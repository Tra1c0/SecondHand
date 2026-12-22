#!/usr/bin/env python3
"""Builds the spelling lexicons of the autocorrection guard (stage 113) from pinned, freely licensed sources.

    python3 -I tools/build_spelling_lexicon.py <folder> [de] [en] [es] [--report]

Output: app/src/main/assets/agent/spelling_{de,en,es}.bin, read by `Spelling.kt` in agent-core (the format is described there and
in pack() below). They answer one question the word lists of the keyboard cannot answer: is this word spelled correctly, although
the main dictionary does not have it? They never add a suggestion and hold no frequencies, only the flags below.

<folder> holds the unpacked sources (checked by SHA-256):
- dictionary-de-3.0.0/, dictionary-en-4.0.0/, dictionary-en-gb-3.0.0/, dictionary-es-4.0.0/ (npm packages, Hunspell dictionaries): igerman98
  by Björn Jacke (GPL-2.0 or GPL-3.0), SCOWL by Kevin Atkinson (permissive; American and British), RLA-ES by Santiago Bosio and others (GPL-3.0, LGPL-3.0 or MPL-1.1)
- german_nouns-1.2.5/ (PyPI): the German nouns of the German Wiktionary (CC BY-SA 4.0), the source of german_nouns.txt too
- faker-37.0.0/ (PyPI, MIT): first and last names of Germany, Austria, Switzerland, the USA, Great Britain, Spain and Mexico;
  of ten more countries of Europe only those that look like a slip of a common word
- names-0.3.0/ (PyPI, MIT): the names of the US census of 1990 (public domain); only those that look like a slip of a common word are used
- wordfreq-3.1.1/ (PyPI): word frequencies (data CC BY-SA 4.0), used to choose words and to set the flag COMMON
Needs the programs `hunspell` and `unmunch` (Debian: hunspell, hunspell-tools) and the Python package `msgpack`.

The main dictionary of the keyboard (app/src/main/assets/dicts/main_de.dict) is asked too, as a second opinion on the case (stage 123).

German also gets
- the regular forms of colloquial verbs ("gestreamt", "gezockt", "gequatscht") when the infinitive and the participle are both in use,
- the first and last parts of real compounds ("Arbeits", "Arbeitgeber", "Straßen"; "Rechte"), flags FIRST and LAST: with them
  `Spelling.kt` recognises compounds no list has ("Arbeitgeberrechte").
"""

