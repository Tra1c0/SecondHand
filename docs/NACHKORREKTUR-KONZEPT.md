# Nachkorrektur im Satz und automatische Satzzeichen (Etappen 104 und 105): Konzept

Geschrieben vor dem Code, danach gepflegt. Code-Landkarte: `docs/ARCHITECTURE.md` → „Kern“ (Satzprüfung) und „Geänderte
Upstream-Dateien“ (`InputLogic`), Prüfnachweise: `docs/VALIDATION.md` → „Etappen 104 und 105“. Arbeitsweise:
`.claude/skills/product-initiative/SKILL.md`.

**Auftrag 104 (Owner, Runde 5):** „Korrigiere rückwirkend, sobald der Satzkontext Fehler eindeutig auflöst“, mit sieben
Beispielen (Bruchteil realer Fehlerketten, keine Sonderregeln), „Keine geratenen Korrekturen, Bedeutungsänderungen oder
Stilumschreibungen“, Schutz bewusster Eingaben, Eigennamen, Jugendsprache, Mehrsprachigkeit; Undo, manuelle Rückkorrektur,
Cursor, sensible Felder, offline; „Kontext vor Änderung validieren; keine veralteten Ersetzungen beim Weitertippen.“
**Auftrag 105:** notwendige Nebensatzkommas, Satzabschlüsse, Fragezeichen, fehlende Punkte direkt am letzten Wort vor
Absatzumbrüchen; keine pauschalen Schlüsselwortregeln; Schutz von Listen, Überschriften, URLs, Zahlen, Abkürzungen, Code und
bewusster Zeichensetzung; keine doppelten Zeichen, keine Konflikte mit 104.

**Einrichtung des Owners (Grundlage jeder Zeile):** Xiaomi 15, Android 16; Layouts `de` (QWERTZ), `en-US`, `es`, keines mit
zweiter Sprache; Englisch tippt er meist auf `de`. Korrekturstufe „Behutsam“ (**„Richtige Wörter nie ändern“ an**),
satzbezogene Autokorrektur an, „Rückgängig gemachte Korrekturen merken“ an, personalisierte Vorschläge an, großer deutscher
Tipp-Verlauf. Leertaste ↑ = Rückgängig (sendet Strg+Z an die App), ← → Cursor.

## 1. Was der Owner will, und was dem widerspricht

**Will:** Fehler, die erst der Rest des Satzes zeigt („Ich haben“ ist erst falsch, wenn klar ist, dass „Ich“ das Subjekt
ist), verschwinden ohne eigenes Zutun, so wie die Autokorrektur ein einzelnes Wort repariert. Satzzeichen, die er beim
schnellen Tippen weglässt (Komma vor „dass“, Punkt vor dem Absatz), stehen danach richtig da.

**Widerspricht dem (Antiprompt):**
- Text, der sich ändert, während er weitertippt, oder ein Wort, das er gerade überschreibt, wird von einer alten Prüfung
  zurückgesetzt.
- Eine Änderung, die er nicht bemerkt und nicht rückgängig machen kann, oder die nach dem Rückgängig-Machen wiederkommt.
- „Korrekturen“ an Namen, Slang („Digga“, „wallah“), englischen oder spanischen Einschüben, Dialekt oder Stil
  („Das macht kein Sinn“ ist Umgangssprache, aber nicht jede Umgangssprache ist ein Fehler).
- Ein Komma oder Punkt doppelt, in einer Liste, in einer URL, nach einer Zahl, im Chat-Eingabefeld beim Senden.
- Spürbar langsameres Tippen, ruckelnde Leertaste.
- Eine Liste von Sonderfällen, die genau die sieben Beispiele abdeckt und sonst nichts.

## 2. Der gemeinsame Mechanismus (rückwirkende, geprüfte Änderung)

**Auslöser:** Nach jedem Tastendruck, der ein Wort abschließt (Leerzeichen, Satzzeichen, Enter mit Zeilenumbruch), liest
`LatinIME.onEvent` nach der Verarbeitung der Taste den Text vor der Schreibmarke aus dem Zwischenspeicher von
`RichInputConnection` (bis 300 Zeichen, nur der aktuelle Absatz zählt). Das ist eine Kopie im Speicher, kein Aufruf an die
App, solange der Zwischenspeicher reicht. Nichts wird geloggt.

