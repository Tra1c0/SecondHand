# Wischgesten mit mehr Platz (Etappe 133)

Stand 22.12.2026: Entwurf zur Auswahl, noch nichts gebaut. Bedienbar im Artefakt „SecondHand: Wischgesten“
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

## 5. Offen

- Auswahl durch den Owner.
- Danach: Was geschieht mit „Sprache wechseln“ und „Touchpad-Modus“ (beide laufen heute mit dem Wisch mit) und mit den drei Rastpunkten?
