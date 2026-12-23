#!/usr/bin/env python3
"""Where the emojis and words of the model come from: palette, keywords, word vectors, word frequencies.

Every emoji of the app's palette gets the keywords of CLDR (de, en, es), emojilib (en) and emoogle (en). Every keyword
and every word gets its vector from ConceptNet Numberbatch 19.08 (mini.h5), where German, English and Spanish words lie
in one common space. How well an emoji fits a word is the mean of the best cosine between the word and one of the emoji's
keywords and the cosine between the word and the mean of all its keywords. wordfreq says how frequent a word is.
Used by build.py.
"""
import gzip, hashlib, io, json, pathlib, re, sys, tarfile
import h5py, msgpack
import numpy as np

LANGS = ("de", "en", "es")
FE0F = "\ufe0f"
PALETTES = ("SMILEYS_AND_EMOTION", "PEOPLE_AND_BODY", "ANIMALS_AND_NATURE", "FOOD_AND_DRINK",
            "TRAVEL_AND_PLACES", "ACTIVITIES", "OBJECTS", "SYMBOLS", "FLAGS")
# signs that nobody writes in a chat (they only push real emojis out of the list) and the middle finger
DROP = set("""🖕 🈁 🈂 🈷 🈶 🈯 🉐 🈹 🈚 🈲 🉑 🈸 🈴 🈳 ㊗ ㊙ 🈺 🈵 🔳 🔲 ◼ ◻ ◾ ◽ ▪ ▫ 🔸 🔹 🔶 🔷 🔺 🔻 Ⓜ 🅰 🅱 🆎 🅾
🆑 🔠 🔡 🔤 🔣 〰 ➰ ➿ 〽 ⏏ 🔼 🔽 ⏫ ⏬ ⏭ ⏮ 🔘 🟰 ♾ ⚕ ♀ ♂ #⃣ *⃣ ❔ ❕ ⤴ ⤵ ↩ ↪ ↕ ↔ ↖ ↗ ↘ ↙ 🔃 ✴ ✳ ❇ 🔅 🔆 📶 📳 📴
🔀 🔂 ⛎ 🛅 🛄 🛃 🚹 🚺 🚾 🚻 🚼 🛗 🚱 🚳 🚯 🔞 📵 🗣 👤""".split()) | {chr(c) for c in range(0x1F550, 0x1F568)}
# Keywords that catch the wrong words: first names, surnames and places (en "smith" for the apple Granny Smith
# catches every surname), words that mean something else in the other languages, and offensive ones.
SKIP = {(l, w) for l, ws in {
    "de": "aye maja hamsa heller rip wi-fi fatima michi stein miriam",
    "en": "smith david miriam nicholas karl sasha stein mary tash fife roger koko walt walker bullock olaf joey tai lai sven "
          "paul buckingham ferris chuck picard legolas jack michi nazar hamsa fatima san de th bush idaho polish turkey "
          "carry-on check-in have can as from saw may will ny md us it wi-fi fuck nigga vagina pussy ass dick boobs papa cuba nick",
    "es": "nazar hamsa miriam david sos papa cuba berlina vueltos tash wi-fi md",
}.items() for w in ws.split()}
FLAGS_OUT = "🇷🇪 🇰🇵 🇸🇸 🇦🇸 🇨🇨 🇩🇬 🇲🇫 🇵🇲 🇩🇴 🇪🇦".split()       # catch "reunión", "korea", "sur", "insel", "saint", "ta" ...
PREGNANT = re.compile("schwanger|pregnan|embaraz")     # the only keywords for the three pregnant emojis
STOP = {"de": "der die das ein eine und oder mit von in im am an auf zu zum zur ohne für nicht",
        "en": "the a an of and or with in on to for at by from",
        "es": "el la los las un una de del y o con en a al por para sin"}
STOP = {l: set(s.split()) for l, s in STOP.items()}
WORD = re.compile(r"[^\W\d_]{2,24}")


def flag(e): return any(0x1F1E6 <= ord(c) <= 0x1F1FF or ord(c) == 0xE0067 for c in e)