**Prüfung im Batch der Taste (nach dem Bau geändert):** Die Satzprüfung (rein, `agent-core`) läuft am Ende der Taste, die das Wort
abschließt, noch in deren Batch-Edit, und ihre Änderung geht in denselben Batch. Zuerst lief sie auf dem Vorschlags-Thread und die
Änderung kam als eigene Nachricht danach; im Emulator kam die Meldung des Editors über die verkürzte Stelle dann nach der nächsten
Taste an, die Tastatur hielt sie für eine Cursorbewegung, und ein Buchstabe erschien doppelt („eein“, „nnicht“). Die Prüfung kostet im
Emulator im Median unter einer Millisekunde (Messung `docs/VALIDATION.md`); nur das Lexikon wird beim ersten Wortende auf dem
Vorschlags-Thread geladen, bis dahin wird nicht geprüft. Ergebnis: höchstens eine
Änderung, beschrieben als „ab Position s steht heute A bis zur Schreibmarke, danach soll dort B stehen“ (A und B enden beide
an der Schreibmarke). 104 und 105 laufen nacheinander auf demselben Text: 105 sieht den von 104 schon korrigierten Satz,
beide Änderungen werden zu **einer** Ersetzung zusammengefasst (eine Rücknahme nimmt beide zurück).

**Anwenden nur bei unverändertem Stand:** Angewendet wird nur, wenn kein Wort zusammengesetzt wird, nichts markiert ist, keine Geste
läuft, die Autokorrektur des letzten Worts nicht mehr zurückgenommen werden kann und die App an der Stelle noch genau A zeigt (ein Text,
den die App inzwischen geändert hat, wird nie ersetzt). Ersetzt wird mit
`RichInputConnection.replaceTextBeforeCursorIfUnchanged` (bestehend, Etappe 24f/42: liest den Text in der App selbst noch
einmal, ersetzt mit einer Region und einem Commit, prüft danach). Sonst wird verworfen; beim nächsten Wortende wird der
Satz neu geprüft. Die Schreibmarke steht danach am Ende von B, also an derselben logischen Stelle; Text nach der
Schreibmarke bleibt unberührt (Cursor mitten im Text).

**Rücknahme:** Die Rücktaste **direkt danach** stellt A wieder her (eine Einheit, wie die Rücknahme einer Autokorrektur;
Einstellung „Rücktaste macht Autokorrektur rückgängig“ gilt auch hier). Das zählt als Ablehnung: jedes geänderte Wortpaar
geht an `RejectedCorrections.remember` (Gewichte von 107, mit „Rückgängig gemachte Korrekturen merken“ oder personalisierten
Vorschlägen) und in ein Feldgedächtnis (nie wieder dasselbe Paar in diesem Feld). Jede andere Taste oder eine
Cursorbewegung beendet das Rücknahmefenster. Eine spätere eigene Rückänderung (Owner tippt das alte Wort wieder hin) sieht
die nächste Prüfung als „Paar schon einmal angewendet, jetzt wieder alt“ und zählt sie ebenfalls als Ablehnung, statt neu zu
korrigieren. Strg+Z/↑ (Undo der App) bleibt Sache der App.

**Nie:** in Passwort- und anderen sensiblen Feldern (wie die Autokorrektur: `mInputAttributes`, `mIsPasswordField`), ohne
eingeschaltete Autokorrektur, bei Inkognito, im Sperrzustand (`LockState`), beim Gestenschreiben in diesem Wort, in einem
privaten Text (Etappe 44/45), wenn der Satz zur anderen Sprache neigt, in Feldern mit URL, E-Mail, Zahl. Alles offline.

**Kosten:** Haupt-Thread: Kopie des Texts und ein Post je Wortende; Prüfung typisch unter 1 ms im Hintergrund. Ziel:
Leerzeichen-Latenz Median +<2 ms, p95 +<8 ms gegenüber `main` 9228c5a0.

## 3. Etappe 104: Regeln (allgemein, je mit Nachweis „eindeutig“)

Daten: Verbformen aus UniMorph Deutsch (dieselbe festgeschriebene Quelle wie die Verbliste von Etappe 72, CC BY-SA 3.0;
nur die vom regelmäßigen Muster abweichenden Formen, ergänzt um „sein“ und „tun“, die UniMorph fehlen), Nomen mit Genus,
Kasus und Numerus aus dem deutschen Wiktionary (Datensatz `german-nouns`, CC BY-SA 4.0, nur Grundformen, die das deutsche
Hauptwörterbuch kennt). Geschlossene Wortklassen (Pronomen, Artikel, Präpositionen mit Kasus, Nebensatzeinleiter) stehen im
Code; das ist Grammatik, keine Liste von Fehlern. Ein Wort, das in den Daten fehlt oder mehrdeutig ist, wird nie geändert.

