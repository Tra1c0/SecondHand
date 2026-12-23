#!/usr/bin/env python3
"""The emoji model of the row "Passt zum Text": how a message becomes emojis. Used by build.py.

A message is a sum over its words. Every word has a short code (RANK numbers); rare words count more than frequent ones.
Words and pairs of words that occur in the example messages have a code of their own on top. The sum times a table
"code -> emoji" gives a value per emoji, to which the emoji's general frequency and, for the word itself, its keywords are
added. The last number of a code says "nothing fits": then the row stays empty, and so it does when the best emoji is only a guess.
The number before it says "this is about death, violence, illness or despair"; a word of words.txt weighs in. Then only sober emojis are
shown.

The file app/src/main/assets/emoji_model.bin holds all of it; `Reader` below reads it exactly as EmojiModel.kt does.
"""
import collections, itertools, re, struct, unicodedata
import numpy as np

RARE = 1e-3                     # weight of a word: RARE / (RARE + its share of all words)
BASE = 0.3                      # keeps a message of frequent words only from shouting
BEFORE = 0.4                    # a sentence counts so much of what the one after it counts
KEYWORD_FROM, KEYWORDS = 0.40, 4  # a word's keywords: from this fit on, this many at most
KNOWN = 2.5                     # Zipf value from which a word of another language, or a part of a compound, is believed
OWN_LANGUAGE = 1.0              # head start of the layout's language
UNKNOWN = 0.5
CLEAR = 1.0                     # an emoji with this value is shown, whatever the judge of silence says
OF_PEOPLE = -1.5                # below this value beside a word for a group of people: no row, a guess ("😢") would be an insult
GUESS = 0.045                   # below this share of the soft-max the best emoji is a guess: no row
LANGS = ("de", "en", "es")
UMLAUTS = (("ae", "ä"), ("oe", "ö"), ("ue", "ü"))
LAUGH = re.compile(r"[bm]?[ou]?[ae]?(?:h+[aei]+){2,}h*|(?:j+a+){4,}j*|(?:j+e+){3,}j*|(?:j+i+){3,}j*")  # "jajaja" may be a German yes
PIECE = re.compile(r"[^ \t\r\n]+")
ADDRESS = re.compile(r"://|www\.|[^@]@[^@]+\.|\.[a-z]{2,}/")  # a piece with this is a web or mail address and says nothing
RUN = re.compile(r"(.)\1{2,}")
GRAVE, PEOPLE, CRISIS, LIGHT = 1, 2, 4, 8  # what a careful word means, see words.txt
LISTED, SAYING = 1.0, -2.5      # so much a grave word of the list, or a saying of it, says to the judge
APART = 3                       # so many words may stand between the two of a pair "a … b"


def letter(c): return unicodedata.category(c)[0] == "L"


def word_form(w):
    w = RUN.sub(r"\1\1\1", w.replace("ß", "ss"))         # "sooooo" is "sooo" for now, see Words.spelled
    return "haha" if LAUGH.fullmatch(w) else w


def runs(w):
    """"halllooo" as it may be meant: every run of letters as it stands ("Schifffahrt"), with two of them ("krass") or one ("so")."""
    n = len(RUN.findall(w)); out = []
    for lengths in itertools.product((3, 2, 1), repeat=n) if n < 4 else [(x,) * n for x in (3, 2, 1)]:
        x = iter(lengths); out.append(RUN.sub(lambda m: m[1] * next(x), w))
    return out


def umlauts(w):
    for a, b in UMLAUTS: w = w.replace(a, b)
    return w


def tokens(text):
    """[(token, sentence)]: words in small letters without apostrophes, and the signs ? ! !! .."""
    text = PIECE.sub(lambda m: " " if ADDRESS.search(m[0]) else m[0], unicodedata.normalize("NFC", text).lower())
    out, sentence, over, i, n = [], 0, False, 0, len(text)
    while i < n:
        c = text[i]
        if letter(c):
            j = i; w = ""
            while j < n and (letter(text[j]) or text[j] in "'’" and j + 1 < n and letter(text[j + 1])):
                if text[j] not in "'’": w += text[j]
                j += 1
            if over: sentence += 1; over = False
            out.append((word_form(w), sentence)); i = j
        elif c in "?!":
            j = i
            while j < n and text[j] in "?!": j += 1
            out.append(("?" if "?" in text[i:j] else "!!" if j - i > 1 else "!", sentence)); over = True; i = j
        elif c in ".…":
            j = i
            while j < n and text[j] in ".…": j += 1
            if j - i > 1 or c == "…": out.append(("..", sentence)); over = True
            elif j == n or text[j].isspace() and text[j] != "\x85": over = True  # not in "z.b."
            i = j
        else:
            if c == "\n" or "\u2190" <= c <= "\u2bff" or c >= "\U0001F000": over = True  # what comes after an emoji is new
            i += 1
    return out