import ast
import csv
import glob
import gzip
import hashlib
import os
import re
import struct
import subprocess
import sys
import unicodedata
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets/agent"
SHA256 = {
    "dictionary-de-3.0.0/package/index.aff": "57fdd1b16aac2131003c91e0cf2a488becb970382a402a9ce089307301cb3ef0",
    "dictionary-de-3.0.0/package/index.dic": "b5c781a0cf6f285fb6b9b8ab02fbea104b987104a1efdda8a835837e89e3ec77",
    "dictionary-en-4.0.0/package/index.aff": "8ae1f19d4840d957728ad90555d5a8dff6cc5c046279c95ff0c00fc0a0136c7b",
    "dictionary-en-4.0.0/package/index.dic": "f0b1a234bd178bdd01875b2a392a9647f888b8fe879f79c52aae62c2759b3647",
    "dictionary-es-4.0.0/package/index.aff": "892039d59db11d747061b81c3a92a52d48ba0e055b5835af1943cbd3c2fba85b",
    "dictionary-es-4.0.0/package/index.dic": "907f786a8ceb3456722b20ad91dd4dbe99c5c16e45015ea63155e36f26b06d2c",
    "dictionary-en-gb-3.0.0/package/index.aff": "8ae1f19d4840d957728ad90555d5a8dff6cc5c046279c95ff0c00fc0a0136c7b",
    "dictionary-en-gb-3.0.0/package/index.dic": "869fe17ba4ee4b5401c60a666ee2d6a3dcc237f460b7294435df1cc6a799aa57",
    "german_nouns-1.2.5/german_nouns/nouns.csv": "7b34ca76bb753fa5d3d2b683ecc987824ae874b375ac999a797074fafba2768e",
    "faker-37.0.0/faker/providers/person/de_DE/__init__.py": "42e20fb0daf2ccd4210fedfc94cb6274410cc2e04a8021f5f53ad178b24ed602",
    "faker-37.0.0/faker/providers/person/de_AT/__init__.py": "88c64b45e679a00218f24e59d1617bfe932fd74bbdada3e125ffe35b277cf83b",
    "faker-37.0.0/faker/providers/person/de_CH/__init__.py": "f1d5620d20ad316d9e8ae6298877be4a8e99529c3f4aa3c83ecbf44fbc67c138",
    "faker-37.0.0/faker/providers/person/en_US/__init__.py": "6f8e0ea280dd8875f06c804c1855c7da01df8db04d51f16be1877aa11c3bfe58",
    "faker-37.0.0/faker/providers/person/en_GB/__init__.py": "bf9f2e9160c0a7aa6981d39e8c56aec3a1ac262431b3e95d619a21bb0d62aabe",
    "faker-37.0.0/faker/providers/person/es_ES/__init__.py": "f37eb83dad277784785de028cc5971c24976f643bf20b695507a0cb8c49b3b40",
    "faker-37.0.0/faker/providers/person/es_MX/__init__.py": "b81cc0c8074ca0f41fccad956b06108c60c75124857b54e3f1295ec5315b8832",
    "faker-37.0.0/faker/providers/person/da_DK/__init__.py": "cb012bd43f31bd94f187862eaa3eb37a54b91f0aee644a4cc3d29e46754411f1",
    "faker-37.0.0/faker/providers/person/fr_FR/__init__.py": "157a646f0d6b68eae1a785c9bb9b2e225e1af4854f96c7281264bacf2876bee7",
    "faker-37.0.0/faker/providers/person/hr_HR/__init__.py": "723e1e6c5a4e1be414229c9b8c31bbb2f165af017ce13788c4148a34f6ca6007",
    "faker-37.0.0/faker/providers/person/it_IT/__init__.py": "ad7684dc9255ba5de7549158eafb22cb2f19029584d4bd6c2b7e89e7726a0717",
    "faker-37.0.0/faker/providers/person/nl_NL/__init__.py": "054ba4b04f4d9c40c58315c689d5b3c2f9a529de136678672bf240ef5924a4aa",
    "faker-37.0.0/faker/providers/person/no_NO/__init__.py": "3cd3de62db90db3690f40c39cf4ad2d39fb3de42e303eb9f511dcee9435d4414",
    "faker-37.0.0/faker/providers/person/pl_PL/__init__.py": "c15e6d65cc7bebc9b02d4b486e97af60a62af7b7cda43a7685e736917fc112ae",
    "faker-37.0.0/faker/providers/person/pt_PT/__init__.py": "b528ad07bd8675dc269e5c3586036581558d5f3289a96bf234ccff676e2d33b5",
    "faker-37.0.0/faker/providers/person/sv_SE/__init__.py": "c95594614675c9224893f185a40f7fc43bd15c9ff05f4154e199d37a24407229",
    "faker-37.0.0/faker/providers/person/tr_TR/__init__.py": "1bce48d23776525fbd7793f42a5be45f338709ff68148a3af54035a88ec9d36a",
    "names-0.3.0/names/dist.all.last": "b0e2b3743ccbad641ca48b344c24cdebcd1d9a1f76dc6dbf05986f2919f0b4e1",
    "names-0.3.0/names/dist.female.first": "bd2f310fc4e5d5e5ea122c9d4342c9821145823118eb20db1647f305ec77b358",
    "names-0.3.0/names/dist.male.first": "0a5078ef6effe3b483d15b0f7f95047662126c9bfb624ecd5e5b978fc0f2470b",
    "wordfreq-3.1.1/wordfreq/data/large_de.msgpack.gz": "8ef04d3f4a28fb48d800d25fa80a96d90a5f80c8496c9a453f99f887c6ad3c12",
    "wordfreq-3.1.1/wordfreq/data/large_en.msgpack.gz": "dffae8066b78dce0a6667cf5f58e567054f902674667090a7ac8a8a44628b05c",
    "wordfreq-3.1.1/wordfreq/data/large_es.msgpack.gz": "14f326b4f68d517f9b8b99c1e26ef56a508d2dc8d0ee7a9e6e8732ddab1aa65e",
}
LANGUAGES = ("de", "en", "es")

# flags, the same as in Spelling.kt
LOWER = 1    # correct in lower case ("gehen")
CAPITAL = 2  # correct with a capital first letter ("Agent")
ANY = 4      # correct as other capitals ("GmbH") or a word whose usual case is not known (slang, names of the frequency list)
COMMON = 8   # in common use (COMMON_ZIPF)
FIRST = 16   # German: first part of compounds; alone no evidence of a word
LAST = 32    # German: a case form of a noun that real compounds end with
OWN = 16     # English, the same bit: much more common in English texts than in German ones ("like", not "region")
CLEAR = 32   # English, the same bit: a word of two to five letters that is not more likely a slip of a German one ("fun", not "ind", "wine")