**Gemeinsame Bedingungen jeder Änderung:** nur Deutsch als Tastatursprache; die Satzsprache neigt nicht zur anderen Sprache
(`SentenceLanguage`); das geänderte Wort ist kein eigenes Wort (`Memory`), kein Slang (`InformalWordsStore`), kein
behaltenes Fremdwort (`ForeignWords`), kein gewöhnliches Wort einer anderen aktivierten Sprache, kein abgelehntes Paar; es
gibt genau einen Kandidaten. Entscheidung frühestens, wenn nach dem betroffenen Wort ein weiteres Wort oder ein Satzzeichen
steht (ein Wort Vorlauf).

- **R1 Subjekt–Verb-Kongruenz.** Ein Satz (ab Satzanfang) mit Verb an zweiter Stelle: Vorfeld genau ein Wort (Pronomen,
  Adverb, „das/dies“), dann das finite Verb V. Subjektkandidaten sind alle Wörter des Satzes, die Nominativ sein können
  (Personalpronomen; Artikel+Nomen mit Nominativ-Lesart; „das“, „es“, „sie“ mit allen Lesarten). Ist ein Kandidat **nur**
  Nominativ (ich, du, er, wir, man), ist er das Subjekt (nach dem Bau eingeschränkt, Abschnitt 10). Sonst müssen alle Kandidaten auf dieselbe Person und
  Zahl zeigen. Passt V zu keinem Kandidaten und ergibt sich genau eine passende Form desselben Verbs, wird V ersetzt.
  Hängt die Entscheidung an einem mehrdeutigen „es/sie/das“ nach dem Verb, braucht es danach ein Wort, das kein Nomen,
  Artikel oder Pronomen ist (sonst könnte das echte Subjekt noch kommen: „Dann machen es die anderen“). Kopula (sein, werden,
  bleiben, heißen) nur mit Personalpronomen 1./2. Person oder er. Konjunktiv I („Er habe“) gilt nur als richtig, wenn der
  vorige Satz ein Verb des Sagens enthält (indirekte Rede). Beispiele: „Ich haben das“ → „habe“, „Mir gehen es gut“ →
  „geht“, „Er habe mir“ → „hat“, „Das machen kein Sinn“ → „macht“.
- **R2 Gleich klingendes Wort am Verbplatz.** Steht nach einem Satzanfangs-Pronomen statt eines Verbs eine Präposition oder
  Konjunktion, und gibt es genau eine gleich klingende Form (Auslaut d/t, s/ß/ss, ä/e), die die passende Verbform ist,
  wird ersetzt: „Ihr seit schon“ → „seid“. Nicht bei Ellipsen ohne passende Form („Wir seit gestern hier“ bleibt).
- **R3 das/dass.** „das“ direkt gefolgt von einem Personalpronomen und vor sich ein kleingeschriebenes Verb oder Komma
  nach einem Verb (also weder Artikel noch Relativpronomen möglich), mit einem finiten Verb später im Nebensatz → „dass“.
- **R3b dass/das (Etappe 113, Beispiel des Owners „Danke, dass reicht“).** „dass“ direkt vor einem finiten Verb ohne Subjekt davor
  leitet keinen Nebensatz ein → „das“. Seit 123 nicht vor einem Adjektiv oder Adverb („dass fast alle“, „dass bestimmte Leute“).
- **R4c Vertippter Artikel (Etappe 113, Beispiel des Owners „ser Bildschirm“).** Ein Nicht-Wort direkt vor einem Nomen, das von genau
  einem Artikel eine Nachbartaste entfernt ist und dessen Artikel zu Genus und Fall des Nomens passt → dieser Artikel. Seit 123 nicht,
  wenn das Nomen schon einen Artikel hat. Seit 126 gilt ein Wort einer anderen Sprache, das nur zweimal stehen blieb, nicht mehr als
  Beleg („ser“ blieb sonst für immer); ein behaltenes (Korrektur zurückgenommen), Kontakte, Apps und das persönliche Wörterbuch
  (nur solange es sich nicht selbst füllt) schützen. Der Artikel muss zum Fall der Präposition davor passen („mit dad Auto“ bleibt).
