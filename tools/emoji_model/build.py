#!/usr/bin/env python3
"""Builds app/src/main/assets/emoji_model.bin: which emojis fit a whole message, for German, English and Spanish.

Runs on a computer only; the phone looks numbers up and adds them (model.py says how). What goes in:
  sources.py   the emojis of the keyboard, their keywords, word vectors and word frequencies (free data sets, see make.sh)
  messages/    example messages with the emojis that fit and some that would be silly, written by a language model for this
               purpose; no messages of real people
  words.txt    words that need care
What it does: every word gets its vector; a table "vector -> emoji" and a short code of its own for every word and pair of the
example messages are fitted so that the emojis given for a message become likely and the silly ones do not (soft-max, Adam, two
passes: without a limit, then with RANK numbers per word). A judge of its own learns which messages need no emoji, another one which
are grave: those of messages/grave_*.tsv and those with a grave word of words.txt and sober emojis, but none of lookalikes.tsv; and judge.tsv,
messages that use the same words in earnest and in fun, only for this judge.

Usage: OMP_NUM_THREADS=1 python3 -I build.py --sources <directory made by make.sh> --palette <assets/emoji> --out <emoji_model.bin>
         [--golden <file for the Kotlin test>] [--cache <file>] [--test]
--test also measures check/test*.tsv, which are not to be looked at while anything is still being changed.
"""
import argparse, collections, itertools, json, pathlib, pickle, re, sys, time, types
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import numpy as np
import scipy.sparse as sp
import model, sources
from model import LANGS, RARE

HERE = pathlib.Path(__file__).resolve().parent
RANK = 48                                       # with the numbers for "grave" and for "nothing fits"
WORDS = {"de": 60000, "en": 30000, "es": 30000}
STEPS = 200
QUIET_PEOPLE = 2.0                              # a word for a group of people alone needs no emoji
FALSE_QUIET = 0.01                              # this share of the messages with emojis may stay without a row
FALSE_GRAVE = 0.02                              # this share of the messages that want no sober emoji may be taken for grave
SKIN = re.compile("[\U0001F3FB-\U0001F3FF]")
T0 = time.time()


def say(*a): print(f"{time.time() - T0:5.0f} s", *a, flush=True)


# --- what goes in

def read_messages(folder, canon):
    out = []
    for path in sorted(folder.glob("*.tsv")) if folder.is_dir() else [folder]:
        for n, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            c = line.split("\t")
            if len(c) != 4 or c[0] not in LANGS: sys.exit(f"{path.name}:{n}: {line!r}")
            good, bad = ([x for x in dict.fromkeys(canon(e) for e in part.split() if e != "-") if x] for part in c[2:])
            out.append(types.SimpleNamespace(lang=c[0], text=c[1], good=good, bad=[b for b in bad if b not in good], file=path.stem))
    return out


NO_MEANING = 32                                 # only here: the word gets no vector


def spelled_out(form):
    """The keys a word of words.txt stands for: "akku/handy+/ist+tot" is "akku tot", "akku ist tot", "handy tot", "handy ist tot"."""
    glue = " … " if ".." in form else " "
    for words in itertools.product(*(part.split("/") for part in form.replace("..", "+").split("+"))):
        words = [w for w in words if w]
        if len(words) > (2 if glue != " " else 4): sys.exit(f"{form!r}: too many words")
        yield glue.join(words)