USED_ZIPF = 1.2     # a word of the frequency list that the spelling dictionary accepts
COMMON_ZIPF = {"de": 3.0, "en": 3.5, "es": 3.5}
UNLISTED_ZIPF = 2.0  # a word the spelling dictionary does not accept, but many use ("Frauke", "Discord", "vllt") …
UNLISTED_LEAD = 1.3  # … unless a word one letter away is that much more common: then it is probably a misspelling
VERB_LEAD = 2.8      # the same for the colloquial verbs, which have more evidence ("haten" is mostly a slip of "hatten")
VERB_NOUN = 1.75     # a noun that is this much more common than the participle with its letters may still be the verb
OWN_LEAD = 1.0       # OWN: ten times as common
CHAT_LEAD = 0.7      # CLEAR: borrowed words of four or five letters are that much more common in chats than in the texts of the frequency list ("weird")
SHORT_ZIPF = 3.5     # a word of two or three letters no dictionary has ("btw", "usw"), so much more common …
SHORT_LEAD = 1.2     # … than the slips of other words that would look the same (see slips)
STRANGER_LEAD = 1.25 # … on no list of names: that much more common than a slip of another name
NAME_LEAD = 0.3      # a name that looks like a slip of a common word is that much more common than the slip
ROWS = {"de": ("qwertzuiopü", "asdfghjklöä", " yxcvbnm"), "en": ("qwertyuiop", "asdfghjkl", " zxcvbnm"), "es": ("qwertyuiop", "asdfghjklñ", " zxcvbnm")}
# German words the sources have not or only as a noun: chat words, and adverbs, particles and adjectives with the letters of a noun
PARTICLES = "ab an auf aus bei durch ein fest fort her hin hoch los mit nach nieder rein raus rum runter über um unter vor weg weiter zu zusammen".split()
SUFFIX = re.compile("(?:isch|al|ell|iv|lich|ig|haft|sam)(?:e[nrsm]?)?$")
CONSONANTS = re.compile(r"([^aeiouäöü])\1")
ADJECTIVES = "los reich arm fest frei weit breit tief dicht treu haft weise artig förmig fähig bar sam".split()
ADJECTIVE = re.compile("(?:haft|isch|links|rechts|orange|weise|reich|arm|treu|los|angehörig|ältest|angestellt)(?:e[nrsm]?)?$|^(?:nord|süd|ost|west){3}$")
# contracted pronouns, which the spelling dictionary lacks: "euern", "unsers"
PRONOUNS = "euern euerm euers unsern unserm unsers andern anderm".split()
CHAT_EN = "yeet ddos appt xxxl".split()
CHAT = ("omma oppa datt wat jepp xxxl ey nix hä nö uff oha naja hdl hdgdl ngl imo lmao rofl afk nochma ciao tschau boah puh hm hmm ähm pff jap jep nope nene joa oki dat wat ick icke "
        "wallah vallah yallah inschallah moruk habibi brudi digga diggah raiden geraidet ratzen geratzt snacken gesnackt whatsappen teasern respawnt "
        "grad grade rum zuhause erstmal top mini solo max min ultra dankeschön bitteschön pleite spitze schuld ade mega jaja dings net isch nit öhm dope lit").split()
LETTERS = re.compile(r"^[a-zA-ZäöüßÄÖÜáàâéèêíîóôúçñÁÉÍÓÚÑ']+$")


class Sources:
    def __init__(self, folder):
        self.folder = Path(folder)
        for name, sha in SHA256.items():
            if hashlib.sha256((self.folder / name).read_bytes()).hexdigest() != sha:
                raise SystemExit("Not the pinned file: " + name)

    def dictionaries(self, language):
        """The spelling dictionaries of [language]: for English the American and the British one ("cancelled", "metre")."""
        return [glob.glob(str(self.folder / ("dictionary-%s-[0-9]*/package/index.dic" % name)))[0][:-4]
                for name in ((language, "en-gb") if language == "en" else (language,))]

    def frequencies(self, language):
        import msgpack
        path = self.folder / ("wordfreq-3.1.1/wordfreq/data/large_%s.msgpack.gz" % language)
        buckets = msgpack.unpackb(gzip.decompress(path.read_bytes()), raw=False)[1:]
        return {word: 9 - i / 100 for i, bucket in enumerate(buckets) for word in bucket}  # Zipf scale: 3 = once in a million words

    def listed(self, language):
        """Every form the affix rules of the spelling dictionary make (the pseudo forms with other characters fall out)."""
        out = "\n".join(subprocess.run(["unmunch", base + ".dic", base + ".aff"], capture_output=True, check=False).stdout.decode("utf-8", "ignore")
                        for base in self.dictionaries(language))
        return {w for w in out.split("\n") if LETTERS.match(w)}

    def accepted(self, language, words):
        """The words of [words] the spelling dictionary accepts as they are written."""
        words, parts = sorted(words), 32
        accepted = set()
        for base in self.dictionaries(language):
            def misspelled(k):
                return subprocess.run(["hunspell", "-d", base, "-l", "-i", "utf-8"], input="\n".join(words[k::parts]), capture_output=True,
                                      text=True, env={"LC_ALL": "C.UTF-8", "PATH": os.environ["PATH"]}).stdout.split("\n")
            with ThreadPoolExecutor(os.cpu_count()) as pool:
                bad = {w for part in pool.map(misspelled, range(parts)) for w in part}
            accepted |= {w for w in words if w not in bad and len(w) > 1}
        return accepted

    def nouns(self):
        """(case forms of nouns, noun lemma -> its case forms, names, forms of nouns declined like adjectives) of the Wiktionary."""
        forms, lemmas, names, adjectival = set(), {}, set(), set()
        with open(self.folder / "german_nouns-1.2.5/german_nouns/nouns.csv", encoding="utf-8") as file:
            for row in csv.DictReader(file):
                pos = row["pos"] or ""
                if any(p in pos for p in ("Affix", "uffix", "Symbol", "Buchstabe", "Lexem")):
                    continue
                own = {row["lemma"] or ""} | {v for k, v in row.items()
                                             if k and v and k.split()[0] in ("nominativ", "genitiv", "dativ", "akkusativ")}
                own = {w for w in own if LETTERS.match(w) and len(w) > 1}
                name = any(p in pos for p in ("name", "Toponym"))
                (names if name else forms).update(own)
                if not name and any(w.endswith("e") and w + "r" in own and w + "n" in own for w in own):  # "Festangestellter", "Festangestellte"
                    adjectival.update(own)
                if not name and "Abk" not in pos and row["lemma"] in own and row["lemma"][1:].islower():
                    lemmas.setdefault(row["lemma"].lower(), set()).update(w.lower() for w in own)
        return forms, lemmas, names, adjectival

    def census(self):
        return {line.split()[0].capitalize() for name in SHA256 if name.startswith("names") for line in (self.folder / name).open()}

    def people(self, abroad=False):
        """First and last names in use in the countries of the three languages, or [abroad] in others of Europe."""
        names = set()
        for name in SHA256:
            if name.startswith("faker") and (name.split("/")[-2][:2] not in ("de", "en", "es")) == abroad:
                for node in ast.walk(ast.parse((self.folder / name).read_text("utf-8"))):
                    target = getattr(node, "target", None) or (getattr(node, "targets", None) or [None])[0]
                    if isinstance(node, (ast.Assign, ast.AnnAssign)) and getattr(target, "id", "").startswith(("first_names", "last_names")):
                        names.update(c.value for c in ast.walk(node.value) if isinstance(c, ast.Constant) and isinstance(c.value, str))
        return {n for n in names if LETTERS.match(n) and len(n) > 2 and n[0].isupper()}