- **R4 Kasus und Genus nach Präposition.** Präposition mit festem Kasus (mit, nach, bei, seit, von, zu, aus → Dativ; durch,
  für, gegen, ohne, um → Akkusativ; Wechselpräpositionen Dativ oder Akkusativ), danach Artikel und **direkt** das Nomen (kein
  Adjektiv dazwischen): passt der Artikel zu keiner Lesart des Nomens im verlangten Kasus und gibt es genau eine passende
  Artikelform, wird der Artikel ersetzt. Ohne Präposition nur, wenn der Satz ein reines Nominativ-Subjekt und ein
  Dativpronomen hat und das Verb keine Kopula ist (dann ist das Nomen Akkusativ). Genus mehrdeutig (Wiktionary nennt zwei)
  → nichts.
- **R5 Großschreibung nach Präposition.** Kleines Wort direkt nach einer Präposition (oder Präposition + Artikel), das das
  Hauptwörterbuch so nicht kennt oder das nur eine finite Verbform ist, dessen großgeschriebene Form aber ein Nomen mit
  Lesart im verlangten Kasus ist: „zu hause“ → „zu Hause“.
- **R6 Fehlerkette über zwei Wörter.** Artikel + zwei großgeschriebene Wörter, bei denen der Artikel zum ersten nur als
  Genitiv passt, obwohl Präposition oder Satz einen anderen Kasus verlangen (vorangestellter Genitiv mit Artikel kommt im
  Chat praktisch nicht vor): Zusammenschluss beider Wörter gegen die Nomen-Daten, Tippabstand (Damerau-Levenshtein ohne
  Leerzeichen und Groß/klein) höchstens 1 je 3 Buchstaben, gleicher Anfang (2 Buchstaben), genau ein Kandidat, Artikel
  passt im verlangten Kasus, Kandidat im Hauptwörterbuch mindestens 100. „mit der Polen Zeit“ → „mit der Polizei“,
  „die Haus Tür“ → „die Haustür“.
- **R7 Hauptwort nach Artikel (Etappe 130, Beispiele des Owners „die ganze leiste“, „ich leiste viel“).** Ein kleines Wort nach Artikel,
  Artikel + Adjektiv oder „beim/zum/im …“, das auch ein Hauptwort ist und dessen Genus und Fall zum Artikel passen, bekommt den großen
  Anfangsbuchstaben, wenn keine Lesart als Verb, Adjektiv oder Partikel übrig bleibt. Zwei Zeitpunkte:
  1. **Beim Tippen** (`Suggest`, wie die Großschreibung aus 113), wenn schon das Davor nur das Hauptwort zulässt: nach einem Adjektiv („die ganze
     leiste“), nach „beim/zum/im“, nach einem Begleiter, der kein Pronomen sein kann („eine frage“, „mein leben“). Sonst steht das
     Hauptwort nur zuerst in der Leiste, die Leertaste lässt das Wort klein.
  2. **Ein Wort später** (`SentenceRepair`), wenn das Davor auch ein Pronomen sein kann: „die leiste ist“ → „Leiste“, aber „die leiste ich mir“,
     „das essen wir heute“, „mit der rede ich nicht“ bleiben, weil das Subjekt folgt. Ein Adjektiv („die liebe Frau“) bleibt, außer direkt
     danach steht das Verb des Satzes („die liebe ist schön“).
  Nie: „die neue“, „der alte“ (Adjektiv ohne sein Hauptwort), Zahlen, „heute“, „mehr“, nach „am besten“ ein Verb, „das mal“ ohne Adjektiv davor.
  Wörter, die klein viel häufiger gemeint sind („halt“, „grad“, „bar“, „weh“), gelten nur nach einer Präposition mit Artikel oder einem Adjektiv als
  Hauptwort; „mir“, „extra“, „sowieso“, „rosa“ nie. Beginnt mit „die“ oder „das“ ein Teilsatz ohne Komma („ich glaube die fragen heute nach“,
  „leute die fragen“), bleibt das Wort klein. Nimmst du einen großen Buchstaben zurück oder tippst links auf dein kleines Wort, bleibt es in
  diesem Feld klein (`RetroCorrections.caseUndone`, nur im Speicher).