def is_word(t): return t[0] not in "?!."


def weights_of(toks):
    """What each token counts: the last sentence fully, those before it less and less."""
    last = max((s for _, s in toks), default=0)
    return [BEFORE ** (last - s) for _, s in toks]


def learned_of(toks, weights):
    """{word or pair "a b": weight}: what the example messages may know."""
    out = {}
    for (t, _), w in zip(toks, weights): out[t] = max(out.get(t, 0.0), w)
    for (a, s), (b, r), w in zip(toks, toks[1:], weights):
        if s == r: out[a + " " + b] = max(out.get(a + " " + b, 0.0), w)
    return out


def keys_of(word):
    """What a single word may be listed as in words.txt: "krebs", "suizid*", "*krebs"."""
    return [word] + [word[:n] + "*" for n in range(3, len(word) + 1)] + ["*" + word[n:] for n in range(3, len(word) - 2)]


def careful_in(toks, careful):
    """{sentence: what its words mean by the lists of words.txt}: the words, two to four side by side, and pairs "a … b"."""
    words, bits = [t for t in toks if is_word(t[0])], collections.defaultdict(int)
    for i, (a, s) in enumerate(words):
        for k in keys_of(a): bits[s] |= careful.get(k, 0)
        line = a
        for n, (b, r) in enumerate(words[i + 1:i + 2 + APART], 1):
            if r != s: break
            line += " " + b
            bits[s] |= careful.get(a + " … " + b, 0) | (careful.get(line, 0) if n < 4 else 0)
    return bits


def careful_bits(toks, careful):
    """The same for the whole message."""
    out = 0
    for b in careful_in(toks, careful).values(): out |= b
    return out


class Words:
    """Which words of the tables stand for a word that was typed. rows: {language: {word: row}}, zipf: {language: values}"""
    def __init__(self, rows, zipf): self.rows, self.zipf = rows, zipf

    def spelled(self, w):
        """The word as the tables write it: "sooo" is "so", "krasss" is "krass", "muede" is "müde"."""
        value = lambda x: max((float(self.zipf[l][self.rows[l][x]]) for l in LANGS if x in self.rows[l]), default=-1.0)
        if RUN.search(w):
            best = max(runs(w), key=value)               # the first one of the most frequent
            w = best if value(best) >= 0 else next((x for x in runs(w) if self.split(x)), runs(w)[-1])  # "Essstörung"
        u = umlauts(w)
        return u if u != w and value(w) < 0 and u in self.rows["de"] else w

    def tokens(self, text): return [(self.spelled(t) if is_word(t) else t, s) for t, s in tokens(text)]

    def language(self, words, layout):
        best = None
        for l in dict.fromkeys((layout,) + LANGS):
            if l not in self.rows: continue
            s = OWN_LANGUAGE if l == layout else 0.0
            for w in words:
                i = self.rows[l].get(w)
                s += UNKNOWN if i is None else float(self.zipf[l][i])
            if best is None or s > best[0] + 1e-6: best = (s, l)
        return best[1]

    def find(self, w, l):
        """[(language, row, share)]"""
        i = self.rows[l].get(w)
        if i is not None: return [(l, i, 1.0)]
        for m in LANGS:
            i = self.rows[m].get(w) if m != l else None
            if i is not None and self.zipf[m][i] > KNOWN: return [(m, i, 1.0)]
        return self.split(w) if l == "de" else []

    def split(self, w):
        """The two words of a German compound that divide it most evenly."""
        rows, zipf, best = self.rows["de"], self.zipf["de"], None
        known = lambda x: rows.get(x) if len(x) > 2 and x in rows and zipf[rows[x]] >= KNOWN else None
        for i in range(3, len(w) - 2):
            b = known(w[i:])
            if b is None: continue
            for cut in (0, 1, 2):
                if cut == 1 and w[i - 1] != "s" or cut == 2 and w[i - 2:i] not in ("en", "es"): continue
                a = known(w[:i - cut])
                if a is not None and (best is None or min(i, len(w) - i) > best[0]): best = (min(i, len(w) - i), a, b)
        return [("de", best[1], 0.7), ("de", best[2], 0.7)] if best else []

    def use(self, toks, weights, layout):
        """[(language, row, weight)] of a message, already divided by its size"""
        words = [t for t, _ in toks if is_word(t)]
        if not words: return []
        l = self.language(words, layout)
        out = [(m, i, w * share * RARE / (RARE + 10 ** (float(self.zipf[m][i]) - 9)))
               for (t, _), w in zip(toks, weights) if is_word(t) for m, i, share in self.find(t, l)]
        size = sum(a * a for _, _, a in out) ** 0.5 + BASE
        return [(m, i, a / size) for m, i, a in out]