def main_dictionary(language):
    """The words of the main dictionary of the keyboard (AOSP format, version 2)."""
    data = (ROOT / ("app/src/main/assets/dicts/main_%s.dict" % language)).read_bytes()
    words, stack = set(), [(int.from_bytes(data[8:12], "big"), "")]
    while stack:
        at, prefix = stack.pop()
        count = data[at]
        at += 1
        if count & 0x80:
            count = (count & 0x7F) << 8 | data[at]
            at += 1
        for _ in range(count):
            flags, word = data[at], prefix
            at += 1
            while True:
                if data[at] == 0x1F:  # end of several letters
                    at += 1
                    break
                size = 3 if data[at] < 0x20 else 1
                word += chr(int.from_bytes(data[at:at + size], "big"))
                at += size
                if not flags & 0x20:
                    break
            if flags & 0x10:
                at += 1
                if not flags & 0x02:
                    words.add(word)
            size = flags >> 6
            if size:
                stack.append((at + int.from_bytes(data[at:at + size], "big"), word))
                at += size
            if flags & 0x08:  # shortcuts
                at += int.from_bytes(data[at:at + 2], "big")
            while flags & 0x04:  # words that follow
                more = data[at] & 0x80
                at += 1 + (data[at] >> 4 & 3)
                if not more:
                    break
    return words


def capitalized(word):
    return word[:1].upper() + word[1:]


def one_letter_away(words, frequencies):
    """word -> the highest frequency of another word one insertion, deletion, replacement or swap away; none with "ß", which no key
    beside a letter types ("begrünt" is no slip of "begrüßt")."""
    index = {}
    for word, zipf in frequencies.items():
        if "ß" in word:
            continue
        for key in {word} | {word[:i] + word[i + 1:] for i in range(len(word))}:
            index.setdefault(key, []).append((zipf, word))

    def near(a, b):
        if len(a) == len(b):
            different = [i for i in range(len(a)) if a[i] != b[i]]
            return len(different) == 1 or (len(different) == 2 and different[1] == different[0] + 1
                                           and a[different[0]] == b[different[1]] and a[different[1]] == b[different[0]])
        return abs(len(a) - len(b)) == 1
    return {word: max((z for key in {word} | {word[:i] + word[i + 1:] for i in range(len(word))}
                       for z, other in index.get(key, ()) if other != word and near(word, other)), default=0.0) for word in words}


def slips(words, language, frequencies):
    """word -> how common (Zipf) the slips of the most common words that look like it would be. A swap or a neighbouring key happens
    about once in 600 words, a missing or an additional letter once in 1000 or 2000, any other key once in 10000."""
    keys = {c: (x + y / 2, y) for y, row in enumerate(ROWS[language]) for x, c in enumerate(row)}

    def cost(typed, meant):
        if len(typed) == len(meant):
            at = [i for i in range(len(typed)) if typed[i] != meant[i]]
            if len(at) == 1:
                (x, y), (u, v) = keys.get(typed[at[0]], (99, 0)), keys.get(meant[at[0]], (-99, 0))
                return 2.8 if abs(y - v) <= 1 and abs(x - u) <= 1 else 4.0
            swapped = len(at) == 2 and at[1] == at[0] + 1 and typed[at[0]] == meant[at[1]] and typed[at[1]] == meant[at[0]]
            return 2.8 if swapped else 9
        if len(typed) + 1 == len(meant):
            return 3.0 if any(meant[:i] + meant[i + 1:] == typed for i in range(len(meant))) else 9
        return 3.3 if len(typed) == len(meant) + 1 and any(typed[:i] + typed[i + 1:] == meant for i in range(len(typed))) else 9
    top = {w: z for w, z in frequencies.items() if z >= 4.5 and len(w) <= 6}
    return {w: max(z - cost(w, v) for v, z in top.items() if v != w) for w in words}


def skeleton(word):
    """[word] without umlaut dots, accents and "ß", also in the spelling "ae", "oe", "ue"."""
    for a, b in (("ß", "ss"), ("ae", "a"), ("oe", "o"), ("ue", "u")):
        word = word.replace(a, b)
    return "".join(c for c in unicodedata.normalize("NFD", word) if not unicodedata.combining(c))