- **R7b zurück zum Verb.** „die Frage ich mal“, „das Spiel ich nicht“: Folgt auf Artikel + großes Wort ein Pronomen, das nur Subjekt sein kann, und
  hat der Teilsatz kein anderes Verb, wird das Wort wieder klein; ebenso „den Schlag dir aus dem Kopf“. Das fängt eine Großschreibung der Tastatur auf, die der Satz widerlegt.

**Stand der sieben Beispiele (vor dem Bau, aus den Daten):**

| Beispiel | Ergebnis | Warum |
| --- | --- | --- |
| Mir gehen es gut | Mir geht es gut | R1 („es“ einziges Subjekt, „gut“ schließt ab) |
| Ich haben das nicht gewusst | Ich habe … | R1 („Ich“ nur Nominativ) |
| Er habe mir ein Gefallen getan | Er hat mir ein Gefallen getan | R1 ja; „einen“ **offen**: Wiktionary kennt „der Gefallen“ und „das Gefallen“, „ein Gefallen“ ist als Akkusativ Neutrum grammatisch |
| Ich bin Zeit gestern wieder zu hause | Ich bin Zeit gestern wieder zu Hause | R5 ja; „Zeit“ → „seit“ **offen**: grammatisch möglich („Zeit“ als Nomen), nur eine Wortpaar-Wahrscheinlichkeit („seit gestern“) könnte es entscheiden, die die Wörterbücher nicht enthalten (geprüft: `main_de.dict` hat keine Bigramme) |
| Ihr seit schon da | Ihr seid schon da | R2 |
| Das machen kein Sinn | Das macht kein Sinn | R1 ja; „keinen“ **offen**: „Das macht kein Mensch“ ist dieselbe Struktur und richtig (Objekt vorn) |
| mit der Polen Zeit | mit der Polizei | R6 |

Die drei offenen Teile sind Kollokationen, keine Grammatik. Lösbar nur mit Wortpaar-Häufigkeiten: entweder aus dem Tipp-
Verlauf des Owners (enthält Paare, aber das eben getippte falsche Paar wird beim Abschicken mitgelernt; die Schwelle müsste
auf seinem Gerät geeicht werden, dazu bräuchte es eine neue Lese-Schnittstelle in `ExpandableBinaryDictionary`) oder aus
einem mitgelieferten Bigramm-Bestand (z. B. Wikipedia-Auszug, CC BY-SA, geschätzt 1–3 MB für Funktionswort-Paare).
Vorschlag an den Owner, nicht gebaut.

## 4. Etappe 105: Satzzeichen

- **P1 Komma vor Nebensatz.** Ein Nebensatzeinleiter (dass, weil, ob, obwohl, wenn, falls, sobald, nachdem, bevor, damit,
  während, seit/seitdem, bis, als, wie, indem, sodass, da) mitten im Satz ohne Komma davor, **und** der Nebensatz zeigt
  Verbletztstellung: direkt nach dem Einleiter ein Subjekt (Personalpronomen oder Artikel+Nomen) und als bisher letztes Wort
  ein finites Verb, das zu diesem Subjekt passt. Dann Komma direkt vor dem Einleiter (bei „ohne dass“, „als ob“, „so dass“,
  „statt dass“ vor dem ersten Wort). Nicht nach „und/oder/sowie“, nicht am Satzanfang. „Ich weiß dass er kommt“ → „Ich weiß,
  dass er kommt“; „Ich bin damit zufrieden“ bleibt (kein Subjekt, kein finites Verb danach).
- **P2 Komma nach vorangestelltem Nebensatz.** Satz beginnt mit Einleiter, Subjekt, …, finites Verb V1, direkt danach ein
  weiteres finites Verb V2 → Komma zwischen V1 und V2: „Wenn du kommst bringe Kuchen mit“ → „…kommst, bringe…“.
- **P3 Punkt oder Fragezeichen vor dem Absatz.** Nur wenn Enter in einem mehrzeiligen Feld einen Zeilenumbruch eingefügt hat
  (kein Senden: Felder mit Aktion bekommen nie etwas). Die abgeschlossene Zeile ist ein Satz: mindestens drei Wörter, ein
  finites Verb, letztes Zeichen ein Buchstabe. Fragezeichen, wenn die Zeile mit einem finiten Verb gefolgt von einem
  Subjektpronomen beginnt („Kommst du morgen“) oder mit einem Fragewort direkt vor dem finiten Verb („Wie geht es dir“);
  sonst Punkt. Eingefügt **direkt am letzten Wort** (vor einem etwaigen Leerzeichen).