def palette(folder, flags):
    """Emojis the keyboard can show (without skin tones) and the one offered for each."""
    shown = [line.split(" ")[0] for name in PALETTES
             for line in (folder / f"{name}.txt").read_text(encoding="utf-8").splitlines() if line.strip()]
    shown = [e for e in shown if flags or not flag(e)]
    bare = {e.replace(FE0F, ""): e for e in reversed(shown)}
    offered = {}
    for key in dict.fromkeys(e.replace(FE0F, "") for e in shown):
        base = re.sub("\u200d(?:\u2642|\u2640|\u27a1)", "", key)              # man running, running right
        if base[0] in "👨👩" and "\u200d" in base and "🧑" + base[1:] in bare:
            base = "🧑" + base[1:]                                           # woman cook -> cook
        if re.fullmatch("[👨👩🧑👦👧🧒\u200d]+", base) and len(base) > 1 and "🤝" not in base:
            base = "👨\u200d👩\u200d👧\u200d👦"                                  # all families -> one
        if base[0] in "👨👩" and "❤" in base:
            base = "💏" if "💋" in base else "💑"
        offered[key] = None if base in DROP else base if base in bare else key
    return offered, bare


def emoogle_keywords(js):
    """The object `T` {emoji: [keywords]} out of the package's bundle (read as text, never run)."""
    start = re.search(r"var T=\{", js).end() - 1
    depth, i, quote = 0, start, None
    while True:
        c = js[i]
        if quote:
            if c == "\\": i += 1
            elif c == quote: quote = None
        elif c in "\"'": quote = c
        elif c in "{[": depth += 1
        elif c in "}]":
            depth -= 1
            if not depth: break
        i += 1
    s = js[start:i + 1]
    s = re.sub(r"\\u\{([0-9A-Fa-f]+)\}", lambda m: chr(int(m.group(1), 16)), s)
    s = re.sub(r"\\x([0-9A-Fa-f]{2})", lambda m: chr(int(m.group(1), 16)), s)
    s = re.sub(r"'((?:[^'\\]|\\.)*)'(?=[,\]:}])", lambda m: json.dumps(m.group(1)), s)
    return json.loads(re.sub(r"([{,])([A-Za-z_$][\w$]*):", r'\1"\2":', s))


def member(tgz, name):
    with tarfile.open(tgz) as t: return t.extractfile(name).read().decode("utf-8")


def keywords(args, emojis):
    """{(language, keyword): set of emoji rows}"""
    row = {e: i for i, e in enumerate(emojis)}
    keys = {}
    def add(lang, emoji, words, country=False):
        i = row.get(emoji.replace(FE0F, ""))
        if i is not None and flag(emoji) == country:
            for w in words:
                w = w.replace("_", " ").strip().casefold()               # Numberbatch writes ß as ss
                if w and (lang, w) not in SKIP and (emoji[0] not in "🤰🫃🫄" or PREGNANT.search(w)):
                    keys.setdefault((lang, w), set()).add(i)
    for l in LANGS:
        data = json.loads((args.cldr / f"annotations/{l}/annotations.json").read_text(encoding="utf-8"))
        for e, v in data["annotations"]["annotations"].items(): add(l, e, v.get("tts", []) + v.get("default", []))
        if args.derived:                                                 # country flags: only the country's name
            data = json.loads((args.derived / f"annotationsDerived/{l}/annotations.json").read_text(encoding="utf-8"))
            for e, v in data["annotationsDerived"]["annotations"].items():
                if flag(e) and e not in FLAGS_OUT: add(l, e, [n.split(":", 1)[1] for n in v.get("tts", []) if ":" in n], True)
    for e, v in json.loads(member(args.emojilib, "package/dist/emoji-en-US.json")).items(): add("en", e, v)
    for e, v in emoogle_keywords(member(args.emoogle, "package/dist/index.js")).items(): add("en", e, v)
    return keys