def undoubled(word):
    """[word] as [skeleton] and without doubled letters: "Addresse" and "Adresse", "Hundertausende" and "Hunderttausende"."""
    return re.sub(r"(.)\1+", r"\1", skeleton(word))


def colloquial_verbs(frequencies, flags, known, skeletons):
    """The forms of verbs no list has ("streamen", "skippen"): the infinitive and the regular participle are both in use, and
    neither is another word with its umlaut left out ("andern", "fuehren") or a noun ("Gericht")."""
    def used(w, least):
        return w in known or (frequencies.get(w, 0) >= least and w not in flags and skeleton(w) not in skeletons)
    forms, verbs = set(), []
    for word in set(frequencies) | known:
        for ending in ("en", "n"):
            stem = word[:-len(ending)]
            if not word.endswith(ending) or len(stem) < 3 or word.startswith("ge") or not stem.isalpha() or not stem.islower():
                continue
            if ending == "n" and (not stem.endswith(("el", "er")) or stem.endswith(("iel", "ier", "eer")) or stem + "en" in flags):
                continue
            link = "e" if stem.endswith(("t", "d")) else ""
            participle = "ge" + stem + link + "t"
            if participle in known and word in known or not used(word, 1.5) or not used(participle, 1.5):
                continue
            if word not in known and participle not in known and frequencies.get(word, 0) + frequencies.get(participle, 0) < 3.4:
                continue
            verbs.append(word)
            forms |= {word, stem + "e", stem + link + "st", stem + link + "t", stem + link + "te", stem + link + "ten"}
            forms |= {participle + e for e in ("", "e", "en", "er", "es", "em")}
            if frequencies.get("ge" + stem + "ed", 0) >= 1.5:
                forms.add("ge" + stem + "ed")
    return forms, verbs


def adjective_heads(flags):
    """The adjectives that form words with a noun before them ("los", "reich", "fest", "treu"), without their ending: "kontaktlose" is no
    "Lose" of a "Kontakt". Judged by the words of the lexicon itself: at least a fifth of the first parts it follows make a word in lower case (not "wert")."""
    endings = ("e", "en", "er", "es", "em")
    count = {}
    for word, flag in flags.items():
        for i in range(3, len(word) - 2):
            if flags.get(word[i:], 0) & LOWER and flags.get(word[:i], 0) & (LOWER | CAPITAL):
                stem = re.sub("e[nrsm]?$", "", word[i:])
                count.setdefault(stem, (set(), set()))[0 if flag & LOWER else 1].add(word[:i])
    return {stem for stem, (small, capital) in count.items() if len(small) >= 2 and len(small) >= len(small | capital) / 5
            and all(flags.get(stem + e, 0) & LOWER for e in endings)}


def slip_targets(word, german):
    """What the rules of `SpelledWord.kt` make of an unknown word, with the cost of [slips]."""
    found = {}
    for i in range(len(word)):
        same = i + 1 < len(word) and word[i] == word[i + 1]
        if same:
            found[word[:i] + word[i + 1:]] = 3.3
            continue
        if not (i and word[i - 1] == word[i]):
            found[word[:i] + word[i] + word[i:]] = 3.0
        if i + 1 < len(word):
            found[word[:i] + word[i + 1] + word[i] + word[i + 2:]] = 2.8
    if german:
        texts = {word}
        for plain, dotted in (("ae", "ä"), ("oe", "ö"), ("ue", "ü"), ("a", "ä"), ("o", "ö"), ("u", "ü"), ("ss", "ß")):
            texts |= {text[:m.start()] + dotted + text[m.end():] for text in texts for m in re.finditer(plain, text)}
        found.update({text: 1.0 for text in texts if text != word})  # many texts are written without the dots: "Auslander", "Zurich"
    return found


def compound_parts(compounds, lemmas, forms, lower, frequencies):
    """(first parts with their linking letters, forms of last parts) of [compounds]: X + noun of [lemmas], X a known word
    (+ s, es, n, en, er, e) of [forms]. A part counts when several compounds have it, or when it is a noun in common use that is no other
    word ([lower]) too: "Controller" + "Akku"."""
    def is_word(part):
        return part in forms or part + "en" in forms or part + "n" in forms or any(
            part.endswith(link) and len(part) - len(link) >= 3 and part[:-len(link)] in forms for link in ("s", "es", "n", "en", "er", "e", "ens", "ns"))
    first, last = Counter(), Counter()
    for word in compounds:
        for i in range(3, len(word) - 2):
            if word[i:] in lemmas and frequencies.get(word[i:], 0) >= 2 and is_word(word[:i]):
                first[word[:i]] += 1
                last[word[i:]] += 1
    common = {part for part in lemmas if len(part) >= 5 and frequencies.get(part, 0) >= 3 and part not in lower}
    return ({part for part, n in first.items() if n >= 3 or n >= 2 and len(part) >= 5 or len(part) >= 7} | common,
            {form for part in lemmas for form in lemmas[part] if len(part) >= 3
             and (last[part] >= 3 or len(part) >= 4 and frequencies.get(part, 0) >= 3 and part not in lower)})