# --- the file

def table(entries):
    """Sorted strings: u32 count, u32 bytes of text, u32 place of every 16th string, then per string: letters shared with the one
    before (0 for every 16th), own length, own bytes (UTF-8)."""
    keys = sorted((k.encode("utf-8"), i) for i, k in enumerate(entries))
    text, places, last = bytearray(), [], b""
    for n, (k, _) in enumerate(keys):
        p = 0
        if n % 16 == 0: places.append(len(text))
        else:
            while p < min(len(k), len(last)) and k[p] == last[p]: p += 1
        text += bytes((p, len(k) - p)) + k[p:]; last = k
    return struct.pack(f"<II{len(places)}I", len(keys), len(text), *places) + bytes(text), [i for _, i in keys]


def scaled(m, bits):
    """whole numbers of so many bits per value, with one scale per column"""
    top = (1 << (bits - 1)) - 1
    s = np.maximum(np.quantile(np.abs(m), 0.9995 if bits == 8 else 0.995, axis=0), 1e-9) / top
    return np.clip(np.round(m / s), -top, top).astype(np.int8), s.astype(np.float32)


def nibbles(q): return ((q[:, 0::2] & 15) | (q[:, 1::2] & 15) << 4).astype(np.uint8).tobytes()


def write(emojis, bias, to_emoji, k, quiet, grave, languages, learned, codes, learned_codes, careful, masks):
    """languages: {l: (words, zipf, keywords)} with keywords = [(emoji, gain)] per word and codes in the same order, one language
    after the other; learned: words and pairs; careful: {what careful_bits asks for: bits}; masks: [emoji numbers] per bit."""
    rank = codes.shape[1]
    out = bytearray(b"EMM1") + struct.pack("<HHfff", rank, len(emojis), k, quiet, grave)
    names = "\n".join(emojis).encode("utf-8")
    out += struct.pack("<I", len(names)) + names + bias.astype("<f4").tobytes()
    q, s = scaled(to_emoji.T, 8)                         # one row per emoji
    out += s.astype("<f4").tobytes() + q.tobytes()
    out += struct.pack("<B", len(masks))
    for m in masks: out += struct.pack(f"<H{len(m)}H", len(m), *sorted(m))
    t, order = table(list(careful)); bits = list(careful.values())
    out += t + bytes(bits[i] for i in order)
    q, s = scaled(learned_codes, 4); t, order = table(learned)
    out += s.astype("<f4").tobytes() + t + nibbles(q[order])
    q, s = scaled(codes, 4); out += s.astype("<f4").tobytes() + struct.pack("<B", len(languages)); o = 0
    for l, (words, zipf, keywords) in languages.items():
        t, order = table(words)
        out += l.encode("ascii") + t + bytes(int(np.clip(round(float(zipf[i]) * 16), 0, 255)) for i in order) + nibbles(q[o:o + len(words)][order])
        out += bytes(len(keywords[i]) for i in order)
        out += b"".join(struct.pack("<HB", e, int(np.clip(round(g * 255), 0, 255))) for i in order for e, g in keywords[i])
        o += len(words)
    return bytes(out)