- **Schutz:** Zeile beginnt mit Aufzählungszeichen (-, *, •, 1., 1), a)); Zeile ohne finites Verb (Überschrift, Gruß,
  „Liebe Grüße“); letztes Wort ist Zahl, URL, E-Mail, Abkürzung (z. B., usw., Dr., Großbuchstabenkürzel), Emoji oder
  enthält Ziffern; Code (Backticks, Klammern, =, ;, ->, {}); schon ein Satzzeichen am Ende oder an der Kommastelle (nie
  doppelt); ein Zeichen, das der Owner an dieser Stelle gelöscht hat (Feldgedächtnis), kommt nicht wieder; einzeilige
  Felder (Suche, Chat-Eingabe mit Senden) nie. Englisch/Spanisch: nur P3 mit Punkt (Fragezeichen nur Englisch bei
  Hilfsverb/Fragewort am Anfang), keine Kommaregeln.

## 5. Zusammenspiel mit vorhandenen Funktionen

- **Autokorrektur (Wort) und Etappe 72/101/107:** unverändert. Die Nachkorrektur läuft danach auf dem schon korrigierten
  Text. Die Rücknahme der Autokorrektur des letzten Worts (`mLastComposedWord`) bleibt; eine Nachkorrektur, die nach dem
  Leerzeichen kam, ist die jüngere Änderung und wird von der ersten Rücktaste zurückgenommen.
- **„Richtige Wörter nie ändern“:** gilt für die Wortkorrektur beim Tippen. Die Nachkorrektur ändert ein richtiges Wort nur,
  wenn der Satz es grammatisch erzwingt; sie hat einen eigenen Schalter (Entscheidung, weil alle sieben Beispiele aus
  richtigen Wörtern bestehen und der Owner sonst nichts davon hätte).
- **Feldbeobachter (Etappe 49):** eine eigene Änderung der Tastatur ist keine Korrektur des Owners: nach dem Ersetzen
  `untrusted()`, damit „gehen → geht“ nicht als Tippfehler gelernt wird.
- **Doppel-Leertaste, Satzzeichen-Tausch, Phantom-Leerzeichen:** der Leerzeichen-Zustand bleibt erhalten (die Ersetzung
  ändert nur Text vor der Schreibmarke, die Endung bleibt gleich).
- **Befehle (`@ki` …), Ablage, Diktat, Zeichen-Kunst:** eingefügter Text ist kein getippter Satz; geprüft wird nur nach
  einer getippten Wortende-Taste.

## 6. Einstellungen

„Tippen & Korrektur → Regeln“: **„Nachkorrektur im Satz“** (104) und **„Satzzeichen ergänzen“** (105), beide Standard an
(Owner zu 105: „Es wäre schön, wenn zukünftig noch Satzzeichen automatisch ersetzt werden“), beide brauchen die
Autokorrektur. Diagnose „Korrektur & Sprache“: Zähler angewendet / zurückgenommen / verworfen (veraltet), nur Zahlen.

## 7. Messung

Messpunkte nur mit `adb shell setprop log.tag.SHLatency DEBUG` aktiv (sonst eine Abfrage je Feldstart): je Taste Zeit vom
Berührungsende (`MotionEvent.getEventTime`) bis zum Ende von `onEvent`, getrennt für Buchstabe und Leerzeichen, und die Dauer
der Prüfung im Hintergrund; nur Zahlen. Frames mit `dumpsys gfxinfo <paket> framestats` beim Tippen eines langen Texts im
Emulator. Erster Commit nur Messpunkte → Vorher-Werte auf `main`-Stand.

## 8. Abnahme-Zeilen