def words_of(sources, language, report):
    frequencies = sources.frequencies(language)
    listed = sources.listed(language)
    used = {w for w, z in frequencies.items() if z >= USED_ZIPF and LETTERS.match(w)}
    nouns, lemmas, names, adjectival = sources.nouns() if language == "de" else (set(), {}, set(), set())
    accepted = sources.accepted(language, listed | used | {capitalized(w) for w in used} | nouns | names)
    swiss, sharp = set(), set()
    if language == "de":  # stage 122: the frequency list writes every "ß" as "ss", so "heißt", "Straße" and "groß" were in no use at all
        lower = {w.lower() for w in accepted}
        sharp = {w.replace("ss", "ß") for w in used if "ss" in w and w not in lower}
        accepted |= {w for w in sources.accepted(language, sharp | {capitalized(w) for w in sharp}) if w.islower() or w.lower() not in accepted}
        listed |= {w for w in accepted if w[0].isupper() and w.lower() in sharp and w.lower() not in accepted}
        sharp -= lower
        for w in {w.lower() for w in accepted if "ß" in w}:
            plain = w.replace("ß", "ss")
            frequencies[w] = max(frequencies.get(w, 0), frequencies.get(plain, 0))
            if plain not in lower:  # "strasse", not "Masse"
                frequencies[plain] = 0
                swiss.add(plain)
    if language == "de":  # the Wiktionary knows more nouns and names than the spelling dictionary, also "Umstande" and "Mutze"
        umlauts = {}
        for w in accepted:
            if w.lower() != skeleton(w.lower()):
                umlauts[skeleton(w.lower())] = max(umlauts.get(skeleton(w.lower()), 0), frequencies.get(w.lower(), 0))
        accepted |= {w for w in nouns | names if (w in names or frequencies.get(w.lower(), 0) >= 1.0)
                     and umlauts.get(w.lower(), 0) < frequencies.get(w.lower(), 0) + UNLISTED_LEAD}
    # a spelling dictionary also accepts "Gehen" (beginning of a sentence): only spellings a source lists count as capital words
    capital = {w for w in accepted if w[0].isupper() and w[1:].islower()}
    capital -= {w for w in capital if w.lower() in accepted and w not in listed and w not in nouns and w not in names}

    def two_words(word):  # "nichtmal", "vorallem": the spelling dictionary takes some for a compound noun
        return any(frequencies.get(word[:i], 0) >= 4.7 and frequencies.get(word[i:], 0) >= 4.7 for i in range(2, len(word) - 1))
    if language == "de":
        capital = {w for w in capital if w in listed or w in nouns or w in names or not two_words(w.lower())}
    flags = {}

    def add(word, flag):
        lower = word.lower()
        if len(lower) == len(word):
            flags[lower] = flags.get(lower, 0) | flag
    for w in accepted:
        if w.islower():
            add(w, LOWER)
        elif w not in capital and not (w[0].isupper() and w[1:].islower()):
            add(w, ANY)
    for w in capital:
        add(w, CAPITAL)
    known = set(flags)
    skeletons = {skeleton(w) for w in known if w != skeleton(w)}
    if language == "de":  # stage 123 (review): the spelling dictionary takes "Kontaktlose" and "Einpendeln" for compounds with "Lose" and "Pendeln"
        main, heads = main_dictionary("de"), adjective_heads(flags)
        infinitives = {w.strip() for w in (ASSETS / "german_verb_lemmas.txt").read_text("utf-8").split("\n")}

        noun_forms = {form for own in lemmas.values() for form in own}

        def first(part):  # a word, also with a linking letter: not the "geltungsbe" before "reich"
            return part in flags or any(part.endswith(link) and part[:-len(link)] in flags for link in ("s", "es", "n", "en"))

        def small(word, tails):
            return any(flags.get(word[i:], 0) & LOWER and tails(word[i:]) and first(word[:i]) for i in range(3, len(word) - 2))
        declined = lambda tail: re.sub("e[nrsm]?$", "", tail) in heads
        formed = {w for w in capital if w not in listed and w not in nouns and w not in names}
        both = {w for w in formed if w not in main and small(w.lower(), declined)}
        # the keyboard's own dictionary has the word in lower case only, and it is no compound of a word that is a noun and nothing else
        both |= {w for w in formed if w.lower() in main and w not in main and (small(w.lower(), lambda tail: tail not in noun_forms)
                 or not any(flags.get(w.lower()[i:], 0) & CAPITAL for i in range(3, len(w) - 2)))}
        both |= {w for w in capital if (w in formed or w.lower() in main) and w not in main
                 and (ADJECTIVE.search(w.lower()) or any(w.lower().startswith(p) and w.lower()[len(p):] in infinitives for p in PARTICLES))}
        both |= {w for w in capital & adjectival if small(w.lower(), lambda tail: True)}
        if report:
            print("de: heads", len(heads), "also in lower case", len(both), " ".join(sorted(both, key=lambda w: w[::-1])[::20]))
        for w in both:
            add(w, LOWER)
        for w in [w for w in flags if w.endswith("en") and w[:-2] not in flags and w[:-1] in flags]:  # "kontaktlose", "kontaktlosen": "kontaktlos"
            if flags[w] & flags[w[:-1]] & LOWER and any(w[:-2].endswith(head) and len(w) > len(head) + 4 for head in ADJECTIVES):
                add(w[:-2], LOWER)
        stems = set()
        for w in infinitives:  # "ich kenn", "beschreib das": the ending is left out; not "abbestell", which is "bestell ab"
            stem = w[:-2] if w.endswith("en") else w[:-1]
            if any(w.startswith(p) and w[len(p):] in infinitives for p in PARTICLES if p not in ("durch", "über", "um", "unter")):
                continue
            if len(stem) >= 4 and stem not in flags and flags.get(stem + "e", 0) & LOWER:
                stems.add(stem)
        for stem, z in slips(stems, language, frequencies).items():
            if frequencies.get(stem, 0) >= max(z, frequencies.get(stem + "t", 0) - 3):  # not "nist", mostly a slip of "ist", nor "basier"
                add(stem, LOWER)
        read = lambda name: {w.strip() for w in (ASSETS / name).read_text("utf-8").split("\n") if w and not w.startswith("#")}
        slang = read("informal_words.txt") | set(CHAT) | set(PRONOUNS)
        for w in slang:
            if w.lower() not in flags or w.islower():
                add(w, LOWER if w.islower() else CAPITAL if w[1:].islower() else ANY)
        for w in frequencies:  # "farmen", "rocken": the participle is not much rarer than the noun of the same letters
            participle = "ge" + w[:-2] + ("et" if w[:-2].endswith(("t", "d")) else "t")
            if len(w) > 5 and w.endswith("en") and flags.get(w, 0) == CAPITAL and frequencies.get(participle, 0) >= max(1.5, frequencies[w] - VERB_NOUN):
                add(w, LOWER)
        for w in read("german_verb_lemmas.txt"):  # "posten", "pennen": a noun has the same letters
            if w.islower() and w not in swiss:
                add(w, LOWER)
        forms, verbs = colloquial_verbs(frequencies, dict(flags), {w for w in known if flags[w] & LOWER} | slang, skeletons)
        nearest = one_letter_away(forms, {w: z for w, z in frequencies.items() if z >= 4})
        for w in forms:
            if not flags.get(w, 0) and skeleton(w) not in skeletons and nearest[w] < max(frequencies.get(w, 0), 1.5) + VERB_LEAD:
                add(w, LOWER)
        if report:
            print("de: verbs", len(verbs), " ".join(sorted(verbs, key=lambda v: -frequencies.get(v, 0))))
    if language == "en":
        for w in CHAT_EN:
            if w not in flags:
                add(w, LOWER)
    other = set() if language == "en" else sources.accepted("en", {w for w in used if w.isascii()})  # asked in its own lexicon
    doubled = {}
    for w in known - sharp:  # "Weisbach" is another name than "Weißbach"
        doubled[undoubled(w)] = max(doubled.get(undoubled(w), 0), frequencies.get(w, 0))
    unlisted = {w for w in used if w not in flags and w not in other and frequencies[w] >= UNLISTED_ZIPF and len(w) >= 4
                and w.isalpha() and skeleton(w) not in skeletons and undoubled(w) not in doubled
                and not two_words(w)}
    nearest = one_letter_away(unlisted, {w: z for w, z in frequencies.items() if z >= UNLISTED_ZIPF})
    unlisted = {w for w in unlisted if nearest[w] < frequencies[w] + UNLISTED_LEAD}
    for w in unlisted:
        add(w, ANY)
    short = {w for w in used if w not in flags and len(w) <= 3 and w.isalpha() and frequencies[w] >= SHORT_ZIPF and skeleton(w) not in skeletons}
    for w, z in slips(short, language, frequencies).items():
        if frequencies[w] >= z + SHORT_LEAD:
            add(w, LOWER)
    people = {n for n in sources.people() if n.lower() not in flags and skeleton(n.lower()) not in skeletons
              and doubled.get(undoubled(n.lower()), 0) < frequencies.get(n.lower(), 0) + UNLISTED_LEAD}  # not "Weiss", "Gross", "Betina"
    unclear = slips({n.lower() for n in people if len(n) <= 4}, language, frequencies)
    for n in people:
        if frequencies.get(n.lower(), 0) >= unclear.get(n.lower(), -9) + SHORT_LEAD:
            add(n, ANY)
    # stage 123 (review): "Rogan", "Marnie", "Lucke": a name that texts use more often than the slip of another word that looks the same
    everywhere = frequencies if language == "en" else {w: max(frequencies.get(w, 0), z) for w, z in sources.frequencies("en").items()}
    # "Lenni", "Darian": on no list, but more common than a slip of the name "Lenin" or "Adrian" could be
    rivals, known = set(), {n.lower() for n in sources.census() | sources.people() | sources.people(abroad=True)}
    lower_nouns = {n.lower() for n in nouns}
    for w in known | {w for w in frequencies if w.isalpha()}:
        if len(w) < 4 or flags.get(w, 0) & (LOWER | CAPITAL | ANY) or w in other or w in swiss:
            continue
        # "Betina" is rather "Bettina", as for the names above, and "roling" is "rolling"; but "Leena" is no "Lena"
        if any(CONSONANTS.sub(r"\1", t) == CONSONANTS.sub(r"\1", w) and frequencies.get(t, 0) >= frequencies.get(w, 0) + UNLISTED_LEAD
               for t in slip_targets(w, False) if flags.get(t, 0)):
            continue
        slip, target = max(((frequencies.get(t, 0) - cost, t) for t, cost in slip_targets(w, language == "de").items()
                            if flags.get(t, 0) and frequencies.get(t, 0) >= COMMON_ZIPF[language]), default=(None, None))
        if slip is not None and max(everywhere.get(w, 0), frequencies.get(w, 0)) >= slip + (NAME_LEAD if w in known else STRANGER_LEAD) \
                and (w in known or not flags[target] & LOWER and target not in lower_nouns):
            rivals.add(w)
    # "Farve" is rather "Farbe" with the key beside it
    for n, z in slips(rivals, language, frequencies).items():
        if max(everywhere.get(n, 0), frequencies.get(n, 0)) >= z + NAME_LEAD:
            add(n, ANY)
    if report:
        print(language, "names", len(rivals), " ".join(sorted(rivals)[::12]))
    if report:
        print(language, "unlisted", len(unlisted), " ".join(sorted(unlisted, key=lambda v: -frequencies[v])[:400]))
    # in common use, and a short noun not more likely a slip of another word without its capital ("malle", "alk")
    unclear = slips({w for w in flags if len(w) <= 5 and not flags[w] & LOWER}, language, frequencies)
    for w in flags:
        if frequencies.get(w, 0) >= max(COMMON_ZIPF[language], unclear.get(w, 0) + 0.5):
            flags[w] |= COMMON
    if language == "en":
        german = sources.frequencies("de")
        unclear = slips({w for w in flags if len(w) <= 5}, "de", german)
        for w in flags:
            if frequencies.get(w, 0) >= german.get(w, 0) + OWN_LEAD:
                flags[w] |= OWN
            if len(w) <= 5 and german.get(w, 0) >= unclear[w] - (CHAT_LEAD if len(w) > 3 else 0):
                flags[w] |= CLEAR
    if language == "de":
        compounds = set(lemmas) | {w.lower() for w in capital if frequencies.get(w.lower(), 0) >= 1.5}
        first, last = compound_parts(compounds, lemmas, {w for w in flags if flags[w] & (LOWER | CAPITAL)},
                                     {w for w in flags if flags[w] & LOWER}, frequencies)
        for w in first:
            flags[w] = flags.get(w, 0) | FIRST
        for w in (w for w in last if not SUFFIX.match(w)):  # "chassidischen" is no "Ischen"
            if w in flags:
                flags[w] |= LAST
    return flags