class Vectors:
    def __init__(self, path):
        data = sys.stdin.buffer.read() if str(path) == "-" else pathlib.Path(path).read_bytes()
        print(f"mini.h5: {len(data)} bytes, sha256 {hashlib.sha256(data).hexdigest()}", file=sys.stderr)
        with h5py.File(io.BytesIO(data), "r") as f:
            names = f["mat/axis1"][:]
            keep = np.array([i for i, n in enumerate(names) if n[:6] in (b"/c/de/", b"/c/en/", b"/c/es/")])
            cut = np.flatnonzero(np.diff(keep) > 1)
            blocks = zip([keep[0], *keep[cut + 1]], [*(keep[cut] + 1), keep[-1] + 1])
            m = np.concatenate([f["mat/block0_values"][a:b] for a, b in blocks]).astype(np.float32)
        self.m = m / np.maximum(np.linalg.norm(m, axis=1, keepdims=True), 1e-6)
        self.row = {names[i].decode("utf-8")[3:]: j for j, i in enumerate(keep)}

    def one(self, lang, word):
        j = self.row.get(f"{lang}/{word}")
        return None if j is None else self.m[j]

    def phrase(self, lang, text):
        text = re.sub(r"[^\w\s'-]", " ", text).strip()
        v = self.one(lang, re.sub(r"\s+", "_", text))
        if v is not None: return v
        ws = [w for w in re.split(r"[\s_-]+", text) if w]
        ws = [w for w in ws if w not in STOP[lang]] or ws
        vs = [v for v in (self.one(lang, w) for w in ws) if v is not None]
        return unit(np.sum(vs, axis=0)) if vs and len(vs) >= 0.6 * len(ws) else None

    def compound(self, lang, word, known):
        """German compounds without a vector of their own: the two parts that split it most evenly."""
        best = None
        for i in range(4, len(word) - 3):
            b = word[i:]
            if b not in known: continue
            for a in (word[:i], word[:i - 1] if word[i - 1] in "sn" else ""):
                if len(a) >= 4 and a in known and (best is None or min(len(a), len(b)) > best[0]):
                    va, vb = self.one(lang, a), self.one(lang, b)
                    if va is not None and vb is not None: best = (min(len(a), len(b)), va + vb)
        return None if best is None else unit(best[1])


def unit(v): return v / max(float(np.linalg.norm(v)), 1e-6)


class Scorer:
    def __init__(self, vec, keys, emojis, offered):
        # a country's name must have a vector of its own: the sum of "north" and "korea" would catch "north"
        rows = [(m, vec.one(l, k.replace(" ", "_")) if all(flag(emojis[i]) for i in m) else vec.phrase(l, k))
                for (l, k), m in keys.items()]
        self.missing = sum(v is None for _, v in rows)
        rows = [(m, v) for m, v in rows if v is not None]
        self.k = np.stack([v for _, v in rows])
        n = np.array([len(m) for m, _ in rows])
        self.w = np.where(n <= 8, 1.0, np.maximum(0.55, 1 - 0.1 * np.log2(np.maximum(n, 8) / 8))).astype(np.float32)
        ki = np.concatenate([np.full(len(m), j) for j, (m, _) in enumerate(rows)])
        ei = np.concatenate([np.array(sorted(m)) for m, _ in rows])
        order = np.lexsort((ki, ei)); self.ki, ei = ki[order], ei[order]
        self.have, self.start = np.unique(ei, return_index=True)
        mean = np.zeros((len(emojis), self.k.shape[1]), np.float32)
        np.add.at(mean, ei, self.k[self.ki] * self.w[self.ki][:, None])
        self.mean = (mean / np.maximum(np.linalg.norm(mean, axis=1, keepdims=True), 1e-6))[self.have]
        self.targets = sorted({offered[emojis[i]] for i in self.have} - {None})
        self.flags = np.array([flag(e) for e in self.targets])
        t = {e: j for j, e in enumerate(self.targets)}
        to = np.array([t.get(offered[emojis[i]], -1) for i in self.have])
        self.perm = np.flatnonzero(to >= 0)[np.argsort(to[to >= 0], kind="stable")]
        self.cut = np.unique(to[self.perm], return_index=True)[1]

    def __call__(self, q):
        s = np.maximum(q @ self.k.T, 0) * self.w
        x = 0.5 * np.maximum.reduceat(s[:, self.ki], self.start, axis=1) + 0.5 * np.maximum(q @ self.mean.T, 0)
        x = np.maximum.reduceat(x[:, self.perm], self.cut, axis=1)         # best variant per offered emoji
        x[:, self.flags] *= x[:, self.flags] >= 0.8                        # a flag only for its own country
        return np.round(x, 4)                                              # same order on every machine


def frequencies(folder, lang):
    """wordfreq list: [(token, zipf)] from frequent to rare."""
    raw = msgpack.unpackb(gzip.decompress((folder / f"large_{lang}.msgpack.gz").read_bytes()), raw=False)
    return [(w, 9 - cb / 100) for cb, bucket in enumerate(raw[1:]) for w in bucket]