| # | Ausgangslage beim Owner | Aktion | Erwartung | Gegenfall | Nachweis |
| --- | --- | --- | --- | --- | --- |
| 1 | de, Behutsam, Textfeld | „Ich haben das nicht gewusst“ Taste für Taste | „Ich habe das nicht gewusst“, Schreibmarke am Ende | „Sie haben das“ bleibt | Kern `SentenceRepairTest`, Robolectric `RetroCorrectionTest`, Emulator `retro_examples` |
| 2 | dasselbe | „Mir gehen es gut “ | „Mir geht es gut “ | „Dann machen es die anderen“ bleibt | Kern, Robolectric, Emulator |
| 3 | dasselbe | „Ihr seit schon da “ | „Ihr seid schon da “ | „Wir seit gestern hier“ bleibt | Kern, Robolectric, Emulator |
| 4 | dasselbe | „Er habe mir ein Gefallen getan “ | „Er hat mir ein Gefallen getan “ („einen“ offen) | „Sie sagte, er habe …“ bleibt | Kern, Robolectric |
| 5 | dasselbe | „Ich bin Zeit gestern wieder zu hause “ | „… zu Hause “ („seit“ offen) | „zu hausen“ (Infinitiv) bleibt | Kern, Robolectric |
| 6 | dasselbe | „Das machen kein Sinn “ | „Das macht kein Sinn “ („keinen“ offen) | „Das machen wir“ bleibt | Kern, Robolectric |
| 7 | dasselbe | „Ich war mit der Polen Zeit “ | „Ich war mit der Polizei “ | „mit den Polen“ bleibt | Kern, Robolectric, Emulator |
| 8 | Nachkorrektur kam eben | Rücktaste | alter Text zurück, Schreibmarke am Ende, Paar abgelehnt; nächstes Wortende ändert es nicht wieder | zweite Rücktaste löscht normal | Robolectric, Emulator |
| 9 | Owner tippt schnell weiter | nächster Buchstabe vor dem Ergebnis | keine Ersetzung mitten im neuen Wort; beim nächsten Leerzeichen neu geprüft | – | Robolectric (Ergebnis verzögert) |
| 10 | Cursor mitten im Text | Satz vor dem Cursor tippen | nur Text vor dem Cursor ändert sich, Text danach bleibt | – | Robolectric |
| 11 | Passwortfeld, Inkognito, gesperrt | „Ich haben das “ | nichts | – | Robolectric |
| 12 | Slang, Namen, Englisch | „Digga was geht“, „Max haben wir gesehen“?, „I have das“ | nichts | – | Kern, Robolectric |
| 13 | mehrzeiliges Feld | „Ich weiß dass er kommt“ + Enter | „Ich weiß, dass er kommt.⏎“ (eine Einheit) | „Ich weiß, dass er kommt.“ getippt: nichts doppelt | Kern `AutoPunctuationTest`, Robolectric, Emulator |
| 14 | mehrzeiliges Feld | „Kommst du morgen“ + Enter | „Kommst du morgen?⏎“ | „- Milch kaufen“ + Enter bleibt | Kern, Robolectric, Emulator |
| 15 | einzeiliges Feld (Senden) | „Ich komme morgen“ + Senden | kein Punkt | – | Robolectric, Emulator |
| 16 | 104 und 105 zusammen | „Ich glaube das er kommt“ + Enter | „Ich glaube, dass er kommt.“ | – | Kern, Robolectric |
| 17 | Owner löscht den Punkt | Rücktaste nach Enter | Punkt weg (Umbruch bleibt), kommt in diesem Feld nicht wieder | – | Robolectric |
| 18 | langer Text | 300 Zeichen tippen | Leerzeichen Median +<2 ms, p95 +<8 ms; keine zusätzlichen verworfenen Frames | – | Emulator-Messung vorher/nachher |

## 9. Grenzen (bewusst)

- Keine Adjektivendungen (Artikel nur direkt vor dem Nomen), keine Relativsatz- und Infinitivkommas, keine Kommas in
  Aufzählungen, keine Großschreibung außerhalb von Präpositionalgruppen, keine Satzprüfung im Spanischen und Englischen
  außer P3.
- Die drei offenen Kollokationen (Abschnitt 3).
- Gestenschreiben: geprüft wird nach dem Wortende genauso; die Rücknahme gilt nur für die Nachkorrektur.

## 10. Kritik vor dem Bau und was daraus wurde

Ein Prüfer (Opus, nur lesend, Sitzung vom 2026-11-26) hat das Konzept gegen den Chat-Alltag des Owners gelesen. Befunde und Folgen:

1. **R1 sucht das Subjekt im ganzen Satz** (hoch): „Morgen kommen die Jungs weil ich Geburtstag habe“, „Gestern haben meine Eltern
   gesagt ich soll kommen“, „Gestern waren Max und ich im Kino“, „Das gefällt ihr bestimmt“. **Geändert:** Kandidaten nur bis zum
   ersten Einleiter, Komma oder „und/oder“; ein sicheres Subjekt im Mittelfeld nur direkt nach dem Verb, sonst nichts; „ihr“ ist kein
   sicheres Subjekt mehr (auch Dativ und Begleiter), nur noch für R2; ein unbekanntes großgeschriebenes Wort (Name) bricht ab; ein
   zweites finites Verb im Satz, das zum Subjekt passt, bricht ab. Alle Sätze als Gegenfälle in `SentenceRepairTest`.
2. **R3 und P1 entscheiden zu früh** (mittel bis hoch): „Ich habe das ich weiß nicht mehr wo“, „Ich war gestern da er war auch da“.
   **Geändert:** „dass“ und das Komma erst, wenn der Teilsatz zu Ende ist (Satzzeichen, „und“/„oder“, Enter, das finite Verb des
   nächsten Satzes); „da“ wird nie beurteilt. Gegenfälle in den Tests.
3. **Rücknahme mit Leertaste ↑** (mittel): ↑ sendet Strg+Z an die App, was dort mit der Ersetzung geschieht, ist offen.
   **Geändert:** `KeyCode.UNDO` direkt nach einer Nachkorrektur nimmt sie in der Tastatur zurück (kein Strg+Z), wie die Rücktaste.
   Eine spätere Rückänderung von Hand erkennt die Nachkorrektur selbst (gesetztes Paar an derselben Stelle wieder alt), nicht über den
   Feldbeobachter.

Zusätzlich nach dem Bau gemessen (eigene Prüfung): Alle 15 589 Sätze der Baumbank UD German GSD (Webtexte, CC BY-SA 4.0) Wort für Wort
als Präfix geprüft (wie beim Tippen): anfangs 398 Änderungen, nach den Schutzregeln 62, davon fast alle echte Fehler im Korpus
(kleingeschriebene Nomen, „das“ statt „dass“, „für einen Zeit“); verbliebene Fehlgriffe: Konjunktiv I in Nachrichtentext („Er habe zwei …“,
vom Owner für „Er habe mir“ ausdrücklich gewünscht) und Namen wie „die Saale“. Kommas ohne Kommas im Text: 117 richtig gesetzt, 12
nicht im Original, davon die Hälfte doch richtig; verpasst wird der Großteil (Relativsätze, Aufzählungen, Infinitive: bewusst nicht
gebaut). Durchschnitt einer Prüfung auf dem Rechner etwa 20 µs.

## 11. Stand der Abnahme-Zeilen

Siehe `docs/VALIDATION.md` → „Etappen 104 und 105“.

## 12. Die drei offenen Beispiele, noch einmal geprüft (2026-11-26)

- **„ein → einen Gefallen“** über „Akkusativobjekt eines transitiven Verbs, maskulines Nomen“: Das deutsche Wiktionary führt
  „Gefallen“ als maskulin (Gefälligkeit) **und** neutral (Freude, „Gefallen finden“). „Er hat mir ein Gefallen getan“ ist mit dem
  neutralen Lesen ein grammatischer Akkusativ; welches Lesen gemeint ist, entscheidet nur die Wendung „jemandem einen Gefallen
  tun“, also Wortwissen über das Verb, das die Daten nicht enthalten. Bleibt offen.
- **„kein → keinen Sinn“** über dieselbe Regel: „Sinn“ ist nur maskulin, aber im Satz „Das macht kein Sinn“ kann „kein Sinn“ das Subjekt
  sein („Das“ vorangestelltes Objekt). Dieselbe Struktur ist richtig in „Das sagt kein Arzt“, „Das glaubt kein Lehrer“, „Das schafft kein
  Hund“ (maskulin, Nominativ, Objekt vorn). Ohne Wissen, dass „Sinn“ nicht handelt, ist die Regel nicht eindeutig. Bleibt offen.
- **„Zeit → seit gestern“** über Tastatur-Nachbarschaft: „z“ und „s“ liegen auf QWERTZ nicht nebeneinander (obere Reihe Mitte, mittlere
  Reihe links), ein Tippfehler erklärt die Änderung also nicht; Wortpaar-Häufigkeiten („seit gestern“) gibt es in den mitgelieferten
  Wörterbüchern nicht (`main_de.dict` ohne Bigramme). Bleibt offen.

Lösbar wären alle drei mit Wortpaar-Häufigkeiten (Abschnitt 3), Entscheidung des Owners.