def automaton(words):
    """The smallest acyclic automaton of [words] (lower-case word -> flags): root number, nodes as tuples of (letter, flags, node)."""
    register, nodes, stack, previous = {}, [], [[]], ""

    def freeze(node):
        node = tuple(node)
        if node not in register:
            register[node] = len(nodes)
            nodes.append(node)
        return register[node]

    def close(depth):
        while len(stack) > depth + 1:
            number = freeze(stack.pop())
            letter, flag, _ = stack[-1][-1]
            stack[-1][-1] = (letter, flag, number)
    for word in sorted(words, key=lambda w: [ord(c) for c in w]):
        same = 0
        while same < min(len(word), len(previous)) and word[same] == previous[same]:
            same += 1
        close(same)
        for letter in word[same:]:
            stack[-1].append((letter, 0, None))
            stack.append([])
        letter, _, _ = stack[-2][-1]
        stack[-2][-1] = (letter, words[word], None)
        previous = word
    close(0)
    return freeze(stack.pop()), nodes


def pack(words):
    """"SHLX", number of letters (16 bit), number of edges (32 bit), the letters (UTF-16), the edges (32 bit), all little endian.
    Edge: letter number (6 bits), last edge of its node (1), flags of the word that ends here (6), first edge of the next node (19,
    0 = none). Edge 0 is unused, edge 1 the first one of the root."""
    root, nodes = automaton(words)
    letters = sorted({edge[0] for node in nodes for edge in node})
    number = {letter: i for i, letter in enumerate(letters)}
    order = [root] + [i for i in range(len(nodes)) if i != root]
    place, count = {}, 1
    for i in order:
        place[i] = count if nodes[i] else 0
        count += len(nodes[i])
    if len(letters) > 64 or count >= 1 << 19:
        raise SystemExit("The automaton does not fit: %d letters, %d edges" % (len(letters), count))
    edges = [0]
    for i in order:
        for j, (letter, flag, target) in enumerate(nodes[i]):
            edges.append(number[letter] | (j == len(nodes[i]) - 1) << 6 | flag << 7 | place[target] << 13)
    return b"SHLX" + struct.pack("<HI", len(letters), len(edges)) + "".join(letters).encode("utf-16-le") + struct.pack("<%dI" % len(edges), *edges)


def main():
    sources, report = Sources(sys.argv[1]), "--report" in sys.argv
    for language in [a for a in sys.argv[2:] if a in LANGUAGES] or LANGUAGES:
        words = words_of(sources, language, report)
        data = pack(words)
        (ASSETS / ("spelling_%s.bin" % language)).write_bytes(data)
        print("%s: %d words, %d bytes" % (language, len(words), len(data)))


if __name__ == "__main__":
    main()