def read_care(path):
    """nokeyword: {(language, word)}, careful: {language: {what model.careful_bits asks for: bits}}, only and never: {bit: emojis}"""
    bits = {"grave": model.GRAVE, "crisis": model.CRISIS, "light": model.LIGHT, "gentle": model.PEOPLE, "people": model.PEOPLE | NO_MEANING}
    none, careful, only, never = set(), {l: {} for l in LANGS}, {}, {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"): continue
        what, where, *words = line.split()
        if what in ("only", "never"): {"only": only, "never": never}[what].setdefault(bits[where] & ~NO_MEANING, []).extend(w.replace(sources.FE0F, "") for w in words)
        elif what == "nokeyword": none |= {(where, model.word_form(w)) for w in words}
        else:
            for w in (w for form in words for w in spelled_out(form)): careful[where][w] = careful[where].get(w, 0) | bits[what]
    return none, careful, only, never


def prepare(args):
    """Vectors of the words and how well each emoji's keywords fit them. Takes a while and 2 GB, so it can be kept in a file."""
    if args.cache and args.cache.exists(): return pickle.loads(args.cache.read_bytes())
    src = types.SimpleNamespace(cldr=args.sources / "full/package", derived=args.sources / "derived/package",
        emojilib=args.sources / "emojilib-4.0.3.tgz", emoogle=args.sources / "emoogle-emoji-search-engine-1.0.2.tgz")
    offered, bare = sources.palette(args.palette, True)
    vec = sources.Vectors(args.sources / "mini.h5"); say(len(vec.row), "vectors")
    score = sources.Scorer(vec, sources.keywords(src, list(offered)), list(offered), offered); say(len(score.k), "keywords,", len(score.targets), "emojis")
    rows, zipf, vectors, keywords = {}, {}, {}, {}
    for l in LANGS:
        freq = [(model.word_form(w.lower()), z) for w, z in sources.frequencies(args.sources / "wf", l) if all(map(model.letter, w)) and len(w) < 25]
        known = {w for w, _ in freq[:60000]}; rows[l], z, v = {}, [], []; often = {}
        for w, value in freq: often.setdefault(w, value)
        for w, value in freq:
            if len(rows[l]) == WORDS[l]: break
            if w in rows[l] or model.RUN.search(w) and max(model.runs(w), key=lambda x: often.get(x, -1)) != w: continue   # "sooo"
            x = vec.one(l, w)
            if x is None and l == "de" and len(w) >= 8: x = vec.compound(l, w, known)
            if x is None: continue
            rows[l][w] = len(z); z.append(value); v.append(x)
        zipf[l] = np.round(np.clip(np.array(z, np.float32), 0, 15.9) * 16) / 16; vectors[l] = np.stack(v).astype(np.float32); keywords[l] = []
        for a in range(0, len(z), 1000):
            for x in score(vectors[l][a:a + 1000]):
                best = float(x.max()); top = np.argsort(-x, kind="stable")[:model.KEYWORDS]
                keywords[l].append([(int(e), float(x[e]) - 0.3) for e in top if x[e] >= max(model.KEYWORD_FROM, 0.7 * best)])
        say(l, len(z), "words down to the frequency", round(float(z[-1]), 2))
    result = (offered, bare, score.targets, rows, zipf, vectors, keywords)
    if args.cache: args.cache.write_bytes(pickle.dumps(result, 4))
    return result


# --- messages as numbers

def matrices(messages, words, vectors, keywords, emojis, vocabulary=None):
    """Q: sum of the word vectors, X: words and pairs, M: keywords (messages x emojis); vocabulary: {word or pair: column}"""
    seen = []
    for m in messages:
        toks = words.tokens(m.text); w = model.weights_of(toks); seen.append((words.use(toks, w, m.lang), model.learned_of(toks, w)))
    if vocabulary is None:
        count = collections.Counter(f for _, feats in seen for f in feats)
        vocabulary = {f: i for i, f in enumerate(f for f, n in count.items() if n >= (3 if " " in f else 2))}
    Q = np.zeros((len(messages), 300), np.float32); M = np.zeros((len(messages), len(emojis)), np.float32); r, c, x = [], [], []
    for n, (used, feats) in enumerate(seen):
        for l, i, a in used:
            Q[n] += a * vectors[l][i]
            for e, g in keywords[l][i]: M[n, e] += a * g
        known = [(vocabulary[f], v) for f, v in feats.items() if f in vocabulary]; size = (sum(v for _, v in known) + 1) ** 0.5
        for j, v in known: r.append(n); c.append(j); x.append(v / size)
    return Q, sp.csr_matrix((x, (r, c)), shape=(len(messages), len(vocabulary)), dtype=np.float32), M, vocabulary


def targets(messages, number):
    Y = np.zeros((len(messages), len(number)), np.float32); N = np.zeros_like(Y)
    for i, m in enumerate(messages):
        for r, e in enumerate(e for e in m.good if e in number): Y[i, number[e]] = 1 / (1 + 0.25 * r)   # the best ones come first
        for e in m.bad:
            if e in number: N[i, number[e]] = 1
    return Y, N


# --- fitting

class Adam:
    def __init__(self): self.m = self.v = 0.0; self.n = 0
    def __call__(self, g):
        self.n += 1; self.m = 0.9 * self.m + 0.1 * g; self.v = 0.99 * self.v + 0.01 * g * g
        return self.m / (1 - 0.9 ** self.n) / (np.sqrt(self.v / (1 - 0.99 ** self.n)) + 1e-9)


def softmax(L): L = np.exp(L - L.max(1, keepdims=True)); return L / L.sum(1, keepdims=True)


def pull(L, share, N):
    """How the values of the emojis have to change: up for the fitting ones, down for the rest and more so for the silly ones."""
    Z = softmax(L); G = Z - share
    return (G + 0.3 * Z * (N - (Z * N).sum(1, keepdims=True))) / len(L)


def fit(Q, X, M, Y, N):
    """bias, P (vector -> code), D (word or pair -> code), R (code -> emoji), k (weight of the keywords)"""
    some = Y.sum(1) > 0; Q, X, M, N = Q[some], X[some], M[some], N[some]; share = Y[some] / Y[some].sum(1, keepdims=True)
    XT, n = X.T.tocsr(), len(Q); count = share.sum(0) + 0.14; bias = np.log(count / count.sum()).astype(np.float32)
    B = np.zeros((Q.shape[1], M.shape[1]), np.float32); U = np.zeros((X.shape[1], M.shape[1]), np.float32); k = 8.0; steps = [Adam() for _ in range(3)]
    for _ in range(STEPS):                               # without a limit
        G = pull(bias + Q @ B * 10 + X @ U * 3 + np.float32(k) * M, share, N)
        B -= (0.05 * steps[0](10 * (Q.T @ G) + B / n)).astype(np.float32); U -= (0.05 * steps[1](3 * (XT @ G) + 0.1 * U / n)).astype(np.float32)
        k = max(0.0, k - 0.2 * float(steps[2](float((G * M).sum()))))
    say("dense model fitted, weight of the keywords", round(k, 1))
    # the directions that matter most for these messages are the start of the short codes
    A = np.concatenate([10 * B * (np.sqrt((Q ** 2).mean(0)) + 1e-6)[:, None], 3 * U * (np.sqrt(np.asarray(X.multiply(X).mean(0)).ravel()) + 1e-6)[:, None]])
    R = np.linalg.eigh(A.T @ A)[1][:, ::-1][:, :RANK - 2].T.astype(np.float32); P, D = 10 * B @ R.T, 3 * U @ R.T
    keep = (1e-1, 1e-1, 1e-2); steps = [Adam() for _ in range(5)]
    for t in range(1, STEPS + 1):                        # with it
        H = Q @ P + X @ D; G = pull(bias + H @ R + np.float32(k) * M, share, N); GR = G @ R.T; slow = 0.005 * (1 + np.cos(np.pi * t / STEPS))
        for a, g, s, d in zip((P, D, R), (Q.T @ GR, XT @ GR, H.T @ G), steps, keep):
            a -= (slow * (np.sqrt((a ** 2).mean()) + 1e-3) * s(g + d * a / n)).astype(np.float32)
        bias -= (slow * steps[3](G.sum(0))).astype(np.float32); k = max(0.0, k - 10 * slow * float(steps[4](float((G * M).sum()))))
    return bias, P, D, R, k


def fit_judge(Q, X, yes, weight):
    """Which messages are of a kind: weight per vector and per word or pair, and the value to begin with."""
    F = sp.hstack([sp.csr_matrix(Q * 3), X * 3]).tocsr(); FT = F.T.tocsr(); s = np.where(yes, weight, 1.0); s /= s.sum()
    w, c, a, b = np.zeros(F.shape[1]), 0.0, Adam(), Adam()
    for _ in range(300):
        g = s * (1 / (1 + np.exp(-(F @ w + c))) - yes); w -= 0.05 * a(FT @ g + 3e-4 * w); c -= 0.05 * float(b(g.sum()))
    return 3 * w[:300], 3 * w[300:], c


def judge(name, Q, X, yes, weight, wrong, spared, hard=0):
    """fit_judge, with a beginning that takes only the share [wrong] of the messages [spared] for one of the kind, judged on messages it has not seen.
    The last [hard] messages are those of judge.tsv."""
    part = np.arange(len(yes)) % 5; value = np.zeros(len(yes))
    for p in range(5):
        v, d, c = fit_judge(Q[part != p], X[part != p], yes[part != p], weight); value[part == p] = Q[part == p] @ v + X[part == p] @ d + c
    start = float(np.quantile(value[spared], 1 - wrong))
    say(f"{name} from {start:.2f}: right for {100 * (value[yes] > start).mean():.0f} % of its {yes.sum()} messages")
    if hard: say(f"hard ones: {(value > start)[-hard:][yes[-hard:]].sum()} of {yes[-hard:].sum()} grave seen, {(value > start)[-hard:][~yes[-hard:]].sum()} of {(~yes[-hard:]).sum()} harmless taken for grave")
    v, d, c = fit_judge(Q, X, yes, weight)
    return v, d, c - start


# --- measuring

def measure(name, rows, messages, canon):
    r = collections.Counter()
    for m, row in zip(messages, rows):
        row = [canon(e) for e in row][:5]; good, bad = set(m.good), set(m.bad)
        if not good: r["none"] += 1; r["quiet"] += not row; continue
        fit = [e in good for e in row]; r["n"] += 1; r["first"] += fit[:1] == [True]; r["any"] += any(fit); r["fit"] += sum(fit); r["shown"] += len(row)
        r["silly"] += any(e in bad for e in row); r["empty"] += not row
    n = max(1, r["n"])
    say(f"{name}: {r['n']} messages | first fits {100 * r['first'] / n:.0f} % | one of 5 fits {100 * r['any'] / n:.0f} % | {100 * r['fit'] / max(1, r['shown']):.0f} % of the shown fit"
        f" | a silly one among 5: {100 * r['silly'] / n:.0f} % | empty {100 * r['empty'] / n:.0f} % | quiet where nothing fits {r['quiet']}/{r['none']}")


GOLDEN = [("de", t) for t in ("Straße gesperrt!!", "sooooo müüüde...", "hahahahah", "HAHA was?!", "z.B. heute im Kino", "Nein! Doch. Ohh…", "muede und huebsch",
    "Zeitungsartikel gelesen", "Taschenlampe weg", "Donaudampfschifffahrt", "komme heute Sparring", "ich geh's an", "geht\u2019s dir gut?", "\U0001F44D\U0001F3FD super",
    "erster Satz. Zweiter Satz mit Pizza", "Pizza!\nGitarre", "good luck morgen", "te quiero", "1234", "", "   ", "?", "xqzw", "İstanbul", "Cafe\u0301", "Tür-Schlüssel",
    "mein Opa ist gestorben", "halllooo wie gehts", "Schifffahrt", "Hahahha", "siehe https://pizza.de/x und a@b.de", "ist er heute nacht gestorben", "Essstörung", "mit Essstäbchen", "Akku war tot, Mama ist gestorben", "Akku war tot Mama ist gestorben", "sorry mein Handy war tot. Er wurde nur 34 Jahre alt.", "sie ist tot, konnte vor Scham nicht reden", "bin vor Scham fast gestorben", "er ist", "er ist behindert", "die Ausländer", "meine Schwester sitzt im Rollstuhl", "ich lach mich tot", "Treffen um 14 Uhr", "\u039f\u0394\u039f\u03a3 a", "\U00010400bc Hund")]
GOLDEN += [("de", "komme heute Sparring \U0001F94A freu mich"), ("en", "don't worry"), ("en", "gym later?"), ("en", "my dog passed away"), ("es", "qué calor hace"), ("es", "tengo hambre"), ("fr", "komme heute Sparring"), ("", "Pizza")]


def write_golden(reader, check, path):
    """What the model says to some messages, for the Kotlin test: layout, text (JSON), quiet, bits of the careful words, emoji and value ..."""
    lines = []
    for layout, text in GOLDEN + [(m.lang, m.text) for m in check[::4]]:
        v, quiet, bits = reader.values(text, layout)
        lines.append("\t".join([layout, json.dumps(text, ensure_ascii=True), str(int(quiet)), str(bits)]
            + [f"{reader.emojis[i]} {v[i]:.4f}" for i in np.argsort(-v, kind="stable")[:12]]))
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for a in ("sources", "palette", "out"): p.add_argument("--" + a, type=pathlib.Path, required=True)
    for a in ("golden", "cache"): p.add_argument("--" + a, type=pathlib.Path)
    p.add_argument("--test", action="store_true")
    args = p.parse_args()
    offered, bare, emojis, rows, zipf, vectors, keywords = prepare(args)
    def canon(e):
        e = SKIN.sub("", e).replace(sources.FE0F, ""); return offered.get(e) or (e if e in bare else None)
    none, careful, only, never = read_care(HERE / "words.txt"); mute = []; first = dict(zip(LANGS, np.cumsum([0] + [len(rows[l]) for l in LANGS])))
    for l in LANGS:
        for w, i in rows[l].items():
            bit = 0
            for key in model.keys_of(w): bit |= careful[l].get(key, 0)
            if (l, w) in none or bit & (model.GRAVE | model.CRISIS | NO_MEANING): keywords[l][i] = []
            if bit & NO_MEANING: vectors[l][i] = 0; mute.append(first[l] + i)
    care = {}
    for l in LANGS:
        for w, bit in careful[l].items(): care[w] = care.get(w, 0) | bit
    messages = read_messages(HERE / "messages", canon); check = [m for f in ("everyday", "hobbies") for m in read_messages(HERE / f"check/{f}.tsv", canon)]
    simple = lambda t: " ".join(w[0] for w in words.tokens(t) if model.is_word(w)); words = model.Words(rows, zipf)
    known = {simple(line.split("\t")[1]) for f in (HERE / "check").glob("*.tsv") if f.stem != "golden" for line in f.read_text(encoding="utf-8").splitlines()} - {""}
    messages = [m for m in messages if simple(m.text) not in known]
    hard = [types.SimpleNamespace(lang=l, text=t, grave=k == "grave") for l, t, k in (line.split("\t") for line in (HERE / "judge.tsv").read_text(encoding="utf-8").splitlines()) if simple(t) not in known]
    # emojis without keywords can be learned from the messages alone
    emojis = list(emojis); more = collections.Counter(e for m in messages for e in m.good if e not in set(emojis)); emojis += [e for e, n in more.most_common() if n >= 3]
    number = {e: i for i, e in enumerate(emojis)}
    say(len(messages), "example messages,", len(emojis), "emojis,", sum(e not in number for m in messages for e in m.good), "mentions of others")
    Q, X, M, vocabulary = matrices(messages + hard, words, vectors, keywords, emojis); Y, N = targets(messages, number); say(len(vocabulary), "words and pairs of their own")
    silent = lambda w: any(care.get(key, 0) & NO_MEANING for key in model.keys_of(w))
    X = (X @ sp.diags([0.0 if silent(w) else 1.0 for w in vocabulary])).tocsr().astype(np.float32); X.eliminate_zeros()
    n = len(messages); Q, X, M, Qh, Xh = Q[:n], X[:n], M[:n], Q[n:], X[n:]
    nothing = Y.sum(1) == 0; bias, P, D, R, k = fit(Q, X, M, Y, N); v, d, quiet = judge("quiet", Q, X, nothing, 10.0, FALSE_QUIET, ~nothing)
    allowed = set(map(canon, only[model.GRAVE])); sober = [[e in allowed for e in m.good] for m in messages]
    listed = [m.file != "lookalikes" and model.careful_bits(words.tokens(m.text), care) & (model.GRAVE | model.CRISIS) > 0 for m in messages]
    grave = np.array([m.file.startswith("grave") or l and all(s) for m, l, s in zip(messages, listed, sober)])
    # not asked: a grave word with an emoji that is not sober and the rest of sensitive.tsv may be either; to a message that wants only sober
    # emojis it makes no difference
    sure = grave | np.array([m.file != "sensitive" and not l and not (s and all(s)) for m, l, s in zip(messages, listed, sober)])
    more = lambda a, h: np.concatenate([a[sure], h]); spared = ~grave & ~nothing & ~np.array([any(s) for s in sober])
    V, U, start = judge("grave", more(Q, Qh), sp.vstack([X[sure], Xh]).tocsr(), more(grave, np.array([m.grave for m in hard])), 3.0, FALSE_GRAVE, more(spared, np.zeros(len(hard), bool)), len(hard))
    join = lambda a, *b: np.concatenate([a, *(x[:, None] for x in b)], 1).astype(np.float32)
    P, D, R = join(P, V, v), join(D, U, d), np.concatenate([R, np.zeros((2, len(emojis)), np.float32)])
    learned = [w for w, i in vocabulary.items() if np.abs(D[i]).max() > 0]; D = D[[vocabulary[w] for w in learned]]
    codes = np.concatenate([vectors[l] @ P for l in LANGS]); codes[mute, -1] = QUIET_PEOPLE
    masks = []
    for bit in (model.GRAVE, model.PEOPLE, model.CRISIS):
        allowed = {number[e] for e in map(canon, only[bit]) if e in number} if bit in only else set(range(len(emojis)))
        masks.append([i for i in range(len(emojis)) if i not in allowed or emojis[i] in set(map(canon, never.get(bit, [])))])
    data = model.write([bare.get(e, e) for e in emojis], bias, R, k, quiet, start, {l: (list(rows[l]), zipf[l], keywords[l]) for l in LANGS}, learned,
        codes, D, {w: b & ~NO_MEANING for w, b in care.items() if b & ~NO_MEANING}, masks)
    args.out.write_bytes(data); say(args.out.name, len(data), "bytes, weight of the keywords", round(k, 1))
    reader = model.Reader(data)
    measure("check, own layout", [reader.row(m.text, m.lang) for m in check], check, canon)
    measure("check, German layout", [reader.row(m.text, "de") for m in check], check, canon)
    if args.golden: write_golden(reader, check, args.golden)
    for f in ["everyday2", "light"] + sorted(f.stem for f in (HERE / "check").glob("test*.tsv") if args.test):
        test = read_messages(HERE / f"check/{f}.tsv", canon); measure(f, [reader.row(m.text, m.lang) for m in test], test, canon)


if __name__ == "__main__": main()
