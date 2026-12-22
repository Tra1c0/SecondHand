# Wischgesten mit mehr Platz (Etappe 133)

Stand 22.12.2026: gebaut ist der Mix (Punkt 5 und 6). Der Entwurf ist bedienbar im Artefakt „SecondHand: Wischgesten“
(https://claude.ai/artifact/BF8bP7tZrYUkj6uRUXGzn8, nur für den Owner sichtbar).

## 1. Auftrag

Leertaste und Löschtaste, also alle Tasten, auf denen man wischen kann, sollen beim Wischen „ausfahren“: mehr Fläche und mehr
Kontrolle, in Höhe und Breite. Die vier Himmelsrichtungen der Leertaste waren provisorisch. Der Owner wählt aus mehreren Ideen.

## 2. Was heute gilt

- Wischbar sind nur Leertaste und Löschtaste (`PointerTracker.isSwiper`). Der Finger wird schon heute über die ganze Tastatur
  verfolgt; es fehlen sichtbare Fläche und ein Sinn für die Höhe.
- Platz von der Tastenmitte (Block, fünf Reihen, 390 dp breit): Leertaste links 214, rechts 176, oben 225, **unten 32 dp**;
  Löschtaste links 358, rechts 32, oben 175, unten 83 dp.
- Ein Zeichen kostet bei langsamem Finger 13 dp, eine Zeile 26 dp; mit Schwung bis zum Vierfachen (senkrecht Doppelten).
- Die Tastatur sieht den Zeilenumbruch der App nicht. Hoch und runter sind Pfeile, die die App ausführt.

## 3. Die Ideen

| Idee | Was passiert | Gut | Preis |
|---|---|---|---|
| Schiene | Die Taste wird so breit wie die Tastatur und doppelt so hoch, die übrigen Reihen rücken zusammen, der Text läuft groß darin mit | kaum etwas zu lernen | weite Sprünge heißen warten; die Höhe hilft nur beim Lesen |
| Fläche | Alle Tasten werden zu einer Platte mit dem Text in groß, der Finger führt die Marke frei | Übersicht, auch in kleinen Feldern | der Blick springt; die Zeilen brechen anders um als in der App |
| **Stufen** (Vorschlag) | Die Reihen über der Taste werden zu langen Steinen: Höhe wählt das Maß (Buchstabe, Wort, Satz, alles), Breite wie viele | alles in einem Zug, beide Tasten gleich | etwas mehr Fingerweg; einmal zu verstehen |

Gerechnet mit 2000 zufälligen Sprüngen in einem Text von 216 Zeichen, langsamer Finger, Schritte 13 / 26 / 40 dp: heute sind
48,7 % ohne Absetzen erreichbar, mit Stufen alle; mittlerer Weg 182 gegen 255 dp. Das ist ein Modell, keine Messung am Finger.

## 4. Für alle drei gleich

- Wischen ist immer Cursor (bzw. Löschen). Die Aktionen der vier Richtungen und des Haltens ziehen in einen Fächer aus fünf Steinen:
  kurz halten, auf einen Stein ziehen, loslassen. Die Belegung bleibt einstellbar; vorhandene Belegungen ziehen mit um.
- Die Tastatur wird dabei nie höher, sonst verschiebt die App ihren Text.
- Gelöscht wird erst beim Loslassen, vorher ist es im Feld markiert.
- Passwortfeld, Inkognito, gesperrtes Gerät: kein Text in Schiene und Fläche, keine Stufen „Wort“ und „Satz“. Gespeichert wird nichts.

## 5. Die Wahl des Owners: ein Mix (22.12.2026, zweiter Entwurf)

Seine Worte: „in meinem kopf war schiene ohne text, weil mein finger eh alles verdeckt, aber deine angepasste logik mit den rändern und
automatischem weiter schieben ist genial. die gerne übernehmen. beim löschen können wir stufen nehmen, allerdings erstmal als schiene. nach
oben ziehen löst lieblich animiert stufen aus.“ Vor dem Einbau wollte er dazu einen weiteren Entwurf; er liegt im selben Artefakt („Mix“).

- **Leertaste:** Schiene ohne Text, 84 dp hoch. Ein heller Stein folgt dem Finger und streckt sich mit dem Tempo. Zieht der Finger hoch,
  wächst die Schiene mit, der Cursor wechselt die Zeile (26 dp).
- **Ränder** (34 dp links und rechts, nach mindestens 20 dp Weg): Der Cursor läuft weiter und wird schneller. Buchstaben 9 bis 30, Wörter
  3 bis 7, Sätze 1,2 bis 2,2 je Sekunde; Zeilen oben und unten 4 je Sekunde (nur Leertaste). Drei Pfeile neben dem Finger zeigen das Tempo.
- **Löschtaste:** dieselbe Schiene; ein heller Balken hinter dem Stein zeigt, wie viel markiert ist. Über der Schiene schauen drei Kanten
  hervor. Verlässt der Finger die Schiene oben (von der Tastenmitte 47 dp, damit schräges Wischen nichts auslöst), springen sie
  nacheinander heraus: Wort, Satz, Alles davor. Die Schiene selbst bleibt „Buchstabe“. Hysterese 7 dp, Schritte 26 / 40 / 34 dp.
- **Abbrechen beim Löschen** (Owner, 22.12.2026: „kannst du es machen, dass nach unten ziehen alles abbricht? ähnlich wie beim ersten versuch“):
  Verlässt der Finger die Schiene unten (von der Tastenmitte rund 45 dp), wird die untere Reihe zu einem Stein „Nichts löschen“, die Markierung
  verschwindet sofort, Loslassen löscht nichts. Zieht er ohne Absetzen wieder hoch, ist die Markierung zurück. Gilt auch aus den Stufen;
  der Rand läuft dort nicht weiter. Auf der Leertaste bleibt unten der Zeilenlauf.
- **Bewegung:** Beim Hochziehen kommen die Kanten entgegen, dann federn sie um 48 ms versetzt in ihre Reihen, die Tasten weichen als Welle vom
  Finger aus, das Licht läuft vom Finger über den gewählten Stein. Beim Loslassen fällt alles in die Taste zurück. Ohne Systemanimationen
  springt es ohne Bewegung um.
- **Eigene Zusätze**, im Entwurf gezeigt und mit „Mix so einbauen“ bestellt: die Wortspur (jedes Wort ein Balken, kein Text; Schalter „Wörter auf der
  Schiene“, anfangs an) und der Fächer aus Punkt 4.

## 6. Gebaut (22.12.2026), und was beim Bau entschieden wurde

- **Alte Wege:** Mit der Schiene läuft auf der Leertaste keine Aktion mehr beim Wischen, auch „Sprache wechseln“ nicht; sie wird ein Stein im Fächer. „Cursor
  bewegen“, „Touchpad-Modus“ und „Nichts“ haben keinen Stein (das macht die Schiene). Die drei Rastpunkte entfallen dort.
- **Belegung bleibt:** links und rechts an ihrem Platz, hoch oben, runter und Halten in den Lücken dazwischen. Der Fächer öffnet nur, wenn eine der vier
  Richtungen eine Aktion hat; hat nur das Halten eine, läuft sie sofort wie bisher. „Nichts“ auf allen vier Richtungen lässt das Wischen aus.
- **Kein Loslassen, kein Löschen:** Nimmt Android die Berührung weg, tippt ein zweiter Finger oder startet das Feld neu, wird nichts gelöscht und keine
  Aktion ausgeführt.
- **Abweichung von Punkt 4:** Die Stufen fehlen nur im Passwortfeld (dort verriete die Markierung die Wortgrenzen). Bei Inkognito und gesperrtem Gerät gibt
  es sie, weil die gewählte Schiene keinen Text zeigt und nichts gespeichert wird.
- **Stufe wechseln:** Was markiert ist, bleibt beim Wechsel der Stufe markiert; die neue Stufe sagt dann „Text markiert“.
- **Grenzen:** nur im Block-Look, ab drei Tastenreihen, und nur mit „Cursor als Trackpad“ an. Löschtaste in der obersten Reihe: Schiene ohne Stufen. Auf der
  unteren Reihe der Emoji-Seite gibt es keine Schiene.
- **Offen:** Tempo an den Enden, Höhe der Stufen und die Vibration kann nur der Owner am Telefon beurteilen.