class Reader:
    """Reads the file, step by step like the phone."""
    def __init__(self, data):
        self.d, self.p = data, 4
        assert data[:4] == b"EMM1"
        self.rank, n, self.k, self.quiet, self.grave = self.take("<HHfff")
        size, = self.take("<I"); self.emojis = data[self.p:self.p + size].decode("utf-8").split("\n"); self.p += size
        assert len(self.emojis) == n
        self.bias = self.array("<f4", n); s = self.array("<f4", self.rank)
        self.to_emoji = self.array("i1", n * self.rank).reshape(n, -1) * s
        self.masks = [list(self.take(f"<{self.take('<H')[0]}H")) for _ in range(self.take("<B")[0])]
        careful = self.strings(); bits = self.array("u1", len(careful)); self.careful = dict(zip(careful, map(int, bits)))
        self.learned_scale = self.array("<f4", self.rank); self.learned = {w: i for i, w in enumerate(self.strings())}
        self.learned_codes = self.codes(len(self.learned)) * self.learned_scale
        self.scale = self.array("<f4", self.rank); rows, zipf, self.word_codes, self.keywords = {}, {}, {}, {}
        for _ in range(self.take("<B")[0]):
            l = data[self.p:self.p + 2].decode("ascii"); self.p += 2
            words = self.strings(); rows[l] = {w: i for i, w in enumerate(words)}
            zipf[l] = self.array("u1", len(words)) / 16; self.word_codes[l] = self.codes(len(words))
            count = self.array("u1", len(words)); start = np.concatenate([[0], np.cumsum(count, dtype=np.int64)])
            pairs = np.frombuffer(data, np.dtype([("e", "<u2"), ("g", "u1")]), int(start[-1]), self.p); self.p += 3 * int(start[-1])
            self.keywords[l] = (start, pairs)
        assert self.p == len(data)
        self.words = Words(rows, zipf)

    def take(self, form):
        v = struct.unpack_from(form, self.d, self.p); self.p += struct.calcsize(form); return v

    def array(self, kind, n):
        a = np.frombuffer(self.d, kind, n, self.p); self.p += a.nbytes; return a

    def strings(self):
        n, size = self.take("<II"); self.p += 4 * ((n + 15) // 16); q, end = self.p, self.p + size; out, last = [], b""
        for _ in range(n):
            p, own = self.d[q], self.d[q + 1]; last = last[:p] + self.d[q + 2:q + 2 + own]; q += 2 + own; out.append(last.decode("utf-8"))
        assert q == end
        self.p = end; return out

    def codes(self, n):
        b = self.array("u1", n * self.rank // 2).reshape(n, -1); q = np.empty((n, self.rank), np.int8)
        q[:, 0::2] = b & 15; q[:, 1::2] = b >> 4
        return np.where(q > 7, q - 16, q).astype(np.int8)

    def code_of(self, toks, layout):
        """(the sum of the codes, what the keywords add per emoji)"""
        w = weights_of(toks); code = np.zeros(self.rank); keys = np.zeros(len(self.emojis))
        for l, i, a in self.words.use(toks, w, layout):
            code += a * self.word_codes[l][i] * self.scale
            start, pairs = self.keywords[l]
            for e, g in pairs[start[i]:start[i + 1]]: keys[e] += a * int(g) / 255
        known = [(self.learned[f], x) for f, x in learned_of(toks, w).items() if f in self.learned]
        if known: code += sum(x * self.learned_codes[i] for i, x in known) / (sum(x for _, x in known) + 1) ** 0.5
        return code, keys

    def values(self, text, layout):
        """(value per emoji, whether the message needs none, what the message means: GRAVE ...)"""
        toks = self.words.tokens(text); code, keys = self.code_of(toks, layout); bits = careful_bits(toks, self.careful)
        said = max((s for s, b in careful_in(toks, self.careful).items() if b & LIGHT), default=None)  # its words count less in a sentence before the last, and so does it
        judged = self.grave + code[-2] + (LISTED if bits & GRAVE else 0) + (0 if said is None else SAYING * BEFORE ** (toks[-1][1] - said))
        bits = bits & ~(GRAVE | LIGHT) | (GRAVE if judged > 0 else 0)
        v = (self.bias + self.to_emoji @ code + self.k * keys).astype(np.float64)
        for b, m in enumerate(self.masks):
            if bits >> b & 1: v[m] = -np.inf
        share = 1 / np.exp(v - v.max()).sum()
        return v, bool(not toks or self.quiet + code[-1] > 0 and v.max() < CLEAR or bits & PEOPLE and v.max() < OF_PEOPLE or share < GUESS), bits

    def row(self, text, layout, limit=9):
        v, quiet, _ = self.values(text, layout)
        return [] if quiet else [self.emojis[i] for i in np.argsort(-v, kind="stable")[:limit] if v[i] > -np.inf]
