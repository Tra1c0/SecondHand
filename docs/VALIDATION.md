# Prüfnachweise

## Etappe 136: „Passt zum Text“ versteht den Satz (2026-12-23)

Meldung des Besitzers mit Build 70: „Die Idee ist fenomenal, aber nicht ausgereift. Ich glaube die app kennt vorallem einprogrammierte Fälle oder?“ (Bild: „komme heute Sparring“, darunter nur 🫴).
Aufbau, Regeln und Grenzen: `docs/EMOJI-KONZEPT.md` → 8; Bau des Modells: `docs/BUILD.md`; was gemerkt wird: `docs/STORAGE.md`.

- **Ursache:** Er hatte recht. Die Reihe schlug jedes Wort einzeln in Stichwörtern nach; „komme“ stand dort bei 🫴, „Sparring“ gar nicht.
- **Messung** (`tools/emoji_model/check/`; „passt“ heißt, das Emoji steht in der Liste, die zu dem Satz geschrieben wurde; vorher ist die Reihe bis Build 71):

  | Sätze | Stand | erstes passt | eins von fünf passt | ein albernes unter den ersten fünf |
  | --- | --- | --- | --- | --- |
  | `test`, 283, unberührt | bis Build 71 | 19 % | 40 % | 17 % |
  | | neu | **59 %** | **87 %** | 6 % |
  | `test2`, 200, unberührt | bis Build 71 | 18 % | 34 % | 0 % |
  | | neu | **71 %** | **91 %** | 3 % |
  | `everyday` und `hobbies`, 370, zum Entwickeln | bis Build 71 | 23 % | 39 % | 24 % |
  | | neu | 73 % | 92 % | 11 % |
  | `light`, 130, nur scheinbar ernst („Mordsspaß“), zum Entwickeln | bis Build 71 | 14 % | 25 % | 10 % |
  | | neu | 42 % | 64 % | 20 % |

  „Unberührt“ heißt: nie zum Entwickeln benutzt. `test` und `test2` wurden nach mehreren Fassungen gemessen; geändert wurde danach nur wegen der Prüfer, nie wegen dieser Zahlen.
- **Heikle Nachrichten** (Tod, Krankheit, Gewalt, Verzweiflung, Gruppen von Menschen): Erkannt als ernst werden 186 von 220 (`care`, zum Entwickeln), 164 von 180 (`traps`, das zurückgehaltene Drittel der Nachrichten der Prüfer) und nur
  82 von 160 (`care2`, unberührt, mit Absicht fast ohne deutliche Wörter: „its stage 4“, „das kinderzimmer bleibt erstmal zu“). Dort steht neben 48 irgendwo in der Reihe ein unpassendes Emoji, meist 😅 oder 😂, bei 30 unter
  den ersten fünf; bis Build 71 neben 9, die Reihe passte dort aber auch nur in 6 % (eins von fünf; jetzt 81 %). Umgekehrt gelten 28 von 133 harmlosen Sprüchen aus `traps` und 10 von 130 aus `light` als ernst und bekommen
  nur ernste Emojis. „Mein Handy ist tot“ vor oder hinter einer der 349 erkannten Nachrichten verdeckt keine; das Gewicht der Redensarten
  ist an genau diesen Nachrichten eingestellt, `traps` war also zum Entwickeln da, und fünf seiner Sätze gleichen einem in `judge.tsv` fast. Unabhängig ist hier nur `care2`.
- **Merken, gespielt mit zwölf erfundenen Leuten:** Ihr eigenes Emoji führt die Reihe an, steht unter den ersten fünf, steht überhaupt da: ohne Merken 8/31/43 %, nach 100 gewählten 12/35/47 %, nach 300 14/39/50 %, nach 1500 16/42/53 %. Ob das
  allgemein Passende darunter leidet: eins von fünf bleibt bei 91 bis 92 %, das erste fällt von 75 auf 67 %. Ob das zu ihm passt, zeigt nur sein Gebrauch.
- **Leser gegen Bauskript:** Der Kotlin-Leser und der Python-Leser sagen zu 154 Nachrichten dasselbe, Wert für Wert (`golden.tsv`). Zwei Bauten aus denselben Quellen ohne Zwischenspeicher sind Byte für Byte gleich.
- **Automatische Tests:** im letzten Stand 1193 Tests aus 56 Klassen, alle, die Emoji-Seite, Leiste, Lernen, Einstellungen oder Schreiben berühren, auch mit der echten Vorschlags-Engine. Drei Fehler: zwei alte des Ursprungsprojekts
  (Hangul, `detectEmojisAtEndFails`) und einer in `BlockEmojiPageTest`, der noch die alte Übergabe erwartete (das ersetzte Wort steht seit der vierten Runde in der Nachricht); Test angepasst, Klasse danach grün. Neu: `EmojiModelTest`, `EmojiHabitsTest`, `SessionWordsTest`; dazu in `BlockEmojiPageTest`, `EmojiViewTest`, `InputLogicTest`, `MemoryScreenTest`, `LearningDataTest`: Reihe, Merken aus Seite,
  Suche, Leiste und Emoji-Reihe; nichts Gemerktes aus Passwortfeld, Inkognito, Lernpause, gesperrtem Gerät, ausgeschlossener App, eingefügtem, erzeugtem und schon vorhandenem Text; Löschen einzeln und ganz.
- **Lint:** 0 neue Fehler.
- **Bilder:** die Emoji-Seite mit „komme heute Sparring“ und der neue Abschnitt „Emojis zu deinen Wörtern“, je angesehen.
- **Prüfer, erste Runde (nur lesend):** 24 Befunde. Die schwersten, behoben und mit Test: Die Reihe lachte neben Todesfällen ohne deutliches Wort („Oma hat es nicht geschafft“), darum der eigene Richter; gelernt wurde
  auch aus privat eingefügten Werten; ein Emoji aus der Leiste wurde ohne das Wort gemerkt, das es ersetzt. Bewusst gelassen: Wer ein Emoji nimmt, es gleich löscht und ein anderes nimmt, hat beide gemerkt; das falsche
  verblasst.
- **Zweite Runde, nur der Korrekturen:** neun Befunde, acht bestätigt und behoben. Der schwerste: Nach der Emoji-Suche wusste die Tastatur nicht mehr, was im Feld privat war, und lernte daraus. Seitdem lernt sie nur
  aus Wörtern, die in diesem Feld getippt wurden. Außerdem: Eine Redensart schaltete die Vorsicht für die ganze Nachricht ab („Akku war tot, Mama ist gestorben“); ein Tippfehler wurde statt der Korrektur gemerkt;
  „no me molestes“ galt als Übergriff, „Essstörung“ wurde zu „Esstörung“ gekürzt und nicht erkannt; neben „er ist jude“ stand 😢.
- **Dritte Runde, nur dieser Korrekturen:** 16 Befunde, alle bestätigt. Der schwerste betraf den Ansatz: Jede Redensart, die ein ernstes Wort zurücknahm, verschluckte neue echte Todesfälle („mein Bruder ist im Auto
  gestorben“ wegen „Auto tot“, „he was hit with a belt“). Außerdem wurden eingefügte Wörter gelernt, sobald die Tastatur sie zum Weiterschreiben aufnahm.
- **Vierte Runde:** acht Befunde an den Redensarten, acht am Merken, alle bestätigt. Darum keine vierte Fassung der Listen, sondern ein anderer Aufbau: Der Richter hört die ganze Nachricht und lernt aus gut 600 Nachrichten der
  Prüfer, ernst und harmlos mit denselben Wörtern; die Liste redet nur mit. Das Drittel, das er nicht gesehen hat (`check/traps.tsv`), prüft ihn. Beim Merken: ein Wort, das nur angetippt oder im Inkognito begonnen wurde,
  wird nicht mehr gelernt.
- **Fünfte Runde, nur dieser Korrekturen:** neun Befunde, keiner schwer: Ein eigenes Wort galt als fremd, wenn man es kürzte oder mitten darin einen Tippfehler behob; auf Koreanisch zählte Inkognito mitten im Wort nicht; fünf Prüfsätze standen ohne ihr
  Satzzeichen auch in den Beispielen. Alles behoben bis auf zwei bewusste Grenzen: Ein Wort, das die Satzprüfung durch ein anderes ersetzt („Polen Zeit“ → „Polizei“), wird nicht gelernt; ein Tasten-Emoji wie 1️⃣ zählt bei
  Wiederholung jedes Mal. Dabei fiel auf, dass der Richter allein auch „Handy ist tot“ für einen Todesfall hielt; seitdem sprechen Redensarten dagegen, mit einem festen Gewicht statt als Ausnahme.
- **Woher es das weiß:** Die Beispielnachrichten und alle Prüfsätze hat eine KI geschrieben, für dieses Projekt, nicht echte Menschen. Echte Nachrichten sind chaotischer, die Zahlen dort vermutlich schlechter.
- **Nicht getestet:** TalkBack auf einem Gerät, Rechts-nach-links, sehr große Schrift, Dialekt außer einzelnen Wörtern.
- **Nicht geprüft:** auf keinem Telefon. Ob die Reihe zu seinen Nachrichten passt, wie schnell sie beim ersten Öffnen da ist und ob das Merken sich richtig anfühlt, zeigt nur das Gerät.

## Etappe 135: Mikrofon (2026-12-23)

Meldung des Besitzers mit Build 70: „Zudem geht das Mikrofon nicht mehr.“ und, mit Bild, „Das Mic leitet mich auf diese Seite weiter“ (leere Textaktionen mit einer
Meldung über die Tastatursprache). Aufbau und Regeln: `docs/ARCHITECTURE.md` → Diktat.

- **Ursache, so weit sie sich ohne sein Telefon belegen lässt:** Die Meldung entsteht nur aus den Nummern 12 und 13, und beide gibt nur der Erkennungsdienst selbst. Der Dienst war also da, das
  Mikrofon erlaubt, die Sprache abgelehnt. Gefragt wurde nach „de“ ohne Region. Ob ihm die Region oder das Sprachpaket fehlte, zeigt erst sein Telefon: Die Seite nennt jetzt Nummer, Sprachen und Dienst.
- **Automatische Tests:** alle Klassen, die Diktat, Einfügen, Leiste, Seiten oder Einstellungen berühren, auch mit der echten Vorschlags-Engine und `InputLogicTest` vollständig: 830 Tests, 2 Fehler. Der eine ist der alte
  Hangul-Test, den auch das Ursprungsprojekt hat. Der andere erwartete bei jedem Link in die Einstellungen eine Gruppe; seit 135 kann ein Link auch eine Zeile nennen. Der Test prüft jetzt beides (Gruppe offen, Zeile
  sichtbar). Nach den Korrekturen aus der ersten Prüfung noch einmal 615 Tests der betroffenen Klassen, nach denen aus der zweiten 901, im letzten Stand 903 (35 Klassen), je 1 Fehler (Hangul). `OnDeviceSpeechEngineTest` und `SpeechPacksTest` spielen den Dienst nach: jede Reihenfolge von Meldung und
  Listen, andere Region, abgerissene Verbindung, Schweigen, Laden mit und ohne Verlauf. `DictationFlowTest` spielt die ganze Tastatur: Tippen, Mikrofon mitten im Wort, späte Meldungen der App, Einfügen neben jedem Zeichen,
  abgelehnter und gekürzter Text, Doppeltipp. `DictationPageSizeTest` misst die Seite in niedrigen und schmalen Fenstern.
- **Lint** fand vier Aufrufe, die auf Android 5 bis 11 fehlen (einer davon beim Bestimmen der Sprache); behoben, danach 0 Fehler.
- **Bilder:** alle 14 Zustände der Seite in zwei Looks und die Zeilen in den Einstellungen, je angesehen. Daran behoben: fehlende Fugen zwischen später gezeigten Steinen, umbrechende Beschriftung, Kleingedrucktes ohne Platz.
- **Prüfer (nur lesend):** Vier Leser (Projektregeln, Erkennung, Seite, Einfügen) meldeten 36 Punkte; ein zweiter Leser prüfte die Befunde nach und fand weitere. Die schwersten, alle behoben und mit Test:
  Ein Diktat kappte das laufende Laden eines Sprachpakets, danach antwortete der Dienst nur noch „getrennt“; schwieg der Dienst, stand „Wird geladen“ für immer da; nach einem Diktat bot die Leiste das letzte Wort an, und
  ein Tipp darauf schrieb es ein zweites Mal; die zweite Hälfte eines Doppeltipps auf „Einfügen“ drückte die Taste darunter, auch Senden; das Mikrofon versetzte den Cursor, obwohl nichts eingefügt wurde; neben „…“, „%“,
  Emojis und Anführungszeichen fehlte der Abstand; auf niedrigen Tastaturen verschwanden die Knöpfe. Drei weitere Gegenprüfer brachen am Nutzungslimit ab und wurden nicht wiederholt; einer hatte bis dahin rund 130 Zeilen
  des Codes probeweise verändert: Die Tests bemerkten fast alle; für die wichtigsten der übrigen gibt es seitdem Tests, der Rest ist gleichwertig oder ein zweiter Schutz. Bewusst gelassen: Den kurzen Hinweis über der Leiste (markierter Text,
  Passwortfeld) liest TalkBack nicht vor; er stammt vom Ursprungsprojekt.
- **Zweite Prüfung, nur der Korrekturen** (zwei Leser, zwei Gegenprüfer): 16 Befunde, alle bestätigt, und zehn weitere der Gegenprüfer. Der schwerste: Ein nicht angenommener Text blieb auch dann lesbar, wenn
  man auf einer Webseite in ein anderes Feld ging. Außerdem: „$5“ und „-5 Grad“ klebten am Wort davor; nach einem abgelehnten Text blieb der Cursor am Wortende; nach dem Fenster des Dienstes wurde der Stand
  eines Sprachpakets nie wieder nachgesehen; der Knopf konnte dasselbe Paket zweimal laden; ein langsamer Download verlor nach 10 min seine Verbindung; „Eingeplant“ stand da, obwohl niemand etwas eingeplant hatte.
  Alle behoben, bis auf drei bewusst gelassene: Abstände bei französischen Anführungszeichen mit Leerzeichen, der stumme Toast für TalkBack und Apps, die das Versetzen der Schreibmarke ignorieren (dort geht nach dem
  Lesen des Codes kein Text verloren).
- **Letzter Blick auf diese Korrekturen** (zwei Leser): sechs kleine Befunde, alle behoben. Drei davon waren neu durch die Korrekturen: Ein zweiter Finger, der die Seite beim „Einfügen“ streifte, schaltete den Schutz vor
  dem Doppeltipp aus; ein schließendes Anführungszeichen hinter einem Doppelpunkt oder nach einem französischen Wort verlor den Abstand; ein vom System eingeplantes Paket blieb auf „Eingeplant“, wenn es unter einer
  anderen Region ankam. Dazu eine Sicherung: Meldet sich ein schon beendetes Diktat doch noch, wird das Mikrofon noch einmal abgeschaltet.
- **Vergleich der Seite** mit Zwischenablage, Raster und Emoji-Seite (zwei Leser; einer bekam eine Kopie mit einem absichtlich eingebauten Fehler und fand ihn): behoben sind Einzug und Größe der Zeile, die Farbe ruhender
  Knöpfe, „Fertig“ hell, obwohl es noch nicht ging, eine leere Reihe ohne Knöpfe, das Leuchten unter dem Finger auf hellen Steinen, Wörter und Zeichen in den Einstellungszeilen; auf halb so breiten Tastaturen waren
  Meldungen und Knopfnamen abgeschnitten. Gewollt anders: Beim Zuhören sind Balken und „Fertig“ hell, und neben dem Zurück gibt es „Abbrechen“.
- **GitHub, erster Stand der Etappe (`b8704630`):** alle Tests grün, Docs-Prüfung grün, Emulator 58 von 59 Szenarien; `autofill_inline` bekam in 13 s keine Chips (dieselbe Störung wie bei Etappe 79b und Build 68). In der Wiederholung war es grün, dafür
  rissen zwei andere ihre Zeitgrenze (∞ nach 1002 ms; 2895 statt 3000 ms beobachtet). Jedes Szenario war mindestens einmal grün; keines davon startet das Diktat.
  Ergebnis des ausgelieferten Stands: `docs/HANDOFF.md`, Build-Log.
- **Nicht getestet:** ein echter Erkenner, ein echtes Mikrofon, Rechts-nach-links, sehr große Schrift.
- **Nicht geprüft:** auf keinem Telefon. Ob „de-DE“ angenommen wird, ob das Paket da ist oder sich laden lässt und wie gut das Diktat versteht, zeigt nur das Gerät.

## Etappe 134: Einstellungen neu geordnet, zum Aufklappen (2026-12-22)

Auftrag des Besitzers: „das komplette Settings restructering bis auf die fertige Main page im block style“, dann zum Entwurf: „Aufklappen bauen“. Aufbau, Zuordnung und
Abweichungen: `docs/EINSTELLUNGEN-KONZEPT.md`.

- **Vollständigkeit:** `SettingsPlanTest` vergleicht den Plan mit allen registrierten Einstellungen: jede genau einmal, keine ohne Platz, jede alte Seite hat eine neue Stelle.
  `SettingsSearchTest` findet jede Zeile unter dem neuen und jedem früheren Namen, `SettingsFoldTest` öffnet jede aus der Suche an ihrer Stelle.
- **Verhalten:** Je Bereich ein Test, der Schalter, Regler und Auswahlen bedient und die gespeicherten Werte mit den alten Schlüsseln, Standardwerten und Nebenwirkungen
  vergleicht. Ältere Tests, die alte Seiten öffneten, prüfen dasselbe jetzt an der neuen Stelle; keine Erwartung an ein Verhalten wurde gelockert.
- **Lauf (lokal, API 28):** alle Klassen, die Einstellungen, Diagnose, Profile, Leiste, RGB, Emojis oder die geänderten Texte berühren: 793 Tests, 0 Fehler. Der volle Lauf
  geschieht auf GitHub (`docs/HANDOFF.md`, Build-Log). Lint: keine neuen Fehler (68 alte stehen in der Ausgangsliste des Ursprungsprojekts).
- **Bilder:** jede Seite zugeklappt und mit jeder offenen Gruppe, alle Werkzeugseiten, je angesehen. Größte Länge 1813 dp (vorher 3630 dp). Kontrast der Texte mindestens 4,5:1 in allen
  vier Looks (`SettingsKitTest`).
- **Prüfer (nur lesend, zwei Durchgänge, alt gegen neu Zeile für Zeile):** acht Befunde, sieben behoben, je mit Test: drei Größen-Zeilen zeigten den Wert eines falschen
  Schlüssels (die Tastatur selbst stimmte; jetzt liest die Zeile wie die Tastatur, und der Test geht durch den echten Dialog); „Aufbewahren“ und „Höchstgröße“ hätten beim
  Streifen des Reglers gleich gelöscht; „Nur Werkzeuge“ war nicht mehr wählbar; „Meine Tippfehler lernen“ und „Zurückgenommenes merken“ ließen sich ohne
  Autokorrektur nicht mehr ausschalten, auf der alten Seite „Gelernte Wörter“ ging das, und Tippfehler lernt die Tastatur auch dann; Vorlage und Profile fragten beim Anwenden nicht; „In der Leiste zeigen“ sagte nicht, dass eine Leiste ohne Wörter
  keine angehefteten Tasten zeigt; unlesbare Skill- und Workflow-Dateien blieben leer statt „Nicht lesbar“. Bewusst weg: die Statuszeile „Löschtaste: aktiv / nicht aktiv“, sie
  wiederholte den Schalter direkt darunter (die Diagnose zeigt sie weiter).
- **Gerätetest:** Die Szenarien, die Einstellungen öffnen, gehen die neuen Wege; Ergebnis siehe `docs/HANDOFF.md`, Build-Log.
- **Nicht getestet:** Rechts-nach-links, sehr große Schrift auf allen Seiten, TalkBack auf einem Gerät (nur Rollen, Zustände und Aktionen im Test), Tablets.
- **Nicht geprüft:** auf keinem Telefon; ob das Aufklappen flüssig ist und ob die richtigen Einstellungen oben stehen, zeigt nur das Gerät.

## Etappe 133: Leer- und Löschtaste werden beim Wischen zur Schiene (2026-12-22)

Auftrag des Besitzers: „dass sich Leertaste und Löschtaste […] beim wischen ‚ausfahren‘ und man mehr Fläche und kontrollspielraum hat“, dann zum Entwurf:
„Mix so einbauen“. Konzept und Entscheidungen beim Bau: `docs/WISCH-KONZEPT.md` → 5 und 6.

- **Automatische Tests:** 811 Tests (alles, was Wischen, Tasten, Zeichnung oder Einstellungen berührt, `InputLogicTest` vollständig), 1 Fehler: der alte Hangul-Test, den auch das Ursprungsprojekt hat. Dazu 72 Tests des reinen Kerns
  (`SwipeRailTest`, `TextUnitsTest`, `CursorTrackTest`), 0 Fehler. `InputLogicTest` `rail133*` (27 Fälle) spielt Finger durch den echten `PointerTracker` und Listener: Buchstaben,
  Wörter, Sätze, Alles davor, Abbruch, Weiterlaufen an den Enden, Fächer, Passwortfeld, zwei Finger.
- **Bilder:** `BlockRailTest` zeichnet jeden Zustand (hoch, quer, Tablet; Fächer, Stufen, Abbruch, Zusammenfallen), je angesehen. Daran behoben: gestauchte
  Beschriftungen der weichenden Reihe, überlappende Steine im Fächer, Symbole am Rand niedriger Tasten, ein Absturz beim Öffnen.
- **Prüfer (nur lesend):** elf Befunde und eine Frage. Zwei hoch, behoben: Nahm Android die Berührung weg (Bildschirm aus, Systemgeste) oder startete dasselbe Feld neu, löschte das
  Ende des Wischs die Markierung, auch „Alles davor“. Weitere behoben: Der Tipp eines zweiten Fingers galt als Loslassen; eine späte Meldung des Feldes konnte mehr löschen
  als markiert; ein Abbruch ohne Schritt nahm dem Wort die Autokorrektur; am Textanfang zitterten die Balken; Stufen öffneten bei hoch liegender Löschtaste zu früh;
  Schutz bei verdrehter Auswahl, geteiltem Emoji und neuem Feld. Sieben Verhaltenstests decken die ersten Punkte ab; ohne die Behebung schlagen sie fehl (ausprobiert).
- **Gerätetest:** drei neue Szenarien (`swipe_delete_word`, `swipe_delete_cancel`, `swipe_space_fan`); Ergebnis siehe `docs/HANDOFF.md`, Build-Log.
- **Nicht getestet:** Rechts-nach-links in der Zeichnung, TalkBack, geteilte Tastatur mit zwei Leertasten.
- **Nicht geprüft:** auf keinem Telefon; Tempo, Vibration und Flüssigkeit zeigt nur das Gerät.

## Überschrift „Autokorrektur“ stand senkrecht (2026-12-22)

Bei der Bestandsaufnahme für Etappe 134 gefunden: Passt keine der drei Stufen (auch mit den Standardwerten), stand der Hinweis „Eigene Einstellung …“
neben der Überschrift und ließ ihr keine Breite, ein Buchstabe je Zeile. So seit Etappe 115c, also auch in Build 63 und 64. Jetzt steht der Hinweis darunter.

- **Automatische Tests:** `SettingsBlockLookTest` prüft Breite und Höhe der Überschrift; vor der Änderung schlug er fehl („0 x 579“). Mit
  `SettingsTypingAreaTest` und `SettingsStartScreenTest` 32 Tests, 0 Fehler. Bild angesehen.
- **Nicht geprüft:** auf keinem Telefon.

## Etappe 132: Emoji-Seite neu im Block-Stil (2026-12-22)

Auftrag des Besitzers: „die Freiheit gebe, die komplette Emoji-page neu in Block zu denken, inkl. buttons und verhalten beim neu öffnen.“ Konzept
und Abnahmefälle E1 bis E7: `docs/EMOJI-KONZEPT.md` → 7.

- **Automatische Tests:** 957 Tests in 39 Testdateien, in zwei Läufen (alles, was Emoji-Seite, Mixer, Suche, Symbole oder Tastenlayouts berührt, auch mit der echten Vorschlags-Engine), 1 Fehler: der alte Hangul-Test, den auch das Ursprungsprojekt hat. Lint ohne Fehler. `BlockEmojiPageTest` (21 Fälle, ganzes Tastaturfenster mit Leiste) deckt E1 bis E6 ab: passende
  Emojis in der ersten Reihe; Passwortfeld, Inkognito, gesperrtes Gerät und ausgeschaltete Vorschläge lesen den Text nicht einmal; Öffnen oben, Rückkehr in
  10 Sekunden und aus der Suche; Überblick samt Merken; Blättern mit dem Finger.
- **Bilder:** Seite, Überblick (7 statt 3 Reihen auf 1199 × 2668), Mixer, gleitender Stein, berührtes Emoji und ein zweiter Look, je angesehen. Daran behoben:
  Der Stein der äußersten Kategorie stand außer Mitte.
- **Prüfer (nur lesend):** 15 Befunde, keiner hoch, sechs mittel. Behoben: neue erste Reihe außer Sicht bei schneller Rückkehr; Mülleimer statt Hautfarben an
  einem passenden Emoji, das auch zuletzt benutzt ist; wartende Emojis gingen beim Leeren des Tastatur-Speichers und beim Drehen verloren; Ausruhen auf der Uhr
  vor dem Blättern löschte alle zuletzt benutzten; ein entferntes Emoji kam zurück; Blättern über das Ende bei Rechts-nach-links; laufendes Scrollen beim
  Sprung; 10 Sekunden zählten erst ab dem nächsten Feld; Text wurde vor der Sperr-Prüfung gelesen; erste Reihe fehlte beim ersten Öffnen. Vier davon waren
  älter als diese Etappe.
- **Nicht getestet:** Rechts-nach-links und TalkBack (nur am Code geprüft).
- **Auf dem Telefon des Besitzers (Build 68, Screenshot vom 2026-12-22):** E1 bestätigt: „alles gute zum Geburtstag“ zeigt 🎂 🥳 🎈 🎁 🎉 unter „Passt zum Text“, darunter zwei Reihen
  „Zuletzt benutzt“; Aufbau und Farben wie in den gerenderten Bildern. „Alter extrem sauber“.
- **Nicht geprüft:** E2 bis E7 auf dem Telefon; wie sich Blättern und Höhe anfühlen, zeigt nur das Gerät. Die gerenderten Bilder nutzen die Emoji-Schrift des Rechners.

## Etappe 131: Leiste und Flächen bewegen sich im Block-Stil (2026-12-22)

Auftrag des Besitzers: „Die vorschlägeleiste ist noch nicht ganz ausgereift und mir fehlen ein paar Animationen. Dahingehend möchte ich, dass du
auf dem aktuellen design aufbaust und wie in den Einstellungen die übergänge lebendig und verspielt gestaltest.“

- **Automatische Tests:** 978 Tests in 40 Testdateien (alles, was Leiste, Flächen, Fenster oder Tippen berührt), 1 Fehler: der alte Hangul-Test, den
  auch das Ursprungsprojekt hat. Beim ersten Lauf fielen sechs Tests in `BarEditModeTest` durch, weil sie das Raster ohne das Fenster (`InputView`)
  berühren, während die Reihen noch aufsteigen; sie rufen jetzt `BlockPanel.settle` auf wie das Fenster und sind grün.
- **Bilder:** `BlockStripTest` zeichnet das Gleiten Bild für Bild (`flow-0.png` bis `flow-end.png`). Daran gesehen und behoben: „können“ stieg auf,
  während „schreiben“ noch darüber glitt; die nächsten Wörter warten jetzt 70 ms.
- **Prüfer (nur lesend):** ein mittlerer und zwei kleine Befunde, alle behoben. Mittel: Ein Tipp während der Bewegung traf das vorbeigleitende Wort; jetzt stellt der
  Finger zuerst alles an seinen Platz (`dispatchTouchEvent` in der Leiste und in `InputView`). Der neue Test mit echter Berührung schlägt ohne diese
  Änderung fehl. Klein: Der erste getippte Buchstabe stieg auf, statt zu stehen; zwei Änderungen vor einem Bild starteten von nie gezeigten Plätzen.
- **Nicht geprüft:** auf keinem Telefon; wie flüssig es läuft, zeigt nur das Gerät.

## Etappe 130: Hauptwort nach dem Artikel, Zusammensetzungen (2026-12-22)

Auftrag des Besitzers: „Leiste wurde hier btw gerade nicht groß geschrieben. Ich verstehe aber den Konflikt bei "ich leiste viel" und schlage vor, dass
die Abhängigkeit von Artikeln und Satzbau mit in die Korrektur einfließt.“ Dazu „Vorschlägeleiste“, das als „Vorschläge leiste“ angeboten wurde.

- **Echter Text (13 813 deutsche Sätze, 131 598 kleingeschriebene Wörter):** Ein Wort später werden 37 davon groß; beim Durchsehen fast alles
  Hauptwörter, die im Text falsch klein stehen („das nächste mal“, „das essen ist“). Beim Tippen setzt die Leertaste 50 groß, davon sind etwa 5 echte
  Fehler (Wortteile vor einem Bindestrich, „lieben“). Umgekehrt: Von 4 802 Hauptwörtern nach einem Artikel, die es auch klein gibt, werden 2 226
  (46 %) erkannt, vorher keins. Im Zweifel bleibt das Wort, wie es getippt ist.
- **Zusammensetzungen:** 3 falsche Angebote auf alle kleinen Wörter des Textes; 52 von 18 785 zufälligen Vertippern werden als Zusammensetzung
  angeboten (nie still eingesetzt); 129 von 1 319 Hauptwörtern, die kein Lexikon kennt, werden richtig zusammengesetzt.
- **160 Sätze eines unabhängigen Prüfers, mit der echten Tastatur gespielt:** zuerst 28 falsche Großbuchstaben („weil der Halt nie da ist“, „ich find das
  Extra“), alle behoben; am Ende keiner. Von 120 gewünschten Großbuchstaben fehlen 9 („vom vielen sitzen“, „zwei stunden“, „nichts neues“). Die Liste diente
  zum Beheben, ist also kein unabhängiger Beleg mehr.
- **Rückgängig:** Ein zurückgenommener großer Buchstabe kam nach dem nächsten Wort wieder. Behoben, mit der echten Engine geprüft (Rücktaste und
  Tipp auf das getippte Wort).
- **18 000-Wörter-Liste mit der echten Engine:** kein richtig geschriebenes Wort ersetzt, kein Vertipper seltener korrigiert als vorher.
- **Automatische Tests auf dem Endstand:** 615 Fälle der App (`InputLogicTest`, Korrektur, Nachkorrektur, Gedächtnis und alle Klassen mit der
  echten Vorschlags-Engine), 1 Fehler = bekannter Altfehler `insertLetterIntoWordHangulFails`; alle 886 Fälle von `agent-core`, 0 Fehler.
- **Prüfer (nur lesend):** drei hohe und fünf mittlere Befunde, alle behoben bis auf einen: „Richtige Wörter nie ändern“ gilt hier nicht, weil die Anleitung
  das für „Satzbezogene Autokorrektur“ so festlegt. Angenommen: Bei etwa 0,5 % der Vertipper hat eine angebotene Zusammensetzung ein falsches
  Fugen-s; ein Wort, das das Rechtschreib-Lexikon selbst zusammensetzen kann, wird nur zusammen angeboten, nicht mit Bindestrich.
- **Nicht geprüft:** auf keinem Telefon.

## Etappe 129: Die Blase nur bei einer echten Korrektur (2026-12-22)

Auftrag des Besitzers: „Das mittlere Vorschlagswort ist immer in dieser Blase, dadurch denke ich die ganze Zeit, dass jetzt korrigiert wird. Ändere
das bitte dezent und lasse die aktuelle Markierung für wirkliche Korrekturen im nächsten schritt.“

- **Automatische Tests:** `BlockStripTest` (16 Fälle): ohne anstehende Korrektur kein Stein, nur kräftige Schrift; mit Korrektur wächst der Stein aus
  der Mitte und geht wieder; bei abgeschalteten Animationen sofort; „Aktive Korrektur hervorheben“ aus = kein Stein. Lauf wie bei Etappe 128.
- **Prüfer (nur lesend, gemeinsam mit 128):** kein Befund ab mittlerer Schwere. Angenommen: Nach einer Korrektur kann der Stein bis zu etwa 250 ms
  stehen bleiben, solange die Leiste die alten Wörter hält.
- **Nicht geprüft:** auf keinem Telefon.

## Etappe 128: Dein gewähltes Wort bleibt links (2026-12-22)

Auftrag des Besitzers (Screenshot „beim schreiben|“): „Bei "schreiben" steht statt "schreiben" links einfach der nächste Vorschlag über die ganze leiste.“

- **Automatische Tests:** `CurrentWordShownTest` und drei neue Fälle in `InputLogicTest` („beim schrei“ → „schreiben“ gewählt: links „schreiben“,
  daneben „können“; Tipp links zeigt die Alternativen, Tipp daneben schreibt mit Leerzeichen; „E-Mail“ ganz, Teile einer Adresse nie). Zusammen mit
  den Klassen der Leiste und denen mit der echten Vorschlags-Engine 642 Fälle, 1 Fehler = bekannter Altfehler `insertLetterIntoWordHangulFails`.
- **Beim Testen gefunden und behoben:** Ein Wort mit zerlegtem Umlaut (o + ¨) wurde beim Antippen nur ab dem Umlaut wieder aufgenommen, eine
  Alternative hätte nur den Rest ersetzt. So ein Wort bleibt jetzt unverändert stehen.
- **Prüfer (nur lesend):** kein kritischer oder hoher Befund. Behoben: Wörter mit Bindestrich standen nur zur Hälfte da; kombinierte Zeichen beendeten
  das Wort; der ausstehende Abstand ging verloren, wenn das Wort nicht wieder aufgenommen wird. Angenommen: Gibt es keinen Vorschlag für das nächste
  Wort, zeigt die Leiste wie bisher die Werkzeuge.
- **Nicht geprüft:** auf keinem Telefon; der Weg über einen echten Tipp auf die Leiste und die verzögerte Aktualisierung sind im Test nachgestellt.

## Etappe 127: Nur noch Block (2026-12-22)

Auftrag des Besitzers: „Du kannst mein design vollständig ersetzen. Entferne alle designs bis auf block.“ Zuerst auf Build 62 gebaut, dann auf
Build 63 (`3e3952c6`) übertragen; auf dem alten Stand wurde nichts ausgeliefert.

- **Automatische Tests:** alle Testklassen, die die Änderung berührt, dazu Suche, Dokumente, Dialoge, Profile und Update-Fenster (349 Fälle) auf
  Build 63. Ein Fall schlug fehl (`RgbLightingRenderTest`: ein Look-Profil ließ sich nicht sichern, solange noch kein Block-Look gespeichert
  war) → `KeyboardProfileStore.capture` nimmt den gültigen Look; danach die betroffenen fünf Klassen noch einmal. Die ganze Suite läuft in CI.
- **Eigener Fehler, im Test gefunden:** Der Start der App wartete auf das Speichern des Looks (`commit`); hinter noch offenen Schreibvorgängen des
  Updates hing ein Testlauf 36 Minuten. Der Start wartet jetzt nicht mehr (`apply`), „Ändern“ in den Einstellungen wartet weiter.
- **Geänderte Erwartungen, offengelegt:** Tests, die das alte Standard-Design voraussetzten, setzen es jetzt selbst (`FixedBarTest`, `FlatPanelTest`,
  `FlatClipboardTest`, ein Fall in `InputLogicTest`); das Raster der Leiste wird im alten und im Block-Look geprüft. Entfallen sind `DesignEditorTest`, `DesignTilesTest`,
  `MyDesignsTest` und zwei Fälle zu eigenen Designs aus Etappe 121, weil es die Funktion nicht mehr gibt.
- **Abgleich mit Build 63:** Jede Zeile, die Build 63 gegenüber Build 62 in gemeinsam geänderten Dateien neu hat, wurde im Ergebnis gesucht. Es
  fehlen nur Zeilen zu eigenen Designs und die Null-Prüfung des Block-Looks in den Einstellungen.
- **Prüfer (zwei, nur lesend, je einer auf dem alten und dem neuen Stand):** kein kritischer oder hoher Befund. Behoben: Ein Block-Look, der nur noch in
  der nicht gezeigten Nachtfarbe stand, galt als gewählt (`BlockLooksTest`); drei Stellen in der Doku nannten den Design-Editor. Angenommen:
  Auf einem Faltgerät berechnet `ensure` die Höhe aus dem gerade aktiven Bildschirm.
- **Nicht geprüft:** auf keinem Telefon. Das Update von einem Design des Besitzers ist nur mit nachgebauten Einstellungen getestet.

## Vollprüfung der ganzen Tastatur, Etappen 113–126 (2026-12-22)

Auftrag des Besitzers: alles prüfen, jeden belegten Fehler beheben. Ergebnis je Funktion, Beispiele des Besitzers, Offenes und nicht Angesehenes:
`docs/PRUEFUNG-2026-12-22.md`. Diese Etappen haben nichts mit den Etappen 112 und 113 (Design) weiter unten zu tun. Basis `d3107b89`.

- **Vorgehen:** je Fehler nachgestellt oder am Code belegt, Test, der erst fehlschlägt, Behebung, dasselbe Muster im ganzen Code gesucht. Vier
  Lesedurchgänge durch die Bereiche d bis h (nur lesend), a bis c durch den Lead, danach sieben Prüfer für die Änderungen.
- **Neu im Testaufbau:** Tests mit der echten Vorschlags-Engine und den mitgelieferten Wörterbüchern (`app/src/test/…/engine/`, Job `engine` in
  „SecondHand Tests“), eingerichtet wie beim Besitzer; elf neue Emulator-Szenarien, darunter ein WebView- und ein Compose-Feld.
- **Autokorrektur, Messliste (18 061 Wörter, gleicher Maßstab vorher und nachher):** richtige Wörter ersetzt 792 → 90 von 14 161; zerlegte
  Zusammensetzungen 5 814 → 3; von 3 900 Vertippern richtig 3 099 → 3 269, falsch 302 → 269, richtiges Wort in der Leiste 3 594 → 3 664.
  Die 90 sind klein geschriebene Hauptwörter, die im Englischen gleich aussehen (81, sie bekommen den großen Anfangsbuchstaben), 5 kurze Wörter
  und 4 mit Apostroph. Die harte Grenze des Auftrags („kein richtiges Wort wird ersetzt“) ist damit bis auf diese mehrdeutigen Fälle erreicht.
- **In den Summen verdeckt:** Drei Gruppen sind je einen bis zwei Fälle schlechter: Nachbartaste (richtig 252 → 251, falsch 18 → 20 von 300, etwa
  „hätre“ → „Härte“ statt „hätte“), Nachbartaste am Wortanfang (falsch 28 → 29), fehlender Buchstabe spanisch (in der Leiste 111 → 110). Dort greift
  jetzt eine Korrektur, die vorher ausblieb, oder ein Dreher liegt gleich nah. Alle anderen Gruppen sind gleich oder besser.
- **Unabhängige Listen (nicht aus den Quellen des Lexikons):** 5 000 zufällige klein geschriebene Wörter aus `main_de`: 113 geändert, fast alle
  Hauptwörter mit zu Recht großem Anfang, etwa 4 fraglich („sakramentale“, „mutagene“, „hochfeste“, „geldwertes“); 1 500 großgeschriebene: 0;
  1 500 Namen aus Sprachen, die nicht im Lexikon stecken: 78 ersetzt (rund 5 %, offen).
- **Offengelegt:** Die Messliste wurde während der Arbeit geändert: 147 Wörter, bei denen auch ein Mensch ohne Satz nicht wissen kann, was gemeint ist
  („reserve“, „art“), stehen seitdem in eigenen Gruppen „mehrdeutig“ (Erwartung unverändert, sie zählen oben mit), eine Erwartung war falsch
  („ehrenmann“), 320 Fälle mit fehlendem Leerzeichen kamen dazu. Alle Zahlen oben sind mit der letzten Fassung für beide Stände gemessen. Der zweite Prüfer zeigte, dass die Liste zu nah an den Quellen des Lexikons lag; daher die
  unabhängigen Listen. In `AutocorrectReportTest` läuft der Fall zu Etappe 92 ohne Lexikon und ohne „Worttrennung“,
  weil er sonst deren Wirkung mitprüft; beide sind dort mit eigenen Erwartungen ergänzt. Der RGB-Zeittest misst beide Varianten abwechselnd statt nacheinander, die
  Grenze ist unverändert. Gegen die Basis ist keine Zeile mit einer Assertion entfernt oder geändert, kein Test abgeschaltet. Geändert
  sind Vorbedingungen und Aufzeichnungen: in drei Fällen von `InputLogicTest` steht der Cursor jetzt zwischen zwei Wörtern (am Wort zeigt die
  Leiste seit 114 das Wort, das ist der Auftrag), und die aufgezeichneten Leisten-Protokolle (`stage84`, `stage89`) sind in den Leisten-Zeilen neu.
- **Prüfer 1 (Eingabeweg, `InputLogic`, `RichInputConnection`, nur lesend):** Tippen auf das Wort am Cursor verdoppelte „5-Zimmer“, gruppierende
  Felder galten als „abgelehnt“, Suche nach einem Doppelpunkt las nur einen Index → behoben (123).
- **Prüfer 2 (Autokorrektur, eigene Wörter):** richtige Wörter außerhalb der Quellen wurden ersetzt („kontaktlose“, „einpendeln“, britische
  Schreibung, seltene Namen), „dass“ vor Adjektiven, PIN-Sätze → behoben (123).
- **Prüfer 3 (Etappen 122 bis 124):** gelernte Vertipper mit großem Anfang galten als Namen anderer Sprachen („Hsus“, „Kaun“), umgekehrt waren
  Verbformen wie „nachgebautem“ nicht geschützt; vier Löschknöpfe konnten einen Fehlschlag nicht melden → behoben (125). Angenommen: Schlägt beim
  Ausschalten der personalisierten Vorschläge das Löschen der Verlaufsdatei fehl, steht das nur im Protokoll (niedrig).
- **Etappe 125 zusätzlich:** Drehen und ein Tipp neben das Fenster warfen Entwürfe in den Einstellungen weg; „nächste Woche Mittwoch“ und
  „1 1/2 Stunden“ wurden falsch gelesen (gefunden mit rund 170 Eingaben für alle Erkenner).
- **Build 61 eingemischt (andere Sitzung, `2edd94e1`):** Sie hatte zwei der Fehler aus Etappe 119 ebenfalls behoben (Rückgängig-Chip, E-Mail-Chip); je eine
  Lösung blieb. Ihre Regel für gelernte Umgangssprache fragt zusätzlich das Lexikon. Beim Auswählen eines Block-Looks lief die Sicherung eines
  eigenen Designs erst, nachdem es verlassen war → behoben. Lokaler Volllauf danach: 738 Tests, nur der bekannte Altfehler.
- **Prüfer 4 (Zusammenführung, Etappe 125, Block-Look):** kein hoher Befund. Behoben (126, je Test vorher rot): Löschen auf der Gedächtnis-Seite wurde
  erst nach der Nachfrage geschrieben; „Planung nächste Woche“ im Titel verschob den Wochentag, „diese Woche Montag“ ergab einen vergangenen Tag;
  „eine Stunde und eine Viertelstunde“; Umschalten beendete den Rückgängig-Chip einer Satzkorrektur; Block-Look: ersetzte Tastatur blieb im
  Speicher und eine Kappe konnte stehen bleiben, quer stieg eine Kappe über fast drei Zeilen (285 von 105 px je Zeile), die Lücke der geteilten Tastatur war
  zugemalt. Dazu vom Lead: „ser“, zweimal stehen gelassen, galt als gemerktes spanisches Wort und wurde nie wieder zu „der“; die Satzregel achtet
  jetzt nur noch eigene Wörter und zurückgenommene Korrekturen.
- **Vom Emulator gefunden (126):** Die Emoji-Suche schloss sich beim Öffnen samt Tastatur, wenn der Emulator langsam war (Lauf 51011902210). Sie sah
  zuerst noch die Tastatur des App-Felds und hielt deren kurzes Verschwinden beim Feldwechsel (64 ms in Lauf 51026356046, unter Last über 200 ms)
  für „vom Nutzer geschlossen“. Die Dauer im gescheiterten Lauf ist erschlossen, nicht gemessen: Der Endzustand (App vorn, keine Tastatur) passt nur
  zu diesem Weg. Test `EmojiSearchActivityTest`, vorher rot.
- **Vom Emulator gefunden (126):** Androids Zurück-Pfeil unter der Tastatur (Gestensteuerung) tat in jedem Feld nichts. Vergleich mit demselben Tipp:
  Die Google-Tastatur verschwindet (Lauf 51037979724), `LatinIME.onKeyDown` wurde gar nicht aufgerufen (Lauf 51040499308). Ursache im Framework
  nachgelesen (`KeyButtonView.sendEvent` in Android 16: nur wenn der Kontext eine Eingabemethode ist); der Speicher-Kontext des Forks gab einen anderen.
  Test `SystemBackButtonTest`, vorher rot.
- **Vom Emulator gefunden (126):** `autocorrect_works` scheiterte einmal (Lauf 51045303562, davor dreimal bestanden): „nciht“ blieb stehen, die
  Leiste zeigte noch die Wörter zu „ncih“. Mit einer absichtlich langsamen Engine genau so nachgestellt: Ein Ergebnis nach dem Zeitlimit wurde
  verworfen. Dass der Emulator an dieser Stelle so lange brauchte, ist erschlossen, nicht gemessen. Test `SlowSuggestionsTest`, drei Fälle vorher rot.
- **Prüfer 6 (späte Vorschläge, `InputLogic`):** nichts Schweres. Behoben: zweites Warten auch ohne Autokorrektur, späte Wörter verdrängten eine offene
  Wortliste oder einen Chip, das Ende der Auswahl wurde nicht verglichen, ein Test konnte nicht scheitern (jetzt zwölf Fälle ohne Zeitabhängigkeit,
  mit absichtlich eingebauten Fehlern gegengeprüft). Runde 2: ein alter Chip blieb über späten Wörtern stehen, ein Wort, zu dem man zurückging,
  wurde noch korrigiert → behoben, je Test vorher rot. Bewusst: Eine schnelle Leertaste wartet im schlimmsten Fall zweimal 200 ms.
  Verdacht, nicht bestätigt: Solange ein gelerntes Wörterbuch schreibt, antwortet es nach 100 ms „unbekannt“. Gemessen (Rechner, echte
  Engine): Neuaufbau des persönlichen Wörterbuchs 20 ms bei 5 000, 75 ms bei 20 000 Wörtern, also unter der Grenze; am Telefon nicht gemessen.
- **Prüfer 5 (Etappe 126, zwei Runden):** Die „ser“-Behebung überging das ganze Gedächtnis für Fremdwörter, auch Wörter, die der Besitzer gegen
  eine Korrektur behalten hatte („Kaffee sin Zucker“, „Wo ist dad Handy“) → behalten und nur zweimal stehen geblieben werden jetzt unterschieden
  (`ForeignWords.isKept`), eine zurückgenommene Satzkorrektur lehrt das Wort, der Artikel muss zur Präposition passen. Älter: Der Satzprüfer fragte
  Kontakte, Apps und persönliches Wörterbuch nie → behoben. „nächste Woche Zahnarzt am Freitag“ lag eine Woche zu früh, „diese Woche Donnerstag
  9 Uhr“ am Nachmittag in der Vergangenheit, „eine Viertelstunde 2 Eier“ waren 17 Minuten → behoben. Runde 2 fand zwei Wege, auf denen die neue
  Regel zu viel lernte (nur der Punkt zurückgenommen; derselbe Vertipper im geleerten Feld) → behoben. Je Punkt ein Test, vorher rot. Geprüft ohne
  Befund: Emoji-Suche, `getSystemService`, Block-Look, Löschen im Gedächtnis, Rückgängig nach Umschalten.
- **Letzter Lesedurchgang (126, Lead, ohne eigenen Prüfer):** Erkenner in `clip/` und `format/`, `CommandGrammar`, `ContextSuggest`, RGB-Maler,
  Zeichen-Kunst-Fenster. Drei Fehler: „Shipping address“/„Mailing address“ waren kein Adressfeld („ip“, „mail“ mitten im Wort), „ZIP code 90210“,
  „Error code 5012“ und „código postal 28013“ galten als Einmalcode, ein nicht ladbares Bild wurde ohne Meldung übergangen → behoben, je Test
  vorher rot.
- **Build 62 eingemischt (andere Sitzung, `b0000a8d`, Etappe 115c):** Block-Look in Leiste, Werkzeugen, Zwischenablage und Einstellungen. Sechs Stellen
  von Hand zusammengeführt (Größe der Steine nach Reihenhöhe, getipptes Wort neben der Mitte in der Block-Schrift gemessen, Schalter nennen weiter
  den fehlenden anderen Schalter). Lokal danach 805 Tests, nur der bekannte Altfehler; Messliste unverändert.
- **Prüfer 7 (Build 62 und Zusammenführung):** nichts Hohes oder Mittleres. Behoben, je Test vorher rot: Der Rückgängig-Chip merkte sich das
  korrigierte Wort über sein Ende hinaus, auch im Passwortfeld (jeder Look, nie angezeigt oder protokolliert); im Block-Look wurden Symbol und
  Steine der Leiste nach jeder Taste neu gesetzt; Block-Farben mit einem anderen Tastenstil mischten zwei Looks. Angenommen: In den ersten rund 100 ms
  eines Wechsels zwischen Werkzeugen und Wörtern antwortet der Rand eines Platzes im Block-Look nicht; nur der Kommentar dazu ist berichtigt.
- **Ohne Test, der vorher fehlschlug:** zwei Fälle der Etappe 120 in `InputLogicTest` liefen nicht auf dem alten Code; der Fehlerweg des
  Screenshot-Chips (Kopie leer) hat keinen eigenen Test.
- **Volle Testläufe auf GitHub („SecondHand Tests“):** `e16b8909` (Lauf 51059336344) agent 2672, engine 54, upstream 2475; mit Build 62 `045590b3`
  (Lauf 51070658502) agent 2716, engine 54, upstream 2521. Beide Male nur die fünf bekannten Altfehler in upstream, lint und build grün.
- **Emulator („SecondHand Device Tests“), Endstand mit Build 62 (`045590b3`, Lauf 51070960365): 56 von 56 bestanden**, davon 11 neue Szenarien und 45
  ältere. Davor ohne Build 62 (`e16b8909`, Lauf 51059336329) ebenfalls 56 von 56. Der Lauf 51070658541 brach vor dem Emulator ab (Maven antwortete 429).
- **Weg dorthin:** 51011902210 (`3418b56c`) 50 von 55. Drei der fünf Fehlschläge lagen am Szenario: Es wertete die nach vier Sekunden gewollten
  Werkzeuge als fehlendes Wort (zweimal), und die Schalter des Besitzers waren noch nicht gesetzt; die zwei übrigen waren das nicht gefundene Web-Feld (Szenario) und die
  Emoji-Suche (echter Fehler, oben). 51022937057 3 von 6, 51026356046 2 von 3 und 51033519060 0 von 1: Szenarien nachgeschärft und derselbe
  Fehler eingegrenzt. 51035729104, 51037979724 und 51040499308: der Zurück-Pfeil, gesucht und gefunden. 51043133188 (`c892af6f`) 2 von 2. 51045303562
  abgebrochen nach 33 bestandenen und `autocorrect_works` rot (echter Fehler, oben). 51051506557 nach 31 bestandenen durch einen neueren Push abgebrochen.
- **Beispiele des Besitzers im letzten Lauf einzeln abgelesen:** „angehangen“ nach 87 ms in der Leiste, in keinem Moment weg, auch nach 0,3, 1 und
  3 Sekunden; „agent“, „testing“, „arbeitgeberrechte“ (gekürzt gezeichnet, ungetrennt) ebenso bis zu den gewollten Werkzeugen nach vier Sekunden; Emoji-Suche nach „katze“ leer
  geöffnet; „danke, dass reicht“ → „danke, das reicht“.
- **Nicht geprüft:** kein Telefon. Im Emulator laufen nur die elf neuen Szenarien mit den Schaltern des Besitzers (nur Deutsch und Englisch), die 45 älteren mit
  Standardwerten. Sein großer Tipp-Verlauf ist nur nachgebildet. Haptik, Farben, echte KI-Schlüssel und einzelne Apps: siehe Prüfprotokoll.

## Etappe 64d — Lernspeicher und „Meine Daten“ ohne Hauptthread (2026-12-16)

Behebt P6 und P11 aus `docs/PRUEFBERICHT-2026-11-16.md`; P5 bewusst nicht gebaut (Begründung in `docs/ARCHITECTURE.md` → P511).
Entwurf und Bau in dieser Sitzung (die Vorgänger-Sitzung hatte nur den Plan in `docs/ROADMAP.md`).

- **Gebaut:** `A/LearningWrites.kt` (gesammeltes Schreiben nach 5 s auf einem Hintergrund-Thread für `TypoMemory`,
  `RejectedCorrections`, `FieldCorrectionMemory`; Feldende `writeSoon`, Beenden `flush`, Löschen/Übernehmen auf der Seite sofort,
  `clear` verwirft Wartendes); `Memory.preload` beim Feldstart; `MyDataCache` liest im Hintergrund, merkt Fehlschläge bis zum
  nächsten Feld oder `drop`, verwirft Antworten nach `drop` oder Feldstart, meldet nicht leere Daten; `AgentEditorController.myDataLoaded`
  baut die Leiste neu, wenn sie vergeblich gefragt hatte.
- **Prüfer (unabhängig, nur lesend), Runde 1:** keine Befunde hoch. Mittel 1: ein Hinweis („meine E-Mail ist “) auf einer Leiste mit
  Wörtern verlor seinen Chip, weil nur eine leere neutrale Leiste neu gebaut wurde → behoben (`ownDataMissed`, sonst einmal
  `postUpdateSuggestionStrip`). Niedrig: `onLoaded` auch bei leeren Daten → behoben; ein Fehlschlag aus Feld A galt für Feld B →
  behoben (`fieldStarted` verwirft ein laufendes Lesen); Serialisierung unter der Sperre des Speichers → angenommen, Kommentar
  angepasst; Test-Determinismus (echte Hintergrund-Threads in anderen Testklassen) → `TypingRig.setUp` und die `@Before` der
  Lern-Tests schreiben sofort. Geprüft ohne Befund: verlorene Schreibvorgänge, `clear` gegen laufendes Schreiben, Reihenfolge der
  Sperren, entschlüsselte Daten nur bei sichtbarer Tastatur, kein Protokoll von Inhalten, P5 nicht bauen ist vertretbar.
- **Prüfer, Runde 2:** niedrig bis mittel: der Neubau nach einer Taste lief auch während einer Komposition oder Geste und doppelt
  neben einer wartenden Aktualisierung → behoben (`hasActiveComposition`, `hasPendingUpdateSuggestions`). Niedrig: `fieldStarted` auch
  beim Neustart desselben Felds → angenommen und in P511 beschrieben (konvergiert). Doku: dieser Abschnitt fehlte → ergänzt.
- **Eigener Fund beim Testen:** `InputLogicTest` „stage 51 learned typo pairs and field corrections stay in their language“ schrieb
  die Datei von Hand, während ein echtes 5-s-Schreiben wartete; `resetForTest` schrieb es zuerst und überschrieb die Hand-Daten.
  Behoben in der Test-Einrichtung (`LearningWrites.runInlineForTest()` in `@BeforeTest`), Assertion unverändert.
- **Tests (JVM/Robolectric, in dieser Sitzung gelaufen):** 25 Klassen, die Lernspeicher, Gedächtnis, „Meine Daten“, Leiste oder
  `TypingRig` berühren (darunter `InputLogicTest`, `SuggestTest`, `AutocorrectReportTest`, `StripRequestsTest` 28, `MyDataStoreTest` 10,
  neu `LearningWritesTest` 6): 787 Tests, 1 Fehler = bekannter Altfehler `InputLogicTest.insertLetterIntoWordHangulFails`
  (`docs/HANDOFF.md` → Offene Punkte). Neu: zwei Änderungen ein Schreiben und keins im Aufrufer-Thread, je Speicher eine Datei,
  Änderung überlebt Feldende ohne Wartezeit, Beenden schreibt direkt, `clear` verwirft, Löschen/Übernehmen sofort, Gedächtnis beim
  Feldstart im Hintergrund; „Meine Daten“ im Hintergrund, Fehlschlag gemerkt, Antwort nach Verbergen/Sperren/Speichern/Feldwechsel
  verworfen, leere Daten ohne Neubau, Leiste kommt für ein leeres Feld und für einen schon getippten Hinweis. Die volle Suite läuft
  auf GitHub („SecondHand Tests“).
- **Nicht geprüft:** kein Gerät, keine Messung der Hauptthread-Zeit (Karte „Tippen“ vor/nach); nicht gemessen, wie lange das
  Entschlüsseln auf einem Telefon dauert; nicht geprüft, wie sich der Neubau der Leiste bei echten Apps mit Gesten anfühlt.

## Etappe 64c — Befehlserkennung einmal je Aktualisierung, Fangnetze je Befehl (2026-12-16)

Behebt P3, P4, P9, S9, K4, Z9 aus `docs/PRUEFBERICHT-2026-11-16.md`. Begonnen von einer anderen Sitzung (WIP-Commit ac1cf81, ein Test rot,
Docs offen), fertiggestellt und nachgeprüft in dieser Sitzung.

- **Rote Stelle im WIP:** `StripRequestsTest.readCacheSkipsPartialCacheAndNullBeforeCursorReads` ersetzte per Reflection `mIC` in
  `RichInputConnection` durch einen Proxy; `getTextBeforeCursorAndDetectLaggyConnection` holt die Verbindung aber bei jedem Lesen neu
  (`mIC = mParent.getCurrentInputConnection()`), der Proxy kam nie zum Zug. Behoben im Test-Shadow (`ShadowInputMethodService.nullTextBeforeCursor`),
  der Test prüft zusätzlich, dass das Lesen die App erreicht hat (`TypingPerf.appRequestCount`). Keine Assertion abgeschwächt.
- **Prüfer (unabhängig, nur lesend), Runde 1:** keine Befunde hoch; mittel M1 (Forget-Test lief über den nicht mehr benutzten `updateGuard`),
  niedrig N1 (Lese-Speicher nicht auf installierte Apps und `dropReadings` geschlüsselt), N2 (Worker-Analyse konnte nach `forget()` Lesungen
  im Speicher lassen), N3 (`load` nur je Befehl, nicht als Ganzes abgesichert), N4 (Tests schwächer als ihre Namen). Alle behoben:
  gemeinsames `applyGuard`, Forget-Test über echte Tasten (`TypingRig` → `LatinIME` → `updateForStrip`), `CommandSystem.readingsStamp()`
  im Schlüssel, `commandsDirty` aus `guardsTextBefore`/`find`, Fangnetz um `load` (Feld startet dann ohne Befehle), Fehlerzähler je Pfad,
  Test für `VirtualMachineError`, Test für geänderte Lesungen und abgeschaltete Befehle bei gleichem Text.
- **Prüfer, Runde 2 (Nachprüfung):** M1, N1–N4 korrekt behoben; neu mittel R1 (falsche Vorbedingung im neuen Forget-Test, der Testbefehl
  schützte sein Argument nicht) – behoben (`protectsArgument = true`) und grün; niedrig R2 (einmal mehr Lesen nach dem Verlassen eines
  Befehls, weil `forget()` die Lesungen verwirft – gewollt, sicher), R3 (enge Lücke bei Sperre mitten im Feld, dokumentiert in
  `docs/ARCHITECTURE.md` → P510; dieselbe Lücke besteht für gewöhnlichen Text schon vorher).
- **Verhaltensänderung (Entscheidung des Leads):** In gesperrten Feldern (Passwort, Inkognito, gesperrt, kein Textfeld) liest und analysiert
  die Befehlserkennung nichts mehr und schützt Argumentwörter nicht mehr vor der Autokorrektur (vorher las `updateGuard` dort und schützte).
  Lernen bleibt dort geschützt bzw. aus.
- **Tests (lokal, Robolectric, JDK 17 + Java 21 für die Tests):**
  - `./gradlew :agent-core:test`: 819 Tests, 0 Fehler (inkl. `CommandSyntaxTest.precomputedAliasTableMatchesInlineAliases`).
  - `./gradlew --continue :app:testDebugUnitTest` mit den 38 Klassen, die Befehle, Leiste oder Diagnose berühren (u. a. `StripRequestsTest`,
    `KeyboardCommandsTest`, `LongCommandTest`, `ContactCommandTest`, `SnipCommandTest`, `CommandSystemTest`, `LanguageCommandTest`,
    `TranslateCommandTest`, `FormatGuardChipsTest`, `FieldSuggestionChipsTest`, `TypingPerfTest`, `LastFieldTest`, `InputLogicTest`,
    `SymbolLatencyTest`, `StripCalmLogTest`, `TypingEquivalenceTest`): 916 Tests, 2 Fehler: `InputLogicTest.insertLetterIntoWordHangulFails`
    (geerbt, Baseline) und der Forget-Test vor der Behebung von R1. Danach `StripRequestsTest` allein: 26/26 grün.
  - Voller Lauf `agent-tests`/`upstream-tests`: auf GitHub (Workflow `agent-tests.yml` beim Push), Ergebnis siehe unten bzw. `docs/HANDOFF.md`.
- **Nicht geprüft:** Gerätetest (Karte „Tippen“ vor/nach mit Screenshot, langer Text nach viel Löschen, `@ki` über 519 Zeichen),
  Messung der Zeit je Taste auf dem Xiaomi 15.

## Etappe 113 — Einheitliches Dark Theme auf Agent-Screens & Event-gesteuerte Settings-Navigation (2026-12-16)

- **UI-/Robolectric-Prüfung (14 Suiten, alle bestanden: 175 Tests, 0 fehlgeschlagen, 0 übersprungen):**
  `./gradlew :app:testDebugUnitTest --tests helium314.keyboard.agent.{MyDesignsTest,DesignEditorTest,DesignTilesTest,SettingsLookScreenTest,SettingsStartScreenTest,RgbSettingsScreenTest,RgbPatternEditorTest,RgbFrameRateCardTest,RgbLightingRenderTest,KeyboardProfileStoreTest,SettingsSystemAreaTest,SettingsSearchTest,SettingsKitTest,AgentSliderTest}`:
  - `AgentSliderTest`: 7/7 bestanden
  - `DesignEditorTest`: 8/8 bestanden
  - `DesignTilesTest`: 4/4 bestanden
  - `KeyboardProfileStoreTest`: 10/10 bestanden
  - `MyDesignsTest`: 16/16 bestanden
  - `RgbFrameRateCardTest`: 14/14 bestanden (`renderTheCardAndCheckTheChosenArea` prüft nach Einführung von `AgentSettingsTheme` auf `AgentRgbScreen` die Token `AgentSettingsTokens.Text` und `AgentSettingsTokens.Card`, plus `theTextOfBothAreasKeepsItsContrastInBothThemes` ergänzt um `AgentSettingsTokens.Card` bei unveränderten Dark/Light-Assertions)
  - `RgbLightingRenderTest`: 30/30 bestanden
  - `RgbPatternEditorTest`: 11/11 bestanden
  - `RgbSettingsScreenTest`: 14/14 bestanden
  - `SettingsKitTest`: 6/6 bestanden
  - `SettingsLookScreenTest`: 24/24 bestanden
  - `SettingsSearchTest`: 6/6 bestanden
  - `SettingsStartScreenTest`: 13/13 bestanden (inkl. `theNavigationHostAcceptsConsecutiveSameRouteNavigationsWithoutDelay`)
  - `SettingsSystemAreaTest`: 12/12 bestanden
- **Sichtprüfung (generierte Preview-PNGs geöffnet und geprüft):**
  `app/build/agent-previews/settings-start.png`, `settings-area_look.png`, `rgb-settings-top.png`, `rgb-settings-curve.png`, `rgb-framerate-card.png`, `rgb-pattern-editor.png`, `app/build/reports/design-editor/my-designs.png`, `editor.png`, `app/build/reports/design-tiles/design.png`: alle prüfen `AgentSettingsTheme` (dunkler Hintergrund, Kartenkontrast, klare Umrandungen und lesbare Texte/Regler). `AgentProfilesScreen` nutzt dasselbe `AgentSettingsTheme`-Muster, besitzt aber keinen eigenen Preview-Schnappschuss.
- **Offen:** Gerätetest auf echtem Telefon.

## Etappe 112 — Design-Bereich: Bugfixes, echte Vorschauen, Haptik-Regler und vollständige Design-Profile (2026-12-16)

Umgesetzt:
- `DesignLook.kt` & `KeyboardView.java`: `.mutate()` vor Radius-Änderung (keine gemeinsame `ConstantState`-Mutation), `DrawableWrapper` (`InsetDrawable`, z. B. Leertaste) ausgepackt, `PopupKeysKeyboardView` und `MoreSuggestionsView` von der Radius-Mutation ausgenommen (nur Schrift wird geladen).
- `MyDesigns.kt` & `ColorThemePickerDialog.kt`: `HEIGHT_RANGE` auf `0.3f..1.5f` erweitert; `selectedId(prefs)` unterstützt Tag/Nacht-Gleichheit, neu `activeId(context)` und `syncSelectedMetrics(prefs, designId)`; `visibleUserColors` blendet `agent_design_*` im HeliBoard-Farbwähler aus.
- `AgentDesignEditor.kt`: `BackHandler` auf `requestClose`, Eckenrundung auf `STYLE_FLAT || keyBorders` begrenzt, `decodePreviewImage` `internal`, `PreviewLook.ofCurrent(context)` + `DesignPreview(look, ...)`, `STYLE_ROUNDED`-Funktionspillen angeglichen, `drawCover` als seitenverhältnistreuem Center-Crop.
- `AgentAreaLookScreen.kt` & `AgentStartScreen.kt`: `DesignsCard` nutzt `activeId(context)`, öffnet „Bearbeiten“ auch für Tag/Nacht-Designs und eigene HeliBoard-Farbsätze (`Colors`/`ColorsNight`), `MiniLookSwatch` zeigt echte Mini-Tastaturen (auch Tag/Nacht-Split), `ROW_GAP` einheitlich in Prozent (`percent`), `ROW_HEIGHT`/`ROW_GAP` rufen `MyDesigns.syncSelectedMetrics`; `LookCard` nutzt echte Tastaturfarben und zeigt `LOOK_RGB_ACCENT_TAG` nur bei `rgb.enabled`.
- `AgentRgbScreen.kt` & `AgentRgbPatternEditor.kt`: Live-Vorschau über `PreviewLook.ofCurrent(context)` und aktives Hintergrundbild (`Settings.getCustomBackgroundFile`), `RgbSlider` und `DraftSlider` auf `AgentSlider` mit Standard-Rastpunkten umgestellt.
- `KeyboardProfileStore.kt`: `ProfileGroup.DESIGN` um `PREF_ICON_STYLE`, `PREF_THEME_DAY_NIGHT`, `PREF_THEME_COLORS`, `PREF_THEME_COLORS_NIGHT`, `DesignLook.PREF_CORNER_RADIUS`, `DesignLook.PREF_FONT`, `MyDesigns.HEIGHT_KEY` und `MyDesigns.GAP_KEY` erweitert (`Binding.scaleRange`, Sentinel-Bereinigung in `apply()`, Legacy-3/4/11-Key-Migration in `decode()`, float-sicheres `matchesCurrent()`).

**Tests (`:app:testDebugUnitTest`, lokal mit JDK 17 / JDK 21 Robolectric-Workern):** 155/155 grün (0 Fehler, 0 übersprungen) über `MyDesignsTest` (16), `DesignEditorTest` (8), `DesignTilesTest` (4), `SettingsLookScreenTest` (24), `SettingsStartScreenTest` (12), `RgbSettingsScreenTest` (14), `RgbPatternEditorTest` (11), `RgbFrameRateCardTest` (14), `RgbLightingRenderTest` (30), `KeyboardProfileStoreTest` (10), `SettingsSystemAreaTest` (12); bestehende `ROW_GAP`-Textprüfungen in `SettingsLookScreenTest` wie im Plan auf „100 %“ / „150 %“ umgestellt.

**Nicht geprüft:** noch kein Gerätetest auf Telefon/Emulator und noch keine Gesamtausführung der Upstream-Suite.

## Etappen 104 und 105 — Nachkorrektur im Satz und Satzzeichen (Owner, Runde 5, 2026-11-26)

Konzept: `docs/NACHKORREKTUR-KONZEPT.md` (mit Kritik vor dem Bau, Abschnitt 10, und den offenen Beispielen, Abschnitt 12). Kern
`agent-core/.../sentence/` (R1–R6, P1–P3, `RetroCheck`), Lexikon aus UniMorph (Verben) und german-nouns/Wiktionary (Nomen),
`tools/build_german_lexicon.py`. App `RetroCorrections` im Batch-Edit der Taste (`InputLogic.onCodeInput` vor `endBatchEdit`).

**Abnahme-Zeilen (Konzept Abschnitt 8):**
- 1–3, 5–7 (Beispiele): Kern `SentenceRepairTest` (alle sieben als Fälle), Robolectric `InputLogicTest` „stage 104 the owner's examples
  typed key by key“, Emulator `retro_examples` (fünf Sätze). Ergebnis: „Mir geht es gut“, „Ich habe das nicht gewusst“, „Ihr seid schon da“,
  „mit der Polizei“ voll; „Er hat mir ein Gefallen“, „Das macht kein Sinn.“, „zu Hause“ (mit „Zeit“) teilweise; offen „einen“, „keinen“,
  „seit“ (Konzept Abschnitt 12).
- 4 (Konjunktiv I): „Er habe mir“ → „hat“; „Man nehme“, „gebe es“, Nachrichtentext mit Verb des Sagens im Satz davor bleiben (Tests).
- 8 (Rücknahme): Robolectric (Rücktaste, Rückgängig ohne Strg+Z an die App, von Hand zurückgeändert, nach Cursorbewegung und
  Leertasten-Wisch keine Rücknahme mehr), Emulator `retro_undo` (Lauf 45845272943 dreimal grün).
- 9 (Weitertippen): Robolectric „typing on is never touched“, „nothing is replaced when the editor shows another text“, „a shortening
  correction with late editor reports doubles no letter“ (Wurzel des Emulator-Befunds „eein“/„nnicht“, P509).
- 10 (Cursor mitten im Text): Robolectric. 11 (Passwort, kein Lernen, gesperrt, Schalter aus): Robolectric.
- 12 (Slang, Namen, Englisch, Spanisch): Kern, Robolectric, Emulator `retro_keeps_correct`.
- 13–17 (Satzzeichen): Kern `AutoPunctuationTest`, Robolectric „stage 105 …“, Emulator `retro_punctuation`, `retro_send_single_line`.
- 18 (Latenz): unten.

**Korpus (eigene Prüfung, nicht im Repository):** 15 589 Sätze UD German GSD Wort für Wort als Präfix: 62 Änderungen (fast alle echte
Fehler im Korpus), Kommas ohne Kommas im Text 117 richtig, 12 nicht im Original (davon etwa die Hälfte doch richtig). Durchschnitt einer
Prüfung auf dem Rechner etwa 20 µs.

**Tests:** lokal agent-core 768/768 grün; lokal (Android-SDK im Container eingerichtet) volle App-Suite 2316 Tests, rot nur die
Baseline (Hangul, Emoji, XLinkTest durch den Netzfilter). GitHub: „SecondHand Tests“ für b26e922f: lint, build, upstream grün, agent rot nur durch die Zeitmessung `RgbOwnPatternTest`
(Infrastruktur laut Auftrag); Gerätetests 45845272943 (dreimal alle 40 Szenarien grün). Nach dem Einmischen von `main` d676b827 (fae7ca54): „SecondHand Tests“ 45876825739 alle vier Jobs grün (agent 2525 Tests, upstream 2340 mit
den fünf geerbten Fehlern), Gerätetests 45876825753 45/45 grün; Kontrolllauf 45881454366 grün (alle 45 Szenarien scheitern am Feldinhalt, die sechs neuen eingeschlossen). Vorher rot und behoben: Emulator „eein“/„nnicht“ (P509), `retro_send_single_line` (Taste „Großbuchstabe I“), alte
Einstellungs-Szenarien (sechs Wische reichten auf der längeren Seite nicht), Robolectric-Sendetest (Kompositionsbereich des
Test-Editors aus dem vorigen Feld).

**Messung** (Emulator API 34 auf GitHub, Szenario `typing_latency`, je Lauf 18 Leerzeichen und 82 Buchstaben mit echten Tippern,
`work_us` = Dauer von `LatinIME.onEvent`, drei Emulatoren je Stand, Werte zusammengelegt):

| Stand | Leerzeichen Median | Leerzeichen p95 | Satzprüfung allein Median / p95 | Bilder (Janky, 50. Perzentil) |
| --- | --- | --- | --- | --- |
| vorher: `main` 9228c5a0 + Messpunkte (`claude/etappe-104-105-baseline` f02d9d85), Lauf 45845279260 | 732 µs | 6798 µs | – | 99–100 %, 97–101 ms |
| nachher: b26e922f (Prüfung im Batch der Taste, Häufigkeiten im Speicher), Lauf 45845272943 | 1389 µs | 8084 µs | 508 µs / 2292 µs | 98–99 %, 89–101 ms |

Unterschied Median +0,66 ms (Ziel < +2 ms), p95 +1,3 ms (Ziel < +8 ms). Die Bilder sind im Software-Emulator in beiden Ständen fast alle
verspätet (kein Unterschied erkennbar); auf dem Telefon nicht gemessen. Frühere Einzelläufe (asynchrone Fassung) streuten stark (ein
Emulator mit Median 4,9 ms bei allen Tasten), deshalb drei Läufe je Stand.

**Prüfer:** Konzept (Opus, 3 Befunde, eingearbeitet), InputLogic-Diff (Opus, 2 mittel, 7 niedrig, alle umgesetzt außer N2/N3
dokumentiert; Nachprüfung ohne neue hohe/mittlere Befunde, zwei niedrige behoben).

**Nicht geprüft:** kein Telefon (Xiaomi 15), nicht in WhatsApp/Instagram (Strg+Z der App und deren Meldungen), nicht in der Einrichtung des
Owners mit seinem Tipp-Verlauf und persönlichem Wörterbuch; die Laufzeit auf dem Telefon.
## Etappe 110 — Bereinigung gelernter Wörter der Regelklassen nach einem Update (Owner, 2026-11-26)

Auftrag: „gibts wird nicht korrigiert … dreht's funktioniert … nach jedem Update das Wörterbuch, die eigenen Wörter etc. nur für solche Fälle automatisch überschreiben. Die anderen Wörter dürfen nicht erwischt werden.“ Befund aus dem Code: Vor Etappe 108 blieb „gibts“ unkorrigiert; nach drei Übernahmen eines Worts, das kein Hauptwörterbuch kennt, wird es ein eigenes Wort (`Memory`, Etappe 46), und eigene Wörter sperren jede Regelkorrektur (`applyShortForm` u. a.). „drehts“ war seltener getippt und nie gelernt. Ob „gibts“ beim Owner wirklich ein eigenes Wort ist, zeigt die Seite „Was ich mir gemerkt habe“; nicht am Telefon gesehen.

Nachweis: `AutocorrectReportTest` „stage 110 the cleanup after an update frees learned short forms and typos and nothing else“ (vorher blockiert, danach „gibt's“/„ich“; bleiben: Name mit Großbuchstaben, Slang, echtes Wort, zurückgenommenes Paar; gleiche Wörter verlassen den Tipp-Verlauf) und „stage 110 the cleanup runs once per update and keyboard language, and never without an update“ (keine Bereinigung ohne Update, Warten auf offene Wörterbücher, einmal je Update, auch nach Neustart). Das persönliche Wörterbuch (Android-Anbieter) ist in Robolectric nicht vorhanden; dieser Pfad ist nur per Codeprüfung belegt. Kein Gerätetest. CI-Lauf 283 (`a620931b`): build, lint, agent grün; upstream rot nur mit dem neuen Test (`expected:<3> but was:<4>`: die Ablehnung von „wirds“ war im Test nicht gespeichert, weil die Regel das Paar vorher nicht angeboten hatte; im echten Ablauf geht das Angebot der Rücknahme immer voraus) → Test bildet jetzt diesen Ablauf nach, Produktcode unverändert.
## Etappe 100 — Gemalte Symbole ohne Wartezeit (Owner, Runde 5)

Auftrag: „Minimiere realistisch die Latenz ab Zeichnungsabschluss. Keine Fehl-, Früh- oder Doppeleingaben …“ Konzept, Abnahme-Zeilen und
Kritik: `docs/SYMBOLE-TEMPO-KONZEPT.md`. Gebaut: `C/InkCompletion.kt` (fertig = angenommenes vollständiges Symbol, das kein Teil eines
Symbols mit mehr Strichen ist, und die Zeichnung selbst ist kein solcher Teil), Prüfung nach jedem Strich auf dem Hilfs-Thread
(`SymbolDrawing.checkFinished`, `SymbolInk.onFinished` mit `serial`), Pause 2,2 × Median bzw. 1,5 × längste Lücke vor einem Strich,
300–1500 ms (vorher 2,5 × Median, 600–1500), Nachzügler, Messpunkte `A/SymbolPerf.kt`.

- **Unit (agent-core, lokal mit JDK 21 außerhalb des Projekts gebaut, und CI):** `InkCompletionTest`: Finger-Modell, 150 Zeichnungen je
  Symbol, Reihenfolge und Richtung zufällig, Größe 1,2–4 Tasten: **0 von 8593** echten Anfängen als fertig genommen; mit 40 persönlichen
  Symbolen aus Finger-Zeichnungen **0 von 2690**, der Anfang, den nur die Teile-Prüfung hielt und der am weitesten von einem Teil lag:
  1,57 (Grenze 2,0). Sofort im Modell: ≤ 93 %, ≥ 92 %, ± 97 %, ÷ 100 %, ∞ 95 %, # 100 %, ? 96 %, ¿ 96 %, × 68 %, ♥ 79 %, ★ 76 %, & 72 %,
  ‰ 56 %, √ 50 %, { 50 %, } 64 %; alle anderen 0 % (sie können weitergehen); gesamt 28 %. → aus „–“ und „>“ in vier Reihenfolgen und
  Richtungen; % aus „/“ und zwei Punkten in beiden Reihenfolgen; ÷ erst nach dem zweiten Punkt; Verwechslungen („/“, tiefer Strich,
  Kreis rund und hoch, „>“ allein ergibt nie →); eigenes Symbol „∞̲“ lässt ∞ warten. Zeit (JVM): `finished()` Median 5 µs, 90 % 9 ms;
  alle Teile und alle erweiterbaren Texte 0,3 s. `InkTimingTest`: neue Pause, Lücken mit einem langsamen Strich, lange Lücke.
- **Robolectric (CI):** `InputLogicTest.symbolDraw…`: `FinishedSymbolIsWrittenRightAfterItsLastStrokeAndOnlyOnce` (≤), `ArrowWaitsFor…`,
  `AnAnswerForAnOlderDrawingWritesNothing` (Antwort nach neuem Strich, auch bereits gepostet), `AStrokeJustTooLateLengthensThePause…`,
  `ALetterTypedBetweenEndsTheWatchForALateStroke`, `AFinishedSymbolRightAfterTypingIsWrittenAtOnceNotTypedAsAKey` (∞).
  Bewusst geänderte Erwartungen: `TwoTappedDotsMakeADivisionSign` (÷ kommt jetzt nach dem zweiten Punkt sofort statt als Vorschau-Chip
  und nach der Pause; „einmal geschrieben“ neu geprüft), `TapInThePauseThatIsNoDotMatchesTheDrawingOnce` (2 statt 1 Erkennung: die
  Prüfung nach dem ersten Strich erkennt den Strich allein; der Pfeil selbst weiter genau einmal), `SymbolInkTest.thePauseFollows…`
  (300 statt 600 ms), `InkTimingTest` (`oneOddGapDoesNotMoveThePause` ersetzt durch `aLongGapLengthensThePauseUntilNewerGapsPushItOut`:
  eine knapp zu späte Lücke soll die Pause jetzt verlängern).
- **Gerätetests (Emulator Android 14, echte Berührungen über `dispatchGesture` der Test-App, `InkProbe.java`):** Szenarien
  `symbol_draw_latency` (10 Fälle) und `symbol_draw_variants` (8 Fälle). Gemessen „Tastatur“ = Loslassen des letzten Strichs bis Ende
  des Schreibens (Zeile `symbolPerf:`, Weg i = sofort, p = Pause, k = Taste), „Feld“ = Feldänderung in der Test-App nach dem geplanten
  letzten Loslassen. Vorher = Stand ohne Verhaltensänderung (nur Messpunkte), Lauf **45793813592** (Commit 3c84b9f2); nachher Lauf
  **45836325702** (Commit bc0bdc74, alle 36 Szenarien grün).

  | Fall | vorher Tastatur / Feld (ms) | nachher Tastatur / Feld (ms) |
  | --- | --- | --- |
  | ÷ („–“, zwei Punkte) | p726 / 842 | **i305 / 247** |
  | ≤ | p640 / 734 | **i171 / 149** |
  | ∞ | p669 / 717 | **i357 / 374** |
  | ? (Haken, Punkt) | p705 / 753 | **i275 / 320** |
  | → „–“ dann „>“ | p1042 / 1155 | p1013 / 1053 (Pause noch 900: unter drei Lücken) |
  | → „>“ dann „–“ rückwärts | p975 / 1049 | p317 / 396 |
  | % „/“ und Punkte (beide Reihenfolgen) | p1124 / 1097, p674 / 699 | p330 / 359, p393 / 461 |
  | = | p778 / 822 | p328 / 402 |
  | „–“ allein | p748 / 779 | p408 / 412 |
  | → schnell (70/80 ms) / langsam (700 ms) | p681 / 654, p666 / 667 | p516 / 553, p372 / 419 |
  | ≤ klein (1,5 Tasten) / groß (4 Tasten) | p716 / 812, p727 / 846 | i364 / 346, i389 / 409 |
  | → Lücke 70 % der Pause | p691 / 700 | p529 / 558 |
  | „/“ allein | p741 / 726 | p547 / 637 |
  | „–“, dann Taste nach 120 ms | k260 / 158 | k245 / 104 |
  | „–“, Pause > 2 Pausen, Kopf | p627, p762 (zwei Zeichnungen, kein →) | p539, p522 (zwei Zeichnungen, kein →) |

  Median Tastatur: vorher 721 ms (alle Fälle über die Pause); nachher sofort 331 ms, über die Pause 400 ms. Die Pause lernte im Emulator
  die Lücken der Test-Gesten (200 ms geplant, gemessen ca. 150 ms) und lag bei 300–471 ms statt 600. Jeder Fall: genau ein Feldwechsel,
  nicht vor dem letzten Loslassen, und die Tastatur schrieb genau eine Zeichnung.
- **Prüfung „sofort“ im Emulator:** Der Emulator rendert in Software (Frame-Median 113–129 ms, 99 % „janky“), die Zeiten oben sind darum
  vor allem Hauptthread-Wartezeit. Die erste Fassung verlangte unter 250 ms und scheiterte (Lauf 45795766638: ≤ 396/412 ms). Statt die
  Grenze zu lockern, prüft das Szenario jetzt zwei begründete Aussagen: (1) der Weg war „sofort“ und kam vor dem Ende der Pause, die
  gewartet hätte (die Sofort-Fälle stehen vorn, solange die Pause 900 ms ist; später lernt sie 300 ms, dann kann eine langsame Prüfung
  im Emulator gegen die Pause verlieren, Lauf 45802675105: ≤ als p372 – gleiches Symbol, gleicher Text); (2) jeder Sofort-Fall liegt
  unter dem Frame-Budget derselben Zeichnungen: Prüfung (150 ms, gemessen 58–137 ms) plus drei Frames am 90. Perzentil
  (`dumpsys gfxinfo` über genau diese vier Fälle; Schreiben und Leiste brauchen zwei bis drei Durchläufe des Hauptthreads). Lauf
  45836325702: p90 150 ms, Budget 600 ms, Fälle 171–357 ms.
- **Frames beim Malen (`dumpsys gfxinfo` seit Reset, gleiche Methode):** vorher (45793813592) latency: 158 Frames, 99,37 % janky,
  p50 125 / p90 150 / p95 200 / p99 250 ms, langsamer UI-Thread 72; variants: 142 Frames, 100 %, 125/150/200/250, 47. Nachher
  (45836325702) latency: 164 Frames, 98,78 %, 113/150/200/250, 49; variants: 137 Frames, 98,54 %, 121/200/200/250, 43. Kein Verlust
  messbar (Software-Rendering überdeckt alles); die Prüfung läuft nicht im Hauptthread.
  Nachmessung auf `main` d676b827 (Etappe 100 eingemischt), nur die zwei Symbol-Szenarien, Lauf **45875736378** (Versuch 3; Versuche 1
  und 2 scheiterten am Bau mit Maven 429): latency 135 Frames, 100 % janky, p50 150 / p90 250 / p95 250 / p99 350 ms, langsamer
  UI-Thread 56; variants 123 Frames, 100 %, 150/200/250/300, 50. Beide Szenarien grün (sofort: ÷ 344, ≤ 548, ∞ 227, ? 140 ms, Budget
  900 ms bei p90 250). Gegenüber vorher (p50 125 ms, 99,4 % janky) ist dieser Emulator-Lauf langsamer; die Streuung zwischen
  Emulator-Läufen ist so groß wie der Unterschied (nachher in 45836325702: p50 113/121 ms, 98,8/98,5 %). Kein Unterschied, der sich
  der Etappe zuordnen ließe; am Telefon nicht gemessen.
- **Kontrolllauf** (der Strich, von dem die Erwartung abhängt, fällt weg): Läufe 45801093442 (068c011f) und 45841421917 (bc0bdc74),
  beide Szenarien FAIL wie verlangt (÷ ohne zweiten Punkt: „–“ plus Buchstabe; → ohne Kopf: „–“).
- **SecondHand Tests:** Lauf 45836326041 (bc0bdc74) alle vier Jobs grün (agent 2441 Tests, 0 Fehler; upstream 2310, nur die fünf
  bekannten). Infrastruktur: Maven 429 (Lauf 45801080121), XLink 503 (45829492563), jeweils ohne Bezug.
- **Prüfer:** Konzept vor dem Bau (drei Befunde, eingearbeitet, Konzept Abschnitt 7); Code-Prüfung des ganzen Zweigs (acht Befunde: u. a.
  Nachzügler nach getippten Buchstaben, `joins` im Hauptthread, Vorwärmen auf dem gemeinsamen Hilfs-Thread; behoben in bc0bdc74);
  Nachprüfung: alle behoben, vier neue niedrige (Reihenfolge Nachzügler/Prüfung, Thread-Priorität, Wahl in der Leiste, KDoc), behoben im
  Commit danach.
- **Nicht geprüft:** Telefon des Owners (Xiaomi 15): Gefühl, eigene Lücken, ob Symbole geteilt werden (Diagnose → Karte „Symbole“:
  Wege, Median, Pause, Nachzügler). „>“ allein ergibt weiter „Nicht erkannt“ oder „)“ (Vorschlag „<“/„>“ als Symbole, nicht gebaut).
  % mit dem Punkt zuerst geht nicht (ein Tipp ohne Zeichnung ist ein Buchstabe).
## Etappe 102 — Screenshots in der Zwischenablage (Owner, 2026-11-26)

Auftrag und Entscheidungen: `docs/SCREENSHOTS-KONZEPT.md` (E1–E13, Abnahme-Zeilen A1–A20, Kritik K1–K4; die Kritik vor dem Bau hat
der Bauende selbst gemacht, ein Prüfer-Agent war in der Bau-Sitzung nicht verfügbar). Code-Landkarte: `docs/ARCHITECTURE.md` →
„Screenshot-Ablage (102)“, Format: `docs/STORAGE.md` → „Screenshot-Ablage (102)“.
- Älterer Owner-Wunsch geprüft: die Werkzeugzeile der Zwischenablage ist seit 106 standardmäßig aus (`AgentPreferences.CLIPBOARD_TOOLBAR`)
  und bleibt so; Smart-Paste-Chips gibt es nur an Textkarten, nie an Bildern/Screenshots (`ClipboardAdapter`); 102 ändert daran nichts.
- Tests neu: `CT/clip/ScreenshotShelfTest.kt` (23), `CT/clip/ShelfDragTest.kt` (14), lokal grün (eigene Gradle-Hülle um `agent-core`,
  Kotlin 2.4.0); `AT/shelf/ShelfStoreTest.kt` (6), `AT/shelf/ShelfViewTest.kt` (11) und `ScreenshotChipTest` (9) lokal grün
  (Android-SDK 37 und JDK 17 im Container nachinstalliert, Robolectric-Jar über den Google-Spiegel von Maven Central, weil
  `repo.maven.apache.org` mit 429 antwortete). Die volle Kern-Suite lief lokal nicht sinnvoll (39 Tests lesen Dateien über relative
  Pfade des Projekts, die die Hülle nicht hat); maßgeblich ist der GitHub-Lauf unten.
- Bewusst geändert: Sieben Tests von `ScreenshotChipTest` zur Kopie neuer Screenshots in den Verlauf (23g, Build 12, 65) sind entfernt,
  weil das Verhalten entfallen ist (E1); ersetzt durch `aNewScreenshotMakesNoCopyInTheHistoryAndAsksTheShelf` und die Tests der Ablage.
  Die Regel „bei Sperre/im Inkognito-Feld gemachte Screenshots nie“ gilt weiter (Entscheidung des Leads): `hidden`, Tests
  `ScreenshotShelfTest.aScreenshotTakenPrivatelyIsHiddenForGoodAndAShownOneStays` und
  `ShelfStoreTest.aScreenshotTakenInIncognitoOrAPrivateFieldIsNeverShownAlsoAfterARestart` (Inkognito, Neustart, Feld ohne Lernen).
- Robolectric-Hinweis: Die Berührungstoleranz in Robolectric ist größer als 42 px; die Tests ziehen deshalb weiter. Views, die
  Robolectric nicht in einem Fenster zeigt, führen `View.post` nie aus: `ShelfUi` und das Einfügen posten auf den Main-Looper.
- Emulator-Szenarien neu: `screenshot_shelf_bundles`, `screenshot_shelf_drag`, `screenshot_shelf_while_off` (Kontrolllauf: fehlender
  dritter Screenshot, Ziehen zurück an den Start, kein Screenshot bei beendeter Tastatur). Probe `screenshot_perf` (nur `--only`).
- Messung vorher (Code = `main` 9228c5a0 + Messpunkte, Commit cd221dbd, Gerätetest-Lauf 45791319949, Probe `screenshot_perf`, 12 Screenshots
  per `screencap`, Emulator Android 14 mit SwiftShader): Zwischenablage öffnen 107/106/113 ms (Median 107), dabei nur **4 von 12**
  Screenshots im Verlauf (die alte Kopie nahm nicht alle); neuer Screenshot bis sichtbar 669 ms; Öffnen 2 Bilder, 2 janky; Scrollen
  35 Bilder, 34 janky (97 %), p50 113 ms, p90 150 ms (SwiftShader: jedes Bild ist im Emulator janky, nur der Vergleich zählt).
  Ordner öffnen: vorher nicht vorhanden. Nachher: unten.
- Prüfer (eigene Sitzung, Modell opus, nur lesend, auf 0278497c): 1 hoch, 2 mittel, 8 niedrig. Alle behoben:
  (1, hoch) veraltete Clip-Zahl im `ConcatAdapter` → Absturz/fehlender Clip beim zweiten Öffnen: `notifyDataSetChanged` beim Öffnen,
  Regressionstest `ShelfViewTest.reopeningAfterTheHistoryChangedShowsEveryClipAndDoesNotCrash` (ohne den Fix rot: 2 statt 4 Einträge,
  lokal geprüft); (2) gewartete Antwort beim Ablegen überschrieben → erst `apply`, dann `endDrag`; (3) Übernahme alter Kopien erst nach
  der nächsten Medienänderung → `Shelf.refresh` in `ClipboardHistoryManager.onCreate`; (4) Übernahme nur über die Zeit und auch bei
  leerer Antwort → nur bei nicht leerer Antwort, jede Löschung über die Prüfsumme bestätigt (Test erweitert: Kopie gleicher Zeit mit
  anderem Inhalt bleibt); (5) Antworten beim Anheben → `hold` ab `Lift`; (6) Vorschaubilder neu dekodiert → Größe aus dem Bildschirm;
  (7) Tipp, der einen Schwung stoppt, fügte ein → nicht verfolgt; (8) Umbenennen mit Emoji → ganze Zeichen, Länge vor dem Anhängen;
  (9) Ordnernummer → leere Ordner vor der Nummernwahl entfernt (Test); (10) Thread je Ansicht → ein Daemon-Executor; (11) Testnamen im
  Konzept. Nachprüfung (dieselbe Prüfer-Sitzung, auf c54557b5): alle elf behoben, keine neuen Befunde ab mittel; drei niedrige
  Restbeobachtungen ebenfalls behoben: (N1) eine während einer Abfrage angeforderte zweite Abfrage verfällt nur, wenn alle Aufrufe es
  erlaubten; (N2) die Prüfsummen der Übernahme laufen auf einem eigenen Thread; (N3) die Aktionszeile sucht ihre Kachel, bevor wartende
  Antworten kommen.
- Nicht geprüft: kein Telefon (Xiaomi/HyperOS, echtes Design des Owners auf dem Gerät), keine angesehenen Bilder (Emulator-Bilder sind
  über den Proxy nicht ladbar), TalkBack nicht ausprobiert.

## Etappe 106 — Werkzeugzeile der Zwischenablage standardmäßig aus (Owner, 2026-11-25)

Owner: „Standardmäßig auf aus. Ich brauche das alles nicht in der Zwischenablage.“ Gebaut: Schalter `AgentPreferences.CLIPBOARD_TOOLBAR` (Standard aus) in
„Knöpfe wählen und sortieren“; aus: `ClipboardHistoryView` baut keine Tasten, im Standardstil versteckt `KeyboardSwitcher.setClipboardKeyboard` den Streifen
und die Ansicht samt Liste wird um seine Höhe größer (die Tastatur behält ihre Höhe), im flachen Look bleiben Zurück-Knopf und Titel. Die Tastenauswahl
(`clipboard_toolbar_keys`) bleibt unberührt. „Zwischenablage leeren“ gab es sonst nirgends (nur einzelne Einträge per Wischen); jetzt bietet das Raster die
Tasten der abgeschalteten Zeile an.
- Tests: `FlatClipboardTest.withTheRowOffTheHeaderKeepsOnlyTheWayBack`, `…withTheRowOffTheDefaultStyleGivesTheRoomOfTheStripToTheList` (neu);
  `clipboardViewGetsHeaderSection…` schaltet die Zeile ein (prüft weiter die Tasten des Presets). Bewusst geändert: `FixedBarTest.theClipboardClearingTool…`
  und `theLeftKeyOpensAGridWithEveryTool…` (das Raster zeigt „Zwischenablage leeren“ jetzt standardmäßig, weil die Zeile, die es hielt, standardmäßig aus ist).
- `FlatPreset.CLIPBOARD_KEYS` (Leeren, Einstellungen) wirkt nur, wenn die Voreinstellung „Flacher Look“ angewendet wird (`FlatPreset.values`), und die Kopfzeile nur im
  Stil `STYLE_FLAT`. Zehn Symbole beim Owner heißen: Liste nicht vom Preset geschrieben (Preset nie angewendet oder Liste danach geändert/wiederhergestellt) oder
  Ansicht nicht im flachen Stil (dann die ganze Zeile). Nicht umgebaut.
- Nicht geprüft: lokal lief nichts; kein CI-Lauf bis zum Push; nicht auf einem Telefon.

## Etappe 99 — Vorschlagsleiste einheitlich, Mikrofon steht fest (Owner, 2026-11-25)

Owner: „Vorschläge nochmal komplett überarbeiten, weil sie mal nach ca. 0,8 Sekunden durch die Leiste ersetzt werden und mal nicht.“ Ursache
(gelesen): 89b schaltete 800 ms nach der letzten Taste nur dann auf die Werkzeuge, wenn das Wörterbuch gerade nichts hatte. Regel und Abnahme-Zeilen:
`docs/LEISTE-RUHE-KONZEPT.md` Abschnitt 10 (Mitte Wörter oder leer, Entprellung 250 ms, Werkzeuge nach 4 s ohne Taste unabhängig vom Inhalt, Kreis
fest als zweiter Knopf `agent_bar_end_circle`, Chips neben dem Kreis ab 340 dp).
- Tests neu: `BarStateTest` (Pause mit und ohne Wörter, `resting`, gepinnt, außerhalb der Sitzung), `FixedBarTest.theLeftKeyAndTheCircleStand…` (320/360/411 dp,
  Standard- und flacher Look: Kreis auf den Pixeln der Zeile, Tipp = Diktieren, leere Mitte nach der Frist, Werkzeuge nach der Pause, nächste Taste, Chips)
  und `…noCircleWithoutAMicrophone…`, `StripCalmLogTest` (`atASlowPaceTheToolsNeverCome…`, `aPauseShowsTheTools…`, `aPauseDoesNotTakeAwayAChip`),
  `BarIconVisibilityTest.theWordsBesideTheFixedCircle…` (Bilder `build/owner-bars/owner-99-words-<dp>dp.png` in der Palette des Owners).
- Bewusst geänderte Erwartungen: `BarStateTest.inTheSessionNeutral…` und `aDeleteInAFieldWithText…` (leere Mitte statt Werkzeuge), `StripCalmLogTest.sentenceWithoutPredictions`
  („nie leer“ aus 89b ersetzt durch „mindestens einmal leer, nie Werkzeuge, ein Buchstabe endet nie leer“), `aTapOnOutdatedWordsInsertsNothing` (nach der Frist „E“, nach 4 s „T“).
  Die drei Protokolle `app/src/test/resources/stage89/strip-protocol-*.txt` sind **nicht** erneuert (lokal keine Toolchain): mit 250 ms statt 800 ms
  erscheint „E“ nach Komma, Leerzeichen und Punkt; sie werden aus dem Job-Log („=== app/build/strip-protocol-…“) des ersten CI-Laufs erneuert.
- Gerätetest `bar_calm_typing` angepasst: nie „T“ beim Tippen und Löschen, „E“ nur außerhalb eines Worts, Kreis nach jeder Taste an derselben Stelle (wenn die Leiste
  des Emulators mit einem Mikrofon endet, sonst Notiz), nach 4,5 s Pause „T“ (Bild `calm_pause_tools`), nächste Taste nicht „T“.
- Nicht geprüft: lokal lief nichts (kein Gradle, kein Emulator); kein CI-Lauf bis zum Push; nicht auf einem Telefon; Bilder nicht angesehen.

## Etappe 107 (Präzisierung) und 107b — Rücknahmen als Gewichte, späte Korrektur zählt (Owner, 2026-11-26)

Konzept Abschnitt 5. `RejectedCorrections` zählt je Paar bestätigt/abgelehnt statt einer festen Sperre (`CorrectionWeights`: zurückgehalten, solange
bestätigt < 3 × abgelehnt; Halbwertszeit 30 Tage; Ablehnung < 0,25 vergessen; dieselbe Rücknahme binnen 60 s einmal). **Bewusst geändertes
Verhalten:** „einmal zurückgenommen = nie wieder“ gilt nicht mehr; eine Rücknahme ohne mindestens drei Bestätigungen hält das Paar weiter sofort
zurück, darum bleiben die vorhandenen Tests mit einer einzelnen Rücknahme (`CorrectionMemoryTest`, `SuggestTest`, `InputLogicTest` 20a/48/49/76)
unverändert gültig; angepasst nur `AutocorrectReportTest` „stage 107 one Backspace …“ (jetzt auch: danach dreimal gewählt → wieder Korrektur). 107b:
`FieldCorrectionWatcher` zählt „automatisch X → Y, später von Hand Y → Z“ als Ablehnung und „X → Z“ als Kandidaten. Neu: `InputLogicTest` „stage 107b a
later change …“ (Korrektur, Leerzeichen, halbes Wort, zurückgelöscht, Wort geändert) und „stage 107 a correction left standing …“, `CT/CorrectionWeightsTest`.
Lokal nichts gelaufen. GitHub-Lauf 45733380477 (aa08f599): agent, build, lint grün; upstream 2294 Tests, rot nur die fünf bekannten und der
Basiszweig-Fehler „deleting shows the word as it stands left …“ (Etappe 96); alle Tests von 101, 107, 107b und 108 grün. Kein Gerätetest.

## Etappen 107 und 108 — seltene Wörter nach Gewichten, Kurzformen mit Apostroph (Owner, 2026-11-26)

Konzept: `docs/AUTOKORREKTUR-101-KONZEPT.md` Abschnitte 5 (mit Tabelle der 68 Paare) und 6. 107: `RareWordWeights` (Konstanten 80/150/111/20/20),
`Suggest.applyRareWord`; Gewicht = Tipp-Verlauf (`DictionaryFacilitatorImpl.historyFrequency`), ohne Verlauf Folgewort-Werte des Kontexts, Ablehnung
über `RejectedCorrections` (für Regelpaare auch ohne Schalter, mit „Personalisierte Vorschläge“; `RuleCorrections`). Kein vierter Speicher; `TypoMemory`
bewusst nicht genutzt (Selbstbestätigung). 108: `GermanShortForms`, `Suggest.applyShortForm`. Diagnose-Zeile „Seltene Wörter und Kurzformen korrigiert
seit Start (behalten / zurückgenommen)“. Bewusst geänderter Test: `AutocorrectReportTest` „stage 101 mur stays …“ setzt jetzt ausdrücklich „kein
Verlauf, keine Folgewort-Werte“ (mit Verlauf wird „mur“ nach 107 korrigiert). Neue Tests: „stage 107 …“ (mur mit/ohne Verlauf, behaltener Tippfehler,
Rücknahme ohne Schalter, aif → auf, alr bleibt, bsi bleibt bei gleich häufigem BSI, gebt ohne/mit Satz und Verlauf), „stage 108 …“ (gibts, wirds,
drehts, gehts, wars, Gibts; nichts, rechts, amts, Peters, wars im englischen Satz, dings, Rücknahme), `CT/RareWordWeightsTest`,
`CT/GermanShortFormsTest`. Lokal nichts gebaut und kein Test gelaufen. GitHub-Lauf 45729738148 (b3a210ca): agent, build, lint grün; upstream
alle neuen Tests grün, neu rot nur `SuggestTest` „stage 75 … no lookup for the others“ (die Regel 107 fragte für „i-r“/„id'“ das Wörterbuch,
6 Abfragen) → behoben (nur Buchstaben vor jeder Abfrage); sonst der Basiszweig-Fehler von Etappe 96 und die fünf bekannten. Ungeprüft: die Zuordnung Verlaufspunkte →
Nutzungen (Annahme aus HeliBoards Kommentar), kein Gerät.

## Etappe 101 — Autokorrektur nach den Fehlfällen des Owners (2026-11-25)

Konzept mit belegten Ursachen, Regeln, Abnahme-Zeilen und Kritiker: `docs/AUTOKORREKTUR-101-KONZEPT.md` (Wörterbuch-Befunde gelesen aus
`main_{de,en-US,es}.dict` mit dem Leser aus `tools/build_informal_words.py`). Gebaut: A Verbformen (`GermanVerbForms`, Schutz in `guardAllows`
und bei Buchstabendrehern), B Wörter anderer aktivierter Sprachen (`OtherLanguageDictionaries` lädt deren Hauptwörterbücher nur lesend auf dem
Hintergrund-Thread von `ForeignWords`; `OtherLanguageWord`, Satzbeleg `SentenceLanguage.evidenceOfFrequencies`), C Ziel in Großbuchstaben oder mit
fremdem Akzent (`CorrectionGuards.blocksTarget`, Veto in `shouldBeAutoCorrected`), D Nachbartaste (`NeighborKeys`, `Suggest.applyNeighborKey`),
Fall 10 „i“ (`EnglishI`, `Suggest.applyEnglishI`). Abweichungen von den Hypothesen des Leads: „auf → AIF“ ist eine Groß-/Klein-Korrektur von
getipptem „aif“ zum Hauptwörterbuch-Eintrag „AIF“ (nicht Verlauf); „mur“ schützt BEHUTSAM (Hauptwörterbuch 56), nicht der Verlauf; „mur → nur“ ist
bewusst nicht gebaut (68 seltene echte Wörter hätten dieselbe Form, z. B. „gebt“ → „geht“). Bewusst geänderter Test: `AutocorrectReportTest`
„reported finding 3 … (level Behutsam)“ erwartet jetzt „I“ (mit satzbezogener Autokorrektur; ohne sie das alte Verhalten). Ebenso die Erwartung des
Gerätetests `reported_finding_3_level_gentle` („And I “; nicht gelaufen). Erster GitHub-Lauf (45718027096): agent, build, lint grün; upstream mit
dem schon auf dem Basiszweig neuen Fehler „deleting shows the word …“ (Etappe 96) und neu `TypingEquivalenceTest` (das „i“ von „it's“ bekam
auf dem englischen Stub-Layout eine Autokorrektur-Anzeige). Danach gilt die „i“-Regel auf dem englischen Layout nur mit „Richtige Wörter nie
ändern“ (sonst setzt das Wörterbuch „I“ selbst). Zweiter Lauf (45722304564): agent, build, lint grün; upstream
**Infrastrukturabbruch** (73 Testklassen `classMethod`, Robolectric konnte sein Android-Paket nicht laden, `IOException` beim Herunterladen,
nur 1047 Tests liefen). Vom Lead neu gestartet (Versuch 2): upstream 2286 Tests, 6 rot, davon fünf bekannte und der schon auf dem Basiszweig
neue „deleting shows the word as it stands left …“ (Etappe 96, `expected:<lösch> but was:<null>`); `TypingEquivalenceTest` grün, kein Fehler aus 101. Neue Tests:
`AutocorrectReportTest` „stage 101 …“ (je Fehlfall, Einstellungen des Owners, feste Treffer mit Wörterbuchtyp und Sprache, Kontrollfälle),
`CT/GermanVerbFormsTest`, `CT/NeighborKeysTest`, `CT/OtherLanguageWordTest`, `CT/EnglishITest`, `CT/SentenceLanguageTest` (Häufigkeiten),
`AT/CorrectionGuardsTest` (Ziele). Lokal ohne Android-Toolchain, nichts gebaut und kein Test gelaufen; GitHub-Läufe im Build-Log. Offen: Fall 9
„gah“, „mocb“, „löschr“; ob „icj“ beim Owner im persönlichen Wörterbuch steht (Diagnose-Zeile „Wörter im persönlichen Wörterbuch“); kein Gerät,
echte Wörterbücher nur aus den Dateien gelesen, nicht in der laufenden Engine.

## Etappe 98 — Feststelltaste und Zahlenreihe (Owner, 2026-11-25)

Owner: „Capslock wird die Zahlenzeile nicht mehr zu Symbolen ändern, sondern holt Zahlen zurück. Symbole gelten nur für einmaliges Shift.“
Ursache (gelesen): `assets/layouts/number_row/number_row.json` legte die Symbole unter `manualOrLocked` des `shift_state_selector`, das
`floris/KeyData.kt` für `ALPHABET_MANUAL_SHIFTED` und `ALPHABET_SHIFT_LOCKED` wählt. Behebung: `shiftedManual` statt `manualOrLocked`; die
Feststelltaste fällt auf `default` (Ziffern), einmaliges Shift bleibt bei den Symbolen, automatisches Shift wie bisher bei den Ziffern. Einen
eigenen Zustand „Shift bei gesperrtem Shift“ gibt es in HeliBoard 4.2 nicht (`KeyboardElement` kennt nur die vier Buchstabenzustände).
Nachweis: neu `SymbolPagesTest.capsLockKeepsTheDigitsOfTheNumberRow` (Material und Flach: gesperrt Ziffern mit Ziffern-Codes und großen
Buchstaben, einmaliges Shift Symbole, ohne Shift Ziffern). Lokal ohne Android-Toolchain, nichts gebaut; GitHub-Läufe im Build-Log. Offen:
eigene Zahlenreihen-Layouts des Owners (falls vorhanden) behalten ihr Verhalten; nicht auf einem Telefon.

## Etappe 97 — zuletzt benutzte Emojis klar abgegrenzt (Owner, 2026-11-25)

Owner: „Bitte die zuletzt verwendeten Emojis klar abgegrenzt von den restlichen.“ Umsetzung in der durchgehenden Liste aus 93b: zwei kleine
Adapter (`RecentsMarkAdapter`, Überschrift „Zuletzt benutzt“/„Recently used“ und eine 1-dp-Linie mit Rand, beide in `ColorType.KEY_TEXT` mit
Alpha 70 % bzw. 40 %, also hell auf dunklem Grund) vor und nach dem Adapter der Zuletzt-Kategorie im `ConcatAdapter`; eigene View-Typen 1
und 2 (die Emoji-Seiten behalten Typ 0, `setIsolateViewTypes(false)`). Die Positionsrechnung (`startOf`/`categoryAt` in `PagerAdapter`)
liegt jetzt in `EmojiListPositions` (Überschrift gehört zur ersten, Linie zur letzten Seite der Zuletzt-Kategorie; ein Tipp auf den Tab
„Zuletzt“ zeigt die Überschrift mit). Ohne zuletzt benutzte Emojis haben beide Adapter keinen Eintrag; das erste Emoji bzw. „Zuletzt
löschen“ blendet sie über `recentsChanged` ein bzw. aus. Unverändert: Die leere Zuletzt-Seite selbst ist wie bisher eine Reihe hoch
(`DynamicGridKeyboard.getOccupiedHeight`). Nachweis: `EmojiListPositionsTest` (mit und ohne Abgrenzung, längerer Zuletzt-Block). Lokal ohne
Android-Toolchain, nichts gebaut; GitHub-Läufe im Build-Log. Offen: Aussehen (Abstände, Kontrast im dunklen Design des Owners) nicht im
Emulator angesehen, nicht auf einem Telefon.

## Etappe 96 — Wort links beim Zurückgehen und Löschen (Owner, 2026-11-25)

Owner: „Beim Zurückgehen auf das Wort oder Zeichenlöschen bis und im Wort wird LINKS das alte Wort jederzeit angezeigt, außer: werden Zeichen
von dem Wort aktiv gelöscht, wird das ebenfalls links im aktuellen Zustand angezeigt (löschen −n = lösche, −en = lösch). Ein Longpress auf das
Wort, während Dinge gelöscht wurden, dauert so lange wie ein Longpress auf die Buchstaben und holt das Wort in seiner ursprünglichen Form zurück.“
Regel: `CurrentWordShown.arrange` setzt das linke Wort an Index 2 (links), die Vorschläge der Engine an 1 (Mitte) und 3 ff.; ohne weiteren
Vorschlag ist Index 1 das Wort selbst (eine Liste aus zwei Einträgen legt die Leiste als ein Wort über die ganze Breite aus). Links steht das
alte Wort (getippte Form aus Etappe 48, sonst das Wort), sobald `WordBeforeDelete` für dieses Wort ein Original kennt, das Wort wie es steht.
`WordBeforeDelete` merkt die Form vor dem ersten Löschen eines Laufs (Anfang im Editor, Form nach dem letzten Löschen) und vergisst sie bei
jeder anderen Taste, neuem Feld, Schreibmarke außerhalb des Worts, Markierung, ganz gelöschtem Wort und nach dem Zurückholen. Langdruck:
eigener Timer in `SuggestionStripView` (`restoreTouch`, `mKeyLongpressTimeout`) nur am linken Wort, wenn `LatinIME.canRestoreWordBeforeDelete`
zutrifft; `InputLogic.restoreWordBeforeDelete` setzt Composer und zusammengesetzten Text in einem Batch-Edit, Schreibmarke ans Wortende.
Nachweis: `CurrentWordShownTest` (a, b, nichts doppelt, ohne Vorschlag, Autokorrektur unberührt, leere Liste), neu `WordBeforeDeleteTest`;
in `InputLogicTest` die vier Erwartungen aus Etappe 94 auf die neue Regel umgestellt (das alte Wort steht jetzt links statt in der Mitte;
`tapSlot(0)` statt `tapSlot(1)`; beim Zurückgehen in „hello“ nur noch links und Mitte geprüft, rechts hängt von der Engine ab) und neu
„deleting shows the word as it stands left and the long press restores it“. Die drei `StripCalmLogTest`-Protokolle: nur die Wortspalte der
Rücktasten 33–42 von Hand nachgerechnet (`Un,Un` → `Un,Un,Un` usw., Einträge mit Vorhersagen unverändert), nicht lokal erzeugt; stimmt
der CI-Lauf nicht, werden sie aus dem Job-Log erneuert. Lokal ohne Android-Toolchain, nichts gebaut; GitHub-Läufe im Build-Log. Offen:
Langdruck nicht im Emulator, nicht auf einem Telefon; in Apps ohne zusammengesetztes Wort (Web-Ansichten, die die Komposition beenden) merkt
die Tastatur kein Original, dort gibt es nur das Wort links, kein Zurückholen.

Nachtrag (Owner, Build 53, 2026-11-26): „Ich habe zum Beispiel ‚tägliche‘ gelöscht und ‚täglich‘ wurde zurückgeholt. Glaube ich.“ und „wenn du
lange auf das Wort drückst, wird eine Wortvorschau ausgeklappt“. Ursache 1 (gelesen, nicht nachgestellt): Das Original wurde nur im Zweig
„zusammengesetztes Wort“ gemerkt; erreicht eine Rücktaste das Wort, bevor es wieder aufgenommen ist (schnelles Löschen über das Leerzeichen,
verzögerte Wiederaufnahme in langsamen Apps), fehlte der erste gelöschte Buchstabe. Jetzt merkt auch der andere Zweig die Form vor dem Löschen
(`noteWordBeforePlainDelete`, `wordEndingAtCursor`; nicht bei gehaltener Taste über 24 Löschungen). Ursache 2: Ohne Original fiel der Langdruck
auf die Liste weiterer Wörter zurück; der linke eigene Platz öffnet sie nicht mehr (`isOwnWordSlot`). Prüfer: zwei Befunde (beschleunigtes
Doppellöschen merkte nichts; Lesezugriff je Rücktaste in langen Texten), beide behoben. Kein eigener Test (der Testaufbau führt die verzögerte
Wiederaufnahme nicht aus). Nicht auf einem Telefon.

## Etappe 93b — Emojis durchgehend scrollen (Owner, 2026-11-22)

Owner: „Fix bitte bei den Emojis, dass bei der Page ein durchgängiger Scroll ist. Oder gibt's dazu schon Settings?“ Geprüft: keine Einstellung
(`Settings.PREF_EMOJI_*`). Umbau in `EmojiPalettesView.PagerAdapter`: eine Seite, deren Liste per `ConcatAdapter` (gemeinsame Ansichten,
`setIsolateViewTypes(false)`) alle Kategorien nacheinander zeigt; `startOf`/`categoryAt` rechnen Listenposition ↔ Kategorie; Tabs scrollen
(`scrollTo`), Scrollen markiert den Tab (`setCurrentCategoryFromScroll`), Seitenanzeige innerhalb der Kategorie; Zuletzt-benutzt wird beim
Verlassen neu geordnet (`flushPendingRecentKeys`), Änderungen daran binden nicht mehr die ganze Liste neu (`recentsChanged`). Abnahme-Zeilen
B1–B8 in `docs/EMOJI-KONZEPT.md` Abschnitt 5. Prüfer: M1 (Tab weg von Zuletzt benutzt ordnete nicht neu) und M2 (kurze letzte Kategorie: Markierung sprang zurück) behoben, L4 (Position bei jedem Pixel gespeichert) behoben. Nachweis: GitHub-Läufe; kein Emulator-Szenario fürs Wischen (offen), nicht auf einem Telefon.

## Etappe 95 — altes Leistenlayout kam zurück (Owner, 2026-11-22)

Owner: „Es kann sein, dass random das ganz alte Layout zurückkommt, also das ohne Drag-and-drop und mit seitlich scrollen.“ Ursache (gelesen,
nicht am Gerät nachgestellt): `SuggestionStripView.fixedBar` wird einmal beim Bau der Ansicht aus `SettingsValues.mFixedBar` gelesen; bei
gesperrtem Gerät ist `mToolbarMode` dort HIDDEN, also `mFixedBar` falsch. Baut Android die Eingabeansicht im Sperrzustand neu (Design- oder
Dunkelmodus-Wechsel, Antwort vom Sperrbildschirm, Neustart des Prozesses), behält die Ansicht nach dem Entsperren das alte Layout, bis sie
neu gebaut wird. Behebung: `fixedBar` liest die Einstellung des Owners (`readToolbarMode`, `AgentPreferences.FIXED_BAR`) ohne Sperrzustand;
die Sperre blendet die Leiste weiter aus (`LatinIME.updateSuggestionStripView`). Kein eigener Test (die Ansicht im Sperrzustand bauen braucht
einen Robolectric-Aufbau, der fehlt); nur vom Owner am Telefon prüfbar.

## Etappe 94 — aktuelles Wort beim Löschen (Owner, 2026-11-22)

Owner: „Wenn man ein Wort Buchstabe für Buchstabe löscht, wird das aktuelle Wort auch angezeigt – in seinem Zustand. Den Anzeigebug gibt es
immer noch: Ein Wort wird korrigiert, Löschtaste, um sein altes Wort links auszuwählen – die Leiste ist schwarz; sobald man den letzten Buchstaben
löscht, kommt links ein ganz anderes Wort.“ Ursache (gelesen): Im Tippstil zeigt die Leiste Index 0 (das Wort im Editor) nie; ein wieder
aufgenommenes gültiges Wort ohne Alternativen ergab eine leere Leiste, nach dem nächsten Buchstaben standen Vorschläge des gekürzten Worts.
Regel: `CurrentWordShown` (Mitte = Wort wie es steht, links = getippte Form, danach Alternativen), nur bei Rücktaste oder wieder aufgenommenem
Wort, nie bei anstehender Autokorrektur. Nachweis: `CurrentWordShownTest`; vier `InputLogicTest`-Erwartungen und die drei `StripCalmLogTest`-Protokolle (nur die Wortspalte der Rücktasten 33–42) auf die neue Regel umgestellt, sie hielten das verdeckte Wort fest. Prüfer: kein Befund ab mittlerer Schwere. GitHub-Läufe im Build-Log. Nicht auf einem Telefon.

## Etappe 93a — Emoji-Suche (Owner, 2026-11-22)

Konzept `docs/EMOJI-KONZEPT.md` mit Abnahme-Zeilen; Kritiker vor dem Bau fand drei Punkte, alle eingearbeitet: (1) sofortiges Senden wäre
verworfen oder ins Suchfeld eingefügt worden (`isEmojiSearch`) → `LatinIME` hält das Ergebnis bis zum App-Feld; (2) die Ergebnisfläche scrollte
nicht und kappte bei 16 (`DynamicGridKeyboard.addKey`) → `ofKeyCount` in einem `ScrollView`; (3) ❤️ heißt „rotes Herz“ und wäre bei „herz“
nach hinten gerutscht → Gleichstand nach kürzerem Namen und Kategorie-Reihenfolge. Nachweis: `EmojiSearchIndexTest` (Zeilen 1–3, 6, 7),
GitHub-Läufe im Build-Log. Prüfer: M1 (geschlossene Tastatur wäre beim nächsten Feld wieder versteckt worden) behoben, nur ein gewähltes Emoji wartet; L3 (Regex je Aufruf) und L4 (Lesefehler dauerhaft gemerkt) behoben. Offen: Zeile 4 (Zeit bis zum Text im Feld) nur am Gerät, kein Gerätetest geschrieben; 93b (durchgehende Ansicht) nicht gebaut.

## Etappe 92 — kein stilles Ersetzen durch Ziele nur aus dem eigenen Tippen (Codex-Analyse P1, Befund 4 des Owners)

Owner: „nichtmal → nicbmal“, „war's → war'a“. Die Codex-Analyse (Upload 2026-11-22, Abschnitt IV.1 und IX P1) bestätigt die Ursache aus dem Code:
Ein Eintrag des Tipp-Verlaufs genügte als Ziel einer automatischen Ersetzung. Regel in `Suggest.guardAllows` → `passiveOnlyTarget`: Ziel nur
aus `TYPE_USER_HISTORY` oder `TYPE_USER` (persönliches Wörterbuch, beim Owner mit automatischem Hinzufügen), kein Hauptwörterbuch und keine
Slang-Liste kennt es, kein Whitelist-/Kürzel-Eintrag → nur Vorschlag. `AutocorrectReportTest` (Befund 4) erwartete bisher den Fehler und erwartet
jetzt das behobene Verhalten (keine Ersetzung, Wort bleibt in der Leiste). Offen: gelernte Tippfehler-Paare (`TypoMemory`) als dritter Weg sind
nicht geändert; ein bewusst eigenes Wort des persönlichen Wörterbuchs wird nicht mehr automatisch eingesetzt, nur vorgeschlagen.
P0 Rücknahme: Die Textprüfung vor `revertCommit` lief nur im Debug-Build; jetzt in jedem Build (`revertTargetIsBeforeCursor`): Text vor dem Cursor ≠ korrigiertes Wort + Trennzeichen → normale Rücktaste; liefert die App keinen Text, bleibt das alte Verhalten. Prüfer: kein Befund ab mittlerer Schwere; niedrig L1: die Prüfung liest den Zwischenspeicher der Tastatur, eine App, die den Text ohne Meldung ändert, sieht sie nicht (keine Verschlechterung gegenüber vorher). Nicht gebaut: Lernbuchung nach unsicherem Commit.

## Etappe 91 — Schutzregeln der Autokorrektur nach AdaptKey (Owner, 2026-11-22)

Auftrag: „Bau nach, was sich nachbauen lässt“ (AdaptKey, GPL-3.0). Ein Agent hat 58 Regeln aus dem Quelltext katalogisiert (Vorschlagsleiste,
Korrekturentscheidung, Rücknahme, Bearbeiten eines Worts, Zeiten). Abgleich des Leads: Die meisten hat die AOSP-Engine schon (Rücknahme per
Rücktaste mit Textprüfung, beschleunigtes Löschen, Echo-Schutz, Leerzeichen nach Vorschlag, Folgewörter, Nachbartasten-Kosten, „Richtige Wörter
nie ändern“ strenger als A-01, Ziffern strenger als D-371). Gebaut: D-404 (Abkürzungen 2–5 Großbuchstaben nie ersetzen; bisher ersetzte die
Engine sie, `isAllUpperCase` war ausgenommen) und D-354 (Austausch einer deutschen Vorsilbe nur als Vorschlag). Nachweis: `CorrectionGuardsTest`; zwei Upstream-Erwartungen in `SuggestTest` („BUR“ und Feststelltaste) auf die neue Regel umgestellt (keine Ersetzung, Vorschläge stehen weiter in der Leiste; AdaptKey D-404/G-05 genauso),
GitHub-Läufe im Build-Log. Nicht übernommen, als Vorschlag offen: S-03/S-04 (stabile Plätze; bei drei Plätzen mit fester Mitte wenig Wirkung),
D-377 (Chip bei verfehlter Rücktaste), S-05 (erkanntes Wort grün färben, ändert das Aussehen).

## Etappe 89b — Wort beim Zurückgehen, keine leere Leiste (Owner, Build 45, 2026-11-22)

Rückmeldung des Owners: „die Vorschlagvorschau blendet sich random aus und die Leiste wird schwarz. Wenn ein Wort korrigiert wird und ich
zurück gehe um es zu ändern, wird es mir nicht angezeigt. Ich muss erst wieder den letzten Buchstaben löschen.“

- Ursache 1 (gelesen, AOSP-Erbe, FUTO hat dieselbe Stelle `InputLogic.java` ~1666): Nach einer einzigen Leseanfrage über 200 ms gilt die
  Verbindung zehn Minuten als langsam; jede Rücktaste zeigt dann die leere Leiste und sucht das Wort nicht. Jetzt: leere Leiste und danach
  `postResumeSuggestions(true)` (entprellt wie eine Cursorbewegung).
- Rücknahme einer Autokorrektur: Der Code nimmt das Wort schon synchron wieder auf (`handleBackspaceEvent` nach `revertCommit`); ein
  zusätzlicher Aufruf des Leads war wirkungslos (Prüfer) und ist wieder entfernt. Ob die Leiste danach Wörter zeigt, misst der Gerätetest
  `revert_correction_shows_word`; mögliche Ursachen beim Owner, wenn nicht: langsame Verbindung (Ursache 1) oder die leere Mitte (Ursache 3).
- Ursache 3 (Folge von Build 45): In der Schreibsitzung blieb der Wörter-Bereich ohne Vorschlag leer (auf #090001 „schwarz“). Jetzt nie
  leer: alte Wörter bleiben bis 800 ms nach der letzten Taste stehen (nicht antippbar), danach Werkzeuge.
- Prüferbefund L1 (niedrig): eine verzögerte Wiederaufnahme konnte ein inzwischen getipptes Wort neu setzen; behoben (Handler überspringt
  sie, solange ein Wort zusammengesetzt wird).
- Vergleich: AdaptKey (eigene Kotlin-Tastatur) hält Plätze beim Tippen stabil (S-03), sortiert erst nach einer Pause (S-04) und heftet bei
  anstehender Autokorrektur das getippte Wort links an (S-06; bei uns `Suggest.kt` Index 2 = links, schon vorhanden). Nicht übernommen.
- Endgültige Regel (nach Prüfer und Tests): Der Wächter gegen späte Wiederaufnahme brach 16 Cursor-, Trackpad- und URL-Tests und ist
  entfernt (Restrisiko L1 niedrig, wie vorher bei Cursorbewegungen). `BarState.onNeutral` bleibt wie in 89; neu `onPause()` am Ende des
  Haltens (800 ms nach der letzten Taste) und „sichtbare Werkzeuge werden nie zur leeren Mitte“.
- Protokolle `StripCalmLogTest` (Tempo 600 ms je Taste, Satz + Absatz + zehn Rücktasten): ohne Vorhersage, mit Vorhersage und mit
  langsamer Verbindung je genau ein Wechsel (Werkzeuge → Wörter bei der ersten Taste), keine leere Mitte (vorher 17 / 7 / 14 Wechsel).
- Nachweis: Gerätetests (Emulator, echte Tasten) `bar_calm_typing` (keine leere Mitte, nach dem Löschen im Wort „W“) und
  `revert_correction_shows_word` grün in den Läufen 44971494145 und 44979055244; „SecondHand Tests“ 44979055247: agent, lint, build grün,
  upstream nur mit den drei alten Protokollen rot (danach erneuert). Nicht auf einem Telefon.

## Etappe 89 — ruhige Leiste beim Schreiben (Stufe 1)

**Auslöser (Owner, Build 43):** Bei Autokorrekturen, Leerzeichen, Satzzeichen und Absätzen wird die Vorschlagsleiste zur Werkzeugleiste, beim Löschen flackert sie. Konzept: `docs/LEISTE-RUHE-KONZEPT.md` (Ursache mit Aufrufketten, Regel, Kritik K1 bis K5, Abnahme-Zeilen).

**Gemessen (Robolectric über `TypingRig`, `StripCalmLogTest`, Stub-Wörterbuch, Satz „Hallo, wie geht es dir. Gut“ + Absatz + „Und“ + zehn Rücktasten, jede Taste in 10-ms-Schritten abgefragt):**
- Vorher (Stand 55ba1c7, nur Werkzeuge gegen Inhalt gezählt): 17 Wechsel ohne Folgewortvorhersage, 7 mit, 14 bei langsamer Verbindung.
- Rot vor dem Umbau (Lauf auf dem Stand vor der Regel): `sentenceWithoutPredictions` (17 statt 1), `sentenceWithPredictions` (7 statt 1), `sentenceWithSlowConnection` (14 statt 1) und
  `deletingInsideAWordWithSlowConnectionAndResumeDoesNotChangeTheBar` (der vermutete Weg der Claude-App: nach der Rücktaste erst Werkzeuge, dann Wörter, `<-|T|W|W>T>W`).
- Nachher: Werkzeuge kommen genau einmal weg (erste Taste) und nie zurück, auch nicht beim Löschen, bei langsamer Verbindung und Wiederaufnahme; alle sichtbaren Wechsel (Wörter, leer, Chip) bleiben an Wortgrenzen (17 ohne Vorhersage, 7 mit Vorhersage, 14 bei langsamer Verbindung, davon null innerhalb eines Worts). Referenzfolgen: `app/src/test/resources/stage89/strip-protocol-*.txt`.
- Weitere Tests: `BarStateTest` (Schreibsitzung, `pinned`, Auswahl-Chips gewinnen), `StripCalmLogTest` (Tipp auf veraltete Wörter fügt nichts ein, „Leiste automatisch anzeigen“ nach Enter, Passwortfeld, Zähler), `BarCalmCountersTest` (nur Zahlen, nichts im geschützten Feld), `InputLogicTest` (Auswahl-Werkzeuge, angepasst: Wörter nehmen die verlangten Werkzeuge erst nach einem getippten Zeichen).
- **Nicht gesehen:** Bilder im dunklen Design (Szenario `bar_calm_typing` liefert `calm_after_space`, `calm_typed`, `calm_deleted`, `calm_undo_redo` über den Job-Log), nichts auf einem Telefon; die Frist von 250 ms ist aus der Struktur (100 ms Verzögerung plus Wörterbuchantwort) abgeleitet, nicht auf dem Xiaomi 15 gemessen.
- Gerätetest `bar_calm_typing` (Emulator Android 14, Standardlook, echte Tastenberührungen: Satz mit Komma und Punkt, zehn Löschtasten, Pfeil links, „Rückgängig“ zweimal, nächstes Zeichen): grün im Lauf „SecondHand Device Tests“ 44891805425 (Wiederholung; der erste Versuch scheiterte am Aufbau: „the keyboard is not among the input methods“; der Lauf davor, 44889607733, am Ende des Szenarios selbst, behoben). Gelesen: Leiste nach jeder Taste beim Tippen `WWWWWWWWWWWWWWWWWWWWWWWWWWW`, beim Löschen `WWWWWWWWWW` (nie Werkzeuge; im Emulator bietet das echte Wörterbuch fast immer etwas an, ein leerer Bereich kam nicht vor), neues Feld `T`, Pfeil links `T` und nach 1,5 s noch `T`, nach „Rückgängig“ `T` mit Wiederholen-Beschreibung, zweites „Rückgängig“ `T`, nächstes Zeichen Wörter. Bilder angesehen (Job-Log, `shots_from_log.py`): `calm_after_space` (Wörter-Bereich mit Update-Chip „Build 33 verfügbar“, Pfeil links), `calm_deleted` (Wörter „er es ein“), `calm_undo_redo` (Werkzeuge mit Wiederholen-Pfeil am Rückgängig-Symbol). **Nicht** in seinem dunklen Eigendesign und nicht im Flachen Look gesehen, nur im Standardlook des Emulators; Enter wird nicht getippt (einzeiliges Testfeld). Die Leiste wird nach jeder Taste einmal gelesen (ein Wechsel kürzer als ein Dump wird nicht gesehen; das zeigt der Robolectric-Test).
- **Prüferbefunde (Stand 3f02b17) und Behebung:**
  - F1 (Leer-Aufblitzen an jeder Wortgrenze): `onTyped` startet die Frist neu, solange Wörter als veraltet gelten. Test `atANormalTypingPaceTheWordsAreaNeverGoesEmptyBetweenWords` (Tasten im Abstand von 200 und 300 ms): vorher rot (bei 300 ms dreimal 50 ms leer zwischen den Wörtern, 15 Proben), nachher grün (Stand 3f02b17 hatte `settle` nach jeder Taste und sah es nicht). Emulator: `bar_calm_typing` liest jetzt auch „leer“ und verlangt es nicht innerhalb eines Worts; ein Dump dauert über eine Sekunde, ein Aufblitzen von 100 ms sieht das Szenario nicht (das tut nur der Robolectric-Test mit 10-ms-Proben).
  - F2 („Feld leer“ bei unlesbarem Text): zusätzlich erwartete Cursorposition 0. Test `anUnreadableFieldMidTextDoesNotEndTheSession` (Position -1, Zwischenspeicher leer, mitten im Text): vorher rot (Werkzeuge), nachher grün.
  - F3 (Test passte durch seine Bauart): `aResumeThatAnswersAfterTheDebounceShowsAShortEmptyBlink` (Wiederaufnahme 350 ms nach der Rücktaste, langsame Verbindung): zeigt eine leere Phase von etwa 110 ms (Mitte leer, dann Wörter), also bleibt in diesem Fall ein kurzes Aufblitzen; `aResumeThatAnswersWithinTheDebounce…` (200 ms) zeigt keines. Keine Konstante passt zu einer App mit unbekannter Antwortzeit; ANLEITUNG enthält die Ablese-Anleitung der Karte „Leiste“.
  - F4 (Zähler): Feldstarts zählen nach dem Laden der Einstellungen des Felds (Inkognito ausgenommen), ein neues Feld setzt die letzte Art zurück. Tests `anIncognitoFieldIsNotCounted`, `BarCalmCountersTest.aNewFieldsFirstKindIsNoChange`: vorher rot, nachher grün.
  - F5 (Wörter am leeren Feldanfang): die Prüfung „Feld leer“ läuft auch auf dem Weg mit Inhalt; die Sitzung endet, die Vorhersagen bleiben. Test `anEmptiedFieldWithPredictionsEndsTheSession`: vorher rot.
- „SecondHand Tests“ 44891805429: erster Versuch rot durch `RgbOwnPatternTest.ownPatternsStayWithinTheBudget` (Zeitbudget, in agent-core, nicht von dieser Etappe), Wiederholung grün. „Docs check“ 44891805421 grün.

## Etappe 88c — Pillen im Raster lesbar (Owner, Build 43, 2026-11-21)

**Auslöser (Owner, Build 43, Xiaomi, 1200 px breit, eigenes dunkles Design):** Im geöffneten Raster und im Anpassen-Modus sind die Pillen „praktisch nicht lesbar“, „das war auch nicht immer so“.
Beleg: sein Bildschirmfoto (grünlichgrauer Text auf grauer Pille) und der Ausschnitt `raster-build43-ausschnitt.png`.

**Ursache (gelesen und gemessen, nicht geraten):**
- `ToolGridView.pillButton`/`applyMark` (Stand vor 88c: Zeilen 507–508, der Hilfsknopf Zeile 478) färbten Text und Symbol mit `StripIconColors.ensureContrast(textColor, pillColor)`, **seit 7d1bc25 (Etappe 88 A)**. `pillColor` ist `KEY_BACKGROUND` des Designs. Sein Wert ist **durchscheinend** (Weiß mit etwa 47 % Deckkraft): sichtbar ist die Pille als Mischung mit dem Grund des Rasters (`#7B7C76` über `#090001`). `ensureContrast` rechnet mit dem Alphakanal nicht; es nahm die Farbe als fast Weiß und machte den Text dunkelgrau (gemessen `#707070`), auf der echten Fläche `#7B7C76` ist das **1,2:1**. Vor 88 (`31d0787`) setzte `pillButton` nur `setTextColor(textColor)` (keine Regel).
- Dazu verdoppelte `pill.alpha = MARKED_ALPHA` (0,5) bei Werkzeugen, die schon in der Leiste sind, den Verlust: Text und Symbol wurden mit der Pille durchscheinend.
- Zwei Folgen, die erst die Bilder zeigten: Lange Namen wurden abgeschnitten („Diktieren (auf dem Gerät)“ → „Dictate (on devic“; die Auto-Größe des Systems greift neben einem Symbol nicht), und nach dem Verkleinern auf zwei Zeilen schob die **Grundlinien-Ausrichtung der Zeile** die Pille nach unten aus der Zeile (unten abgeschnitten). Die Knöpfe „Rückgängig“/„Zurücksetzen“ hatten den Text oben (Knopf ohne Stil: Schwerkraft oben).

**Behebung:**
- `PillColors` (neu): Fläche = Tastenfarbe über dem Grund des Rasters (`RgbColors.over`), Text und Symbol mindestens 4,5:1 gegen **diese** Fläche (`StripIconColors.ensureContrast`); erreicht die Richtung des Designs das nicht, rückt die Fläche zum Grund hin (bleibt mindestens 1,3:1 vom Grund). „Nicht verfügbar“: Text und Symbol bei 3:1, erkennbar blasser. „In der Leiste“: eine **dumpfere, deckende** Fläche mit dünnem Rand in der Textfarbe statt `alpha` 0,5 (lesbar, aber vom Rest zu unterscheiden). Die Farben des Owners bleiben, wo sie schon reichen.
- `ToolGridView`: eigene `fitText` (16 dp bis 10 dp, dann zwei Zeilen; nie „…“ darüber), Zeilen ohne Grundlinien-Ausrichtung, Text von Rückgängig/Zurücksetzen mittig. Nur die Pille des gehaltenen Werkzeugs bleibt durchscheinend (`LIFTED_ALPHA`).

**Bilder** (`app/build/owner-bars/raster-*.png`, 1200 px bei 440 dpi = Xiaomi, 945 px bei 360 dp, 1200 px bei 520 dpi; Palette des Owners **gemessen**: Grund `#090001`, Symbole `#FFFFFF`, Pille `#7B7C76` über dem Grund; angesehen):
- *Vorher* (`raster-vorher-*`): grünlichgrauer Text auf grauer Pille, kaum zu erkennen; „Dictate (on devic“ abgeschnitten; „Clipboard“, „Voice input“ (in der Leiste, `alpha` 0,5) fast unsichtbar. Das Bild reproduziert sein Foto. (Die Symbole fehlen im Vorher-Bild, weil das Prüfgerüst damals die Anfangssymbole ohne Fenster nicht auflöste: ein Mangel des Bildes, nicht gemessen am Gerät.)
- *Nachher* (`raster-nachher-*`): weißer Text und weiße Symbole auf grauen Pillen, klar lesbar, alle acht Namen vollständig; „Dictate (on device)“ in zwei Zeilen innerhalb der Pille; bei 360 dp brechen „Store (prompts)“ und „Character art“ in zwei Zeilen um, nichts wird abgeschnitten; „Clipboard“ und „Voice input“ (in der Leiste): dunklere Fläche mit hellem Rand, Text weiß; „Rückgängig“ (ausgegraut, weil nichts zu tun ist) ist blass, aber erkennbar; „Nicht verfügbar“: Text und Symbol sichtbar blasser. Nicht in den Bildern: ein zweiter Fund beim Ansehen, die Leiste „Anpassen“ im offenen Raster ist über die ganze Breite gezogen (so war es schon vor 88c, nicht angefasst).

**Tests:**
- `GridPillsTest` (+ `GridPillsNarrowTest` 945 px/360 dp, `GridPillsOwnerPhoneTest` 1200 px/440 dpi), echte Pixel (NATIVE-Grafik): `everyPillIsReadableOnItsOwnSurfaceInEveryStateAndDesign` misst je Zustand (normal, Anpassen außen/in der Leiste, nicht verfügbar, gedrückt) Text und Symbol gegen die **gezeichnete** Fläche der Pille, Designs: Owner (gemessen, weiß), Owner deckend, Owner mint (die frühere Schätzung), dunkel, hell, Flach, „blass“, Mittelgrau; `anInBarPillCanBeToldFromAnOutsidePillAndBothFromTheGround`; `noLabelIsCutOff` (keine Auslassungspunkte, keine Zeile breiter als der Platz, Text nicht höher als die Pille, **Pille liegt in ihrer Zeile**).
- **Rot (Zustand vor 88c, `ToolGridView` aus 458c509 mit nur dem Prüfhaken `colorsOverride`):** 3 von 4 rot: „owner normal AGENT: no text is drawn (… colour #707070 …)“ (Text praktisch gleich der Fläche), „owner DICTATE: line 0 is 371.7 px wide, the room is 316 px“, dazu die Unterscheidung in der Leiste. Zusätzlich vor der Behebung der Grundlinien-Ausrichtung: `noLabelIsCutOff` rot in allen drei Breiten („the pill lies at 26..158 in a row of 132 px, its lower part is cut off“).
- **Owner-Palette in allen Tests umgestellt** auf die gemessenen Werte (Grund `#090001`, Symbole `#FFFFFF`, Akzent `#DA3658`, linke Scheibe `#500C0D`): `BarIconVisibilityTest.owner`, `GridPillsTest.owner`. Die frühere Schätzung hatte mintfarbene Symbole (`#C8FFEE`). Ergebnis: alle Prüfungen von `BarIconVisibilityTest` (11) bleiben grün; keine sagte vorher etwas anderes (die Regeltests mit Mint sind allgemeine Farbfälle, nicht die Palette des Owners); die Owner-Bilder der Leiste (`owner-*.png`) zeigen jetzt weiße statt mintfarbener Symbole, das ist gewollt. Eine Annahme, die beim Umstellen kippte: keine.
- Ältere Tests auf die neuen Merkmale umgestellt, nicht abgeschwächt: `FixedBarTest.aLongToolNameShrinksInItsPillInsteadOfBeingCutOff` (jetzt: zwei Zeilen, `ellipsize` am Ende, keine Auto-Größe des Systems; die Größe messen die Pixeltests), `BarEditModeTest` („in der Leiste“ ist die Markierung `contentDescription`/Fläche statt `alpha` 0,5; `alpha` ist überall 1, außer bei der Pille des gehaltenen Werkzeugs).

**Knopf „Anpassen“ (Lead, nach den Bildern):** der Knopf im offenen Raster war ein flacher Balken über die ganze Breite (`build()` überschrieb seine eigenen Layout-Parameter mit „match parent“). Jetzt so hoch wie Rückgängig/Zurücksetzen (40 dp), Breite nach Inhalt, mittig, Text mittig, Farben aus `PillColors`. Test `GridPillsTest.theCustomizeButtonIsAsHighAsTheSmallButtonsCentredAndNarrowerThanTheGrid` (Höhe = Höhe von Rückgängig, Breite unter 60 % des Rasters, Mitte = Mitte des Rasters, Text ≥ 4,4:1 und senkrecht mittig; bei 360 dp, 1200 px und 1200 px/520 dpi). **Rot** auf dem Stand davor: „the button is as high as the small buttons expected: 130 but was: 70“ (110/59 bei 1200 px, 105/57 bei 360 dp). Bild: `raster-nachher-xiaomi-1-offen.png` (der Knopf steht mittig, normal hoch; sein Symbol fehlt nur im Bild, weil das Prüfgerüst Symbole ohne Fenster nicht auflöst, der Test löst es auf).

### Prüferbefunde zu 88c (Stand 937cf30): dieselbe Fehlerklasse an weiteren Stellen, an der Wurzel behoben

Die Fehlerklasse: ein Kontrast wird gegen eine **rohe, möglicherweise durchscheinende** Farbe gerechnet, gemalt wird sie über einem Grund.
**Wurzelbehebung:** Der Typ `dev.agentkeyboard.core.Seen` (agent-core, `RgbLighting.kt`; Wertklasse, privater Konstruktor) ist die **einzige** Art, einer Kontrastfunktion einen Hintergrund zu geben: `Seen.over(farbe, grund)` (eine Farbe über einem gesehenen Grund) oder `Seen.of(farbe)` (nichts Weiteres bekannt: durchscheinend wird über Schwarz gelegt). `StripIconColors.ensureContrast`/`off`, `PillColors.*`, `RgbColors.readable`/`label` nehmen nur noch `Seen`; eine Funktion mit rohem `Int` als Hintergrund gibt es nicht mehr. `RgbColors.over` wirft die Deckkraft eines durchscheinenden **unteren** Wertes nicht mehr weg (`bottom or BLACK` hielt „Weiß 50 %“ für Weiß). `StripIconColors.background` ist jetzt Streifenfarbe über Tastaturhintergrund über Schwarz (vorher `MAIN_BACKGROUND or BLACK`: RGB behalten, Alpha verworfen).
Tests an der Funktion: `SeenSurfaceTest` (6 Tests; u. a. `noContrastFunctionTakesARawIntAsItsBackground`: keine Methode `ensureContrast`/`off`/`readable`/`label` mit rohem `Int`-Hintergrund; `theExactBuild43CaseIsJudgedAgainstWhatIsDrawn`: weißer Text auf `Seen.over(#80EDF8EB, #090001)` bekommt ≥ 4,5:1 gegen die gemalte Pille, und der alte Weg, die Farbe als deckend zu nehmen, ergibt dagegen < 2,5:1) und `RgbColorsOverTest` (agent-core; **rot** mit der alten Zeile `over`: 1 von 2 Tests, „expected 0xFF808080“ für Schwarz-0 % über Weiß-50 %).

**Aufrufer** (grep nach jedem Aufruf im Fork; was dahinter wirklich gemalt wird):
- `StripIconColors.guaranteed` (und `hard`): `seenBackground` = Streifenfarbe über Tastaturhintergrund über Schwarz; gemalt wird der Streifen (`SuggestionStripView`) über dem Tastaturfenster.
- `FixedBar.circle`: Kreis rechts. `CircleBadge` zwingt den Farbwert auf Deckkraft `0xFF`: gemalt wird das RGB der Akzentfarbe, `Seen.of(fill or BLACK)` ist genau das. **Der Prüfer vermutete hier einen Fehler; er besteht nicht** (Pixeltest `theMicrophoneCircleWithATranslucentAccentColourIsReadableAgainstWhatIsDrawn` misst den gezeichneten Kreis, ist auf dem alten Stand **nicht rot**, bewacht nur, dass der Kreis deckend bleibt).
- `FixedBar.applyIcon`: `off(…, Seen.of(Tag))`; der Tag hält den Streifen (gesehen) oder den gemalten Kreis, beide deckend.
- `FixedBar.showHint`: `ensureContrast(TOOL_BAR_KEY, seenBackground)`; der Hinweis wird auf die deckende Streifenfarbe gemalt.
- `SuggestionStripView` linke Taste: `StripIconColors.leftKeySurface` (neu): flach mit Scheibe = `FUNCTIONAL_KEY_BACKGROUND` **über dem Streifen** (die Scheibe ist ein Oval mit roher, womöglich durchscheinender Farbe; vorher roh gerechnet = **echter Fehler B**), flach ohne Scheibe = Streifen, sonst `TOOL_BAR_EXPAND_KEY_BACKGROUND` über dem Streifen. Test `SeenSurfaceTest.theLeftKeyIsJudgedAgainstItsDiscAsDrawnOverTheStrip` (Funktion; ein Pixeltest der Taste selbst fehlt, kein Rot-Beleg am alten Code möglich, weil der alte Ausdruck inline stand).
- `PillColors.resolve`/`unavailable`: Fläche = Tastenfarbe über dem Grund des Rasters, deckend; Text/Symbol gegen diese Fläche.
- `ToolGridView.build`: Hinweis und Frage beim Zurücksetzen (**C**): `ensureContrast(KEY_TEXT, Seen.of(Grund))`; gemalt auf dem Hintergrund von `scroll`, den das Raster jetzt **deckend** setzt.
- `ToolGridView.smallButton`: `ensureContrast(Text, Seen.of(look.fill))`; gemalt die deckende Fläche der Pille.
- `ToolGridView.startFloating` (**A**): die Kopie nimmt Fläche und Symbolfarbe der Pille aus `PillColors.normal` (deckende Scheibe, Symbol dagegen ≥ 4,5:1); Ring = Akzentfarbe über der Scheibe.
- `RgbStrip.paintText`/`paintImage` (**B, bestätigt**): vorher `STRIP_BACKGROUND` roh als Hintergrund für `RgbColors.label`; jetzt `seenBackground` (Streifen über Tastaturhintergrund).
- `RgbKeyPainter.labelColor`: `label(…, Seen.of(behind))`; `behind` ist Taste (mit Licht) über dem Tastaturhintergrund, jetzt mit dem durchscheinenden unteren Wert richtig (`over`).
- `AgentDesignEditor` (Vorschau): Wörter des Streifens gegen `Seen.over(strip, Seen.of(background))`; Tasten-Beschriftungen gegen `Seen.of(behind)`.

**D (Grund hinter dem Raster):** `MAIN_BACKGROUND` kann durchscheinend sein (eigene Designfarben mit Alpha), und bei einem Hintergrundbild ist die Farbe nicht das, was man sieht (das Bild liegt auf dem Fenster). Das Raster malte die Farbe durchscheinend über das, was darunter liegt (die Tasten). Jetzt malt es den Grund **deckend** (durchscheinend über Schwarz, `Seen.of`), damit gerechnet = gemalt gilt. Folge für Designs mit durchscheinendem Grund: das Raster ist dunkler und lässt die Tasten nicht mehr durchscheinen; ein deckender Grund (der des Owners, `#090001` gemessen) ändert sich nicht (Bilder unverändert).

**E (in der Leiste = Fläche, nicht nur Rand):** `PillColors.inBar` sucht die Fläche auf der Strecke zur Grundfarbe, die mindestens 1,15:1 von der normalen Fläche absteht (am nächsten bei 60 % des Weges) und höchstens bis 1,1:1 an den Grund heranreicht; hat ein Design kaum Spielraum (Tastenfarbe = Grund) gilt der größtmögliche Abstand; der Rand (Textfarbe, 1,5 dp) bleibt der zweite Hinweis. Test `anInBarPillCanBeToldFromAnOutsidePillAndBothFromTheGround` misst jetzt die **Flächen** (häufigste Farbe in der Pille, ≥ 1,1:1) und den Randpixel (≥ 1,5:1 zum Grund), für zwölf Designs, darunter „Taste = Grund“ (`#202020` auf `#202020`, `#F2F2F2` auf `#F2F2F2`) und Weiß 47 % auf `#EEEEEE`. **Rot** auf dem Stand davor: „dark default: the surface of a pill in the bar differs from the others (#303030 / #2B2B2B: 1.07)“. Die Aussage `out != 0 || true` ist weg.

**F (Umbruch):** `fitText` misst mit demselben Umbruch, den die Pille anzeigt: der Button bekommt ausdrücklich `BREAK_STRATEGY_SIMPLE` und keine Silbentrennung (ab API 23; davor ist es ohnehin einfach), und `fitText` misst mit `StaticLayout` (`Builder` ab API 23, sonst Konstruktor) mit derselben Regel und denselben Abständen (`layoutOf`). `noLabelIsCutOff` läuft jetzt über **alle zwölf Designs**, `noGermanLabelOfAnyToolIsCutOff` mit den **deutschen Namen aller Werkzeuge** („Zwischenablage“, „Spracheingabe“, „Diktieren (auf dem Gerät)“, „Inkognito-Modus erzwingen“, „Schwebende Tastatur“ …) bei 320 dp (840 px), 360 dp (945 px), 1200 px/440 dpi und 1200 px/520 dpi, offen und im Anpassen-Modus: keine Auslassungspunkte, höchstens zwei Zeilen, keine Zeile breiter als der Platz, Pille in ihrer Zeile. **Kein Rot-Beleg:** der Test fand keinen Fall, in dem die alte Messung abwich (die Vorgabe der TextView ist in dieser Umgebung einfacher Umbruch); die Angleichung ist jetzt ausdrücklich gesetzt statt von der Systemversion abhängig. Die Systemschrift-Größe wirkt auf die Pillen **nicht** (die Größe ist in Pixeln, `fitText`): so gelassen, als Fallstrick in `docs/ARCHITECTURE.md` (P488) festgehalten.

**A (schwebende Kopie):** Pixeltest `theFloatingCopyIsReadableOnItsOwnDiscOverTheGridAndOverTheBar` mit **echten Berührungen** (Drücken auf eine Pille, seitliche Bewegung nimmt auf, weiter zu einem Punkt über dem Raster bzw. über der Leiste) für alle zwölf Designs: Symbol gegen die gemalte Scheibe ≥ 4,4:1. **Rot** auf dem Stand davor: „owner over the grid: the icon #B1B6AD on its disc #7B7C76: 2.04“ (Symbolfarbe gegen die rohe Tastenfarbe gerechnet, Scheibe durchscheinend gemalt).
**C (Hinweis, Frage):** Pixeltest `theHintAndTheResetQuestionAreReadableOnTheGroundOfTheGrid` (Text gegen den gemalten Grund ≥ 4,4:1, auch „Frage beim Zurücksetzen“ nach Tipp auf „Zurücksetzen“), zwölf Designs. **Rot** auf dem Stand davor: „mid grey: the hint #E2E2E2 on the ground #777777: 3.46“ (die Farbe war nur gegen die Pille geprüft).

**Bilder (Palette des Owners, 1200 px; `raster-nachher-xiaomi-*`):** `-1-offen` (Anpassen-Knopf mittig), `-2-anpassen`, `-4-ziehen` (schwebende Kopie über dem Raster: weißes Textaktionen-Symbol auf deckender grauer Scheibe mit Rand, die Pille „Text actions“ bleibt als dunkler leerer Platz), `-4-ziehen-leiste` (Kopie über der Leiste; im Bild oben angeschnitten, weil das Prüfgerüst-Fenster dort endet; die Leiste selbst ist nicht gezeichnet), `-5-deutsch-offen` (deutsche Namen: „Spracheingabe“, „Zwischenablage“, „Ziffernblock“, „Steuerkreuz“, „Alles auswählen“, „Wort auswählen“ …, „Schwebende Tastatur“ umbricht in zwei Zeilen; das Bild ist unten bei 1300 px abgeschnitten, die übrigen Pillen prüft der Test).

**CI der Prüfer-Runde (Kopf `d11a685`):** „SecondHand Tests“ Lauf 44898085302 grün (build, lint, agent, upstream), „SecondHand Device Tests“ Lauf 44898085344 grün, Docs check Lauf 44898085311 grün. Auf `a006244` war Lint rot (`WrongConstant`: `Layout.BREAK_STRATEGY_SIMPLE` statt `LineBreaker.…`, beide 0; lokal mit `./gradlew :app:lintDebugNoMinify` reproduziert und behoben). Lokal: 273 Tests der Gruppen Rgb, FixedBar, BarEditMode, BarDrag, UndoOffer, FlatStyle, Strip, Design, Colors, BarIcon, SeenSurface grün, dazu `GridPills*` (4 Klassen mit je 8 Tests) und die agent-core-Tests von `RgbLightingTest`/`RgbColorsOverTest`.

**CI (Kopf `fa28186`):** „SecondHand Tests“ Lauf 44890098244 grün (build, lint, agent, upstream), „SecondHand Device Tests“ Lauf 44890098260 grün (Emulator, bestehende Szenarien der Leiste). Auf dem ersten Stand (`8cf63c2`) rot: Lint `NewApi` (`StaticLayout.Builder` braucht API 23, Minimum 21; behoben mit dem Konstruktor), Agent-Job an der bekannten Maven-Störung („Could not find …“, nach dem neuen Push nicht wieder aufgetreten) und der Emulator-Job ohne Szenario („the keyboard is not among the input methods“, Setup, nicht wieder aufgetreten). Die Gerätetests prüfen das neue Raster nicht eigens (keine neuen Szenarien in 88c).

**Nicht geprüft:** auf dem Telefon des Owners (sein echtes Design, seine Schrift, `Settings.getValues().mColors`); nur Robolectric mit der Palette aus seinem Foto. Die Fläche der Pille `#7B7C76` ist aus dem Foto abgeleitet, nicht aus seinen Einstellungen gelesen.

## Etappe 88 — Leiste v2: sichtbare Symbole, echtes Ziehen

**Auslöser (Owner, Build 41, Xiaomi 15, eigenes dunkles Design):** „Die Leiste ist nicht gleichmäßig.“ Zwei Symbole (Textaktionen, Skill-Taste) waren nicht zu sehen; das Drag and Drop „funktioniert nicht
zuverlässig, bzw. gar nicht“: Die Symbole folgten dem Finger, schnappten zurück, und erst ein Tippen setzte sie irgendwohin. Dazu: Die Funktionen seien gut getestet, aber nicht durchdacht.

**Was falsch war:**
- **Schwarze Symbole:** Die Leiste färbt Symbole mit einer Farbliste im Modus MULTIPLY (`Colors.setColor(…, TOOL_BAR_KEY)`); die Symbole der Fork `ic_agent_actions` (Füllung `#FF000000`), `ic_skill_1…3` und `ic_agent_dictate`
  (Strich `#FF000000`) waren schwarz, `ic_edit` (Zeichen-Kunst) grau: schwarz mal Farbe ist schwarz. Auf dunklem Grund sind sie Löcher. Die Mitten lagen schon gleichmäßig (175 bis 178 px, gemessen); das „ungleichmäßig“ war die Sichtbarkeit.
  Es hat nie jemand ein Bild in einem dunklen Design angesehen; die Tests prüften Mitten, nicht Pixel.
- **Systemziehen:** `startDragAndDrop` im Tastaturfenster (IME-Fenster: nicht fokussierbar, neben dem App-Fenster) lieferte auf dem Gerät kein Ablegen. Der Grund wurde nicht bewiesen (aus den Regeln der Plattform
  abgeleitet, `docs/LEISTE-KONZEPT.md` → 6); die Entscheidung war, es nicht mehr zu verwenden. Die Tests von Etappe 86 simulierten `DragEvent`s und konnten das nicht finden.

**Was jetzt geprüft ist (Tests, Robolectric, lokal):**
- `BarIconVisibilityTest` (5): jedes `ToolbarKey` (alle angebotenen Werkzeuge) wird mit dem echten Anordnungscode in ein Bitmap gezeichnet und die Farbe der Kernpixel des Symbols gemessen, in fünf Designs (Farben des
  Owners: Grund `#0A0001`, Mint `#C8FFEE`, Rosa, Dunkelrot; hell; fast unsichtbare Symbolfarbe; mittleres Grau; flacher Stil): normal mindestens 4,5:1, nicht verfügbar mindestens 2:1 und sichtbar blasser, Kreis mit Symbol
  auf seiner Füllung, die früher schwarzen Symbole sind Mint. **Rot-Nachweis:** Mit den alten schwarzen `ic_agent_actions` und `ic_skill_1` schlugen 2 der 5 Tests fehl („owner AGENT: no icon is drawn at all“).
- `FixedBarTest` (30): Mitten gleichmäßig für 0, 1, 2, 3, 4, 5, 6 und 8 Werkzeuge im Standard- und im flachen Stil (je drei Mengen, mit und ohne Kreis am Ende), gleiche Symbolflächen und gleiche sichtbare Lücken zwischen gleich
  großen Symbolen; nicht verfügbar nach Grund (privates Feld, Zahlenfeld; gesperrtes Gerät im Modell): Beschreibung, Zeile bei Tipp und Langdruck, Raster; Rückgängig-Angebot (Pfeil als echte Pixel, Plätze unverändert, Ende bei
  Eingabe, Verstecken und neuem Feld, Aktion für Screenreader, nichts bei Wiederholen in der Leiste, kompakte Reihe).
- `BarDragTest` (16, reine Logik mit falscher Uhr), `BarEditorTest` (inkl. Rückgängig, Zurücksetzen), `BarEditModeTest` (24, **echte `MotionEvent`s** an den Behälter, kein `DragEvent`): Pille halten und zwischen zwei Werkzeuge
  ziehen (Lücke öffnet sich, Kopie unter dem Finger, Speichern erst beim Loslassen), jede Lücke 0 bis 4, Umordnen, Herausziehen nach unten, Abbruch, Tastatur mitten im Ziehen versteckt, voll (neuntes Werkzeug), leere Leiste,
  zweiter Finger, senkrechter Zug scrollt, Tippen, Halten und auf der Stelle loslassen, rechts nach links, verstecktes Sprachwerkzeug. **Rot-Nachweise (Sabotage in `BarDrag`):** Ablegen fügt nie ein: 13 von 39 Tests rot;
  „Halten auf der Stelle legt zurück“ entfernt: 2; ein zweiter Finger wird angenommen: 1.
- `UndoOfferTest` (5).
- **Emulator (Android 14, 1080 × 2400, 420 dpi, echte Berührungen mit `input motionevent`), `tools/devicetest/devicetest.py`:** sechs neue Szenarien, alle 31 Szenarien grün auf jedem Emulator, der startete:
  `bar_icons_visible` (Kern-Pixel jedes Werkzeugs der Standard-Leiste gegen den Streifen, Tag- und Nachtlook: Kontrast 6,9 bzw. 10,4, der Kreis 4,6 bzw. 5,9, also über 3:1; das Symbol der Textaktionen, in Build 41 schwarz, ist dabei),
  `bar_edit_drag_in` (Pille halten, zwischen zwei Werkzeuge ziehen: während der Finger unten ist, hat die Leiste einen Platz mehr und die Lücke liegt zwischen zwei Werkzeugen, nach dem Loslassen steht das Werkzeug dort,
  die anderen in alter Reihenfolge, nach Verstecken und Öffnen der Tastatur unverändert), `bar_edit_reorder` (erstes Werkzeug ans Ende; während des Ziehens und danach, gespeichert), `bar_edit_drag_out` (nach unten ins Raster:
  die Leiste rückt schon beim Ziehen zusammen, gespeichert), `bar_edit_undo` (Tippen hängt an, „Rückgängig“, Zurücksetzen mit „Nein“ und „Ja“) und `bar_shots` (8, 3 und 1 Werkzeug). Jedes endet mit dem Tippen von „ab“ (der
  Kontrolllauf lässt das letzte Zeichen weg und lässt sie darum scheitern) und stellt die Standard-Leiste über die Oberfläche wieder her. Der erste Lauf dieser Szenarien scheiterte an den Szenarien, nicht an der Tastatur: nach dem
  Öffnen der Tastatur zeigte die Leiste noch den Zwischenablage-Chip aus dem Szenario davor („Werkzeuge zeigen“ zuerst tippen, jetzt `ensure_tools`). Die Szenarien fanden sonst nichts; die Drag-Szenarien hatten in den Läufen
  nach dieser Korrektur keinen Fehlschlag.
- **Läufe auf GitHub (Zweig `claude/etappe-88-leiste`, Stand `d3a849b`):** „SecondHand Tests“ 44814865700: beim ersten Versuch rot durch `RgbOwnPatternTest.ownPatternsStayWithinTheBudget` in `agent-core`
  (ein Zeitbudget, das auf GitHub schon vorher in zwei von vier Läufen eines Tages scheiterte; `agent-core` ist in dieser Etappe unverändert), dadurch liefen die App-Tests in diesem Versuch nicht; beim einmaligen Wiederholen
  der fehlgeschlagenen Jobs grün (alle vier Jobs). Zuvor auf `448a6fe` (App-Code derselbe): 44798815483 grün. „SecondHand Device Tests“: 44811097485 (ein Emulator, `58cbabc`): 31 von 31 grün; 44814865726 (Push, `d3a849b`):
  30 von 31, rot allein durch `clipboard_pill` (altes Szenario: nach dem Zurück aus den Einstellungen kam die Test-App 20 s lang nicht nach vorn; die sechs neuen Szenarien grün; sonst in jedem anderen Lauf grün, nicht untersucht);
  44818635598 (**fünf Emulatoren**, Hand): im ersten Versuch vier grün und ein Emulator ohne Start (das System-Image ließ sich nicht installieren, „Error on ZipFile unknown archive“; kein Szenario lief), im Wiederholen (alle fünf
  Emulatoren neu gestartet) **alle fünf grün, je 31 von 31**; 44825244436 (**Kontrolllauf**, drei Emulatoren, `--control`): der Bau scheiterte zuerst am Netz („Could not find …“ bei Maven), nach dem Wiederholen alle drei Emulatoren
  grün, das heißt hier: jedes Szenario, auch die sechs neuen, scheiterte am Vergleich, wie es soll.
- **Bilder (durch das Job-Protokoll, `shots_from_log.py`; 270 × 175 px, Farben auf 4 Bit gekürzt):** Gesehen wurden: Standardleiste im Tag- und im Nachtlook (alle fünf Werkzeuge und der Raster-Knopf lesbar, gleichmäßig verteilt,
  Mikrofon im Kreis rechts), der Anpassen-Modus (Plätze umrandet, Häkchen links, Hinweis, „Rückgängig“ ausgegraut, „Zurücksetzen“, markierte Pille „Textaktionen“), mitten im Ziehen (Kopie mit Ring am Finger über der Leiste,
  zwischen Zahnrad und Zwischenablage), nach dem Ablegen (sechs Werkzeuge, „Rückgängig“ jetzt hell), acht Werkzeuge (kompakt, alle lesbar, gleichmäßig), drei Werkzeuge (weit, gleichmäßig) und eines (der Raster-Knopf ganz links,
  das Werkzeug ganz rechts: so folgt es aus „Mitten von Rand zu Rand“, wirkt bei einem Werkzeug allein aber verloren; nicht geändert, Vorschlag mit Rückfrage). Nichts war abgeschnitten, keine Überlappung, kein Loch.
  Die Pille „Diktieren (auf dem Gerät)“ ist in der halben Breite abgeschnitten (die Beschriftung läuft wie in allen Pillen; alt). **Nicht in seinem Design:** Der Emulator hat die Standardfarben; für die Farben des Owners (dunkel, Mint,
  Dunkelrot, Rosa) gibt es nur den Test `BarIconVisibilityTest` mit seiner Palette (Farben aus seinem Bild geschätzt): ein eigenes Design lässt sich in der nicht debugbaren Tastatur nicht über `adb` setzen (kein `run-as`),
  über die Oberfläche wäre es ein langer Weg; nicht gemacht.

- Geänderte bestehende Erwartungen: `FixedBarTest` (nicht verfügbar ist kein `isEnabled=false`/Alpha mehr, sondern `FixedBar.reasonOf`; die Beschreibung nennt den Grund), `PromptsWindowTest` (dasselbe), alle `DragEvent`-Tests von
  `BarEditModeTest` ersetzt, `EditListener.onDrag` und `dropListener` entfallen. Die Mitten-Erwartung der flachen Referenzbilder (`FlatStyleRenderTest`) ist unverändert: ich hatte erst gleiche Lücken statt gleicher Mitten gebaut, der Test
  zeigte den Widerspruch zu den Referenzbildern des Owners, ich habe es zurückgenommen.

### Prüferbefunde zu Stand 2006b1f und ihre Behebung (2026-11-20)

- **HIGH, Ziehen nach dem Scrollen:** Nach einem senkrechten Zug auf einer Pille ging kein Ziehen mehr, bis der Anpassen-Modus verlassen wurde (der Behälter blieb in `SCROLLING`, der `ScrollView` hatte das Ende der Geste). Das ist genau die Klage des Owners („nur Antippen“), und sein Raster hat rund 25
  Werkzeuge. **Behebung:** `BarDrag.kt` (Scroll geht sofort nach `IDLE`), `ToolGridView.kt` (`endTouch` bei jedem DOWN, Timer prüft `scrollY`, `onDetachedFromWindow`). **Tests:** `BarEditModeTest.afterScrollingTheGridAPillCanStillBeDraggedIntoTheBarAndThisRepeats` (drei Werkzeuge hintereinander nach je einem Scrollen),
  `afterScrollingTheGridASlotCanStillBeReordered`, `aScrollThatTheContainerNeverSeesTheEndOfDoesNotBlockTheNextTouch`; **vorher rot** (alle drei auf dem alten Code: „the tool is picked up after the hold“, „actual value is null“, „a new touch is never blocked by an old one“). Gerätetest `bar_edit_scroll_then_drag` (Raster mit dem Finger
  scrollen, ein Werkzeug von weit unten in die Leiste ziehen, danach ein zweites im selben Modus, gespeichert). **Rot-Beleg am Gerät:** Lauf 44831845249 auf dem Zweig `claude/etappe-88-oldcode` (alter App-Code 2006b1f mit dem neuen Skript): 31 von 32, allein `bar_edit_scroll_then_drag` rot („while the finger is down (Kopieren) the bar has one place more: expected 6, got 5“); auf 92f4058 (Lauf 44831815180) 32 von 32 grün.
- **Zweite Nachprüfung, MEDIUM an/aus (dritte Korrektur der Regel):** Ein eingeschaltetes Symbol konnte auf etwa 1,1:1 fallen (an `#FAFAFA` auf `#F2F2F2`, aus `#202020`: das Anheben ging auf die dunkle Seite, die Schleife zog „an“ nach Weiß quer durch den Grund; ebenso `#080808` auf `#101010` und `#FFFFFF` auf `#E8E8E8`). **Behebung:** die Regel ist einfacher und hat eine harte Schlussprüfung (Mindestkontrast zuerst und immer, „an“ geht nur auf seiner Seite weiter weg vom Grund, kein Rückzug von „aus“, zuletzt `hard` >= 3:1; `StripIconColors.guaranteed`). **Tests:** `BarIconVisibilityTest.theRuleHoldsOverAGridOfGroundsAndColours` (Grautreppe in 16er-Schritten plus Owner-Farben und bunte Töne, Grund x an x aus, jede Ausgabe >= 3:1, normal und an >= 4,5:1, auseinander oder an bei Weiß/Schwarz erschöpft, Kreis-Symbole >= 3:1) und `theThreeCasesOfTheSecondReviewStayInRange`; beide **rot auf aa88a90** (z. B. „ground fff2f2f2 on fffafafa off ff202020 -> on ffffffff 1.12“, „floor … ground ff101010 on ff000000“), jetzt grün. Die Tests mit den Fällen aus der ersten Nachprüfung bleiben (Seite nur dort geprüft, wo sie den Mindestkontrast erreichen kann; auf einem mittleren Grau gewinnt der Mindestkontrast). **Pixelvergleich** der fünf Owner-Bilder (`owner-*.png`), erzeugt mit der Regel von aa88a90 und mit der neuen: identisch (PIL `ImageChops.difference`, kein Unterschied).
- **Dritte Kurzprüfung, LOW an/aus am Extrem:** Lag „aus“ schon bei Weiß/Schwarz, lief „an“ bis genau dorthin, beide wurden identisch (1,00:1; an `#8AB4F8`, aus `#FFFFFF` auf `#101010`; an `#606060`, aus `#000000` auf `#F2F2F2`). **Behebung:** ist „an“ am Extrem und noch nicht 1,25:1 von „aus“ entfernt (oder noch das schwächere), kommt „aus“ zum Grund hin zurück, höchstens bis 4,5:1 (`StripIconColors.guaranteed`). **Tests:** `aSwitchedOffToolAtTheExtremeDoesNotSwallowTheSwitchedOnOne` (die zwei Beispiele) und der Gittertest verschärft (die Ausnahme „erschöpft“ gilt nur noch bei „an“ am Extrem UND „aus“ bei 4,5:1); **rot auf 6b1049f** („on and off stay apart: … on ffffffff off ffffffff“, Gitter: „ground ff000000 on ff000000 off fff0f0f0“), jetzt grün. Pixelvergleich der Owner-Bilder wieder identisch.
- **Nachprüfung MEDIUM, Fling:** Ein Finger, der ein ausrollendes Raster anhält, nahm nach 180 ms ein Werkzeug auf (der `ScrollView` fing das DOWN, rief `requestDisallowInterceptTouchEvent(true)`, der Behälter sah nichts mehr, die `scrollY`-Prüfung griff nicht). **Behebung:** `ToolGridView.requestDisallowInterceptTouchEvent` beendet bei `true` eine noch nicht ziehende Berührung (`endTouch`); die `scrollY`-Prüfung ist entfallen (jedes Übernehmen durch ein Kind läuft durch diesen Aufruf). **Test:** `BarEditModeTest.aTouchThatStopsAFlingPicksNothingUpAndTheNextDragWorks` (echte MotionEvents; `ScrollView.fling`, in Robolectric endet der Scroller nie, das ist hier der Fall: tippen und halten 400 ms ergibt keine Kopie, die Pille ist nicht gedimmt, danach hängt nichts und ein normales Ziehen speichert); **rot** ohne die Überschreibung („no tool is picked up by a finger that only stops the panel“).
- **LOW 1, zweiter Finger auf einer zweiten Pille:** `ToolGridView` schaltet geteilte Berührungen aus. `aSecondFingerOnAnotherPillDuringTheFirstHundredAndEightyMsDoesNothing`; rot mit eingeschalteter Teilung (Assertion).
- **LOW 2, Wiederholen-Angebot:** endet jetzt auch bei `onTextInput`, Gestenbeginn, gewähltem Vorschlag und Umschalt+Enter (`UndoOffer.onTextChange`). Nachprüfung LOW B: der Hook sitzt an den gemeinsamen Stellen in `LatinIME` (`onTextInput`, `onPrivateTextInput`, `pickSuggestionManually` für Leiste, erweiterte Vorschläge und Chips) und im Listener (`onStartBatchInput`, `onContent`); `UndoOfferHooksTest` (6, je Weg; rot ohne die Hooks: 5 von 6). `UndoOfferTest`, `FixedBarTest.everyWayTextComesIn…`; rot ohne die Hooks („onTextInput“).
- **LOW 3, falscher Grund:** eigener Grund `INCOGNITO_SWITCH` für den Schalter „Immer Inkognito“ (`BarTools.unavailableReason`, `SuggestionStripView.alwaysIncognito`). `FixedBarTest.aSwitchOfTheUserForAlwaysIncognitoSaysSoNotPrivateField`.
- **LOW 4a, an/aus:** Test `BarIconVisibilityTest.aSwitchedOnToolStaysApartFromASwitchedOffOneAfterTheLift` zeigte bei einem Design mit dunklem Symbolgrau (an `#707070`, aus `#606060` über `#202020`) nach dem Anheben fast gleiche Farben (1,10:1); die Regel hält jetzt 1,25:1 zwischen beiden (`StripIconColors.guaranteed`);
  rot ohne den Abschnitt. Nachprüfung LOW A: die Richtung wurde aus den angehobenen statt den Originalfarben bestimmt (Grund `#F2F2F2`, an `#989898`, aus `#A0A0A0` gab an `#838383`, aus `#6D6D6D`: an schwächer); jetzt aus den Originalen und mit der Bedingung „an nicht schwächer als aus“; `theSwitchedOnToolIsNeverTheWeakerOneAndKeepsItsSide` (vier Fälle inkl. `#777777`/`#7A7A7A`/`#808080`), rot auf dem alten Code mit genau diesen Zahlen. Die Farben des Owners (`AllColors`) kennen keinen Unterschied. **LOW 4b:** das Hintergrundbild des Designs wird von der Kontrastregel nicht berücksichtigt (nicht gebaut, P483).

### Zusätze nach der Rückmeldung des Leads

- **Owner-Bilder:** `BarIconVisibilityTest.theOwnerLikeBarsAreWrittenAsPicturesToLookAt` schreibt die Leiste in der Palette des Owners nach `app/build/owner-bars/` (1200 × 260 px, nicht versioniert; fünf, sechs, acht Werkzeuge, nicht verfügbar mit Schloss). Gesehen: alle Symbole in Mint gut lesbar und gleichmäßig verteilt,
  das Mikrofon weiß auf Rosa; die Scheibe der linken Taste (Dunkelrot auf fast Schwarz) ist wie in seinem Design nur schwach zu sehen. Nicht verfügbare Werkzeuge: grünliches Grau, deutlich blasser als Mint, Form gut erkennbar, mit Schloss; nicht wie ein Loch. Schwächen: Das Schloss deckt einen Teil des Symbols (rechte Zacke des Funkens,
  unteres Eck der „1“); im Kreis ist das Mikrofon blassrosa auf Rosa mit Schloss (gerade noch lesbar, 3:1). Erste Fassung: Das weiße Mikrofon auf Rosa war wegen der Regel (4,5:1; Weiß hat 4,35:1) schwarz geworden, ein Eingriff in sein Design; jetzt gilt für Symbole im Akzentkreis 3:1 und die Anhebung folgt der Richtung des Designs.
- **Schmale Bildschirme:** `FixedBarTest.upToEightToolsFitOnNarrowScreensIn…` (360 dp und 320 dp, 0 bis 8 Werkzeuge, mit und ohne Mikrofonkreis, beide Stile): jede Zelle liegt im Bild, keine überlappt, die sichtbaren Flächen haben 3 dp Abstand zum Rand und 4 dp zueinander.
- **Pille „Diktieren (auf dem Gerät)“ (ersetzt in 88c, siehe oben: eigene `fitText` mit zwei Zeilen):** Die Pillen verkleinern lange Namen bis 11 dp statt sie abzuschneiden (`TextViewCompat` Auto-Größe, einzeilig); kurze Namen bleiben bei 16 dp.

## Etappe 87b — Trackpad-Diagnose

**Auslöser (Owner, 2026-11-20, Build 41 auf dem Telefon):** Der Cursor-Trackpad (Etappe 87) „funktioniert weder auf der Leertaste noch auf der Löschtaste“, „etwas fühlt sich glatter an“. Im Emulator mit den Standardeinstellungen funktioniert er. Vom Telefon sieht der Lead nichts; diese Etappe lässt die Tastatur sagen, was sie entschieden hat, und ändert **kein Verhalten** (weder `PointerTracker` noch `InputLogic` noch `RichInputConnection`). Etappe 87c fand die wahrscheinliche Ursache in seiner Belegung (← und → „Cursor bewegen“, ↑ und ↓ mit anderen Aktionen: nach der Regel von Stufe 87 kein Trackpad) und ersetzte die Regel; **87b ist auf die Regel von 87c umgestellt** (Zweig von 87c eingemischt, `spaceReason` ist die einzige Stelle der Regel). Ob das Trackpad jetzt am Telefon wirkt, ist damit nicht bewiesen; die Karte zeigt es.

- **B1 Zähler (nur Zahlen, Enum-Namen und Flags, im Speicher, ab Prozessstart, nichts gespeichert oder protokolliert):** `CursorTrackCounters` (Prozess-Singleton `shared`, Muster `InlineAutofillCounters`) je Taste (Leertaste, Löschtaste): Berührungen, die `onCursorTrack` erreichten; Entscheidungen: Trackpad übernommen (ACTIVE); bei der Leertaste Aktion statt Trackpad (der Start lag in einer Richtung mit eigener Aktion: Entscheidung, kein Fehler; Richtung und Aktion als Enum-Namen, auch „nichts“ im einzeiligen Feld); aus mit Grund (Schalter aus, Eingabe gesperrt durch ein Panel, keine Richtung auf „Cursor bewegen“); abgewiesen mit Grund (ein anderer Finger führt den Cursor, ein anderer Finger führt eine Aktion der Leertaste aus); nie übernommen (Finger vor der Wischstrecke gehoben); für übernommene Spuren waagerechte Schritte, gesendete senkrechte Pfeile, unterdrückte Pfeile (Feld nicht mehrzeilig, gezählt je 26 dp senkrechtem Weg), Rasten, ob eine Markierung zusammengezogen wurde (nur ein Zähler und ein Flag, nie die Markierung); die Feldart der letzten übernommenen Spur nur als zwei Flags (Textklasse, Mehrzeilig-Flag), nie das Paket der App; für das Löschwischen: gestartete Wische, beim Loslassen markierte Zeichen (eine Zahl), Loslassen mit Löschen.
- **B2 Karte „Cursor-Trackpad“** auf der Diagnose-Seite (`Diagnose.trackpad`, `Part.TRACKPAD`, vor „Autofill-Vorschläge“, nach „Tippen“; kopierbar mit dem Knopf „Kopieren“ wie alle Karten): die Einstellung in Worten (Schalter, ← und → und ↑ und ↓ mit ihren Aktionen; für die Leertaste, was jede Startrichtung tut, z. B. „Trackpad aktiv – Start nach ← oder → bewegt den Cursor frei; Start nach ↑ löst „Rückgängig“ aus, nach ↓ „Wiederholen““; für die Löschtaste „Trackpad aktiv“ oder „nicht aktiv, weil …“; Löschen durch Wischen an/aus), die Zähler und der letzte Wisch in Klartext, z. B. „Trackpad, 14 Schritte, senkrecht nicht möglich, weil das Feld einzeilig gemeldet ist“ oder „Start nach ↑: Aktion „Rückgängig“ (SWIPE_UP = UNDO), kein Trackpad – so ist es eingestellt“ (eine Entscheidung, nicht „nicht gestartet“). Die Karte liest beim Öffnen der Seite (nicht live; Tastatur und Einstellungen teilen den Prozess).
- **B3 Statuszeile** unter dem Schalter „Cursor als Trackpad“ (Gesten & Gefühl → Treffen & Wischen): genau eine Aussage je Taste, neben dem Erklärtext des Schalters von 87c: „Leertaste: aktiv – Start nach ← oder → bewegt den Cursor frei; Start nach ↑ löst „Rückgängig“ aus, nach ↓ „Wiederholen““ (Belegung des Owners), „Leertaste: aktiv – jeder Wisch bewegt den Cursor frei (↑ oder ↓ nur in mehrzeiligen Feldern)“ (alle vier frei; Richtungen ↑/↓, die frei sind, bekommen den Zusatz „(↑ oder ↓ nur in mehrzeiligen Feldern)“, weil „nichts“ auf ↑/↓ im einzeiligen Feld den Wisch schluckt), „Leertaste: nicht aktiv – keine Richtung steht auf „Cursor bewegen“; lege unter „Leertaste“ eine Richtung (zum Beispiel links) darauf“ (diese Zeile trägt den Hinweis; `agent_gestures_trackpad_summary_none` von 87c entfiel, der Erklärtext des Schalters ist in allen Fällen derselbe; kein Test prüfte den alten Text, der Fall wird jetzt in `CursorTrackDiagTest.noDirectionOnTheCursor…` an der neuen Stelle geprüft), bei ausgeschaltetem Schalter für beide Tasten eine einzige Aussage „Aus: Leertaste und Löschtaste arbeiten wie bisher (ohne Trackpad).“; „Löschtaste: aktiv“ oder „nicht aktiv – „Löschen durch Wischen“ ist aus“. Berechnet aus den Einstellungen mit `CursorTrackpad.spaceReason`, derselben Funktion wie der Listener (`spaceBlocker` von 87b entfiel; keine zweite Kopie der Regel). Was nur beim Tippen bekannt ist (Panel, zweiter Finger, Feldart), steht nicht in der Zeile, sondern in der Karte. Richtungen mit „nichts“ zählen als frei, wie in `decideStart`; im einzeiligen Feld tut ↑/↓ mit „nichts“ nichts (das zeigt der letzte Wisch der Karte).
- **Haken:** nur in `KeyboardActionListenerImpl` (`decideTrackMode`, Beginn und Ende einer Berührung, Anspruch auf die Spur, Abweisung, die Entscheidung „Aktion“ im LEGACY-Zweig, `collapseSelection`, die Läufe in `feedTrack`, `pumpArrows`, `onUpWithDeletePointerActive` in zwei Funktionen zerlegt, damit das Ergebnis des Löschens zählbar ist) und `CursorTrackpad` (Feldart-Hilfen); das Verhalten von 87c bleibt unverändert, die Zähler lesen nur mit. Kosten ohne Berührung von Leertaste oder Löschtaste: keine.
- **Prüferbefunde (Etappe 87b, kein Verhaltensfehler der Tastatur; alles Zählcode und Texte) und Behebung:**
  - **M-1** Statuszeile und Karte versprachen in einzeiligen Feldern zu viel (↑/↓ mit „nichts“ gelten als frei, schlucken dort aber den Wisch): Richtungen ↑/↓ unter den freien bekommen den Zusatz „(↑ oder ↓ nur in mehrzeiligen Feldern)“, „jeder Wisch bewegt den Cursor frei“ den gleichen Zusatz „(↑ oder ↓ nur in mehrzeiligen Feldern)“. Test für die Belegung ← Cursor, → Rückgängig, ↑/↓ nichts und für „alle vier“.
  - **L-1** „senkrecht unterdrückt“ ist eine Schätzung: Text „etwa N Pfeile senkrecht unterdrückt“; beim Neustart der Spur in `feedTrack` setzt jetzt auch `suppressedLines` zurück (wie `originY`).
  - **L-2** „Berührungen seit dem Start“ zählte nur bewegte Finger: Zeilen heißen „Wische seit dem Start der Tastatur“.
  - **L-3** Datenschutz, nach der Nachprüfung als eine vollständige Regel: In einem geschützten Feld (Passwort, Inkognito oder Feld ohne Lernen, gesperrtes Gerät; `isProtectedField`) erfasst die Diagnose nur die Entscheidung (Trackpad / Aktion / aus / abgewiesen) und dass ein Wisch stattfand, **keinen Bewegungswert**: keine Schritte (ein Schritt ist eine Zeichengrenze, beim Löschwisch die Zahl der markierten Zeichen), keine Pfeile, keine Rasten, keine Markierungslänge, kein „Markierung zusammengezogen“, auch nicht in Summen. Die Regel steht an einer Stelle: alle Bewegungswerte liegen in `CursorTrackCounters.Movement` und werden nur über `move` geschrieben, das bei `protectedSwipe` (gesetzt beim Anspruch, `onClaimed(…, protectedField)`) nichts aufzeichnet; der Listener liest die Markierungslänge dann gar nicht (`isProtectedSwipe`). Karte: „Trackpad – Bewegung nicht erfasst (geschütztes Feld)“ und „1; zuletzt nicht erfasst (geschütztes Feld)“. Die Sperrabfrage ist die Live-Abfrage des Projekts (`LockState.isLocked`, gemeinsam, 1 s / 5 s zwischengespeichert; nicht der Settings-Wert), nicht mehr `KeyguardManager` je Anspruch. Die Paketnamen-Assertion war unter Robolectric trivial (verglich mit null): der Test setzt über `ShadowInputMethodService.currentPackageName` einen echten Paketnamen und prüft vorher, dass das Feld ihn trägt.
  - **L-4** `deleteClaimed` (nur Zählcode): `onCursorTrackEnd(-1)` setzt es zurück (die Markierung eines neuen Felds wird nicht als Länge des alten Wischs gezählt); das Ende eines abgewiesenen zweiten Lösch-Fingers lässt es stehen (nur das Ende des beanspruchenden Fingers setzt zurück). Je ein Test.
  - **L-5** Texte: bei ausgeschaltetem Schalter eine Aussage für beide Tasten („Aus: Leertaste und Löschtaste arbeiten wie bisher (ohne Trackpad).“, auf der Seite einmal); die Zeile „zuletzt Aktion statt Trackpad“ zeigt „↑ Rückgängig (SWIPE_UP = UNDO)“; „noch keine“/„noch keins“ passend, „einmal“ statt „1 mal“.
  - **Rotbeweis (Nachprüfung):** `move` ohne die Prüfung von `protectedSwipe`: `aProtectedSwipeRecordsNoMovementValueAtAll`, `theCardSaysMovementWasNotRecordedInAProtectedField` und `cursor87bAProtectedFieldRecordsNoSelectionLengthAndNoDetents` rot; die Sperrabfrage aus `isProtectedField` entfernt: derselbe InputLogic-Test rot im Fall „locked“; jeweils zurückgenommen und grün. Der Zählertest vergleicht jedes Feld von `Movement` und lässt jede neue Zahl in `PerKey` außerhalb einer Liste von Entscheidungszählern scheitern.
  - **Rotbeweis (erste Fassung):** `isProtectedField` auf `false` gesetzt: `cursor87bAProtectedFieldRecordsNoSelectionLengthAndNoDetents` rot; das Zurücksetzen in `onCursorTrackEnd(-1)` entfernt: `cursor87bAFieldChangeLeavesNoClaimForTheNextFieldsSelection` rot; der Zusatz für ↑/↓ entfernt: `nothingOnUpAndDownIsOnlyFreeInMultiLineFields` und `oneActionDirectionNamesOnlyThatOne` rot; die Bedingung „nur der beanspruchende Finger“ entfernt: `cursor87bARefusedSecondDeleteFingerThatLiftsFirstDoesNotLoseTheFirstLift` rot; jeweils zurückgenommen und grün. Geänderte Erwartungen nur in 87b-eigenen Tests, soweit sich Texte änderten.
- **Tests (Robolectric):** `CursorTrackDiagTest` 16 (Statuszeile für die Belegung des Owners, für nur eine Aktionsrichtung, für alle vier Richtungen frei, für keine Richtung auf „Cursor bewegen“, Schalter aus, Löschwischen aus; die Zeile folgt `spaceReason` für jede Aktion; Karte vor jeder Berührung, letzter Wisch in Klartext, jeder Aus-Grund, Aktion statt Trackpad und beide Abweisungsgründe); in `InputLogicTest` `cursor87b…` 11 (übernommene Spur mit Schritten und Feldflags, jeder Aus-Grund einzeln gezählt und dargestellt, Start in Aktionsrichtung ist Entscheidung und kein Fehler, zusammengezogene Markierung als Flag, zweiter Finger bei laufender Aktion, abgewiesen und zu früh gehoben, einzeiliges Feld zählt unterdrückte Pfeile und sendet keinen, Löschwisch mit Loslassen, Karte nach einem Wisch über ein Feld mit einer Markierungszeichenfolge enthält diese und den Paketnamen nicht). Rotbeweis: der Zählaufruf für „nie übernommen“ in `countNeverClaimed` abgeschaltet, `cursor87bARefusedFingerAndAFingerLiftedTooEarlyAreCounted` schlug fehl, nach dem Zurücknehmen grün (vor der Umstellung auf 87c; der Test blieb unverändert). Rotbeweis nach der Umstellung: der Zählaufruf `onAction` im LEGACY-Zweig abgeschaltet, `cursor87bAStartInAnActionDirectionIsADecisionNotAFailure` und `cursor87bASecondFingerWhileAnotherRunsAnActionIsRefusedForThatReason` schlugen fehl, nach dem Zurücknehmen grün. Erwartungen, die wegen der neuen Regel anders sein mussten: die 87b-Tests für „Belegung passt nicht“ und „Markierung vorhanden“ (die Gründe gibt es nicht mehr: ein Start in Aktionsrichtung ist eine Entscheidung, die Markierung wird zusammengezogen); sonst keine Assertion geändert oder entfernt. Erster GitHub-Lauf: `DiagnoseScreenTest.copyPutsExactlyTheShownValuesOnTheClipboard` schlug fehl, weil die Zeilenbeschriftungen der Karte „: “ enthielten (der Test teilt die kopierten Zeilen am ersten „: “); die Beschriftungen haben jetzt „ – “ statt „: “, die Erwartung des Tests blieb unverändert. Beschriftungen der Diagnose-Karten dürfen kein „: “ enthalten. Lint meldete `MissingTranslation` für die neue Texte-Datei (nur Englisch und Deutsch); sie trägt wie die anderen Agent-Dateien `tools:ignore="MissingTranslation"`. `RgbOwnPatternTest.ownPatternsStayWithinTheBudget` (bekannt flackernd) schlug im Agent-Job auf.

Nicht geprüft: das Verhalten am Telefon des Owners. Der Befund steht erst fest, wenn er einen Screenshot der Karte nach einem Wisch auf Leertaste und Löschtaste schickt.
## Etappe 87c — Trackpad startet seitlich, auch wenn ↑/↓ belegt sind (2026-11-20)

**Auf dem Gerät nichts geprüft.** Nachweis: Robolectric mit echtem `PointerTracker` und echtem Listener (`TouchRig` mit Zeitschaltuhren in virtueller Zeit), reine Funktionen.

- **Fund des Owners (Build 41):** Das Trackpad der Etappe 87 startete bei ihm nie. Seine Belegung: ← und → „Cursor bewegen“, ↑ und ↓ mit anderen Aktionen. `CursorTrackpad.appliesToSpace` verlangte ↑/↓ frei (nichts oder „Cursor bewegen“) und war darum falsch. **Warum kein Test es sah:** Alle Tests der Etappe 87 benutzten die Vorgabe (↑/↓ nichts) oder „Cursor bewegen“ für ↑/↓; eine Belegung mit Aktionen auf ↑/↓ kam in keinem vor. Sein Wunsch: ←→ lässt den Cursor in alle Richtungen zu, weil es den Cursor an sich aktiviert; später verallgemeinert: „Der Cursor soll nicht auf Gesten gelegt werden, wenn er freie Beweglichkeit fordert“ — egal wo und wie gebunden, soll er sofort frei beweglich sein.
- **Regel (Entscheidung):** `CursorTrackpad.spaceReason(Belegung, Schalter)` (reine Funktion mit `SpaceReason`, für die Diagnose von 87b): `QUALIFIES_ALL_AXES` (jede Richtung „Cursor bewegen“ oder nichts, mindestens eine „Cursor bewegen“: der Anspruch auf jeder Achse bei 10 dp, wie in Etappe 87), `QUALIFIES_START_DECIDES` (mindestens eine Richtung „Cursor bewegen“, eine andere mit Aktion: **die Startrichtung entscheidet**), `NOT_SETTING_OFF`, `NOT_NO_CURSOR_DIRECTION` (keine Richtung „Cursor bewegen“: alles wie früher; die Einstellungszeile sagt es und was zu tun ist). `decideStart(Belegung, dx, dy, mehrzeilig)` in dp seit dem Aufsetzen: unter 10 dp auf beiden Achsen `UNDECIDED` (ein Tipp bleibt ein Tipp, auch mit 9/9 dp Zittern); bei der ersten Meldung mit 10 dp auf einer Achse wird mit dem Vergleich des alten Wischens (`PointerTracker.onKeySwipe`) entschieden: senkrecht, wenn |dy| ≥ 10 dp und |dx| < |dy|, sonst seitlich (Gleichstand seitlich), dann das Vorzeichen: links, rechts, oben oder unten. Es gibt **keine Wartezone** (eine erste Fassung hatte Verhältnis 1,5 : 1 und bis 16 dp Wartezeit für Diagonalen; der Prüfer fand dort M-1, siehe unten). Die Belegung der Startrichtung: „Cursor bewegen“ = Trackpad (alle vier Richtungen für den Rest der Berührung, senkrecht nur in mehrzeiligen Feldern); eine Aktion = `TRACK_OFF` für den Rest der Berührung (alter Code, Aktion wie vor Etappe 87); nichts = Trackpad (eine andere Richtung ist der Cursor, hier geschähe sonst nichts), **außer** ein Start nach oben/unten in einem nicht mehrzeiligen Feld, dort soll nichts geschehen (alter Wisch, verschluckt). Wer die Spur hat, bekommt nie `TRACK_OFF`; `OFF` ist nur vor dem Anspruch möglich.
- **Beispiele (Tests):** (←,→ Cursor; ↑ Rückgängig, ↓ Wiederholen): Start seitlich: freier Cursor, danach hoch bewegt eine Zeile, kein Rückgängig; Start hoch: Rückgängig. (← Cursor, → Wiederholen): Start links: freier Cursor, auch danach nach rechts; Start rechts: Wiederholen mit den Rastpunkten wie vorher (Fixture). (↑,↓ Cursor; ←,→ Sprache): Start senkrecht: Cursor in mehrzeiligen Feldern; Start seitlich: Sprachwechsel (Fixture). Keine Richtung Cursor: Trackpad aus, alles wie früher (Fixture). Gemischt: ↑ Rückgängig, ↓ nichts: ↓-Start im mehrzeiligen Feld ist das Trackpad, im einzeiligen nichts.
- **Markierung (Entscheidung):** Bisher war das Trackpad mit Markierung aus (alter Wisch: `Start + Schritte`, Markierung weg). Das trifft den Owner oft („Halten = Alles auswählen“, Auswahl-Chips). Jetzt kein Grund mehr: Beginnt der Wisch nach links oder oben, wird die Markierung auf ihren **Anfang** zusammengezogen, nach rechts oder unten auf ihr **Ende** (wie Pfeiltasten in Texteditoren; in Rechts-nach-links-Sprachen nach der Textrichtung vertauscht), danach bewegt sich der Cursor frei von dort. Nichts wird getippt, gelöscht oder ersetzt (Tests: Text bleibt gleich). Verglichen mit dem alten Wisch: links dasselbe erste Ergebnis (Anfang − Schritte), rechts besser (Ende + Schritte statt Anfang + Schritte). Das Löschwischen bleibt unverändert (wählt rückwärts aus, löscht beim Heben); Halten auf der Leertaste feuert, solange der Finger ruht (Test: Halten = Alles auswählen, danach ein Wisch nach rechts zieht die Markierung zusammen).
- **PENDING → OFF gegen den alten Code:** `PointerTracker.onKeySwipe` rechnet nach dem Haken immer aus `mStartX`/`mStartY`; vorher laufen nur die Schnelltipp-Sperre und `SpaceDetents.cancelsHold`, beide unabhängig vom Haken. Bei `OFF` mitten in der Berührung laufen die Einmal-Aktionen von ↑/↓ also bei der ersten Meldung nach der Entscheidung, die seitlichen Einmal-Aktionen mit Rastpunkten zählen den Abstand ab Aufsetzpunkt (der Start seitlich wird bei 10 dp entschieden, lange vor dem ersten Rastpunkt bei 0,8 Tastenbreiten), fortlaufende (Sprachwechsel, Touchpad-Modus) bekommen die Schritte ab Aufsetzpunkt (`mStartY`/`mStartX` rücken nur bei `true` vor). **Beleg (Fixture, vor der Änderung auf dem Stand 31d0787 aufgenommen):** Aufruffolge des echten Listeners (`onSpaceSwipe`, `onSpaceSwipeDistance`, `onCodeInput`, `toggleLayout`, `onEndSpaceSwipe`) bei ↑ Rückgängig/↓ Wiederholen (Start hoch und runter), ↑ Sprache wechseln (fortlaufend), ↑ Touchpad-Modus mit ↓ Ziffernblock, ← Sprache wechseln (links bleibt der alte Wisch), Start hoch und danach zur Seite, → Wiederholen mit ← Cursor (Rastpunkt-Wisch), ←→ Sprache mit ↑↓ Cursor, keine Richtung Cursor, dazu Tipp mit Zitterweg, Halten = Alles auswählen und Doppel-Leerzeichen-Punkt, **Ruhe bei 9 dp seitlich / 12 dp hoch über die Haltezeit** (Rückgängig läuft, kein „Alles auswählen“) und **Loslassen bei 12/9 und 9/12 dp** (Wisch, kein Leerzeichen): `bindings87c*` (12 Tests), grün auf dem unveränderten 31d0787 (eigene Kopie, nur die Testdatei neu) und auf dem neuen Code unverändert. Nur die ersten drei Meldungen der Sprach-Fälle sind verglichen (die Folge danach hängt von der Zahl der aktivierten Sprachen aus früheren Tests ab). Da die Entscheidung beim ersten Bericht ab 10 dp mit dem Vergleich des alten Codes fällt, gibt es **keine Ausnahme mehr**: Die Berührung ist nie länger `PENDING` als im alten Code ein Tipp oder Halten (die benannte Ausnahme „Einmal-Aktion bis 16 dp später“ der ersten Fassung entfällt).
- **Einstellungstext:** Unter dem Schalter „Cursor als Trackpad“ steht die Regel in einem Satz („Beginnt ein Wisch auf der Leertaste in einer Richtung, die auf „Cursor bewegen“ liegt, bewegt sich der Cursor frei in alle Richtungen; beginnt er in einer Richtung mit anderer Aktion, läuft diese“); ist keine Richtung auf „Cursor bewegen“ gestellt, steht dort stattdessen, dass alles wie bisher bleibt und was zu tun ist. Der Text kommt aus `CursorTrackpad.spaceReason`; die Diagnose-Karte von 87b kann dieselbe Funktion benutzen.
- **Prüferbefunde (Review von 87c) und was geändert wurde:**
  - **M-1 (mittel) Wartezone der Diagonale:** Solange `decideStart` bei 10 bis 16 dp und Verhältnis unter 1,5 `UNDECIDED` lieferte, kehrte `onKeySwipe` früh zurück. Ein ruhender Finger bei 9 dp seitlich / 12 dp hoch (↑ = Rückgängig) ließ „Alles auswählen“ feuern (der nächste Buchstabe ersetzt dann den Text), und Loslassen dort schrieb ein Leerzeichen (auch als halber Doppeltipp), wo der alte Wisch schon begonnen hatte. **Behoben** wie vom Lead vorgegeben, nach dem Code gelesen (`PointerTracker.onKeySwipe`, senkrecht: `stepsY != 0 && abs(dX) < abs(dY)`, seitlich: `stepsX != 0`): Entscheidung bei der ersten Meldung ab 10 dp mit demselben Vergleich, Wartezone, `DOMINANCE` und `DECIDE_CAP_DP` entfernt; `PointerTracker` bleibt unverändert (0 Zeilen). Der Unterschied 10 dp gegen `dpToPx(10)` (Rundung auf Pixel, `Resources.getSystem()` gegen die Dichte des Dienstes) ist wie in Etappe 87 nicht eigens geprüft.
  - **L-1 (niedrig) zweiter Finger:** `LEGACY` gab `OFF` zurück, bevor der Besitzer geprüft wurde: Ein zweiter Finger, der vor dem Anspruch des ersten schon wartete, konnte eine Aktion (zum Beispiel Rückgängig) auslösen. Jetzt kommt der Besitz-Check vor `OFF`: der zweite Finger ist `REFUSED` (wie in 87).
  - **L-2 (niedrig) `onCursorTrackEnd(-1)`:** setzte auch `OFF`-Finger auf `UNDECIDED` zurück; ein als Aktion begonnener Wisch konnte im neuen Feld zum Trackpad werden. Jetzt bleiben `OFF`-Finger `OFF` (ACTIVE bleibt wie vorher ohne Spur, alle anderen werden zurückgesetzt).
  - **L-3 (niedrig) Zusammenziehen:** `collapseSelection` rief `setSelection` ohne `setExpectCursorMove()` und ohne `checkpointFieldCorrectionsBeforeOwnCursorMove` auf; jetzt wie `applyHorizontalMove` (erwartete Bewegung, `finishInput`, Checkpoint, `setSelection`).
  - **Nachprüfung N-1 (niedrig) Rundungsrand px/dp:** Der alte Wisch beginnt bei `PointerTracker.sPointerStep` = `10.dpToPx(Resources.getSystem())`, und `dpToPx` schneidet mit `toInt()` ab: floor(10 · Dichte) px, bei 2,625 also 26 px, bei 2,75 27 px, bei 3,0 30 px. `decideStart` rechnete in dp und entschied erst ab ceil(10 · Dichte) px (27 px bei 2,625): in dem einen px dazwischen wischte der alte Code schon, der neue wartete (Halten konnte feuern, Loslassen tippte ein Leerzeichen, die Richtung konnte zwischen zwei Meldungen kippen, zum Beispiel 26/10 px = alt seitlich, danach 27/28 px = senkrecht). **Behoben (zuerst mit einer Formel `CursorTrackpad.pointerStepPx`, siehe N-2, danach mit dem Wert des Trackers):** Der Listener vergleicht die rohen px mit dem Schritt des alten Wischens; `claims`, `startDirection` und `decideStart` haben dafür den Parameter `claim` (Standard `CLAIM_DP` in dp), `collapseSelection` ebenso. Das gilt auch für den Anspruch bei `QUALIFIES_ALL_AXES`, bei REFUSED-Fingern und beim Löschwischen (dort rechnet der alte Code mit demselben Schritt). Die Spur selbst rechnet weiter in dp. **Tests:** Gitter-Vergleich gegen die alte Regel in px bei 1,0, 2,625, 2,75 und 3,0 (jeder Punkt von −3·Schritt bis +3·Schritt, dazu die Abläufe Ruhe knapp im senkrechten Bereich, Loslassen nach der ersten Meldung, 26/10 gegen 27/28), `cursor87cTheListenersStepIsTheTrackersStepAtEveryDensity` (in der ersten Fassung: Wert des Trackers = `pointerStepPx`, und 10, 10, 26, 27, 30 bei 160, 168, 420, 440, 480 dpi; angepasst durch N-2), und drei Abläufe am echten Tracker bei Dichte 1,05 (floor(10,5) = 10 px bleibt der Schritt des Trackers, 10 dp wären 10,5 px: derselbe Rand wie bei 2,625; `sPointerStep` ist `static final` und wird nur einmal beim Laden der Klasse gesetzt, darum ist 2,625 am echten Tracker nicht herzustellen).
  - **Dritte Nachprüfung N-2 (niedrig) zwei Rechenstellen für den Schritt:** `PointerTracker.sPointerStep` ist `static final` und wird einmal beim Laden der Klasse berechnet, `pointerStepPx(Resources.getSystem())` wurde bei jeder Meldung neu berechnet. Ändert der Owner die Anzeigegröße, während der Tastaturprozess lebt, laufen beide auseinander (zum Beispiel 26 gegen 30 px): wieder ein Band, in dem der alte Wisch schon begonnen hätte und der Listener noch wartet (Halten feuert, Leerzeichen beim Loslassen). **Behoben:** Der Listener liest den Schritt nur noch vom Tracker, über `PointerTracker.getPointerStep()`. **Änderung in `PointerTracker.java`: genau 1 Zeile** (`static int getPointerStep() { return sPointerStep; }` mit Kommentar am Zeilenende, nach der Zeile von `sPointerStep`, kein Verhalten geändert). `CursorTrackpad.pointerStepPx` ist entfernt (kein Produktaufrufer, zweite Rechenstelle). **Tests angepasst, keine Assertion ersatzlos gestrichen:** Der Test der Gleichheit per Reflexion/Formel ist `cursor87cTheTrackersStepComesFromTheTrackerAndDoesNotFollowALaterDensityChange`: Er zeigt mit `10.dpToPx(Resources.getSystem())` (der Formel der ersten Fassung) 10, 10, 26, 27, 30 bei 160, 168, 420, 440, 480 dpi und dass der Getter den Wert des Trackers liefert (der bleibt bei Dichteänderung nach dem Laden stehen); die drei Abläufe am echten Tracker laufen jetzt bei den Dichten 1,0, 1,05, 2,625 und 3,0, die NACH dem Laden der Klasse eingestellt werden (Ruhe bei 5/10 px, Loslassen bei 10/5 px, Richtung kippt nicht bei 10/4 gegen 11/12 px): Der Listener muss bei 10 px, dem Schritt des Trackers, entscheiden, nicht bei floor(10 · neue Dichte). Die Gitter-Tests im Reason-Test (px-Schwelle bei 1,0, 2,625, 2,75, 3,0) bleiben. Der Fixture-Test `bindings87cAfterADensityChange…` läuft grün auf dem unveränderten 31d0787. **Rot belegt:** Mit der Formel statt des Getters (so wie vorher) sind `bindings87cAfterADensityChangeRestingAtTheStep…` und `cursor87cAfterADensityChangeASidewaysStart…` rot (bei 2,625 und 3,0, dort wartet der Listener bis 26 bzw. 30 px); der Test „Richtung kippt nicht“ bleibt dabei grün (er bleibt unter 26 px, schützt aber weiter vor dem Kippen innerhalb des Schritts).
  - **Nachprüfung L-1 Rest (niedrig), umgekehrte Reihenfolge:** Finger B entschied sich zuerst für eine alte Aktion (`OFF`, kein `trackOwner`), danach nahm Finger A das Trackpad; eine fortlaufende Aktion von B (Sprachwechsel) lief neben dem Cursor von A weiter. **Behoben im Listener** (PointerTracker unverändert): `TrackState.runsAction` ist wahr, wenn die Startrichtung eine alte Aktion entschieden hat (`LEGACY`) und diese Richtung nicht „nichts“ ist (ein verschluckter Wisch zählt nicht); es gilt, solange der Finger unten ist und `OFF` bleibt, und endet mit `onCursorTrackEnd(Finger)` (Heben, Abbruch, Verlassen der Warteschlange) oder bei `onCursorTrackEnd(-1)` (neues Feld; der Finger bleibt `OFF`, sperrt aber niemanden mehr, damit eine Sperre, deren Ende nie kam, nicht bleibt). Beansprucht ein anderer Finger auf der Leertaste das Trackpad (Start in „Cursor bewegen“ oder „nichts“, Anspruch im Modus alle Achsen) und läuft so eine Aktion, ist er `REFUSED` (`TRACK_REFUSED_DRAG`) für den Rest seiner Berührung. Andere `OFF`-Zustände (Schalter aus, Eingabe gesperrt) setzen `runsAction` nie. Zwei alte Aktionen nebeneinander bleiben möglich wie vor 87c; das Löschwischen ist unberührt. **Nebenwirkung, benannt:** Solange B eine Aktion fährt, kann A auf der Leertaste kein Trackpad starten (das ist die Forderung).
  - **Test am echten Einstieg:** Die Tests zur Markierung und zum senkrechten Start mit „nichts“ im einzeiligen Feld riefen `onCursorTrack` direkt auf; je ein Test über den echten `PointerTracker` (`TouchRig`) ist ergänzt, die direkten bleiben.
- **Neue und geänderte Tests:** `InputLogicTest` `cursor87c*` (26: die 13 aus der ersten Fassung, dazu Diagonale mit Ruhe und Loslassen am echten Einstieg, zweiter Finger, `onCursorTrackEnd(-1)` direkt und am echten Tracker, Zusammenziehen als eigene Cursorbewegung, Markierung links/rechts und senkrecht mit „nichts“ am echten Tracker) und `bindings87c*` (13, Fixture; die neue bei Dichte 1,05 läuft grün auf dem unveränderten 31d0787), `CursorTrackpadReasonTest` (6: der Wartezonentest ist durch zwei Tests ersetzt, einen mit den Beispielen und einen, der jeden Punkt eines Gitters von −30 bis 30 dp gegen eine Kopie der alten Regel vergleicht; dazu das Gitter in px bei vier Dichten). Neu in der Nachprüfung (N-1, L-1 Rest): `cursor87cTheListenersStepIsTheTrackersStepAtEveryDensity`, drei Abläufe bei Dichte 1,05 am echten Tracker (Ruhe, Loslassen, Richtung kippt nicht), die Sperre durch einen Finger mit alter Aktion mit Heben, mit Abbruch und mit einem verschluckten Wisch, der nicht sperrt). **Eine bestehende Erwartung, die die Änderung zu Recht trifft:** `cursor87WithASelectionTheOldBehaviorStays` (mit Markierung läuft der alte Wisch) heißt jetzt `cursor87WithASelectionTheTrackpadCollapsesItAndMovesOn`; `cursor87ASwipeBoundToAnotherActionKeepsItsAction` (↑ = Rückgängig: seitlicher Wisch `TRACK_OFF`) erwartet für den seitlichen Wisch `TRACK_ACTIVE`, für den senkrechten Start `TRACK_OFF`. Alle anderen Tests der Etappe 87 unverändert grün.
- **Rot belegt (Prüferbefunde):** Auf dem Stand eedaaa6 (Hauptcode, neue Tests) sind rot: die beiden Fixture-Tests der Diagonalzone und der neue Test dazu (M-1), der Test des zweiten Fingers (L-1), beide `onCursorTrackEnd(-1)`-Tests (L-2), der Test des Zusammenziehens (L-3), im Reason-Test die beiden neuen Tests. Einzelne Mutationen auf dem neuen Code: Besitz-Check nach `OFF` → nur der Zweite-Finger-Test rot; `OFF`-Finger bei `-1` zurücksetzen → beide `-1`-Tests rot; ohne `setExpectCursorMove` und Checkpoint → nur der Test der Eigenbewegung rot.
- **Rot belegt (Nachprüfung):** N-1: Wird im Listener wieder in dp verglichen (10 dp als px), sind die drei Dichte-Tests am echten Tracker rot; verschiebt man die Schwelle von `decideStart` um 1 px, sind zusätzlich die drei Gitter-Tests rot (die beiden dp-Gitter und das px-Gitter) und die drei Dichte-Tests. L-1: Ohne die Sperre ist nur `cursor87cAFingerThatRunsAnOldActionKeepsAnotherFingerFromTakingTheTrackpad` rot. Mutationen zurückgenommen.
- **Rot belegt (erste Fassung):** Ohne die Zusammenziehung der Markierung 3 Tests rot (Halten/Alles auswählen, Start unten/oben, Start rechts); mit „nichts = Trackpad“ auch im einzeiligen Feld der Einzeilig-Test; mit der alten Regel (links und rechts verlangt) 2 Verhaltenstests und der Reason-Test; früher (Etappe-87c-Stand): senkrechter Start immer Trackpad ließ 9 von 12 Tests rot werden.
- **Gerätetest-Szenario:** nicht gebaut (die Belegung der Richtungen über die Einstellungsseite im Emulator ist nicht billig).
- **Ungeprüft:** Gerät und Finger des Owners; ob die Entscheidung bei 10 dp (mit dem Vergleich des alten Wischens, Gleichstand seitlich) sich auf dem Gerät gut anfühlt; ob das Zusammenziehen der Markierung beim Wisch nach rechts den Erwartungen entspricht; senkrechtes Randverhalten in WebView-/Compose-Feldern.

## Etappe 79b — Autofill ohne leeren Kasten, Diagnose

- **Prüfer (lesend, 2026-11-20):** kein Befund ab mittlerer Schwere. Behoben: `showInlineAutofill` prüft jetzt,
  ob es die Leiste noch gibt (der Aufruf kommt seit 79b aus einem späteren Rückruf; ohne die Prüfung wäre ein
  Absturz möglich gewesen, wenn die Leiste zwischen Antwort und erstem Chip verschwindet; eine Zeile, ohne
  eigenen Test). Offen, nicht behoben: (1) tippt man, bevor die Chips da sind, können die ungefilterten Chips
  der ersten Antwort kurz die Wortvorschläge ersetzen, bis zum nächsten Tastendruck; (2) kommt für eine zweite
  Antwort nie ein Chip, bleiben die alten Chips stehen; (3) der Zähler hält die Ansichten der letzten Antwort
  bis zur nächsten im Speicher; (4) die Tests prüfen die neuen Klassen, nicht die Verdrahtung in `LatinIME`.
  Zum Ausfall „keine Rückmeldung für die erste Antwort“ (Zähler: `pending=3 withView=0`): wahrscheinlichste
  Erklärung aus den AOSP-Quellen ist, dass das Fenster der Tastatur beim ersten Feld nach einem Start des
  Tastatur-Prozesses noch kein Eingabe-Token hat und der Zeichendienst die Anfrage deshalb ohne Rückruf ablehnt;
  nicht am Gerät bestätigt, keine verlässliche Abhilfe in der Tastatur bekannt.

**Auslöser:** Auf dem Gerätelauf des Leads zeigte einer von drei Emulatoren 14 s lang den Autofill-**Kasten** (Container mit Schließen-Kreuz) ohne einen einzigen Chip (erwartet: drei vom Test-Dienst). Eine Prüfung durch Lesen schloss die Slot- und Generationslogik der Tastatur aus; der Kasten stand schon vor jedem Chip (so macht es auch Upstream). Wenn der Renderdienst der Plattform die Ansichten nie liefert oder für alle `null`, bleibt ein leerer Kasten mit Kreuz stehen, und der Code konnte „null“, „nie“ und „veraltet“ nicht unterscheiden. Kein Logcat verfügbar.
**Die Ursache auf der Plattformseite ist NICHT bewiesen.** Diese Etappe beseitigt den leeren Kasten und macht den nächsten Fehlschlag lesbar; sie behebt nicht, was den Chip ausbleiben ließ.

- **A1 Kasten erst beim ersten Chip:** `InlineAutofillUtils.createView(…, InlineAutofillResponse)`; `InlineAutofillResponse.onResult(index, hasView, place)` setzt den Chip über `InlineAutofillSlots`, und wenn es der erste Chip der **aktuellen** Generation ist (Slots 0 → 1), läuft genau einmal
  die Aktion „erster Chip“, nach dem Einsetzen. `LatinIME.onInlineSuggestionsResponse` zeigt den Kasten (`showInlineAutofill`, damit weiter über `setExternalSuggestionView`, in der festen Leiste `BarState.onContent`) nur dort, nicht mehr bei der Antwort. Bis dahin bleibt, was die Leiste zeigt (Werkzeuge, Zwischenablage-Pille, Wörter);
  `isShowingInlineAutofill` ist bis dahin falsch, die Pille darf also kommen. Eine Antwort, deren Chips nie kommen oder alle `null` sind, hinterlässt nichts. Eine neuere Antwort, das Ende der Eingabe oder das Schließen vor dem ersten Chip macht die alte Antwort ungültig (Generationsprüfung in `onResult`, unverändert aus 79).
  **Rangfolge (entschieden, unverändert gegenüber vorher):** Kommt der erste Chip, während der Nutzer schon ein Wort tippt oder Wörter zeigt, ersetzt der Kasten die Leiste wie vorher bei der Antwort (Autofill vor Wörtern, Werkzeugen und Pille); nur der Zeitpunkt ist später. `removeExternalSuggestions` und das Kreuz sind unverändert.
- **A2 Zähler (nur Zahlen, nie Text oder Titel):** `InlineAutofillCounters` (Prozess-Singleton `shared`): Antworten angenommen / leer / abgelehnt (Eingabe geschlossen oder keine Leiste), Leistenbreite bei der Anfrage, Generation offen/geschlossen; je letzter Antwort: Vorschläge, Rückrufe mit Ansicht, mit `null`, veraltet verworfen, noch nicht beantwortet,
  Chips eingesetzt, ms von der Antwort bis zum ersten Rückruf (beliebiger Art), Kasten gezeigt. Lesen: (a) `LatinIME.dump()` druckt eine Zeile `InlineAutofill: responses accepted=… empty=… refused=… last: suggestions=… withView=… null=… stale=… pending=… placed=… firstCallbackMs=… shown=…; stripWidthPx=… generation=open|closed`, abrufbar mit
  `adb shell dumpsys input_method` (das System leitet die Dump-Anfrage an die aktuelle Tastatur weiter; nicht an einem Gerät geprüft, hier gab es keinen Emulator) oder `adb shell dumpsys activity service dev.personal.agentkeyboard.debug/helium314.keyboard.latin.LatinIME`; (b) die Diagnose-Seite, Karte „Autofill-Vorschläge“ (vor „App und Telefon“).
  Kosten ohne Autofill: keine; die Zähler ändern sich nur, wenn eine Anfrage oder Antwort eintrifft (ein paar `volatile`-Felder).
- **Tests:** `InlineAutofillResponseTest` 11 (erster Chip zeigt genau einmal und nach dem Einsetzen; nur `null` zeigt nie; nie beantwortet zeigt nie; `null` vor dem ersten echten Chip blockiert nicht; später Chip nach neuerer Antwort, nach Eingabeende und nach Schließen tut nichts; Neustart derselben Eingabe zeigt weiter; ms bis zum ersten Rückruf;
  jede Klasse von Ausgang wird gezählt; die Dump-Zeile), `InlineAutofillCardTest` 2 (Karte vor jeder Antwort und mit Zahlen). Der Prüfstand bildet die Verdrahtung von `onInlineSuggestionsResponse` nach (Generation, Zähler, Aktion „erster Chip“); `LatinIME` und `createView` selbst laufen ohne Plattform (`InlineSuggestion`) nicht, das bleibt wie in Etappe 79 offen.
  Alle `InlineAutofill*Test` (Card 2, Generation 12, Response 11, Sizing 10, Slots 9) lokal grün, die bestehenden ohne geänderte Erwartung.
- **Rot-Nachweis (XML gelesen):** Mit drei Sabotagen in `InlineAutofillResponse.onResult` (Aktion „erster Chip“ bei jedem Chip, Generationsprüfung entfernt, `null` nicht gezählt) schlugen 7 der 11 Tests von `InlineAutofillResponseTest` fehl; danach zurückgesetzt.
- **A4 Gerätetest `autofill_inline`:** Alle Prüfungen und der Kontrolllauf unverändert. Neu, nur bei einem Fehlschlag (nicht im Kontrolllauf), nur als `INFO`-Zeilen: die Zeile `InlineAutofill:` aus `dumpsys input_method` (sonst `dumpsys activity service <Komponente aus default_input_method>`), `pidof com.google.android.ext.services`, die letzten 25 passenden Zeilen aus
  `logcat -d -t 400` für `InlineSuggestionRenderService RemoteInlineSuggestionUi InlineContentProviderImpl AutofillInlineSuggestionsRequestSession InlineSuggestionSession AutofillSession` (je höchstens 200 Zeichen), und nach dem Fehlschlag: Feld verlassen, `login` erneut fokussieren, 8 s lang zählen, wie viele Chips erscheinen (nur Information, nie ein Bestehen).
  Vor dem Schritt `cmd autofill set log_level verbose` und `logcat -c`, danach `cmd autofill set log_level off`. Das Skript besteht `py_compile`; **nicht gelaufen**, die Befehlstexte (besonders `dumpsys input_method` für den Dump einer IME) sind nicht an einem Gerät geprüft.
- **Nicht geprüft:** alles auf Gerät und Emulator, die Plattformursache, echte Passwortmanager.

**Etappen 85/86, zwei niedrige Befunde der Nachprüfung (B):**
- **B5 `onFieldStarted` setzt den Zustand der Leiste zurück** (`barState.reset()`): Vorher konnte `stickyTools` in ein anderes Feld derselben App hinüberleben, das mit einer Markierung startet; seine Auswahl-Chips wurden zurückgehalten. Test `FixedBarTest.aNewFieldDropsTheStickyToolsOfTheLastFieldsSelection` (rot ohne den Aufruf).
- **B6 Ablage in Zahlenlayouts:** `KeyboardSwitcher.setKeyboard` ruft nach `showRecentEmojis` neu `SuggestionStripView.onKeyboardLayoutChanged()`; es berechnet die Abdunklung nur, wenn sich der Zahlenzustand geändert hat (Zwischenwert `numberLayoutShown`). `AgentEditorController.openPrompts` lehnt in Zahlenlayouts ohne Hinweis ab, wie das Komma-Popup (`PromptsKey.shown`) die Taste dort nicht anbietet. Tests: `FixedBarTest.theStoreIsDimmedAtOnceWhenTheKeyboardSwitches…`,
  `PromptsWindowTest.theBarsStoreToolFollowsTheSwitchToTheNumpadWithoutAStripUpdate` (echte Leiste und Umschalten über `KeyCode.NUMPAD`), `PromptsWindowTest.theWindowDoesNotOpenInANumberLayoutAndNoNoticeIsShown`. Rot-Nachweis: ohne `barState.reset()`, ohne den Aufruf im `KeyboardSwitcher` und ohne die Prüfung in `openPrompts` schlugen genau diese drei Tests fehl (FixedBarTest 1, PromptsWindowTest 2); `FixedBarTest`/`PromptsWindowTest` sonst grün (64 Tests).

**C Der unbeständige Test `InputLogicTest.typedWorkflowChoiceIsDroppedWhenTheEditorChanges`:** Die Ursache ist eine **Wettlaufbedingung im Test, kein Fehler des Produkts.** `setText` startet ein „anderes Feld“ nur über `latinIME.mHandler.onStartInput`; den Aufruf `LatinIME.onStartInput` → `AgentEditorController.startEditor` (der einzige Ort, der die gemerkte Wahl `chosenWorkflowId` verwirft) macht es nicht.
Der Test hat die Wahl also nie verworfen: `open()` bereitete den gemerkten Workflow vor (`prepareStoredWorkflow`, Lesen des Speichers auf `Dispatchers.IO`, Fortsetzung auf Main), und der Test bestand nur, solange diese Vorbereitung beim Prüfen von `agent_cloud_send == GONE` noch nicht fertig war. Unter Robolectric (Legacy-Fixture mit gespiegeltem `Handler`) läuft die Fortsetzung ohne Warteschlange sofort auf dem IO-Thread, sobald das Lesen fertig ist; ist der IO-Thread schneller als der Test-Thread (Last, Reihenfolge, warme JVM), ist die Schaltfläche sichtbar („Senden-Knopf sichtbar“, so mehrfach in früheren Läufen notiert).
**Beleg:** Mit `Thread.sleep(400)` vor der Prüfung schlug der Test im Einzellauf fehl (Statuszeile „Selected: 5 characters“, Senden-Knopf sichtbar, Warteschlange leer: die Fortsetzung war schon gelaufen). **Behebung (nur Test):** Der Test ruft nach `setText` wie `LatinIME.onStartInput` `controller.startEditor(…)` auf und prüft zusätzlich, dass der Status nicht „Workflow wird geladen“ ist
(sofort sichtbar, ohne Wettlauf). Danach besteht er auch mit 400 ms Pause; mit einem `startEditor`, das die Wahl nicht mehr löscht, schlägt er mit Pause verlässlich fehl. Nichts gelöscht, ausgeschlossen oder gelockert. Verwandt (nicht angefasst): andere Tests, die `setText` als Feldwechsel benutzen und danach nur negativ prüfen, könnten dasselbe Muster haben.

**Gelaufen (lokal, über die Gradle-Sperre, nur berührte Klassen):** `InlineAutofill*Test`, `FixedBarTest`, `PromptsWindowTest`, `InputLogicTest.typedWorkflowChoiceIsDroppedWhenTheEditorChanges` (einzeln); die volle Suite und die Emulatoren laufen auf GitHub (Ergebnisse im Bericht der Sitzung, nicht hier eingetragen). Nicht lokal gelaufen: `DiagnoseScreenTest` (die Diagnose-Seite hat eine Karte mehr).

**GitHub, erster Stand (`51d69ef`) und was er zeigte:** (1) Der Lauf „SecondHand Tests“ war rot: `TypingPerfTest.thePageShowsTheCardAndTheResetButtonClearsIt` fand `hasText("noch keine –", substring = true)` zweimal, weil der Text der neuen Karte („noch keine – ein Feld …“) genauso begann wie der der Karte „Tippen“. Behoben im Text der neuen Karte („noch keine Antwort; …“), nicht im Test;
`TypingPerfTest` danach lokal 13/13. (2) Lint war rot (jetzt lokal `lintDebugNoMinify` 0 Fehler): `java.util.function.LongSupplier`/`BooleanSupplier`/`IntConsumer` brauchen API 24 (`NewApi`, minSdk 21); `InlineAutofillResponse` hat jetzt eigene kleine `fun interface`s (`Current`, `Clock`, `Place`). (3) Fünf Emulatoren (`device-tests.yml`, repeats 5): alle 23 Szenarien bestanden, `autofill_inline` auf allen fünf mit drei Chips in der Reihenfolge nach 1,2 s; der gleichzeitige Push-Lauf mit einem Emulator
wurde von diesem Lauf abgebrochen (gleiche Nebenläufigkeitsgruppe). In diesem Lauf trat der Fehlschlag aus dem früheren Lauf nicht auf.
**Gerätebefund (Stand `78ffab1`, Push-Lauf mit einem Emulator, nach einem ersten Lauf ohne Szenarien wegen „adb root: unable to connect“ und „Re-run failed jobs“):** `autofill_inline` scheiterte mit „0 Chips in 14 s“ (`0@1.1s … 0@13.9s`), und die neuen Diagnosezeilen lieferten zum ersten Mal Zahlen. Wörtlich:
`InlineAutofill: responses accepted=1 empty=31 refused=0 last: suggestions=3 withView=0 null=0 stale=0 pending=3 placed=0 firstCallbackMs=-1 shown=false; stripWidthPx=1080 generation=open` (Befehl `dumpsys input_method`: der Befehl funktioniert auf API 34, die Zeile steht in der Ausgabe);
`ext.services pid: '4237'` (der Dienst lief); `logcat`: 0 passende Zeilen der letzten 400 (die sechs Tags schrieben nichts, trotz `log_level verbose`); nach erneutem Fokussieren des Feldes: 3 Chips, Zähler danach `accepted=3 … last: suggestions=3 withView=3 null=0 stale=0 pending=0 placed=3 firstCallbackMs=434 shown=true`.
**Was das belegt:** Die Tastatur hat die Antwort mit drei Vorschlägen angenommen (richtige Leistenbreite, Eingabe offen), aber **kein einziger Rückruf von `InlineSuggestion.inflate` kam an** (weder mit Ansicht noch `null` noch veraltet, `pending=3`): Die Plattform lieferte die Chip-Ansichten für diese erste Antwort nie. Es lag nicht an der Slot-, Generations- oder Veraltet-Logik der Tastatur, und mit A1 blieb dabei kein leerer Kasten stehen (`shown=false`). Beim zweiten Fokussieren desselben Feldes kamen alle drei Chips nach 434 ms.
**Was nicht belegt ist:** *warum* die Plattform bei der ersten Antwort schweigt (die Vermutung: der Render-Dienst `com.google.android.ext.services` ist beim ersten Mal nach dem Start noch nicht bereit oder die erste Oberfläche geht verloren; ohne Protokoll der Plattform nicht zu entscheiden). Eine Gegenmaßnahme in der Tastatur (z. B. eine erneute Anfrage) gibt es nicht und wurde nicht gebaut; das Szenario wurde nicht geändert, der Fehlschlag bleibt ein Fehlschlag.

## Etappe 87 — Cursor als Trackpad (2026-11-20)

**Auf dem Gerät nichts gespürt und nichts geprüft.** Nachweis: JVM-Tests von agent-core und Robolectric. Alle Konstanten (13 dp je Zeichen, 26 dp je Zeile, Kurve bis ×4 / ×2, Magnetismus 35 %, Spiel 3 dp, 20 dp Achsengedächtnis) sind erste Schätzungen und müssen am Telefon mit dem Owner eingestellt werden; ob sich das Trackpad „gut“ anfühlt, sagt kein Test.

- **Die Bestandsaufnahme (`RUNDE3-BESTANDSAUFNAHME.md` Abschnitt 5) im Code nachgelesen.** Richtig: `sPointerStep` = 10 dp (PointerTracker Zeile 108), Leertaste waagerecht linear 1 Zeichen je 10 dp über `onSpaceSwipe` → `onMoveCursorHorizontally` (`moveStepsToCharCount`, `setSelection`, Pfeiltasten als Rückfall); Löschwisch `onMoveDeletePointer` 10 dp je Zeichen, `onUpWithDeletePointerActive` löscht die Auswahl; der Touchpad-Modus nur an der senkrechten Geste. Ungenau oder falsch: (1) `TouchpadHandler` liefert dem Listener **keine** Abstände: Er schickt selbst `ARROW_*`-Codes mit Pixel-Schwellen (10–70 px) und rechnet mit `int`-Beschleunigung `1 + |d|/50`; er lässt sich nicht für `setSelection`, Zeichenschritte oder Wortgrenzen wiederverwenden und blieb unberührt. (2) Der alte senkrechte Wisch ist bei der Vorgabe „oben/unten: nichts“ eine Einmal-Geste (`oneShotSwipe`): Nur der erste Schritt wird gemeldet, bei „Cursor bewegen“ läuft er mit; `onMoveCursorVertically` schickt je Aufruf **eine** Pfeiltaste, auch bei mehreren Schritten. (3) „Nur `sPointerStep` ändern“ reicht nicht: Kurve, Achswahl und Wortgrenzen brauchen Zustand (Geschwindigkeit, Text), deshalb ein 12-Zeilen-Haken in `onKeySwipe` statt eines anderen Schrittwerts. (4) Mit Markierung setzt der alte waagerechte Wisch `Start + Schritte` und löst die Markierung auf (nicht „Auswahl erweitern“).
- **Entwurf (Entscheidungen):** Kern `CursorTrack` in agent-core (rein, ohne Android), Haken `KeyboardActionListener.onCursorTrack` (`TRACK_OFF`/`PENDING`/`ACTIVE`), Zustandsmaschine im Listener; Leertaste nur dort, wo links und rechts „Cursor bewegen“ sind und oben/unten nichts oder „Cursor bewegen“ (sonst bleibt die Belegung des Owners), nicht mit Markierung; Löschwischen gilt mit demselben Schalter immer. Waagerecht 13 dp je Zeichen (der Auftrag nannte 12–14; langsamer als die alten 10 dp, weil jetzt auch Zeilen und Beschleunigung dazukommen), senkrecht 26 dp je Zeile. Kurve: Faktor 1 bis 90 dp/s, glatt (smoothstep) bis ×4 waagerecht / ×2 senkrecht ab 1100 dp/s (1500 dp/s über die Tastaturbreite ≈ 1 Zeichen je 3,3 dp). Magnetismus: Verlassen einer über einen Schritt erreichten Wortgrenze kostet `magnetism · 1,0 · Tempofaktor` Schritte mehr; Standard **35 %** (nicht die 5 % des Owners: 5 % wären 0,65 dp, weniger als das Zittern eines ruhigen Fingers, also nicht zu spüren; 35 % sind 4,5 dp, mehr als das Zittern und weniger als ein halber Schritt); der Tempofaktor ist 1 bis 120 dp/s und 0 ab 600 dp/s. Spiel bei Umkehr 3 dp. Die Zahlen stehen im `companion` von `CursorTrack` und im Regler „Magnetismus“ (0–100 %).
- **Tests agent-core** (`CT/CursorTrackTest.kt`, 33, alle grün): Genauigkeit bei langsamem Finger (12 dp nichts, 15 dp genau ein Zeichen; 66 dp fünf), Kurve stetig und monoton (Schritt 0,5 dp/s von 0 bis 3000, kein Sprung über 0,01), schneller Finger gibt ≥ 2,5× so viele Schritte und höchstens das Vierfache, Rampe ohne Sprünge; Achse (leicht schräg bleibt waagerecht, klarer senkrechter Zug wechselt ohne Absetzen und zurück, Weg der anderen Achse bleibt als Guthaben, vor 8 dp keine Entscheidung, nur-waagerecht für den Löschwisch); Wortgrenzen (Verlassen kostet 35 % mehr: Abstände 17,55 dp statt 13; 0 % keine; 100 % genau 26 dp; im Wort und am Apostroph keine; Startposition frei; schneller Finger gleich viele Schritte mit und ohne Magnetismus; stärkerer Tick nur bei langsamem Finger an einer Grenze; Satzzeichen, Leerraum und Textanfang sind Grenzen); Zittern und Umkehr (Spiel), Rest bleibt erhalten (44 dp in 1, 2, 7 oder 20 Teilen mit Pausen: immer 3 Schritte); Graphem-Cluster (Familien-Emoji 8 Zeichen, Flagge 4, Akzent 2: ein Schritt je Cluster, nie mittendrin); ohne Text kein `chars` und keine Grenzen; Textende ohne Anlauf; Vorwärtsgrenze des Löschwischs mit Text dahinter; gekürztes Fenster verlangt Text; nach senkrechtem Schritt Text neu verlangen; Determinismus (dieselbe gerade Bahn bei 50, 60, 90, 100, 120, 144, 200 Hz: **gleiche** Schrittfolge; eine glockenförmige Bahn bei 60/120/240 Hz: höchstens 1 Schritt Unterschied); eine Pause von 3 s ist keine Geschwindigkeitsspitze.
- **Tests App:** `AT/CursorGestureTrackerTest.kt` (13, echter `PointerTracker`, Mock-Listener): **Fixture des alten Verhaltens** (5, vor der Änderung am unveränderten Tracker aufgenommen und danach unverändert grün: Leertasten-Wisch waagerecht 10 dp je Schritt `swipe RIGHT 1, 2, 3, -1`, senkrecht ohne Aktion nur der erste Schritt, senkrecht mit „Cursor bewegen“ `-1, -2`, Löschwisch `delete -1, -2, 1` und `delete-up`, Tipp mit 4 dp Zitterweg tippt ein Leerzeichen) und das Protokoll des Hakens (8: rohe Abstände vom Aufsetzpunkt in px und Zeit, der alte Schritt-Code bleibt draußen, `PENDING` bleibt ein Tipp, `ACTIVE` markiert den Wisch und endet wie ein seitlicher, auch senkrecht, hebt das Halten auf, Löschwisch löscht beim Heben, Buchstabentaste wird nie gefragt, `OFF` mitten in der Geste gibt die alten Schritte). `InputLogicTest` `cursor87*` (15, echter `KeyboardActionListenerImpl` und `LatinIME`, Schatten-Editor): Leertaste rechts 3 Zeichen; links über Familien-Emoji und Akzent ganze Cluster; nach unten ein `DPAD_DOWN`, 2 Zeilen hoch zwei `DPAD_UP`; ein Zug seitlich dann ohne Absetzen nach unten; Wortgrenze: 67 dp ergeben Position 6, 74 dp Position 5 (frei beweglich), mit Magnetismus 0 schon bei 67 dp Position 5; „Wie bisher“ → `TRACK_OFF` und alter Pfad unverändert; andere Belegung der Leertaste und Markierung → `TRACK_OFF` (Löschwischen bleibt an); Tipp unter 10 dp bleibt `PENDING`; Komponieren: gleiches Ergebnis (Cursor, Text, Komponier-Spanne) wie der alte Wisch; Löschwisch wählt „Welt“ aus und löscht beim Heben genau das (`Hallo `); zurück nach rechts verkleinert, nie über den Startpunkt, dann nichts zu löschen; Löschen mit Magnetismus 0 reine Cluster; Overlay sperrt; Rechts-nach-links (Arabisch) folgt der sichtbaren Richtung wie der alte Wisch.
- **Rot belegt (Kern, Änderungen wieder zurückgenommen):** `MAX_DETENT_EXTRA` = 0, `PLAY_DP` = 0, `HORIZONTAL_GAIN` = 1, `AXIS_SWITCH_RATIO` = 1e9, Cluster = einzelne Zeichen, Rest beim Schritt auf 0: 11 von 33 Tests rot (Wortgrenzen 35 %/100 %/Startposition/Apostroph, Umkehr-Spiel, Cluster, Beschleunigung, Achswechsel, Guthaben). Rest je Probe verworfen: 25 rot, darunter das Carry-Spiel `the remainder is carried`. Ohne das Zurücksetzen am Textende rot: `the end of the text stops the cursor without wind-up`. Ohne die Vorwärtsgrenze rot: `a forward limit holds the cursor` (erst nachdem der Test Text hinter dem Startpunkt bekam; vorher blieb die Probe grün, weil das Textende sie verdeckte). Ehrlich: Der Test `jitter around a step threshold` bleibt auch ohne Spiel grün (der Rest-Mechanismus verlangt nach einem Schritt ohnehin einen ganzen Schritt Weg zurück); das Spiel prüft `a reversal swallows a little play`.
- **Rot belegt (App, zurückgenommen):** Haken im `PointerTracker` abgeschaltet, Markierungsprüfung, RTL-Umkehr und Magnetismus-Einstellung entfernt, `appliesToSpace` immer wahr: 9 von 28 Tests rot (4 Protokolltests des Trackers; `cursor87DeleteSlideBack…`, `ASwipeBoundToAnotherAction…`, `Rtl…`, `WordEdge…`, `WithASelection…`); die 5 Tests der alten Fixture blieben grün.
- **Lauf vor der Nachprüfung (überholt, Zahlen der Nachprüfung unten) (`:agent-core:test :app:testDebugUnitTest`, 20 min):** agent-core 63 Dateien, 702 Tests, 0 Fehler. App 146 Dateien, 1878 Tests, 7 Fehler, alle bekannt und geerbt: `InputLogicTest.insertLetterIntoWordHangulFails`, `StringUtilsTest.detectEmojisAtEndFails`, fünf `XLinkTest` (Netz). Darin `InputLogicTest` 322 Tests (1 Fehler, der bekannte Hangul-Fall), `AgentSpaceGestureTest` 22, `SymbolInkTest` 51, `SettingsAreaGesturesTest` 11, `SpaceGesturesTest` 7, `SpaceDetentsTest` 10, `CursorGestureTrackerTest` 13, alle grün. Geänderte oder entfernte Erwartungen: **keine** (der Schatten-Editor `Shadows.kt` zeichnet zusätzlich die gesendeten Tastencodes auf).
- **Gerätetest-Szenarien `cursor_trackpad` (waagerecht, „Hallo welt“, 100 dp nach links, danach „x“) und `cursor_trackpad_vertical` (zwei Zeilen, 40 dp hoch, „x“): geschrieben, nicht gelaufen (kein Emulator in dieser Umgebung).** Sie prüfen eine Menge statt einer Stelle: Das „x“ muss links vom Leerzeichen und nicht vor dem zweiten Buchstaben stehen (Toleranz: die Stelle hängt von der Fingergeschwindigkeit ab; `input motionevent` braucht 100–300 ms je Aufruf, der Kern deutet Lücken über 100 ms als Ruhe). Der Kontrolllauf scheitert, weil `d.type("x")` das „x“ weglässt. Ob die Zeile 1 nach `DPAD_UP` im Test-Textfeld (zwei Zeilen, `textMultiLine`) getroffen wird, entscheidet das Feld.
- **Ungeprüft:** Gerät und Finger (Schrittweiten, Beschleunigung, Gefühl des Magnetismus, Stärke und Takt der Ticks, ob ein Tick je Zug bei schnellem Wischen zu dicht ist), echte Editoren außer dem Schattenmodell (`BaseInputConnection`-Nachbildung: Browser, Firefox-Felder, Apps ohne lesbaren Text gehen den alten Pfad), das Scrollen der Apps beim Zeilenwechsel, Verhalten mit TalkBack, andere RTL-Schriften als Arabisch, ein Wisch mit zwei Fingern (P411), Hangul und indische Schriften (P414).

### Etappe 87, Nachprüfung (Prüfer: ein Punkt hoch, einer mittel, sechs niedrig)

**Auf dem Gerät weiterhin nichts geprüft.** Der Prüfer hatte recht; die erste Fassung hielt den Zustand des Trackpads für alle Finger in einem Feld und setzte ihn bei jedem `onPressKey` zurück.

- **1 (hoch) Ein Zustand für alle Finger, still löschen möglich.** Ablauf: Finger A wischt auf der Leertaste (aktiv), Finger B tippt auf Löschen; das Drücken von B setzte den Zustand zurück, A nahm den ganzen Weg als einen Klumpen wieder auf (Cursor sprang), B bekam `TRACK_ACTIVE` (sein Tipp verschluckt), seine Probe lief in die Spur von A mit dem Code Löschen und markierte Zeichen, das Heben löschte die Markierung. Behoben: `onCursorTrack(pointerId, code, dx, dy, zeit, downTime)`, Zustand je Finger (`trackStates`), höchstens ein Besitzer (`trackOwner`), Berührungskennung `downTime`; ein zweiter Finger bekommt `TRACK_PENDING` für die ganze Berührung (er bleibt ein Tipp und kann nicht wischen: **die Entscheidung: eine zweite Spur wird verweigert, solange eine aktiv ist; das alte Löschwischen eines zweiten Fingers geht dann auch nicht**, vor Etappe 87 ging es parallel). Kein Druck, keine Wiederholung (`repeatCount > 0`) und kein Ende eines anderen Fingers berührt einen Zustand; `onCursorTrackEnd(pointerId)` kommt vom Tracker (Heben, Abbruch über `cancelKeyTracking`). Nach einem Zurücksetzen mitten im Wisch (Overlay sperrt die Eingabe) beginnt die Spur am Finger neu, ohne Weg von vorher (`needsRestart`), nie als Klumpen.
- **Zweifinger-Tabelle (echter `PointerTracker` mit zwei Fingern und echtem Listener; die Fixture lief auf dem unveränderten Stand 3455b72, 7 Tests, 0 Fehler; die Tests sind für den neuen Code dieselben):** (a) A wischt auf der Leertaste (aktiv), B tippt Löschen: genau ein Zeichen vor dem Cursor weg, Cursor −1, nichts markiert, kein Sprung, das Heben von A löscht nichts. **= vorher.** (b) A aktiv, B tippt Leertaste: ein Leerzeichen am Cursor, Cursor +1. **= vorher.** (c) A aktiv, B hält Löschen mit 3 Wiederholungen: **3** Zeichen weg (das Drücken selbst löscht nichts, das Heben nichts mehr; „4“ im Prüfauftrag war eins zu viel), A läuft nicht davon. **= vorher.** (d) A wischt auf Löschen, B tippt einen Buchstaben: der Buchstabe geht dorthin, wohin der Editor ihn setzt (über die Markierung), vom Wisch nicht verschluckt. **= vorher (der Test rechnet relativ).** (e) A ruht auf der Leertaste, B tippt drei Buchstaben: alle drei stehen im Feld, der Cursor bewegt sich nur durch das Tippen; das erste Aufsetzen von B gibt die Leertaste von A frei (Zwei-Daumen-Tippen von HeliBoard), also steht das Leerzeichen vor den Buchstaben. **= vorher.** (f) B ruht auf Löschen, A wischt: nichts wird gelöscht, bis B hebt, dann ein Zeichen. **= vorher.** (g) Leertasten-Tipp mit Zitterweg 8/8 px: ein Leerzeichen, der Punkt nach doppeltem Leerzeichen funktioniert. **= vorher.** Anders als vorher nur: Ein zweiter Finger kann, solange der erste die Spur besitzt, nicht wischen (siehe oben), und ein Wisch von A endet, wenn B hebt (das tat er vorher auch: `releaseAllPointersOlderThan` im Tracker). Zusätzlich neu (nicht in der Fixture, weil nach ihr geschrieben): ein Finger hält Löschen und die Wiederholungen laufen durch den echten Listener (`twoFingersOneFingerHolding…`).
- **2 (mittel) Senkrechte Bewegung in einzeiligen Feldern.** Behoben: Senkrecht nur, wenn `inputType` die Klasse Text mit `TYPE_TEXT_FLAG_MULTI_LINE` hat (`isMultiLineField`; `IME_MULTI_LINE` zählt nicht, ein unbekannter Typ auch nicht); sonst läuft die nur waagerechte Spur (`CursorTrack(horizontalOnly = true)`, senkrechter Weg wird ignoriert, auch für die Geschwindigkeit, kein Achswechsel). In mehrzeiligen Feldern gehört die senkrechte Bewegung zum Schalter, auch bei „oben/unten: nichts“; bei einer anderen Aktion auf oben/unten gilt das Trackpad nicht (wie gebaut). Kein neuer Schalter. Tests: Diagonale und senkrechter Zug im einzeiligen Feld senden keine Tasten und bewegen genau so weit wie der reine Seitwärtszug; mehrzeilig Pfeile; unbekannter Typ, `IME_MULTI_LINE` und Zahlenfeld nicht.
- **3 (niedrig) Rückfall auf die alte Logik mitten in der Geste:** unmöglich gemacht: Der Modus wird einmal je Berührung gewählt, `ACTIVE` kehrt nie zu `OFF` zurück (Test: Schalter aus und Markierung mitten im Wisch ändern nichts, erst die nächste Berührung). Der Test `trackpadOffAfterAnActiveDragGivesTheOldStepsAgain` hieß falsch (er ging nie auf aktiv) und heißt jetzt `trackpadOffFromTheStartLeavesEverythingToTheOldLogic`. Der Tracker erzwingt es nicht selbst (das würde ein eigenes Feld verlangen); der Vertrag steht im Kommentar von `onCursorTrack`.
- **4 (niedrig) Waagerecht nach einem Pfeil auf alter Stelle:** Nach einem senkrechten Schritt hält der Kern waagerechte Schritte zurück (trägt den Weg), und der Listener liest den Text erst, wenn `expectedSelectionStart` sich ändert oder 300 ms vergangen sind (`awaitSelection`). Test mit einem Schatten-Editor, der den Pfeil sofort ausführt und die neue Stelle erst auf `onUpdateSelection` meldet: nichts wird auf die alte Stelle 7 angewandt, nach der Meldung läuft der Weg von 19 aus. Grenze: Ein Editor, der länger als 300 ms braucht, bekommt Schritte auf der alten Stelle; am ersten oder letzten Zeilenende ändert ein Pfeil nichts, dann gilt die volle Wartezeit.
- **5 (niedrig) Kürzere Antwort als gefragt ist kein Textrand:** `atStart`/`atEnd` nur noch bei leerer Antwort. Test: Der Schatten-Editor beantwortet das Fenster (200) mit 50 Zeichen; ein langer Zug nach rechts geht über 60 Zeichen weit (vorher blieb er bei 50 stehen). Das Vorwärts-Fenster läuft über den Editor; das Rückwärts-Fenster kommt aus dem Zwischenspeicher von `RichInputConnection` (ein kurz antwortender Editor stört dort deren eigene Rechnung, darum nur der Test nach rechts).
- **6 (niedrig) Wischschwelle:** wieder die alte (10 dp auf der Wischachse, `CursorTrackpad.claims`), nicht die Länge. Test über den echten Tracker und Listener: Tipp mit Zitterweg 8/8 px tippt ein Leerzeichen, zweimal der Punkt-Leerzeichen-Fall wie bei glatten Tipps.
- **7 (niedrig) Gerätetest:** `drag_on` macht den ersten `MOVE` 16 dp lang direkt nach dem `DOWN`, dann Schritte von 4 dp; die Szenarien bleiben geschrieben, nicht gelaufen (kein Emulator).
- **8 (niedrig) Probenliste:** auf 64 begrenzt (`MAX_PENDING`; Test: 2000 Proben eines ruhenden Fingers, danach normaler Wisch).
- **Rot belegt (App, Änderungen zurückgenommen):** Mehrfinger-Besitz entfernt, Zurücksetzen bei jedem Drücken (die alte Fassung), Mehrzeilen-Prüfung immer wahr, Warten auf den Editor entfernt, Wischschwelle als Länge, Neustart nach Sperre entfernt, Probenliste unbegrenzt und „aktiv fällt zurück auf aus“ ließen 13 von 47 Tests rot werden; darunter die Zweifinger-Tests des echten Trackers (a) bis (d) und der Zitter-Tipp. Die Kurzantwort-Probe (`atStart` = kürzer als gefragt) ließ ihren Test rot werden, nachdem er auf die Rechts-Richtung umgestellt war (vorher blieb sie grün, weil der Zwischenspeicher antwortet). Kern: ohne das Zurückhalten nach senkrechtem Schritt und mit Geschwindigkeit aus 2-D im nur waagerechten Modus 2 Tests rot.
- **Zahlen (letzter Lauf auf dem Endstand, `:agent-core:test :app:testDebugUnitTest`, 20 min):** agent-core 63 Dateien, 704 Tests, 0 Fehler (`CursorTrackTest` 35). App 146 Dateien, 1897 Tests, 9 Fehler: die 7 bekannten geerbten (`InputLogicTest.insertLetterIntoWordHangulFails`, `StringUtilsTest.detectEmojisAtEndFails`, fünf `XLinkTest`) und zwei, die einzeln auf dem Endstand grün sind: `UpdatePromptsTest.theNotesOfThisBuildAreEmbeddedFromTheReleaseNotesFile` (ich änderte `release-notes/next.md` während des Laufs; einzeln grün) und `InputLogicTest.typedWorkflowChoiceIsDroppedWhenTheEditorChanges` (in dieser Datei schon vor Etappe 87 als zeitabhängig bekannt, einzeln grün). `CursorGestureTrackerTest` 15, `InputLogicTest` 339 (`cursor87*` 24, `twoFingers*` 8), `AgentSpaceGestureTest` 22, `SymbolInkTest` 51, `SettingsAreaGesturesTest` 11, `SpaceGesturesTest` 7, `SpaceDetentsTest` 10, alle grün außer wie genannt. Geänderte oder entfernte Erwartungen: keine (die Etappe-87-eigenen Tests wurden angepasst, vorhandene nicht).

### Etappe 87, Zweite Nachprüfung (Prüfer: zwei mittel, fünf niedrig)

**Auf dem Gerät weiterhin nichts geprüft.** Die Zuordnung des Besitzes hielt; neu gefunden wurden zwei Lücken, die die Zweifinger-Tests der ersten Nachprüfung nicht sahen, weil der Prüfstand-Timer nie von selbst auslöste.

- **1 (mittel) Verweigerter Finger auf Löschen wiederholt und löscht.** Finger A wischt auf der Leertaste (aktiv), B setzt auf Löschen und wischt zur Seite: B bekam bei jedem Move `TRACK_PENDING`, `onKeySwipe` kehrte vor dem alten Code zurück, `cancelKeyTimersOf` lief nie, 400 ms nach dem Aufsetzen löschte die Wiederholung alle 50 ms ein Zeichen am Cursor von A. Behoben: Neuer Rückgabewert `TRACK_REFUSED_DRAG`: Ein verweigerter Finger, der die Wischschwelle (10 dp auf der Wischachse, auch senkrecht) überschreitet, bekommt ihn; der Tracker ruft `cancelKeyTimersOf(this)` und `cancelTrackingForAction()` (der vorhandene Weg einer verworfenen Taste: kein Move-Aufruf mehr, das Heben tippt nichts, kein Langdruck). Ein verweigerter Finger, der nicht wischt, bleibt Tipp oder Halten wie bisher. Dazu (niedrig 8) bei `TRACK_ACTIVE` `cancelKeyTimersOf` bei jedem Move. **Der Prüfstand löst jetzt wirklich aus:** `TouchRig.FakeTimer` (ein `TimerProxy.Adapter`) hält Wiederholung und Langdruck in virtueller Zeit (die Ereigniszeit des Prüfstands, 8 ms je Ereignis, `wait(ms)` schickt MOVEs) und feuert, was fällig ist; ohne eigene Wiederholzeiten der Test-Attribute 400 ms Anlauf und 50 ms Takt. Tests: A aktiv und B wischt 1 s auf Löschen: nichts gelöscht, nichts markiert, auch das Heben tippt nichts; B tippt: ein Zeichen; B hält 700 ms ohne Bewegung: so viele Wiederholungen wie ein Finger allein; B wischt 600 ms senkrecht auf der Leertaste: kein Langdruck, kein Leerzeichen; allein: gehaltene Löschtaste wiederholt, gehaltene Leertaste löst ihren Langdruck genau einmal aus, ein beanspruchter Leertasten- und ein Lösch-Wisch brechen beide Zeitschaltuhren ab; drei Finger (A aktiv, B verweigert, C tippt: ein Buchstabe am Cursor von A, nichts gelöscht); ein Wisch von A hinunter auf die Buchstaben tippt keinen; `ACTION_CANCEL` beim Leertasten-Wisch lässt den Cursor, beim Löschwischen löscht er das Markierte (so tat es der alte Code; jetzt dokumentiert, P428). **Fixture auf dem unveränderten Stand 3455b72:** die Zweifinger- und Zeitgeber-Tests ohne neue Namen (14 Tests inklusive derer der ersten Nachprüfung), 0 Fehler; dieselben Quelltexte laufen auf dem neuen Code.
- **2 (mittel) Pfeile am ersten und letzten Feldende, Pfeil-Salven.** Ein Pfeil nach oben in Zeile 0 springt auf 0, der nächste wird nicht behandelt, und Android bewegt den Fokus in ein Nachbarfeld; `repeat(run.count)` schickte mehrere Pfeile ohne Antwort. Behoben: Die Zeilen werden gemerkt (`pendingLines`, höchstens 3) und **ein Pfeil je Antwort** gesendet. Vorab nie nach oben bei Cursor 0, nie nach unten ohne Text dahinter. Verlässlicher Randmelder: „der Pfeil bewegte nichts“: nach 300 ms wird die echte Stelle gelesen; unverändert = Rand erreicht, kein weiterer Pfeil in diese Richtung in dieser Berührung (umbrochene Zeilen sieht die Tastatur nicht). Tests mit einem Schatten-Editor, der DPAD bewegt wie Android (Zeile 0: auf 0, letzte Zeile: ans Ende) oder verschluckt: eine einzelne sichtbare Zeile: höchstens ein Pfeil nach oben; erste Zeile von dreien: einer; mittlere Zeile: bewegt; letzte Zeile nach unten: einer, Cursor am Ende; ein Editor, der den Pfeil verschluckt: einmal gefragt, die Gegenrichtung bleibt frei; ein schneller senkrechter Wisch (200 dp in 130 ms): genau ein Pfeil, nach der Antwort genau der nächste.
- **3 (niedrig) Überschuss nach dem Tippen:** Die Schnelltipp-Sperre schluckt die ersten Moves, die erste durchgekommene Probe wurde 10 ms nach einem künstlichen Start (0,0) abgespielt (Tempo ≈ 800 dp/s, Faktor ≈ 3,3). Jetzt beginnt die Spur an der ersten angekommenen Probe mit Weg 0 und Tempo 0. Test: erste Probe 40 px weit, danach 5 px: kein Schritt.
- **4 (niedrig) Später Editor:** Nach 300 ms ohne Antwort wird die echte Stelle gelesen und der Zwischenspeicher nachgezogen (`resetCachesUponCursorMoveAndReturnSuccess`) statt der alten erwarteten Stelle zu glauben. Test: Der Editor meldet nichts; die Schritte laufen von der echten Zeile 2 aus (nicht von der alten Stelle 7).
- **5 (niedrig) Besitz beim Löschwischen:** Das Löschwischen ist ein Besitzer wie die Leertaste: Leertasten-Wische anderer Finger werden verweigert (früher lief der alte Wisch daneben und löste die Auswahl auf); `decideTrackMode` prüft den Besitz vor der Markierung. Ein Schritt, der nicht angewandt werden kann (`moveDeleteRun` gibt false zurück), lässt die Spur am Finger neu beginnen statt dem Feld davonzulaufen (Test über die Fingerstelle des Neubeginns). Beim Anschauen fiel auf: Mit der Fensterrand-Regel der ersten Nachprüfung (nur eine leere Antwort ist ein Rand) hätte jeder Cursor in den ersten 24 Zeichen eines kurzen Textes alle 60 ms gelesen; jetzt fragt die Tastatur einmal nach einem weiteren Zeichen, und nur ein Editor, der nichts mehr liefert, gibt den Rand (P422).
- **7 (bestehend, dokumentiert)** `ACTION_CANCEL` beim Löschwischen löscht das Markierte wie vorher (Test, P428). **Felder:** Ein Feldwechsel mitten im Wisch (Fenster schließt, neues Feld) beendet die Berührung für die Spur: kein Schritt erreicht das neue Feld (Test), der Besitz ist frei.
- **GitHub (Zweite Nachprüfung, erster Lauf 44746919324 / 44746919230):** Lint rot: `0 %` in `agent_gestures_magnetism_summary` (de und en) gilt als Formatzeichen (`% s`), jetzt „Bei 0 Prozent ist er aus“. Volle Suite: ein neuer Fehler, `twoFingersTimersSoloSpaceLongPress…`, nur in der vollen Klasse: Der Prüfstand startete bei 50 000 ms und sprang gegenüber früheren Prüfständen zurück (Tipp-Zeitschreiber statisch: schnelles Tippen, die Wisch-Geste verschluckt) und der Langdruck der Leertaste öffnete die Eingabemethodenwahl ohne Fenster-Token (NullPointerException). Behoben (`rigClock`, Statik-Reset, Wahl aus); lokal die ganze Klasse `InputLogicTest` (362 Tests): nur der bekannte Hangul-Fehler; die Fixture-Tests liefen auf dem Stand 3455b72 in der ganzen Klasse (321 Tests, 14 `twoFingers*`, nur der Hangul-Fehler). Emulator: `cursor_trackpad` PASS (das „x" landete bei Index 5, vor dem Leerzeichen), `cursor_trackpad_vertical` FAIL: Der senkrechte Zug von 40 dp reichte nicht (der 16-dp-Sprung zählt wegen der Spur ab der ersten Probe nicht mit); jetzt 70 dp.
- **Rot belegt (App, Änderungen zurückgenommen):** Tracker ohne die Verwerfung des verweigerten Wischs (`TRACK_REFUSED_DRAG` ignoriert), Pfeile ohne Warten auf die Antwort, ohne Vorprüfung, ohne Lesen der echten Stelle, Spur von (0,0) aus, ohne Feldwechsel-Prüfung, Besitz erst nach der Markierungsprüfung, Löschschritt ohne Neubeginn: 13 von 52 Tests rot (die Tests der Verwerfung, der Pfeil-Einzelschritte, des Überschusses, des Feldwechsels und des Löschwischen-Besitzers); der Neubeginn-Test wurde erst scharf, nachdem er die Fingerstelle prüfte. Tracker-Tests: ohne die Verwerfung `aRefusedDragCancelsTheTimers…` und `aRefusedDragOnDelete…` rot, dazu die zwei Prüfstand-Tests mit echten Zeitschaltuhren.
## Etappen 85 und 86, Nachprüfung (Prüfer, 2026-11-20)

**Ergebnis des Prüfers:** kein hoher Befund, ein mittlerer (Verhalten), mehrere niedrige; die Sperre zur Ausführungszeit (Passwort, Inkognito, gesperrtes Gerät) bestätigt. **Auf dem Gerät weiter nichts geprüft.** Behoben, je mit Test:

1. **Mittel, Auswahl:** Die Auswahl-Chips ersetzten alle Werkzeuge (auch Stift und Skill-Tasten), und jede spätere Änderung der Markierung (Griffe, Echo der App) brachte die Chips nach „Werkzeuge zeigen“ zurück.
   Jetzt ist „Werkzeuge zeigen“ **für diese Markierung klebrig** (`BarState.stickyTools`, `LatinIME.tryShowSelectionChips` meldet `selection = true`): Bereichsänderungen bauen die Chips dahinter neu, die Werkzeuge bleiben, bis die Markierung endet
   (neutrale Leiste) oder Wörter kommen; der Pfeil links ist dann „Auswahl-Aktionen zeigen“ und schaltet zwischen Chips und Werkzeugen um (`LeftKey.SHOW_CONTENT`). Preis: Solange die Wahl klebt, ist das Raster nur über Langdruck auf den Pfeil
   (Anpassen) oder nach dem Ende der Markierung erreichbar. Test an der echten Leiste: `InputLogicTest.theToolsChosenForASelectionStay…` (markieren → Chips; Pfeil → Werkzeuge; Bereich dreimal geändert → Werkzeuge; Pfeil → Chips; Pfeil → Werkzeuge; Markierung
   aufgehoben → Werkzeuge; neu markieren → Chips; Wörter → Vorschläge), `BarStateTest` (2 neue).
2. **Niedrig, Langdruck:** Das Kreuz des Inline-Autofills (`CLOSE_HISTORY`, gleicher Knopftyp) startete den Anpassen-Modus; jetzt nur Knöpfe der Zeile `toolbar` (`view.parent === toolbar`) und die linke Taste. Test `BarEditModeTest.theCloseCrossOfTheInlineAutofill…`.
3. **Niedrig, Feldwechsel:** Raster und Anpassen-Modus blieben über einem neuen Feld ohne `hideWindow` offen, gedimmt nach den alten Einstellungen. `LatinIME.onStartInputViewInternal` ruft bei anderem Feld `SuggestionStripView.onFieldStarted` (Modus beenden ohne zu speichern, Raster schließen,
   Verfügbarkeit neu); ein Neustart im selben Feld lässt das Raster offen. Test `InputLogicTest.aNewFieldClosesTheToolGrid…`.
4. **Niedrig, Sperre:** `KeyCode.AGENT_DESIGN` lief vor der Sperrprüfung. Jetzt prüft `KeyboardActionListenerImpl` den Sperrzustand live (`SettingsValues.mIsLocked` oder `LockState.isLocked`) und tut gesperrt nichts. Test `BarEditModeTest.theDesignToolDoesNotOpen…`.
5. **Niedrig, zerstörendes Werkzeug:** Gewählt wurde die **kleinere Änderung**: `CLEAR_CLIPBOARD` (leert Verlauf, Tresor und Zwischenablage mit einem Tipp) steht nur im Raster, wenn der Nutzer es vorher in einer Liste hatte (Leiste, alte Leistenliste, angeheftete,
   `BarTools.DESTRUCTIVE`); keine Bestätigungs-Pille. Alle anderen Pillen geprüft: `INCOGNITO`, `AUTOCORRECT`, `ONE_HANDED`, `FLOATING`, `SPLIT` schalten zurück, `UNDO`/`REDO`/`CUT`/`PASTE` sind rückgängig zu machen, `DESIGN`/`SETTINGS`/`PROMPTS`/`CHAR_ART`/`AGENT`/`SKILL_n`/`DICTATE` öffnen
   Fenster oder gehen durch ihre eigene Freigabe, `BACKGROUND_GATHERING` (Daten sichern oder verwerfen) wie in den Einstellungen erst nach der ersten Nutzung. Test `FixedBarTest.theClipboardClearingToolIsOnlyInTheGrid…`.
6. **Niedrig, Einstellungen:** (a) `FlatPreset` setzt und sichert `agent_bar_tools` (seine vier Werkzeuge; das Zurücksetzen holt die vorherige Leiste oder entfernt den Wert), `isApplied()` sieht es. (b) `pinKey` gibt `false` zurück und ändert keine der beiden Listen, wenn die feste Leiste voll ist; die Skill-Seite und
   der Dialog zeigen „Die Leiste ist voll“ und lassen den Schalter aus. (c) `isKeyPinned` zählt in der festen Leiste nur die Leiste: ein im Anpassen-Modus herausgenommenes Werkzeug gilt nicht mehr als angeheftet. (d) Ein leerer oder zerstörter `agent_bar_tools` (ein Eintrag nicht
   `NAME:true`/`NAME:false`) fällt auf die Berechnung zurück, nicht auf eine leere Leiste, und wird nicht überschrieben, bis der Nutzer bearbeitet (`BarTools.parse` gibt null). Tests: `theFlatPresetSetsTheBar…`, `pinningAKeyToAFullBar…`, `aKeyTakenOutOfTheBar…`, `aGarbledStoredBar…`, `BarToolsTest.parsingLimits…`.
7. **Niedrig, verstecktes VOICE:** Plätze zählen sichtbare Werkzeuge, `BarTools.move/insert` die ganze Liste: Bei verstecktem `VOICE` in der Mitte landete ein Ablegen um eine Stelle zu weit links. `BarEditor.listIndexForSlot` rechnet Platz in Listenstelle um, `shift`/`canShift` überspringen
   versteckte Werkzeuge (auch die Screenreader-Aktionen). Tests: `BarEditModeTest.aHiddenVoiceKeyInTheList…` (Einfügen, Verschieben, „Nach rechts“), `BarEditorTest` (3 neue).
8. **Niedrig, Bericht und linke Taste:** (a) Der Bericht für die Diagnose sagt jetzt „Werkzeugleiste“, sobald Werkzeuge über vorhandenem Inhalt stehen (auch erzwungen, z. B. „automatisch zeigen“), und meldet die verdeckten Chips/Pille dann nicht als sichtbar; die linke Taste meldet nach dem Umschalten neu
   (Aufdecken zählt als neuer Inhalt, weil `LastField` ein Aufdecken sonst nie annimmt). (b) Solange die letzten Emojis (flacher Stil) laufen, ist die linke Taste „Alle Werkzeuge“ und öffnet das Raster (vorher „Werkzeuge zeigen“ ohne sichtbare Wirkung). Tests `theDiagnoseReportMatchesWhatIsOnScreen`, `whileTheRecentEmojisShow…`.
9. **Niedrig, Kosten je Tastendruck:** `toolGrid()` sucht je Wurzel-View einmal (`BarCounters.gridLookups`), Beschreibungen aus Zwischenspeichern (`labelOf`, `unavailableLabelOf`), `FixedBar.arrange` nur bei Änderung der Sprachtaste und beim Neubau der Plätze, die linke Taste setzt Text und Hintergrund nur bei Änderung.
   Test `FixedBarTest.aStripUpdateWhileTypingBuildsLooksUpAndArranges…`: nach dem Anwärmen 60 Aktualisierungen, alle vier Zähler (Suche, Neubau, Anordnung, Textabrufe) bleiben 0.
10. **Niedrig, Ablage in Zahlenfeldern:** `PROMPTS` ist wie `PromptsKey.shown` (Komma-Popup) auch in Zahlenlayouts abgedunkelt (`BarTools.NOT_IN_NUMBER_LAYOUTS`, Probe `numberLayoutProbe` aus `KeyboardSwitcher`); `CHAR_ART` bleibt nach der Regel seines Popups (`CharArtKey.popupKeys`, ohne Zahlenregel) verfügbar. Test `theStoreIsDimmedInANumberLayout…` (Leiste und Raster).
- **Geänderte Erwartungen:** keine bereits vorhandenen über die vier genannten hinaus. Geändert wurden nur eigene Tests dieser Etappen: (i) `FixedBarTest` Raster listet jetzt ohne `CLEAR_CLIPBOARD` (37 statt 38 Pillen mindestens); (ii) `theFlatPresetKeepsItsThreeTools…` erwartet jetzt den vom Preset geschriebenen Wert statt „nichts geschrieben“;
  (iii) `BarToolsTest.parsing…` (Junk-Einträge): ein kaputter Eintrag macht den Wert unbrauchbar (null) statt ignoriert zu werden, ein unbekannter Name wird weiter ignoriert; (iv) `InputLogicTest.theChipsReplaceTheToolsOfTheFixedBar…`: nach „Werkzeuge zeigen“ bleiben die Werkzeuge bei Bereichsänderungen (klebrig, Punkt 1), die Chips kommen mit dem Pfeil zurück.
- **Rot belegt:** 14 Stellen absichtlich kaputt gemacht (klebrige Wahl, `parent === toolbar`, `onFieldStarted`, Sperrprüfung, zerstörendes Werkzeug im Raster, Preset ohne Leiste, `pinKey` ohne Grenze, `isKeyPinned` wie vorher, `parse` ohne Prüfung des Eintrags, Platz statt Listenstelle,
  Bericht mit `toolsChosen`, linke Taste ohne Emoji-Regel, Raster-Suche ohne Zwischenspeicher, Zahlenlayout ignoriert): von 75 Tests (`BarEditModeTest` 16, `BarToolsTest` 12, `FixedBarTest` 25, `BarStateTest` 8, `BarEditorTest` 12 und die zwei neuen `InputLogicTest`) schlugen 18 fehl, jede der 14 Stellen von mindestens einem Test; danach alle grün.
- **Lauf auf dem Endstand (`:app:testDebugUnitTest`, 150 Dateien):** 1927 Tests, 8 Fehler: die 7 bekannten (fünf `XLinkTest`, `InputLogicTest.insertLetterIntoWordHangulFails`, `StringUtilsTest.detectEmojisAtEndFails`) und `UpdatePromptsTest.theNotesOfThisBuildAreEmbedded…`, das nur rot war, weil
  `release-notes/next.md` während des Laufs geändert wurde (das Asset entsteht beim Bauen); nach dem Lauf einzeln wiederholt (`UpdatePromptsTest` und `FixedBarTest`, 33 Tests): grün.
- **Ungeprüft:** wie bei 85/86 alles Sichtbare und echte Finger; dass die Griffe einer Markierung die Werkzeuge in einer echten App wirklich stehen lassen (Robolectric simuliert Bereichsänderungen); wie das Raster bei klebrigen Werkzeugen erreicht wird (Langdruck auf den Pfeil, nicht ausprobiert).

## Etappe 86 — Leiste in der Tastatur anpassen (2026-11-20)

**Auf dem Gerät nichts geprüft, und Ziehen mit dem Finger wurde nie ausgeführt.** Die Drags sind **simuliert**: Eine View ohne Fenster kann
`startDragAndDrop` nicht ausführen (kein `ViewRootImpl`); die Tests ersetzen darum den Starter der Leiste (`SuggestionStripView.dragStarter`),
nehmen den Zustand, den sie bekommt, und schicken echte `DragEvent`-Objekte (STARTED, ENTERED, LOCATION, EXITED, DROP, ENDED) an den Zuhörer der Leiste und
des Rasters (nicht durch `ViewGroup.dispatchDragEvent`, das ohne Fenster nicht läuft). Ob das System diese Ereignisse wirklich so sendet, ob die
Schatten-Ansicht aussieht, ob Halten und Ziehen sich gut anfühlt und ob die Pillen im Raster das Halten nicht mit dem Scrollen verwechseln, ist ungeprüft.

- **Entscheidungen:** (1) **Gespeichert wird beim Loslassen**, jedes Ablegen schreibt sofort `agent_bar_tools`; das Häkchen beendet nur den Modus und schließt das Raster.
  Ein Ziehen, das nicht mit einem Ablegen auf Leiste oder Raster endet (Tastatur geschlossen, Finger woanders), speichert nichts (`BarEditor.dragEnd`, `onKeyboardHidden`).
  (2) Das Anpassen ist **überall** möglich, wo die Leiste steht, auch in Passwortfeldern und im Inkognito-Modus: es liest und schreibt nichts im Feld, nur die Einstellung; gedimmte
  Werkzeuge lassen sich dort verschieben und herausnehmen, laufen aber nie. Bei gesperrtem Gerät gibt es die Leiste nicht. (3) Langdruck auf einen Platz startet den Modus nur bei
  Werkzeugen **ohne eigene Langdruck-Aktion** (Textaktionen, Einstellungen, Ablage, …); Rückgängig (Wiederholen), Zwischenablage (Einfügen), Pfeile (Wiederholen) behalten ihre
  Aktion, sonst gäbe es sie nicht mehr. Dazu: Langdruck auf den Raster-Knopf und der Knopf „Anpassen“ im Raster. (4) Im Anpassen-Modus sind Pillen von Werkzeugen, die in der
  Leiste liegen, gedimmt; Tippen auf eine Pille legt ans Ende oder nimmt heraus, Tippen auf einen Platz nimmt heraus (die Aktion des Werkzeugs läuft nie).
- **Zuordnung des Ziehens:** ein neues Werkzeug (noch nicht in der Leiste) wird vor dem ersten Ereignis hinter alle Plätze eingefügt, deren Mitte links vom Finger liegt
  (`FixedBar.insertionIndexAt`), danach und beim Verschieben im Rahmen der **nächste** Platz der angezeigten Leiste (`slotIndexAt`). Die Mitten werden aus der Anzahl
  und der Breite der Zeile **gerechnet** (`FixedBar.slotCentres`), nicht aus den Views: Beim Ziehen werden die Plätze bei jedem Ereignis neu gebaut und sind bis zum
  nächsten Layout-Durchlauf noch nicht gelegt (gefunden im ersten Lauf: ein Platz mit Breite 0 ergab immer Platz 0).
- **Tests** (`AT/BarEditModeTest.kt` 13, `CT/BarEditorTest.kt` 9, alle grün): Einstieg über „Anpassen“ (Hinweis, Umrandungen, Häkchen, Pillen in der Leiste gedimmt, nichts geschrieben),
  Langdruck auf Platz mit und ohne eigene Aktion und auf den Raster-Knopf, deutsche Texte, Einfügen aus dem Raster mit sichtbarem Platzmachen vor dem Loslassen und Speichern **genau
  einmal** beim Loslassen (danach sechs Werkzeuge: kompakte Reihe), Verschieben in der Leiste, Herausziehen (verschwindet schon beim Verlassen der Leiste, gespeichert erst beim Ablegen auf dem Raster),
  Ziehen ohne Ablegen (nichts gespeichert, Leiste wie vorher), Tastatur während des Ziehens geschlossen (kein Modus, nichts gespeichert, ein spätes Ablegen wirkt nicht), nach Ablegen und Schließen
  und in einer neuen Leiste noch da, volle Leiste (neuntes Werkzeug abgelehnt, Zeile im Raster sagt es, danach wieder Platz), Tippen statt Ziehen, Aktionen für Screenreader (Zur Leiste hinzufügen, Aus der Leiste
  entfernen, Nach links, Nach rechts, jeweils nur wo sinnvoll, und sie speichern), dieselbe gespeicherte Reihenfolge wie die Einstellungen (Dialog-Format, Eintrag in `createToolbarSettings`), Passwortfeld.
  Das reine Modell (`BarEditor`, `BarTools`): Einfügen an einem Platz, Entfernen, Verschieben, Grenze 8, Speicherformat, Umzug (`BarToolsTest`, siehe 85).
- **Rot belegt (Sammellauf):** Sechs Stellen absichtlich kaputt gemacht (Speichern schon beim Ziehen, `onKeyboardHidden` ohne `exitEdit`, `BarEditor.dropOnGrid` nimmt nie heraus, `toggle` nimmt nie heraus, Langdruck auf
  einen Platz ohne eigene Aktion startet den Modus nicht, `dragEnd` löscht die Vorschau nicht): Von 22 Tests (`BarEditModeTest` 13, `BarEditorTest` 9) schlugen 10 fehl (6 und 4); fünf der sechs Stellen sind je durch mindestens einen Test allein belegt. Die zweite
  (Schließen ohne `exitEdit`) ist doppelt gesichert: Das Schließen des Rasters beendet den Modus ebenfalls (`onClosed`), ein Test hängt nur an der ersten Stelle; sie ist also nicht einzeln belegt. Danach alle grün.
- **Lauf auf dem Endstand (nach allen Änderungen beider Etappen, `:app:testDebugUnitTest`, 150 Testdateien, ~25 min mit Wartezeit):** **1906 Tests, 7 Fehler, alle bekannt:** die fünf geerbten
  (`InputLogicTest.insertLetterIntoWordHangulFails`, `StringUtilsTest.detectEmojisAtEndFails`, `XLinkTest.layoutsLinks`, `readmeLinks`, `knownDictionaries`) und die zwei der Cloud-Umgebung
  (`XLinkTest.layoutsLinksInternal`, `otherLinks`, HTTP 403 des Netzwerkfilters). Neue Tests dieser Runde (alle grün): `FixedBarTest` 16, `BarEditModeTest` 13, `BarToolsTest` 10, `BarEditorTest` 9, `BarStateTest` 6 (54);
  `InputLogicTest` 308 (ein neuer Test der festen Leiste), `FlatStyleRenderTest` 6 (ein neuer), `SettingsBarAreaTest` 12, `FlatMenuTest` 6, `LastFieldTest` 19, `RgbLightingRenderTest` 30. `agent-core` nicht berührt, nicht gelaufen.
- **Ungeprüft:** alles Sichtbare und das echte Ziehen mit dem Finger; Auswahl-Verhalten von Halten gegen Scrollen im Raster (Android startet ein Ziehen aus einem Langdruck, das Scrollen des Rasters kann
  mit einem Ziehen nach oben/unten konkurrieren); wie die Schatten-Ansicht einer Pille aussieht; der Fall, dass die Tastatur im Ziehen neu gebaut wird.

## Etappe 85 — Leiste wie Gboard: feste Plätze und Raster aller Werkzeuge (2026-11-20)

**Auf dem Gerät nichts geprüft.** Nachweis: Robolectric (echte `SuggestionStripView`, `ToolGridView`, `LatinIME`), reine JVM-Tests des Modells.

- **Bestandsaufnahme gelesen und am Code geprüft** (`docs/RUNDE3-BESTANDSAUFNAHME.md` Abschnitt 2): **Richtig:** Aufbau der Leiste (`suggestions_strip.xml`, `SuggestionStripView`), `ToolbarMode` mit Standard EXPANDABLE, Flat-Zweig (`FlatStrip`, `FlatMenuView`) mit Raster-Taste, gleichmäßiger Verteilung und Kreis, die Rangfolge der Chips
  (`setSuggestedWords`, `setNeutralSuggestionStrip`), `auto_show_toolbar`/`auto_hide_toolbar` (beide aus), Tests und `STRIP_FIXED` im Gerätetest. **Falsch oder zu ergänzen:** (a) Das Flat-Menü ist im Flat-Stil nur über die linke Taste erreichbar, und die ist nur im
  Modus EXPANDABLE sichtbar (`toolbarExpandKey.isVisible = toolbarIsExpandable`): in keinem anderen Modus gab es das Menü je; „andere Modi unverändert“ lässt es also nur noch hinter einem Schalter zurück (siehe unten). (b) „Mikrofon rechts im Kreis“ ist im Flat-Stil die **letzte angeheftete** Taste
  (Diktat), im Standard ist die angeheftete Taste die Textaktionen-Taste; die Spracheingabe (`VOICE`) steht im Standard mitten in der Toolbar. (c) Es gibt keine Werkzeuge „Ablage“, „Zeichen-Kunst“ und „Design“ als `ToolbarKey`, nur als Tastencodes (`AGENT_PROMPTS`,
  `AGENT_CHAR_ART`) und als Pille des Flat-Menüs; sie sind jetzt Werkzeuge. „Größe ändern“ gibt es nirgends als Werkzeug und ist nicht erfunden. (d) Die Leiste meldet der Diagnose (`LastField`) „Werkzeugleiste offen“; die neutrale feste Leiste (Werkzeuge) musste als leer gemeldet werden, sonst zeigte
  der Update-Chip (`UpdateOnOpen.refresh`) nichts mehr (gefunden im ersten Vollauf, `InputLogicTest.updateChipAppearsAtOnce…`). (e) Skill-Tasten-Schalter und „Skill-Tasten anheften“ schrieben nur die alte Liste der angehefteten Tasten.
- **Gebaut:** siehe `docs/ARCHITECTURE.md` → „Feste Leiste“. Zustandsmaschine (`BarState`), Zuordnung der Modi (nur EXPANDABLE, Schalter „Feste Leiste wie Gboard“ unter Leiste & Befehle → Knöpfe wählen und sortieren, Standard an; aus = die alte aufklappbare Leiste mit Pfeil, angehefteten Tasten und im flachen Stil dem Menü, als
  Rückweg, weil nichts auf einem Gerät gesehen wurde), Umzug aus den alten Einstellungen (`BarTools.migrate`, schreibt nichts), Dimmen statt Entfernen, Raster mit allen Werkzeugen.
- **Was beim Owner nach dem Update in der Leiste liegt** (Berechnung, `BarToolsTest`, `FixedBarTest.aUserWhoNeverCustomised…`): Wenn er den Modus und die Reihenfolge nie geändert hat (Annahme): Textaktionen, Einstellungen, Zwischenablage, Rückgängig und die Mikrofon-Taste (Spracheingabe, nur wenn sein Telefon eine hat; sonst vier Werkzeuge),
  ganz rechts im Kreis; im Raster stehen Wiederholen, Wort markieren, Kopieren, Einfügen, Cursor-Pfeile und alles andere. Hat er „Flacher Look“ angewendet: Zwischenablage, Emoji, Textaktionen und Diktat im Kreis (wie vorher). Hat er die Leiste in den Einstellungen sortiert: seine ersten fünf plus die angehefteten.
- **Tests:** `FixedBarTest` 16 (Geometrie für 0, 1, 2, 3, 4, 5, 6 und 8 Werkzeuge im Standard- und im flachen Stil: Mitten gleichmäßig von Rand zu Rand und symmetrisch, gleiche Plätze für gleiche Anzahl bei anderen Werkzeugen, kompakte Größe ab 6, Kreis nur bei der letzten Mikrofon-Taste, keine `HorizontalScrollView`, Raster-Knopf links; Zustandsmaschine an der echten Leiste; Raster listet alle Werkzeuge und führt das getippte mit dem Code seiner Taste aus; Umzug aus drei Einstellungen; Dimmen im Passwortfeld; andere
  Modi unverändert; Schalter aus gibt die alte Leiste zurück), `BarToolsTest` 10, `BarStateTest` 6 (rein, ohne Robolectric). Läufe: Zielläufe `helium314.keyboard.agent.*`-Klassen der Leiste/Menü/Zwischenablage/Einstellungen plus `InputLogicTest` (17 Dateien, 527 Tests, 1 Fehler: der geerbte `insertLetterIntoWordHangulFails`), Vollauf vor den Korrekturen: 148 Dateien, 1880 Tests, 11 Fehler = 7 bekannte (die fünf geerbten und die zwei 403 der Cloud) und 4 neue
  (siehe unten, alle behoben).
- **Geänderte Erwartungen (jede Zeile mit Grund; nichts Sicherheitsrelevantes abgeschwächt):**
  1. `SettingsBarAreaTest` Zeile mit „Ausklappbar, angeheftete Knöpfe bleiben“ → „Feste Leiste, Vorschläge beim Tippen“: der Hinweis der Karte „Tasten + Vorschläge“ (`agent_bar_mode_expandable_hint`) war nicht mehr wahr.
  2. `FlatMenuTest.leftStripKeyTogglesTheMenuAndAnyToolbarKeyClosesIt`: drei Zeilen am Anfang schalten „Feste Leiste“ aus; die Behauptungen sind unverändert. Das Flat-Menü gehört zur alten Leiste.
  3. `FlatStyleRenderTest.symbolPagesShowRecentEmojisInsteadOfTheTools`: jetzt Hilfsfunktion mit `fixedBar`; die alte Fassung läuft als `…InTheOldBar` mit allen alten Behauptungen; in der festen Leiste ist nur die Zeile „angeheftete Tasten (Diktat) bleiben sichtbar“ anders: `pinned_keys` ist GONE (das Diktat ist eines der Werkzeuge,
     die die Emojis ersetzen).
  4. `InputLogicTest.theChipsNeverCloseAToolbarTheUserHasOpen`: läuft mit `FIXED_BAR = false` (alte Leiste, alle Behauptungen unverändert); dazu neu `theChipsReplaceTheToolsOfTheFixedBarAndTheLeftKeyBringsTheToolsBack` (P361 „eine offene Werkzeugleiste verdeckt die Chips“ gilt in der festen Leiste nicht mehr: Chips ersetzen die Werkzeuge).
  Nicht geändert, laufen aber (gleiche gemessene Positionen): `FlatStyleRenderTest.stripShowsFiveEvenlySpacedButtonsWithTheLastOneInACircle` (Mitten 75,5 / 338 / 600 / 861 / 1124,5 px, Kreis, Pixelfarben), `RgbLightingRenderTest`, `FlatStyleTest`, `FlatClipboardTest`, `LastFieldTest`, `SettingsTypingAreaTest`.
- **Rot belegt (Sammellauf):** Sechs Stellen absichtlich kaputt gemacht (`BarState.onLeftKey` ohne Wechsel, `BarTools.migrate` ohne Mikrofon-Verschiebung, `BarTools.isUnavailable` immer falsch, `BarTools.insert` ohne Grenze 8, `setSuggestions` immer Inhalt, linke Taste ohne gleiche Breite): von 41 Tests (`FixedBarTest` 16, `BarToolsTest` 10, `BarStateTest` 6, `BarEditorTest` 9)
  schlugen 13 fehl (BarToolsTest 4, FixedBarTest 6, BarEditorTest 1, BarStateTest 2), je Stelle mindestens einer; danach alle grün. Zusätzlich war die Geometrie im ersten Lauf von selbst rot (kompakte Reihe: linke Taste 40 dp gegen Werkzeuge 30 dp, Abstand 171 gegen 175 px), daraus folgt „linke Taste so breit wie ein Werkzeug“.
- **Gerätetest-Skript** (`tools/devicetest/devicetest.py`, `py_compile` bestanden, nicht gelaufen): `STRIP_FIXED` um die Beschreibungen der linken Taste ergänzt („Alle Werkzeuge“, „All tools“, „Werkzeuge zeigen“, „Show tools“, „Alle Werkzeuge schließen“, „Close all tools“), neu `STRIP_TOOL_IDS` und eine Bedingung in `strip_nodes`
  (Werkzeug-Knöpfe tragen die Kennung `agent_bar_tool`, die linke Taste `suggestions_strip_toolbar_key`): sonst gälten die Werkzeuge in der neutralen Leiste als „Wortvorschlag“ (`wait_for_suggestions`, `tap_in_strip`). Szenarionamen unverändert; die Szenarien prüfen dasselbe (Wörter, Zwischenablage-Pille, Autofill-Chips, Passwortfeld).
- **Ungeprüft:** alles Sichtbare (Größe und Lage der Symbole, Kreis, Farben in den vom Owner eigenen bunten Stilen), das Verhalten auf dem Telefon des Owners (Modus vermutlich Standard), die Rangfolge der Chips live (nur die vorhandenen Robolectric-Tests), Querformat (Leistenhöhe 36 dp: die linke Taste ist dort 36 dp hoch statt 40), kleine Bildschirme mit acht Werkzeugen (30 dp breite Knöpfe: bei 320 dp bleiben sechs dp Abstand), RTL.

## Etappe 84 — Symbole ohne Verzögerung (2026-11-20)

- **Prüfer (lesend, höchste Stufe, 2026-11-20):** kein Befund ab mittlerer Schwere; Urteil „für eine täglich
  benutzte Tastatur vertretbar“ (nur gelesen, nichts ausgeführt). Offen, nicht behoben: (1) mit „Leiste
  automatisch zeigen“ und „automatisch ausblenden“ (beide anfangs aus) verschwindet die Leiste bei einem schnell
  getippten Trennzeichen erst mit den Vorschlägen des nächsten Worts; (2) TalkBacks gemerkte Autokorrektur wird
  auf diesem Weg nicht mehr aufgefrischt; (3) die 41 Vergleichsabfolgen laufen nur in einem normalen Textfeld mit
  Standardeinstellungen (keine Passwort-, Inkognito-, Markierungs-, Gesten-, Popup-Tasten-Fälle), und im
  Schnelltipp-Weg wird nur das Textfeld verglichen, nicht die Leiste. Nur am Gerät prüfbar: der spürbare Gewinn
  und Apps, die Änderungen verzögert übernehmen (Browser, Compose, Flutter).

**Auf dem Gerät nichts geprüft, und nichts auf einem Telefon gemessen.** Nachweis: Robolectric mit echter `LatinIME`, echter `SuggestionStripView`, echter Vorschlags-Thread,
Schattenverbindung des Editors; gezählt wird Arbeit (Aufrufe, Schritte), nicht Zeit. Die Zeiten der Tabelle unten sind nur zum Einordnen und nicht geprüft.

- **Was gemessen wurde (vor jeder Änderung, `SymbolLatencyTest.theWorkTable`, Messwerkzeug: ARCHITECTURE → Etappe 84):** je Taste die Aufrufe der Tastatur in den Editor (Lesen, Schreiben,
  `beginBatchEdit`/`endBatchEdit`), Wartezeiten auf den Vorschlags-Thread, Umbauten der Leiste, geprüfte Chip-Quellen, Aufrufe des Zwischenablage-Dienstes und gebaute Pillen, jeweils mit der Angabe,
  ob der Batch des Editors offen war. Die Wörterbuchantwort ist eine kleine Wortliste (`TypingRig`), die Autokorrektur („teh“ wird „the“) läuft durch das echte `Suggest`.
- **Befund 1 (die Ursache):** 23 von 37 ASCII-Symbolen (`! " & ( ) * + , . / : ; < = > ? [ ] _ { | } °`) beenden ein Wort (`handleSeparatorEvent`), 14 (`# $ % ' - @ \ ^ ` ~ € £ ¥ §`) bleiben im Wort
  und kosten wie ein Buchstabe. Bei den 23 baute die Tastatur die neutrale Leiste (`setNeutralSuggestionStrip`: 5 Chip-Quellen, dann `setSuggestedWords` mit weiteren 4, Leistenumbau; mit Pille
  Dienstaufruf und Inflate) **innerhalb** des Batches der Eingabe: 11 Schritte zwischen Zeichen und `endBatchEdit()`, bei einem Buchstaben und beim Leerzeichen 0. Im Framework gelesen (Bytecode von Android 16,
  `TextView.handleTextChanged`: `updateAfterEdit()` nur bei `mBatchEditNesting == 0`): Ein `EditText` zeichnet das Zeichen erst, wenn der Batch endet; die Zeit der Leiste lag also zwischen Tippen und Anzeige.
  Das gilt für `EditText`, nicht gelesen für WebView und Compose. Der Commit selbst stand schon vor der Leiste (`commitCodePoint` vor `setNeutralSuggestionStrip`); dass er nicht angezeigt wurde, lag am offenen Batch.
- **Befund 2:** Zeichen wie `-`, `@`, `1` nach einem Leerzeichen lasen nach dem Commit noch zweimal das Textfeld (`getWordAtCursor`, `getTextBeforeCursor`/`getTextAfterCursor`), ebenfalls im Batch (Anfragen an die App, die im Editor warten).
- **Befund 3:** Mit sichtbarer Zwischenablage-Pille fragte `getClipboardSuggestionView` den Dienst zweimal (`primaryClip`, dann `isClipSensitive` noch einmal; im flachen Stil dreimal) und inflatete die Pille bei jedem Trennzeichen neu.
- **Befund 4:** Kommt ein Trennzeichen früher als 100 ms nach dem Buchstaben, wartet der Hauptthread synchron auf den Vorschlags-Thread (`commitCurrentAutoCorrection`, bis `GET_SUGGESTED_WORDS_TIMEOUT`, 200 ms im Release),
  und baute dafür die Leiste mit den Wörtern des Wortes, das im selben Zug festgeschrieben und durch die neutrale Leiste ersetzt wird: 6 Schritte vor dem Zeichen. Das Warten selbst bleibt (die Autokorrektur hängt daran, Kommentar im Code).
- **Nicht symbolspezifisch (gemessen, nicht geändert):** das Warten auf den Vorschlags-Thread 100 ms nach jedem Buchstaben und jedem Leerzeichen (`wait 1`, 6 bis 12 Schritte), die zweifache Prüfung von Befehls-, Symbol- und Auswahl-Chips je neutraler Leiste (zweite Runde nach `mSuggestedWords`, siehe P371),
  `getTextAfterCursor` vor dem ersten Zeichen eines Wortes (`isCursorTouchingWord`, eine Anfrage an die App, auch bei Buchstaben).

Arbeit der Hauptthread-Schritte je Taste, vorher → nachher (Schritte = Lesen, Chip-Quellen, Leistenumbauten, Wartezeiten, Dienstaufrufe; „Batch“ = zwischen Zeichen und `endBatchEdit()`, „vor“ = vor dem Zeichen,
„danach“ = nach dem Ende des Batches, „später“ = die verzögerte Aktualisierung nach 100 ms):

| Fall | Lesen (App) | Warten | vor dem Zeichen | im Batch | danach | später |
| --- | --- | --- | --- | --- | --- | --- |
| a Buchstabe im Wort (hel+l) | 0 | 0 | 0 | 0 | 0 | 6 (1 Warten) |
| b Buchstabe am Wortanfang (hello_+w) | 1 | 0 | 1 | 0 | 0 | 6 (1 Warten) |
| c Leerzeichen nach Wort | 0 | 0 | 0 | 0 | 0 | 12 (1 Warten) |
| d `.` nach Wort (auch `,` `!` `(`) | 0 | 0 | 0 | **11 → 0** | **0 → 11** | 0 |
| e `@`, `-` nach Wort (bleiben im Wort); `@`/`-` auf der Symbolseite | 0 | 0 | 0 | 0 | 0 | 6 (1 Warten) |
| e' `(` nach Wort | 0 | 0 | 0 | **11 → 0** | **0 → 11** | 0 |
| f `.` nach Leerzeichen | 0 | 0 | 0 | **11 → 0** | **0 → 11** | 0 |
| f `-` nach Leerzeichen | 3 | 0 | 1 | **2 → 0** | **0 → 2** | 12 (1 Warten) |
| f `@` nach Leerzeichen (Befehls-Chips) | 0 | 0 | 0 | 0 | 0 | 4 |
| g zweites Symbol (`hello-` + `-`, `hello@` + `-`) | 0 | 0 | 0 | 0 | 0 | 6 |
| schnell: `.` unter 100 ms nach dem Buchstaben | 0 | 1 | **6 → 1** | **11 → 0** | **0 → 11** | 0 |
| schnell: Leerzeichen unter 100 ms | 0 | 1 | 6 | 0 | 0 | 12 |
| Autokorrektur `teh` + `.` | 0 | 0 | 0 | **11 → 0** | **0 → 11** | 0 |
| h Pille, `.` nach Wort | 0 | 0 | 0 | **9 → 0** | **0 → 8** | 0 |
| h Pille, `-` nach Leerzeichen | 3 | 0 | 1 | **2 → 0** | **0 → 2** | 10 → 9 |
| i Werkzeugleiste offen, `-` nach Leerzeichen | 3 | 0 | 1 | **2 → 0** | **0 → 2** | 12 |

- **Zwischenablage-Pille:** Dienstaufrufe je gebauter Pille 2 → 1 (Spalte nicht in der Tabelle; `theClipboardPillIsReadOnceAndBuiltOncePerStrip`); eine Pille wird weiter je Trennzeichen neu gebaut (1 Inflate), das Behalten zwischen zwei Tasten ist nicht gebaut (ROADMAP).
- **Zeiten (nur Einordnung, Robolectric auf der Entwicklermaschine, Median von 200 Läufen nach 30 Vorläufen, der Editor antwortet sofort):** Taste hoch, Buchstabe im Wort 0,13 ms; Buchstabe am Wortanfang 0,12 ms; Leerzeichen 0,30 ms;
  `.` nach Wort 0,40 ms (vorher 0,57 ms, im Rauschen: die Arbeit ist insgesamt dieselbe, sie liegt nur nach dem Batch); `-`/`@` im Wort 0,02 bis 0,05 ms; `.` mit sichtbarer Pille 1,9 ms. Der Gewinn
  (der Editor zeichnet früher) ist in einem Test ohne zweiten Prozess nicht zu sehen und nicht gemessen.
- **Rangfolge der Kosten je Taste (Hauptthread, ohne Binder):** Trennzeichen mit sichtbarer Pille ≫ Trennzeichen ohne Pille > Leerzeichen > Buchstabe > Symbol, das im Wort bleibt.
- **Geändert:** `InputLogic.java` (Felder, `onCodeInput` nach `endBatchEdit`, `setNeutralStripAfterBatch`/`flushNeutralStrip`, `handleSeparatorEvent`, `commitCurrentAutoCorrection`/`performUpdateSuggestionStripSync` mit `showOnStrip`),
  `ClipboardHistoryManager.kt` (`isClipSensitive` liest nicht selbst), Zählstellen (`TypingPerf.work` in `LatinIME.java`, `SuggestionStripView.kt`, `AsyncResultHolder.java`, `ClipboardHistoryManager.kt`). Zeilen: ARCHITECTURE → Etappe 84.
  **Nicht geändert:** `RichInputConnection.java`, `PointerTracker.java`, Autokorrektur, Lernen, Doppelleerzeichen-Punkt, Großschreibung nach Satzende, Rücktaste-macht-rückgängig.
  Ein Versuch, die zweite Runde der Chip-Quellen je neutraler Leiste zu überspringen, wurde zurückgenommen (P371): `screenshotChipKeepsTheAppsCompletionsAndInlineAutofill` wurde rot.
- **Gleichheit des Editorinhalts:** `TypingEquivalenceTest` vergleicht 41 Tippfolgen (Wörter, Tippfehler, die korrigiert werden, Zeichen jeder Art, Leerzeichen, Rücktasten, Doppelleerzeichen) je in zwei Weisen (nach jeder Taste läuft die
  verzögerte Aktualisierung; die nächste Taste kommt davor) mit den Aufzeichnungen aus dem Stand vor der Etappe (`src/test/resources/stage84/typing-transcripts.txt`: Text, Rest der Komposition, jeder
  Schreibaufruf in den Editor mit seinem Text in der Reihenfolge, bei Folgen ohne Rücktaste im normalen Tempo auch die Wörter der Leiste): gleich. Vor den Änderungen aufgenommen, auf dem Stand mit den Änderungen grün.
  Dazu: `InputLogicTest` 307 Tests, ein Fehler, das geerbte `insertLetterIntoWordHangulFails` (keine geänderte Erwartung), `SuggestTest` 63 grün.
- **Neue Tests** (`SymbolLatencyTest` 8, `TypingEquivalenceTest` 3, beide `T/latin/`): `aSeparatorsStripWorkRunsAfterTheBatchEditEnds` (`. , ! (` nach Wort und nach Leerzeichen: nichts vor dem Zeichen, 0 im Batch, die Leiste genau einmal gebaut, danach),
  `aSymbolThatStartsAWordDoesItsReadsOutsideTheBatch` (`- @ 1 # _` nach Leerzeichen: keine Lesezugriffe im Batch, weiter 3 Lesezugriffe), `aSeparatorTypedBeforeTheDelayedUpdateDoesNotBuildTheStripItReplacesAnyway`,
  `theClipboardPillIsReadOnceAndBuiltOncePerStrip`, `theWorkTable`, `theSymbolSurvey`, `theWallClockProbe` (nur Datei, kein Assert), `theRigTypesLikeAFinger`; `theEditorTranscriptsAreTheOnesRecordedBeforeStage84`,
  `theTranscriptsAreTheSameEveryTime`, `theSequencesDoSomething` (prüft, dass die Aufzeichnung Korrekturen, Punkt statt Doppelleerzeichen und das Zurückholen mit der Rücktaste enthält).
- **Rot belegt (auf dem Stand vor der jeweiligen Änderung, Gradle-Lauf mit den neuen Tests):** `aSeparatorsStripWorkRunsAfterTheBatchEditEnds`: „hello.: no strip work inside the batch … expected:<0> but was:<11>“ (Folge `|beginBatchEdit |commitText |commitText |STRIP_NEUTRAL |CHIPS_COMMAND … |endBatchEdit`);
  `aSymbolThatStartsAWordDoesItsReadsOutsideTheBatch`: „hello - / |beginBatchEdit |getTextAfterCursor |commitText |getTextBeforeCursor |getTextAfterCursor |endBatchEdit expected:<0> but was:<2>“;
  `theClipboardPillIsReadOnceAndBuiltOncePerStrip`: „one call to the clipboard service, not one more for the mark … expected:<1> but was:<2>“;
  `aSeparatorTypedBeforeTheDelayedUpdateDoesNotBuildTheStripItReplacesAnyway`: „.: only the neutral strip is made … expected:<1> but was:<2>“. Ein fünfter Test (jede Chip-Quelle genau einmal) wurde mit der zurückgenommenen Änderung gestrichen.
- **Lauf auf dem Endstand (`:app:testDebugUnitTest`, alle, 19 Minuten):** 147 Dateien, 1861 Tests, 7 Fehler, alle nicht aus dieser Etappe: `XLinkTest` (5: Netz im Prüfrechner gesperrt, 403 vom Proxy), `InputLogicTest.insertLetterIntoWordHangulFails` und `StringUtilsTest.detectEmojisAtEndFails` (geerbt, Name „…Fails“). Nicht gelaufen: `agent-core` (unverändert).
- **Nicht gemessen / ungeprüft:** jede Zeit auf einem Telefon (Xiaomi 15); wie lange die Anfragen an die App wirklich dauern (Binder, Lesen von Text); ob die App des Owners das Zeichen erst nach `endBatchEdit()` zeichnet (nur `TextView` im Framework-Bytecode gelesen); die Wirkung in WebView/Compose-Feldern;
  `onUpdateSelection` je Taste (der Test-Editor meldet keine Auswahländerungen); Tastenvorschau, Haptik und Ton, RGB-Beleuchtung (`RgbLighting` zeichnet über `Choreographer` alle Tasten neu, `view.invalidateAllKeys()`); ein Gerätetest-Szenario
  (der Treiber tippt mit `adb shell input tap` und `time.sleep(0.15)`, ein Abstand von 60 ms ist so nicht möglich; nicht gebaut).
- **Weitere mögliche Ursachen auf dem Gerät (Codestellen, nicht gemessen):** Tastenvorschau erscheint beim Drücken (`MainKeyboardView.showKeyPreview`, 377) und stört das Tippen nicht; das Popup-Timeout für Langdruck ist 300 ms (`Defaults.PREF_KEY_LONGPRESS_TIMEOUT`), ein Tipp wartet nicht darauf;
  „zurück zu Buchstaben“ gibt es nur nach Leerzeichen und Enter auf Symbolseiten (`KeyboardState.onEvent`, `mAlphaAfterSpace`), nicht nach einem Symbol; Haptik und Ton laufen beim Drücken (`hapticAndAudioFeedback`) auf dem Hauptthread; die RGB-Beleuchtung zeichnet je Bild alle Tasten neu.

### Etappe 87, Dritte Nachprüfung (Prüfer: kein Befund ab mittel, Urteil „als Testbuild mit Standard AN“)

**Auf dem Gerät weiterhin nichts geprüft; senkrechtes Randverhalten in WebView-/Compose-Feldern und alles, was das Gefühl betrifft, ist ohne Gerät ungeprüft.** Erledigt wurden die niedrigen Punkte:
- **1 Waagerechte Schritte bei laufendem 2. oder 3. Pfeil:** `CursorTrack.holdForEditor` bei jedem gesendeten Pfeil; ein Schritt, der bei laufendem Pfeil ankäme, startet die Spur neu. Test mit einem Schatten-Editor, der die Cursorstelle erst auf `onUpdateSelection` meldet: Wisch nach oben über mehrere Zeilen und sofort zur Seite: alle 4 Pfeile (1 unterwegs, 3 gemerkt) gehen hinaus, zwischen einem Pfeil und der Antwort liegt nie ein `setSelection`, danach wirken die Schritte auf der letzten Zeile. Rot belegt: ohne Halten und ohne den Schutz meldet der Test den waagerechten Schritt bei laufendem Pfeil.
- **4 Feldstart/Verbergen:** `onCursorTrackEnd(-1)` aus `LatinIME.onStartInputViewInternal` und `onFinishInputViewInternal` gibt jeden Besitz frei. Test: Besitzer ohne Heben, Feldstart (und Verbergen), der nächste Wisch eines anderen Fingers wird beansprucht, nicht verweigert. Rot belegt ohne die zwei Zeilen.
- **5 `getSelectedText` = null:** Markierungslänge aus der erwarteten Auswahl, Text unlesbar statt halbem Fenster. Test (Neubeginn der Spur bei einem Editor mit null): zurück nach rechts verkleinert die Markierung. Rot belegt mit der alten Rechnung.
- **6 Feldwechsel beim Löschwischen:** `deleteSlideField` im Listener (Spur und alter Pfad), `onUpWithDeletePointerActive` löscht nichts in einem anderen Feld; weder `PointerTracker` noch `InputLogic` berührt. Tests für beide Wege, auch „im selben Feld löscht das Heben wie immer“. Rot belegt ohne die Prüfung.
- **2 Wortlaut:** Ein verweigerter Wisch wird verworfen (kein Tipp, keine Wiederholung, kein Langdruck), aber die Taste bleibt bis zum Heben gedrückt gezeichnet und das Heben beendet den Wisch eines älteren Besitzers (HeliBoards `releaseAllPointersOlderThan`; ein Löschwischen löscht dann seine Markierung). KDoc, FEATURES, ANLEITUNG, Hinweise und P425 berichtigt.
- **7 Prüfstand:** Jeder Tipp bekommt eine eigene Aufsetzzeit (der Prüfstand schiebt `ShadowSystemClock` mit der Ereigniszeit; Test: drei Aufsetzzeiten verschieden); ein neuer Tipp desselben Fingers ohne Ende setzt neu an (Listener-Test); `FakeTimer` bricht beim Auslösen eines Langdrucks die Langdruck-Zeitschaltuhren aller Tracker ab, wie `TimerHandler`.
- **Lokal (betroffene Klassen):** siehe Bericht; die volle Suite lief auf GitHub.

## Etappe 83 — Gezeichnete Symbole logisch (2026-11-20)

**Auf dem Gerät nichts geprüft.** Nachweis: JVM-Tests von agent-core und Robolectric.

- **Nachgestellt (vor der Änderung, `InkRecognizer` auf der Entwicklermaschine):** Ein einzelner gerader Strich ergab, je nach Winkel zur Waagerechten: 20° „–“, 30° nichts, **40°, 45°, 55°, 65° „%“**, 75°/90°/110° „|“, 125°/135° nichts, 145°/160° „~“. Ursache: Es gab keine Vorlage für „/“ und „\“, und „%“ (Strich mit zwei Punkten, seit 43 mit Fingervarianten) war die nächste; der Strukturterm kostet je fehlenden Punkt nur 0,30 (zwei Punkte: 0,6 gegen die Annahmeschwelle 1,8). Der Weg über die Nachbartaste (Bestandsaufnahme Abschnitt 3) ist nicht der Grund: Symbole malen läuft nur auf Buchstabenseiten.
- **Prüfung aller Vorlagen (Teilzeichnungen):** Für jede eingebaute Zeichnung (bis 5 Striche) und jede echte Teilmenge ihrer Striche, ergibt die Erkennung ein Symbol, dessen Zeichnungen alle mehr Striche brauchen? Vorher **65 Fälle**: Strich allein → „%“ (aus Pfeilen, ×, ⇒, ≠, ↔, %, ‰), „÷“ nur aus Strich und einem Punkt, „‰“ aus Strich und einem Punkt, „%“ aus Strich und einem Punkt, „#“ aus drei oder zwei Strichen, „€“ aus dem Bogen allein, „?“/„¿“ aus dem Haken allein, „$“ aus dem „§“-S, „=“ aus dem Bogen von ≤/≥, „?“ aus dem Herz, „↔“ aus Schaft und einem Kopf. Alle diese Klassen betreffen die Regel unten; „:“, „;“, „*“ und „-“ gibt es nicht als Vorlagen (also kein Ergebnis mit ungezeichneten Strichen, aber auch kein Symbol dafür).
- **Regel (allgemein, nicht je Symbol):** `InkMatch.complete` (jede nahe Vorlage des Textes braucht mehr Striche als gemalt: nein). `InkResult.best` nimmt nur vollständige Kandidaten; unvollständige sind nur Alternativen, nach den vollständigen. Neu „/“ und „\“ (47 eingebaute Symbole). `InkDots` Regel 4 vergleicht nur mit vollständigen Symbolen ohne Punkte und überspringt reine gerade Striche (`bareLines`): Ohne das kostete „/“ die Punkt-Tipps von „%“ (InkDotFlowTest: % 177/200, Schwelle 190, vorher 195).
- **Nachher (gleiche Zeichnungen):** Strich 20°–75° „/“ (alternativ „✓“, „%“, „↗“ als zweite Wahl), 90° „|“, 110°–160° „\“; Strich mit einem Punkt „–“ statt „÷“; senkrechter Strich allein „|“, mit Punkt „!“; Strich und zwei Punkte „%“; Strich und ein Punkt „/“ (Alternativen ✓ % ‰); drei von vier Strichen von „#“ „π“ (vorher „#“); zwei Balken „=“; zwei Punkte, ein Punkt: nichts.
- **Neue Tests** (`CT/InkLogicTest.kt`, 10, alle grün; `AT/SymbolInkTest.kt` +1: ein über die Tasten gewischter Schrägstrich ist „/“, ein Rückstrich „\“ mit dem echten PointerTracker). Geänderte oder entfernte Erwartungen: **keine**; kein Test ausgeschlossen. Der Test `aSlashStrokeIs…` prüft 35°–70° beider Richtungen, `aHandDrawnSlashIsNeverPercent` 300 zufällige Striche (Winkel 35–70°, Länge, Drehung ±8°; mindestens 95 % „/“, nie „%“), `noSingleStrokeIsPercent…` alle Winkel von 0° bis 180° in 5°-Schritten, `percentNeedsItsDotsOrCircles`, `otherPartialDrawingsAreNotTheWholeSymbol`, `noPartialDrawingBecomesASymbolThatNeedsMoreStrokes` (die Prüfung aller Vorlagen), `aSlightlyTiltedDash…` (±10° bleibt „–“ bzw. „|“).
- **Rot belegt:** Mit der Regel ausgeschaltet (`drawn = Int.MAX_VALUE`) und ohne „/“, „\“ schlugen 6 von 9 (damals) Tests von `InkLogicTest` fehl (`percentNeedsItsDotsOrCircles`, `noSingleStrokeIsPercentWhateverItsAngle`, `noPartialDrawingBecomesASymbolThatNeedsMoreStrokes`, `aSlashStrokeIsASlashAndABackslashStrokeABackslash`, `aHandDrawnSlashIsNeverPercent`, `otherPartialDrawingsAreNotTheWholeSymbol`); die drei übrigen (Besitz-Symbole, `InkResult`-Struktur, Eigenerkennung) prüfen anderes. Danach grün.
- **Zahlen (letzter Lauf auf dem Endstand):** agent-core `Ink*`: InkAreaTest 3, InkBenchmarkTest 3, InkDotFlowTest 4, InkDotsTest 11, InkLogicTest 10, InkRecognizerTest 16, InkTimingTest 5, alle grün (52). App `helium314.keyboard.agent.*` (Lauf vor der letzten Änderung der Release-Notizen): 126 Dateien, 1332 Tests, 1 Fehler (`UpdatePromptsTest.theNotesOfThisBuildAreEmbeddedFromTheReleaseNotesFile`, weil die eingebettete Notiz beim Start des Laufs älter war als meine Änderung an `release-notes/next.md`; Wiederholung auf dem Endstand: UpdatePromptsTest 8 grün, SymbolInkTest 51 grün; ganzes agent-core: 62 Dateien, 665 Tests, 0 Fehler). SymbolInkTest 51 grün, SymbolSettingsScreenTest 13 grün.
- **Ungeprüft:** Gerät und die Finger des Owners (die Winkel sind aus idealen Geraden und dem Finger-Modell abgeleitet). Ein Strich um 20° zählt nun als „/“ (vorher „–“); wer flache Striche schräg malt, bekommt „/“. Getestet ist nur, dass bis ±10° „–“ bleibt (ebenso „|“ bis ±10° um die Senkrechte); dazwischen und darüber ist es nicht ausgemessen. Es gibt weiter kein „-“, „_“, „:“, „;“, „*“, „<“, „>“.

### Etappe 83, Nachprüfung (Prüfer: Punkte 8 bis 11)

- **8 Rückfall für Symbole mit weniger Strichen:** Die erste Fassung der Regel (unvollständige Kandidaten nie am besten) ließ „?“ ohne Punkt, „+“, „×“, „=“ in einem Zug, „#“ in drei Strichen, „↗“ „↘“ in einem Strich, „%“ in ein oder zwei Strichen, „±“, „≠“, „π“ in zwei Strichen, „$“ in einem Zug nicht mehr gewinnen (nur Nachbarn oder nichts). Jetzt: `InkResult.best` nimmt den nächsten vollständigen Kandidaten, wenn er angenommen wird; sonst den nächsten unvollständigen unter denselben Schwellen; Ausnahme (Zusatz von mir): Wird der vollständige nur als „klarer“ angenommen (Abstand über 1,8) und liegt ein unvollständiger innerhalb von 1,8 und näher, gewinnt der unvollständige (der Haken ist näher an „?“ als an „°“, 1,63 gegen 2,22). `alternatives` ist unabhängig von `best`: erst vollständige, dann unvollständige; ohne Bestes nur unvollständige (ein nicht angenommenes vollständiges Symbol wird nicht angeboten; der bestehende Test `thresholdRejectsFarDrawings` verlangt das). Neue Fingervarianten, weil der Rückfall sie nicht fand: „%“ in einem Zug, „$“ mit Strich in einem Zug, „≠“ mit Zickzack-Balken oder angehängtem Schrägstrich.
- **Audit der 65 Fälle unter der neuen Regel (Endstand, Ausgabe von `anIncompleteFirstResultOnlyComesWhenNoCompleteSymbolIsAccepted`):** 21 liefern noch ein unvollständiges Symbol als Erstes, jeweils nur, weil kein vollständiges angenommen wird: „#“ 10× (zwei oder drei von vier Strichen), „⇒“ 2×, „=“ 3× (aus dem Haken von ≤ und ≥, schwach, Abstand 2,25, und aus einer Teilzeichnung von ≠), „?“ 2× (Herzhälfte 1,46 und der Haken), „↔“ (Schaft und ein Kopf), „≠“, „€“, „¿“ je 1×. Bewertung: Alle sind Teilzeichnungen genau dieses Symbols, ohne dass etwas Einfacheres passt (vor Etappe 83 gewann dort dasselbe); fragwürdig sind „=“ aus dem Haken von ≤/≥ und „?“ aus der Herzhälfte (hoher Abstand), ich habe sie nicht verändert. „$“ und „%“ aus Teilzeichnungen sind durch die neuen Fingervarianten jetzt vollständig und stehen nicht mehr in der Liste. Die übrigen 44 (Strich allein wird %, „÷“, „‰“, „%“ aus Strich und einem Punkt, „#“ aus zwei Strichen, „€“ und „$“ aus einem Bogen und andere) liefern ein vollständiges Symbol oder nichts. Der Test hält fest, dass nie ein angenommenes einfacheres Symbol übergangen wird (außer dem schwach angenommenen, das dem näheren unvollständigen weicht).
- **Familien (`InkLogicTest.symbolsDrawnWithFewerStrokes…`, synthetische Linienzüge, keine Rauschfinger):** „?“ und „¿“ ohne Punkt, „+“ und „×“ in einem Zug, „=“ als Zickzack, „#“ in drei Strichen, „↗“ „↘“ in einem Strich, „%“ in einem Zug und in zwei Strichen, „±“, „≠“, „π“ in zwei Strichen, „$“ mit Strich in einem Zug: alle erkannt. Nicht erkannt bleiben (nicht getestet, nur beobachtet): „#“ in zwei Strichen (Alternative „#“), „$“ als S ohne Strich (nichts), „=“ als „N“-Zug (wird „\\“).
- **9 Winkel (`theAnglesOfASingleStrokeArePinned`, Strich 220 px, beide Richtungen, gespiegelt für „\\“):** 0, 5, 10, 15° „–“; 18, 20, 22, 25, 28, 30, 35, 45, 60, 70, 75° „/“ (bei 15° ist „–“ mit 0,31 knapp vor „/“ mit 0,49); 78, 80, 85, 90° „|“; gespiegelt 165–180° „–“, 102–162° „\\“ wie „/“ gespiegelt. Die Vorlagenwinkel (45°, 60,8°, 31°) mussten nicht geändert werden. Roter Beweis: mit dem flachen Strich auf 15° gestellt, schlugen die Winkel- und die Neigungsprobe fehl.
- **10 Code und Satz:** Der Satz „unvollständig nur, wenn jede nahe Vorlage mehr Striche braucht“ stimmte mit dem Code nicht überein (der Code kennt keine Nähe-Schwelle: ein Text ist vollständig, sobald irgendeine Vorlage nicht mehr Striche hat). Ich habe KDoc und Docs auf den Code berichtigt, nicht umgekehrt, und `near` je Art gerechnet (ein naher unvollständiger Treffer kürzt die Drehung der vollständigen nicht). Dieser Test (`anIncompleteNearestTemplateDoesNotCutTheTurning…`) ist **nicht rot belegt**: mit dem alten gemeinsamen `near` blieb er grün, ich habe keine Zeichnung gefunden, die den Unterschied zeigt; die Änderung steht nur durch Lesen des Codes.
- **11 `SymbolInk.resolve`:** Eine Zeichnung direkt nach dem Tippen, die ein einzelner Strich und kein Rutscher ist, aber nicht erkannt wird (`recognizes` = `best != null`), wird weiter als Taste getippt. Mit dem Rückfall ist `best` so selten null wie vor Etappe 83 (damals gewannen unvollständige Symbole auch); gegenüber der ersten Fassung von 83 seltener. Kein eigener Test (die Logik in `resolve` ist unverändert).
- **Lauf auf dem Endstand (nach allen Änderungen beider Nachprüfungen, `:agent-core:test :app:testDebugUnitTest`, 18 min):** agent-core 62 Dateien, 669 Tests, 0 Fehler. App 144 Dateien, 1834 Tests, 7 Fehler, alle bekannt: die fünf geerbten (`InputLogicTest.insertLetterIntoWordHangulFails`, `StringUtilsTest.detectEmojisAtEndFails`, `XLinkTest.layoutsLinks`, `readmeLinks`, `knownDictionaries`) und die zwei der Cloud-Umgebung (`XLinkTest.layoutsLinksInternal`, `otherLinks`, HTTP 403 des Netzwerkfilters). Davon `InputLogicTest` 307 Tests (7 neue der Nachprüfung 82 zu den 11 der ersten Fassung), `SettingsBarAreaTest` 12, `SymbolInkTest` 51, `UpdatePromptsTest` 8: alle außer dem geerbten Fehler grün.
- **Tests:** `InkLogicTest` 14 (vorher 10; neu: `aCompleteCandidateBeats…` ersetzt `anIncompleteCandidateIsNeverBest…`, `symbolsDrawnWithFewerStrokes…`, `aCompleteSimplerSymbolStillWins…`, `theAnglesOfASingleStrokeArePinned`, `anIncompleteNearestTemplate…`, `anIncompleteFirstResultOnlyComesWhen…` ersetzt `noPartialDrawingBecomesASymbolThatNeedsMoreStrokes`). **Geänderte Erwartungen eigener früherer Tests:** `anIncompleteCandidateIsNeverBestAndOnlyASecondaryOffer` (unvollständig nie bestes Ergebnis) und `noPartialDrawingBecomesASymbolThatNeedsMoreStrokes` (nie ein Symbol, das mehr Striche braucht) sind durch die Fallback-Fassung ersetzt, weil die erste Regel zu hart war. **Bestehende Tests geändert: keine** (`InkRecognizerTest`, `InkDotFlowTest` u. a. unverändert und grün). Roter Beweis (Rückfall aus, altes `near`, Alternativen abhängig, flache Vorlage 15°): `aCompleteCandidateBeats…`, `theAnglesOfASingleStrokeArePinned`, `symbolsDrawnWithFewerStrokes…`, `aSlightlyTiltedDash…` fielen durch.

## Etappe 82 — „Alles markieren“ zeigt Aktionen (2026-11-20)

**Auf dem Gerät nichts geprüft.** Nachweis: Robolectric (`InputLogicTest`, echte `LatinIME`, `SuggestionStripView`, Schattenverbindung des Editors).

- **Gelesen und im Code bestätigt:** `SPACE_HOLD` → `runSpaceAction` → `CLIPBOARD_SELECT_ALL` → `InputLogic` (Zeile 1030) → `RichInputConnection.selectAll` (950–955): wenn schon alles markiert ist, Cursor ans Ende (`mIC.setSelection`), sonst `performContextMenuAction(android.R.id.selectAll)`. Die erwartete Markierung der Tastatur wird dabei nicht gesetzt; sie kommt über `onUpdateSelection` zurück. Mit Markierung ruft `restartSuggestionsOnWordTouchedByCursor` `setNeutralSuggestionStrip`. Die Kopieren-Taste (`copyText`) prüft kein Passwortfeld.
- **Entscheidung:** Chips für **jede** nicht leere Markierung, nicht nur die der Tastatur. Grund: Der Zustand wird beim Bauen der Leiste gelesen (`getAgentSelection`), das ist sauber und billig; „nur Tastatur-Markierung“ bräuchte einen Merker, der bei Markieren von Hand, Feldwechsel und Tippen nachgeführt werden müsste, und Gboard zeigt seine Aktionen ebenso bei jeder Markierung (Annahme, nicht geprüft). Nachteil: Die Chips erscheinen auch neben dem Menü der App und bei Feldern, die beim Fokus alles markieren (Adressleiste). Kein Schalter.
- **Geändert:** `A/SelectionChips.kt` (neu), `LatinIME.java` (+20 Zeilen: `getAgentSelection`, `tryShowSelectionChips`, zwei Aufrufe in `setSuggestedWords`/`setNeutralSuggestionStrip`, ein Aufruf am Ende von `onEvent`), `agent_selection_strings.xml` (Englisch, Deutsch). **`InputLogic.java` und `RichInputConnection.java` unverändert** (kein Prüfer nötig). Test-Schatten `Shadows.kt`: `performContextMenuAction(selectAll)` markiert alles und merkt sich die Aufrufe.
- **`startSelectingText`:** Nicht eingebaut (siehe ARCHITECTURE P362): Aus dem Framework gelesen, `TextView` kennt die Kennung nicht, andere Editoren (WebView) schalten damit einen Auswahlmodus ein; nicht harmlos, ohne Gerät ungeprüft.
- **Tests** (`InputLogicTest`, 11 neue, Lauf 300 Tests, 1 Fehler = geerbt `insertLetterIntoWordHangulFails`): Alles auswählen über die Leertaste (Halten) zeigt Kopieren, Ausschneiden, Löschen mit den Beschreibungen und nur den Aufruf `selectAll` am Editor; Einfügen nur mit Text in der Zwischenablage (Bild-Clip: nein); Kopieren setzt die Zwischenablage erst beim Tipp, lässt Markierung und Chips stehen und bringt Einfügen; Ausschneiden entfernt den Text erst beim Tipp, Chips weg; Einfügen ersetzt die Markierung; Löschen löscht; Tippen, Cursor-Tipp, neues Feld und Alles auswählen auf voller Markierung nehmen die Chips weg; leeres Feld: keine; Passwort (Text, Web, Zahl), Feld ohne Lernen: keine; Markierung von Hand und „Wort markieren“: Chips; Wortvorschläge ersetzen die Chips nicht, solange markiert ist; ein Chip einer alten Markierung tut nichts; deutsche Texte vorhanden.
- **Rot belegt:** Mit `createChipsView` auf `return null` schlugen 10 der 11 Tests fehl (der Test der deutschen Texte prüft nur Ressourcen); der Lauf zeigte außerdem `typedWorkflowChoiceIsDroppedWhenTheEditorChanges` rot, der in den Läufen davor und danach grün war (nicht ursächlich; im Endstand 1 Fehler, der geerbte). Danach grün.
- **Lauf auf dem Endstand:** `InputLogicTest` 300 Tests, 1 Fehler (geerbt). Weitere Klassen im Lauf `helium314.keyboard.agent.*` (1332 Tests, 1 Fehler wie oben): SmartPasteChipsTest 18, ScreenshotChipTest 15, KeyboardCommandsTest 5, AgentSpaceGestureTest 22 grün.
- **Gerätetest-Szenario `select_all_actions`: nicht gebaut.** Es bräuchte die Leertasten-Aktion „Halten“ = „Alles auswählen“ über die Einstellungen (Gesten & Gefühl → Leertaste → Halten), ein Textfeld mit Inhalt in der Test-App, einen Langdruck auf die Leertaste (Zeiger-Geste, `Driver` hat nur Tippen und Wischen) und das Auslesen der Chips über ihre Beschreibungen; die vorhandenen Hilfen setzen keine Einstellung über die Oberfläche. Das ist mehr als „billig“.
- **Ungeprüft:** Gerät, andere Editoren als `BaseInputConnection`-Nachbildung, ob eine App nach „Alles auswählen“ ihr eigenes Menü doppelt zeigt, das Verhalten in Adressleisten mit Auto-Markierung.

### Etappe 82, Nachprüfung (Prüfer: Punkte 1 bis 7)

- **1 Sperrzustand:** `SelectionChips.isBlocked` fragt jetzt auch `LockState.isLocked` (frische, kurze Antwort, wie `KeyboardCommands`), beim Bauen und beim Tipp (der Tipp leert die Antwort schon in `KeyboardCommands.chipRow`). Test `aDeviceLockedAfterTheFieldStartedTakesTheChipsAndTheirTaps` (wie `LiveLockGateTest`: Feld entsperrt gestartet, Gerät sperrt, `mIsLocked` bleibt falsch; ein schon gezeigter Chip tut nichts, eine neue Leiste hat keine Chips).
- **2 Werkzeugleiste:** `tryShowSelectionChips` ruft `setToolbarVisibility` nicht mehr auf (vorher bei jedem Neubau `false` im Modus „Aufklappbar“, nichts öffnete sie wieder, und `mAutoShowToolbar` wurde übersprungen). Mit `mAutoShowToolbar` bauen die Chips nichts: das alte Verhalten (Werkzeugleiste bei Markierung) bleibt genau (Entscheidung: wer die Werkzeugleiste für Markierungen gewählt hat, bekommt keine Chips). Eine offene Werkzeugleiste bleibt offen, die Chips warten hinter ihr; ist sie zu, stehen sie da. Nach dem Ende der Markierung ist der Zustand wie vorher, weil nichts verändert wurde. Im Flat-Stil und mit „Leiste automatisch ausblenden“ gilt `setExternalSuggestionView` für alle externen Ansichten (Werkzeugleiste aus, wie bei der Pille); das ist nicht von den Chips und nicht eigens getestet (der Flat-Stil hat denselben Weg, keinen eigenen). Tests: `theChipsNeverCloseAToolbarTheUserHasOpen`, `withAutoShowToolbarTheToolbarShowsForASelectionAsBeforeAndThereAreNoChips`.
- **3 Hängende Chips:** `LatinIME.onUpdateSelection` ruft nach dem Eingabelogik-Aufruf `SelectionChips.afterSelectionUpdate`: Stehen Chips und ist die Markierung eine andere (oder weg, oder ein anderes Feld), wird die Leiste neu gebaut, ohne `InputLogic` anzufassen. Die vorhandenen Tests riefen bisher selbst `suggestionsCameBack()` nach dem Zusammenfallen; **geänderte Erwartungen eigener Tests:** diese vier Aufrufe sind entfernt (`typingCollapsingAndANewFieldTakeTheChipsAway`, `aSelectionMadeByHandOrWithSelectWordGetsTheChipsToo`, `noChipsInAnEmptyField…`), die Chips müssen jetzt ohne die verzögerte Vorschlagsaktualisierung verschwinden.
- **4 Bindung an das Feld:** `Bound(Anfang, Ende, Editor-Sitzung)` mit `AndroidEditorAdapter.generation` (neue Sitzung je Feldstart; die vorhandene `EditorSession`, nur gelesen). Test `aChipIsBoundToTheFieldItWasShownIn`: gleicher Text, gleiche Markierung, anderes Feld: der alte Chip tut nichts, der neue kopiert. Hinweis: Der Test-Schatten `setText` startet keine Sitzung, der Test ruft `agentEditorController.startEditor` selbst (wie `LatinIME.onStartInput`). Eine Markierungsbindung allein ist nicht prüfbar, weil jede Auswahländerung die Zeile neu bindet (Punkt 5).
- **5 Leistung:** Die Zeile kommt aus `KeyboardCommands.rowFor` (bei gleicher Beschriftung dieselbe Ansicht, nur die Tipps neu gebunden); „Einfügen“ fragt die Zwischenablage einmal je Clip (`clipChanged` aus `ClipboardHistoryManager.onPrimaryClipChanged`, eine neue Zeile dort; auch `afterKey` bei Kopieren/Ausschneiden leert den Merker). Test `aHandleBeingDraggedReusesTheRowAndAsksTheClipboardOnce`: sieben Auswahländerungen, `rowsBuilt` ändert sich nicht, dieselbe Ansicht, eine Frage an die Zwischenablage (Zähler, keine Zeit), nach einem neuen Clip die zweite. **Geänderte Erwartung:** `theChipsStandInFront…` (früher „ein Chip einer alten Markierung tut nichts“, jetzt „eine wiederverwendete Zeile gilt für die neue Markierung“, weil sie neu gebunden wird; Name geändert).
- **6 Schalter:** `AgentPreferences.SELECTION_CHIPS`, Zeile „Aktionen bei markiertem Text“ in Leiste & Befehle → Zwischenablage & Bilder (`AgentAreaBarScreen`), Standard an. Tests `theSwitchTurnsTheChipsOff` (`InputLogicTest`) und `theSelectionActionsSwitchWritesItsPreference` (`SettingsBarAreaTest`, 12 Tests grün; der bestehende Test `switchesWriteTheirPreferences` ist unverändert).
- **7 Wischtippen über einer Markierung:** Eine Markierung bleibt beim Wischen zunächst stehen, `setSuggestedWords` hätte die Wörter für `UPDATE_BATCH`/`TAIL_BATCH` durch die Chips ersetzt. Jetzt zeigt `setSuggestedWords` für diese Stile (und `APPLICATION_SPECIFIED`) keine Chips. Test `gestureTypingOverASelectionStillShowsItsWordsAndTheChipsComeBack`. (Der erste Wert einer Wörterliste außer bei Vorhersagen ist das getippte Wort und wird nicht gezeigt; der Test gibt zwei.)
- **Rot belegt:** Mit allen Änderungen rückgängig (Sperre, Bindung, Schalter, Zeile neu bauen und Zwischenablage immer fragen, Hook aus, Werkzeugleiste schließen, Auto-Anzeige ohne Prüfung, Wischtipp-Stile ohne Prüfung, Zeile der Einstellung umgetagged) fielen alle elf neuen oder geänderten Tests durch (`InputLogicTest` 307 Tests, 11 Fehler plus der geerbte (7 neue und 4 geänderte Tests); `SettingsBarAreaTest` 1 Fehler).
## Etappe 81 — Symbolseiten wie Gboard (2026-11-20)

**Auf keinem Gerät gesehen.** Alles unten sind Robolectric-Tests (JVM), kein Gerätetest.

- **Was gebaut ist:** Beide Symbolseiten sind in jedem Stil gleich und Taste für Taste wie Gboard (Zeilen siehe FEATURES); die Hinweise der Buchstabentasten kommen aus `symbol_hints/symbols_hints.txt`; Pfeiltaste standardmäßig aus; „12/34“, `<`, `>` auf Seite 2 über `functional_keys.json`. Einzelheiten: ARCHITECTURE → „Symbolseiten wie Gboard (Etappe 81)“, P345–P348.
- **Rot vor dem Umbau:** `SymbolPagesTest` (ohne den später ergänzten Test der alten Flat-Namen) lief gegen den alten Stand: 6 von 7 Tests rot (Seiten, Währung in Englisch, Zahlenreihe an/aus, Reihenanzahl 5 statt 4, Pfeiltaste, Hinweis-Aufnahme fehlte). Danach wurde die Hinweis-Aufnahme (`src/test/resources/symbols81/letter_keys.txt`, 88 Zeilen: Material, Rund, Holo, Flach × Deutsch, Englisch × Zahlenreihe an, aus) aus dem alten Stand geschrieben. **Rot beim Hinweis-Test:** mit der neuen Seite als Hinweisquelle (statt `symbols_hints.txt`) zeigt q `@` statt `%`; der Test schlug fehl (`expected ... q | 1 | 1 [% ; ...`), nach dem Zurücksetzen der Datei grün.
- **Grün nach dem Umbau:** `SymbolPagesTest` 15 von 15 (am Ende der Nachbesserung): beide Seiten Taste für Taste in vier Stilen (Material, Rund, Holo, Flach-Vorlage) mit Zahlenreihe an und aus; Englisch (nur `$` statt `€` auf Seite 1); Seiten mit „Zahlenreihe an“ und „aus“ und „Zahlenreihe in Symbolen aus“ identisch inklusive Popups; vier Reihen auf den Symbolseiten (die Buchstabenseite hat mit Zahlenreihe fünf), gleiche Gesamthöhe; Pfeiltaste nur mit gesetztem `show_dpad_key`; Hinweise und Popups aller Buchstabentasten gleich der Aufnahme von vor der Änderung; ein noch gespeichertes `layout_SYMBOLS = symbols_flat` / `layout_MORE_SYMBOLS = symbols_shifted_flat` ergibt dieselben Seiten und Hinweise. Die übrigen 22 Klassen der Liste aus der Bestandsaufnahme (Flat*, Settings*, ParserTest, SubtypeTest, SymbolInkTest, TouchZonesDynamicTest, FieldCorrectionMemoryTest, InputLogicTest u. a.): 594 Tests, 1 rot (`InputLogicTest.insertLetterIntoWordHangulFails`, geerbt, Baseline in HANDOFF).
- **Geänderte Erwartung (einzige):** `FlatStyleRenderTest.shiftedKeyboardAndUrlFieldRender` erwartete `Δ` (U+0394) als zehnte Taste von Seite 2, jetzt `∆` (U+2206, so schreibt der Owner Gboard; `Δ` ist Popup). Alle anderen Zeilen (Seite 1, Zeile 2 und 3 von Seite 2, Boden mit „1234“, `<`, `>`, keine Pfeiltaste) sind unverändert und grün, obwohl der Test jetzt über den gemeinsamen Weg läuft statt über die Flat-Dateien.
- **Gerätetests:** `tools/devicetest/devicetest.py` tippt nur Buchstaben, Ziffern (`12345`, `Arbeit73`), `@` und `.`; alle sind auf Seite 1 (oder der Buchstabenseite) erreichbar, `Driver.type` sucht sie über die Taste „Symbole“ und die Beschreibung. Keine Änderung am Skript. Nicht ausgeführt.
- **Prüfer (zweite Sitzung, nur lesend):** kein Befund der Stufe mittel oder höher. Die niedrigen Befunde und was daraus wurde:
  (1) Es fehlten Tests für die Codes von `<`, `>` und „12/34“ (jetzt `angleKeysTypeTheirCharacterAndTheNumpadKeyOpensTheNumpadOnBothPages`: Code `<`/`>`, kein Ausgabetext, „12/34“ mit `KeyCode.NUMPAD` auf beiden Seiten, ABC und ?123 auf dem Ziffernblock; `theNumpadKeyOnTheSymbolPagesSwitchesAsDesigned` mit der echten `KeyboardState`: dieselbe Taste führt von Ziffernblock zurück auf Seite 1 bzw. 2, ABC zu den Buchstaben, ?123 zu Seite 1 auch von Seite 2 aus), für die Popups (`popupsOfTheAngleKeysAndTheCommaKey`: `‹ ≤ «`, `› ≥ »`, das Komma auf Seite 1 wie auf der Buchstabenseite mit Zwischenablage, Ablage-Taste `AGENT_PROMPTS`, Emoji, Einhandmodus, Schwebend, Einstellungen; im flachen Look ohne Emoji, weil dort die Emoji-Taste steht), für `show_dpad_key` ungesetzt, `false`, `true` (`dpadKeyFollowsAnExplicitSwitchBothWays`) und für ein eigenes Symbol-Layout sowie `symbols_arabic` (`anOwnSymbolLayoutKeepsTheOldBehaviour`, `symbolsArabicKeepsTheOldBehaviour`: Ziffern ersetzen die erste Reihe, Schalter aus zeigt sie, Zahlenreihe an gibt fünf Reihen, die Hinweise von q folgen dem Layout). (2) Die Höhenprüfung `700..793` ist ersetzt durch `pagesHaveFourRowsAndTheHeightOfTheLetterPage`: mit Zahlenreihe an fünf Reihen auf der Buchstabenseite und vier auf jeder Symbolseite, gleiche belegte Höhe und gleiche Unterkante, alle vier Reihen gleich hoch. (3) Der Schalter „Zahlenreihe in Symbolen“ wirkte auf den eingebauten Seiten nicht mehr: seine Zeile sagt jetzt „Gilt nur für eigene Symbol-Layouts; die eingebaute Seite zeigt die Ziffern immer“ (neue Zeichenkette `agent_keys_number_row_in_symbols_sub`, Deutsch und Englisch, in Tasten & Sprachen und auf der alten Seite Optionen; Test `SettingsKeysScreenTest.numberRowInSymbolsSaysItOnlyAppliesToOwnSymbolLayouts`, der deutsche Text; der englische ist nicht eigens getestet). (4) Tablet- und Khipro-Funktionstasten hatten die alte zweite Seite: beide haben jetzt dieselben `moreSymbols`-Einträge (`tabletAndKhiproLayoutsGetTheSameSecondPageAsTheStandard`); nur eigene Funktions-Layouts ohne diese Einträge behalten die alte Unterreihe. (5) Die Aussage „Langdruck nur Varianten desselben Zeichens“ in FEATURES, ANLEITUNG und Versionsnotiz war falsch und ist durch die tatsächliche Liste ersetzt.
- **Rot der neuen Tests:** Vor der Umsetzung rot (Stand des Tests ohne den Fix): der Test der Tablet-/Khipro-Seite (tablet: `[abc], <, [space], >, [emoji]` ohne „12/34“) und der Test der Zusammenfassung. Danach mit absichtlichen Fehlern im fertigen Stand (Ziffernblock-Eintrag aus `functional_keys.json`, `usesBuiltInSymbols` immer wahr, `PREF_SHOW_DPAD_KEY` wieder `true`): 9 von 15 Tests rot (u. a. Pfeiltaste, Seiten, Codes von „12/34“, eigenes Layout und Arabisch), nach dem Zurücknehmen alle 15 grün. Der Test des eigenen Layouts war einmal wegen meiner Testdatei rot (eine letzte Reihe mit zwei Tasten gilt als Komma und Punkt), nicht wegen des Codes.
- **Nicht geprüft:** Aussehen auf dem Telefon, Langdruck-Popups von Hand, Verhalten bei eigenen Symbol-Layouts und beim mitgelieferten `symbols_arabic` (kein Test mit einer eigenen Datei).

## Etappe 80f — HyperOS-Grenze für dma-buf (2026-11-19)

**Auf dem Gerät ist von 0.6 noch nichts gelaufen.** Alles unten ist aus Dateien, Quelltexten und Servern gelesen oder von der JVM-Prüfung der eigenen Logik; „belegt“ heißt: in einer Quelle oder einer Messung des Owners steht es so.

- **Gerätebericht des Owners (Spike 0.5, Xiaomi 15, HyperOS, Android 16):** Das 1,7B-Paket (`local/qwen3-1-7b-v066`, QAIRT 2.50.0, 1,6 GB Rechenprogramme) wurde geladen und importiert. Beim Laden endete der Prozess mit `ApplicationExitInfo` „vom Nutzer beendet“ und dieser Beschreibung des Systems:
  `[FORCE STOP] stop dev.personal.secondhand.companion due to used too many dmabuf resource,dmabuf used rss:3966224kb,dmabuf threshold:1572864kb`. **Belegt:** HyperOS beendet eine App, deren dma-buf über 1 572 864 kB (1,5 GiB) liegt; das Modell erreichte 3 966 224 kB (3,78 GiB), das 2,3-Fache der Rechenprogramme
  (1 742 958 592 Bytes). Der Absturz des 4B-Pakets in 0.4 (Meldung „Speichermangel“, App und Launcher beendet) war vermutlich dieselbe Grenze oder ihre Folge; nicht belegt. (Die frühere Bemerkung, AICore „könne 6 GB belegen“, betraf Speicherplatz, nicht Arbeitsspeicher oder dma-buf, und gilt hier nicht als Argument.)
- **Warum 0.5 nichts davon sah (belegt):** Die Regel über freien Speicher und der Wächter messen `MemAvailable`, nicht dma-buf. **Warum der Block „Letzte Speichermessung“ fehlte, ist nicht bewiesen:** Der Wächter startet im Code vor `port.load` und schreibt mit `commit()`; ein Test mit echtem Wächter und Dateien (`RunLogTest`) findet die Messungen nach einem nie endenden Laden wieder. Gefunden wurde eine Lücke in der Anzeige (der Block erschien nur bei unfertiger Messung; ein Prozessende nach `stop()`
  und vor dem Schrittende ließ ihn verschwinden). Ob `commit()` das Zwangsbeenden von HyperOS nicht überlebt, ist offen. Unabhängig davon hat 0.6 eine Berichtsdatei je Lauf (Zeile für Zeile mit `sync`, siehe ARCHITECTURE P343).
- **Frage 1, warum dma-buf (Quelltext `qualcomm/geniex-qairt-plugin` auf `main`; AAR 0.10.0 enthält dieselben Zeichenketten, die Datei selbst ist nur für `main` gelesen):**
  *Belegt:* Die Ein-/Ausgabepuffer (KV-Cache, Aktivierungen) legt `IOTensor` mit `BufferAlloc::SHARED_BUFFER` an, fest eingetragen (`core/src/model_init.cpp`, Zeile 147), über `libdmabufheap` aus `/dev/dma_heap` (`qnn-api/src/DmaBufAllocator.cpp`, Zeilen 44 bis 105) als ein gemeinsamer Block je Kontextdatei; alle Graphvarianten (Kontextlängen, Phase) einer Datei teilen ihn (`core/include/graph.h`, `core/src/llm/llm_model.cpp`, Zeile 866, `qnn-api/src/QnnApi.cpp`, Zeilen 1640 bis 1660). Die Rechenprogramme (Gewichte) lädt das QNN-Backend selbst
  (`contextCreateFromBinary`, `QnnApi.cpp`, Zeilen 1530 bis 1600) mit `mmap` der Datei und `FILE_READ_MEMORY_BUDGET` 40 MB (`model_init.cpp`, Zeilen 160 bis 171, `QnnApi.cpp`, Zeilen 1558 bis 1562). Alle Graphen aller Dateien werden geladen: `loadSelectGraphs` und `graphSwitching` sind fest `false`, `spill_fill_buffer_size` 0, `asyncInit` false (`model_init.cpp`, Zeilen 160 bis 181).
  *Belegt (Binärdatei):* Jede Kontextdatei enthält mehrere Graphen: in den ersten 13 MB von `part1_of_2.bin` des 0.6B stehen `prompt_ar128_cl{512,1024,4096}_1_of_2` und `token_ar1_cl{512,1024,4096}_1_of_2`, also sechs Graphen je Datei (weitere im Rest der Datei nicht ausgeschlossen); Metadaten und `genie_config.json` beschreiben nur den mit Kontext 4096.
  *Plausibel, nicht belegt:* Das Backend legt die Gewichte in Speicher an, den der Chip lesen kann (dma-buf über FastRPC), und je Kontext und Graph Zwischenspeicher (Spill/Fill); das erklärt den Rest über 1×. Dass dma-buf das 2,3-Fache der Dateigröße erreicht, ist belegt, die Aufteilung (Gewichte, KV-Cache, Spill/Fill) ist unbekannt: Das soll 0.6 messen.
  *Auf dem Papier:* Die Rechenprogramme des 1,7B allein sind 1,62 GiB (Teil 1 ist die 16-Bit-Einbettungstabelle: 151 936 × 2048 × 2 Bytes = 622 329 856, Dateigröße 622 596 096). Selbst wenn nur 1× davon im dma-buf liegt, **liegt der Bedarf des 1,7B schon ohne KV-Cache und Zwischenspeicher über der Grenze von 1,5 GiB** (1,62 gegen 1,50). Der KV-Cache des 1,7B bei Kontext 4096 (28 Schichten, 8 Köpfe, 128, uint8) kommt dazu mit etwa 0,23 GiB.
  Der Hinweis des Owners (4-Bit-Gewichte des 1,7B seien etwa 0,85 GB) stimmt für die Transformer-Schichten; die Dateien enthalten zusätzlich die 16-Bit-Einbettung und die Mehrfach-Graphen. Das 0.6B hat 0,70 GiB Rechenprogramme (Teil 1 mit 311 328 768 Bytes entspricht der 16-Bit-Einbettung 151 936 × 1024 × 2 = 311 164 928): 1× passt, das 2,3-Fache (1,6 GiB) nicht.
  *Regler:* Von der Android-Schnittstelle 0.10.0 aus erreichbar ist keiner (`ModelConfig` hat nur `nCtx`, `nGpuLayers`, Threads, `power_mode`; für qairt müssen `nCtx` und `nGpuLayers` 0 sein). Aus den Dateien des Pakets: `htp_backend_ext_config.json` wird nur für `devices[].cores[]` (Leistungsprofil, Latenzen) gelesen (`core/src/llm/llm_spec_loader.cpp`, Zeilen 708 bis 841; `memory`, `mem_type`, `context` stehen in
  `kHandledElsewhere`, Zeile 767, `mem_type` ist wirkungslos, weil `SHARED_BUFFER` fest ist); `genie_config.json` wird nur für Kontextlänge, Sampler und `rope-theta` gelesen (Zeilen 380 bis 420); `use-mmap`, `mmap-budget`, `spill-fill-bufsize` und `allow-async-init` kommen im AAR nicht vor. **Ein Auswählen nur einer Kontextlänge gibt es nicht** (die Auswahl der Graphen ist im `main`-Quelltext fest aus). Eigene Pakete mit weniger Graphen bräuchten Qualcomms Export (Konto).
- **Frage 2, Größen:** Beobachtet: 1,7B 3,78 GiB bei 1,62 GiB Programmen (2,33-fach). Unter demselben Faktor: 0.6B 0,70 GiB × 2,33 = 1,63 GiB (über 1,5), 4B 2,94 GiB × 2,33 = 6,8 GiB. Mit einem festen Anteil statt eines Faktors (der Überschuss von 2,2 GiB beim 1,7B hängt mit 28 Schichten und 6 Graphen je Datei zusammen, das 0.6B hat ebenfalls 28 Schichten): 0.6B etwa 2,9 GiB. Beides über der Grenze; **0.6B passt nach beiden Schätzungen nicht unter 1,5 GiB (Sicherheit etwa 70 Prozent)**, es sei denn, der Überschuss entsteht erst bei größeren Gewichten.
- **Frage 3, die Grenze von HyperOS:** Websuche (Systemtext, Chinesisch und Englisch, Xiaomi-Entwicklerseiten, Foren): **nichts gefunden**, weder die Zeichenkette noch eine Dokumentation der Grenze, noch Berichte anderer Apps (MLC Chat, PocketPal, AI Edge Gallery, GenieX-Chat). Gefunden wurden nur allgemeine HyperOS-Hinweise zum Hintergrund-Beenden (Autostart, Akku „Keine Einschränkungen“); das betrifft einen anderen Mechanismus. Ob die Grenze von RAM oder Vordergrund abhängt, ist unbekannt (Vermutung: fest). Ausnahmen für Nutzer ohne Root sind unbekannt;
  `dev.mi.com` war aus der Cloud-Sitzung nicht erreichbar. Der Kernel zählt dma-buf je Prozess (LKML 2021: ein Zähler in `meminfo`, um fehlerhafte Anwendungen zu erkennen); Android 12 ordnet dma-buf-Zahlen in sysfs. **Die Systemtexte sind der einzige Beleg.**
- **Frage 4, Messen (Android 14 bis 16, ohne besondere Rechte):** In 0.6 gelesen und im Bericht beim Start gezeigt (was lesbar ist, steht in `dmabufLines`): `/proc/self/dmabuf_rss` und `_hwm` (Xiaomi-Dateien, Einheit und Lesbarkeit unbekannt: Einheit aus dem Text oder aus dem Vergleich mit den anderen Summen), `/proc/self/fdinfo/*` (Dateien mit `exp_name:` und `size:`, je Inode einmal) und `/proc/self/maps` (Abbildungen mit „dmabuf“ im Namen); Notbremse und
  Anzeige nehmen das Größte. `/sys/kernel/dmabuf` ist für Apps nicht erwartet lesbar (der Bericht prüft es). Ob dies die Zählung von HyperOS trifft, ist eine Vermutung; der Bericht nennt jede Quelle einzeln, so lässt sich das vergleichen.
- **Frage 5, GGUF (llama.cpp) mit NPU (Tatsachen, nichts gemessen):** GenieX `llama_cpp` führt GGUF über Qualcomms GGML-Hexagon-Backend aus (Doku: „Pin to Hexagon NPU (HTP0)“, „hybrid: per-tensor HTP+CPU scheduling“, Vorgabe Q4_0 „Best NPU support“). `ggml-hexagon` legt Gewichte der NPU in `rpcmem` an (`rpcmem_alloc2(RPCMEM_HEAP_ID_SYSTEM …)` und `fastrpc_mmap`, `ggml-hexagon.cpp`, Zeilen 443 und 482): **das ist ebenfalls dma-buf**, aber nur für die auf die NPU gelegten Tensoren (Beispiel der Doku: „HTP0 model buffer size = 504,26 MiB“ für Llama-3.2-1B Q4_0, der Rest und der KV-Cache auf dem Host); eine NPU-Sitzung hat etwa 3,5 GB Adressraum.
  Für Qwen3-1.7B Q4_0 (Hugging Face `unsloth/Qwen3-1.7B-GGUF`, 1 056 782 912 Bytes, Qwen3-0.6B Q4_0 382 156 480 Bytes) wäre das (Vermutung) etwa 0,8 bis 1,0 GiB dma-buf, also unter 1,5 GiB. **In 0.6 nicht enthalten:** (a) die Rechnung ist ungemessen (Rechen- und Warteschlangenpuffer des Backends sind unbekannt), (b) der Adapter ist fest auf `qairt` ausgelegt (anderer Laufzeitname, `nCtx` ungleich 0, andere Prüfung der Laufzeit, Pull aus Hugging Face über das SDK), das wäre ein blinder Umbau ohne Messwerte. Vorschlag: erst die Kurve von 0.6 abwarten (zeigt, ob die Messung stimmt), dann 0.7 mit GGUF, Notbremse und etwa 1 GB Download nach ausdrücklichem Tipp.
- **Frage 6 und die Kandidaten des Owners:** (1) mehrfaches Anlegen beim Laden: nicht belegt, nicht ausgeschlossen (die Aufteilung zeigt erst die Messung; Quelle lädt Kontext für Kontext und legt den Ein-/Ausgabeblock einmal an); (2) übergroße Puffer: KV-Cache für Kontext 4096 fest in den Programmen; (3) mehrfache Instanzen: Die App hält höchstens eine (`InstanceCounter`, Prüfung vor jedem Laden, Zähler im Bericht je Phase; ein zweites Laden gibt die erste frei); in den bisherigen Läufen gab es je Prozess nur einen Ladeversuch des 1,7B, ein Leck eines gescheiterten `create()` ist unbekannt (die Phasenmessung nach einem gescheiterten Laden zeigt es);
  (4) Spitzen aus den Rechenprogrammen: `mmap` mit 40 MB Lesebudget, ein Kopieren in den Hostspeicher findet bei `mmap` nicht statt (`QnnApi.cpp`, Zeilen 1184 bis 1240); (5) HyperOS-Grenze: belegt als Auslöser. Zur Versionsfrage: Das Paket v0.66.0 ist mit QAIRT 2.50.0 gebaut, die Laufzeit ist 2.50.40 (gleiche Nebenversion, Paket nicht neuer): Das Plugin prüft nur die QNN-Schnittstelle der Laufzeit (Untergrenze 2.27, „older and newer … load without ABI breaks“); erwartet kompatibel, aber nicht belegt (das Laden endete nie).
- **Was 0.6 ändert (Version 0.6-spike, versionCode 6):** (1) Sicherheit: Regel 2 sagt das dma-buf vorher (2,4 mal Rechenprogramme gegen 1,5 GiB) und sperrt das Laden; „Messversuch“ lädt trotzdem, und der Wächter (alle 100 ms) beendet die App selbst bei 1350 MiB dma-buf (88 Prozent der Grenze 1536 MiB; Spielraum für den Zuwachs zwischen zwei Messungen, geschätzt) und schreibt vorher „Selbst beendet: dma-buf der App stieg auf X MB (…); so weit kam das Laden: nach Y s, dma-buf X MB = Z-fache der Rechenprogramme“. Das SDK-`create()` lässt sich nicht abbrechen, darum endet der ganze Prozess; der Dialog sagt das vorher.
  Ist kein dma-buf-Wert lesbar, wird das 1,7B nicht geladen (nur das 0.6B). (2) Messreihe im Bericht: Zeile je Messung (frei, RSS, dma-buf) in der Berichtsdatei, Phasenzeilen (dma-buf mit dmabuf_rss, _hwm, fdinfo- und maps-Summe, RSS, nativer Heap, frei, Instanzen) nach dem Start des SDK, vor und nach dem Laden, am Anfang und Ende der Erzeugung und nach dem Entladen. (3) Berichte überleben das Prozessende (Datei, drei Läufe, 200 kB, „Bericht des vorherigen Laufs“, Kopieren mit Trennung).
- **Tests (JVM):** 174 von 174 grün (neu: `DmabufTest` (Schwelle, Notbremse und deren Satz, Einheit der Proc-Datei, Parsen von fdinfo und maps mit Fixtures, keine Messquelle), `InstanceCounterTest`, `RunLogTest` (Datei, Aufheben, drei Läufe, Größenbegrenzung, Kopieren, ein nie endendes Laden hinterlässt Schritt, Befunde und Messungen), Phasen und Instanz im `SpikeRunnerTest`). Rotprobe: Schwelle auf 1700 MiB, Einheit-Erkennung, Sperre ohne Messung, Spitzenzähler und Instanzprüfung entfernt: 9 Tests rot; zurückgesetzt, alle grün.
- **Nicht geprüft:** alles auf dem Telefon: ob `dmabuf_rss` lesbar ist, ob die Summen die Zählung von HyperOS treffen, ob 100 ms und 1350 MiB reichen, ob das Beenden rechtzeitig kommt (ein Sprung von mehr als 186 MiB zwischen zwei Messungen ist möglich; das 1,7B legte in einem Schritt bis zu 594 MiB je Datei an), ob die Berichtsdatei den Neustart überlebt.

## Etappe 80e — vierter Lauf auf dem Gerät: Speichermangel beim Laden, Speicherwächter, kleines Modell zuerst (2026-11-19)

- **Gerätebericht des Owners (Spike 0.4, Xiaomi 15, HyperOS, Android 16, RAM 10,9 GB):** Der Owner meldet: „die App stürzt ab, und der Launcher des ganzen Systems lädt neu“. Der Bericht nach dem Neuöffnen: „WARNUNG: Der vorherige Lauf endete mitten im Schritt ‚Modell auf der NPU laden (nur qairt, kein CPU/GPU-Ersatz)‘.
  Ende des vorherigen App-Prozesses: vom System wegen Speichermangel beendet (Status 0).“ und „Vorhandenes Paket: local/qwen3-4b-instruct-2507-v066, gebaut mit QAIRT 2.50.0.260828221209“. Damit gilt: **der eigene Download samt CRC-Prüfung und der Import über LOCALFS haben funktioniert, das SDK nimmt das Metadaten-Format der
  Ausgabe v0.66.0 an (das Laden kam über den Punkt hinaus, an dem 0.3 scheiterte), und das Laden des 4B-Pakets trieb das Telefon in den Speichermangel: Android beendete die App und den Launcher.** Vorher waren nur etwa 4,2 GB frei (`MemAvailable`; Swap 12,6 GB, davon 6,4 GB frei). Der Chip wurde bis dahin nicht fertig geladen; ob der Ladeversuch den Chip erreichte, ist offen.
- **Recherche zum Speicherbedarf (aus Dateien gelesen, nichts davon auf dem Gerät gemessen):** (1) Veröffentlichte Speicherzahlen gibt es nicht: Die Leistungslisten der Ausgaben v0.66.0 und v0.67.0 von Qwen3-0.6B, 1.7B, 4B und 4B-Instruct (Qualcomms S3) enthalten nur Tokens pro Sekunde, Zeit bis zum ersten Token und Einlesegeschwindigkeit je Kontextlänge;
  die Hugging-Face-Karten und die AI-Hub-Seite nennen keinen Arbeitsspeicher. Die GenieX-Doku gibt als einzigen Anhalt ein 4,94-GB-Modell, das auf einem Gerät mit etwa 4,7 GB frei vom Kernel beendet wird. (2) Die Plugin-Doku: „Memory footprint: Dominated by KV cache size (num_layers * num_kv_heads * context_length * head_dim * 2 * dtype_size)“;
  aus der Metadaten-Datei des 4B gerechnet etwa 0,3 GB bei Kontext 4096, der Rest sind die Gewichte (3,16 GB, vier Dateien). (3) Regler: Die Schlüssel `use-mmap`, `mmap-budget`, `spill-fill-bufsize` und `allow-async-init` der Genie-Konfiguration des Pakets kommen im AAR 0.10.0 nicht vor (weder im Plugin noch im Kern, per Zeichenkettensuche); das Plugin liest daraus nur `rope-theta`.
  GenieX selbst hat `mmap_context_bins = true` und `file_read_budget_mb = 40` schon als Vorgabe (Quelltext `types.h` des Plugins), die Kotlin-Klasse `ModelConfig` des AAR bietet kein Feld dafür. Kontextlängen (bis 4096) und Zerlegung in vier Dateien stecken in den Programmen. **Ergebnis: kein dokumentierter Regler, der den Spitzenbedarf des 4B senkt; es wird keine „sparsame Einstellung“ angeboten.**
  Vermutung (nicht belegt): Der Speicher für die Gewichte wird dem Chip als gemeinsamer Speicher zugeteilt und lässt sich vom System nicht verdrängen; `MemAvailable` zeigt ihn bis zur Belegung als frei.
- **Pakete (Qualcomm S3, Ausgabe v0.66.0, for_galaxy, GENIEX_QAIRT, Objekt-Format, QAIRT 2.50.0; Größen der Zip-Datei / der `.bin`-Dateien):** Qwen3-0.6B 640 473 082 / 0,75 GB (zwei Dateien); Qwen3-1.7B 1 534 158 813 / 1,74 GB (vier Dateien); Qwen3-4B(-Instruct) 2 659 737 495 / 3,16 GB. v0.65.0 hat dieselbe Zip-Datei wie v0.66.0 (gleiche Größe und QAIRT) für 0.6B und 1.7B.
  1.7B und 0.6B haben keine Instruct-Fassung (die normalen Qwen3-Modelle, das Denken wird abgeschaltet).
- **Änderung (Version 0.5-spike, versionCode 5):** (1) Speicherwächter vor jedem Laden: frei (`MemAvailable`) mindestens das Doppelte der Rechenprogramme plus 512 MB (4B 6,4 GB, 1,7B 3,7 GB, 0,6B 1,9 GB; der Faktor 2 ist eine Vermutung, eingestellt an der einen Beobachtung); reicht es nicht, wird nicht geladen, mit einer Erklärung (Apps schließen, Telefon neu starten, kleineres Modell)
  und „Trotzdem laden“ nur hinter einer zweiten Bestätigung, die vor Neuladen von Bildschirm und Launcher warnt. (2) Messung alle 200 ms während des Ladens (frei, RSS der App, freier Swap, `onTrimMemory`-Stufen), jede Messung synchron gespeichert; beim nächsten Start steht die letzte Messung im Bericht. (3) Notbremse: unter 800 MB frei (Vermutung) oder bei
  `TRIM_MEMORY_RUNNING_CRITICAL` beendet sich die App selbst, nachdem sie den Grund gespeichert hat (das native Laden lässt sich nicht abbrechen). (4) Kandidaten: 1. Qwen3-1.7B, 2. Qwen3-0.6B, dann die beiden 4B (v0.66.0); das schon vorhandene 4B-Paket bleibt, die Tests nehmen das gewählte Modell („Test-Modell wählen“ mit Speicher-Check je Paket), standardmäßig das erste in dieser Reihenfolge.
  Ein Vordergrunddienst wurde erwogen und nicht gebaut (siehe ARCHITECTURE P341).
- **Tests (JVM):** 144 von 144 grün (neu: `MemoryGuardTest` 13: Regel mit den echten Größen, der beobachtete Fall wird abgelehnt, die kleinen Pakete bestehen, Notbremse unter der Untergrenze und bei kritischer Trim-Meldung genau einmal, jede Messung wird gespeichert, Text-Rundlauf des gespeicherten Laufs; `SpikeRunnerTest` +6: Sperre, „trotzdem laden“, Wächter um das Laden auch bei Fehler, Auswahl und Entladen,
  Größen aus den `.bin`-Dateien; `PullPlannerTest` +3). Rotprobe: Faktor auf 1, Trim-Abbruch und die Sperre entfernt: 7 Tests rot; zurückgesetzt, alle grün.
- **APK 0.5:** gleiche Signatur wie 0.1 bis 0.4 (Zertifikat-SHA-256 `ba38b227…c1ad`), also ein Update. **Nicht geprüft:** alles davon auf einem Telefon; ob 1.7B (Download 1,5 GB) lädt und läuft; ob die Notbremse im Ernstfall rechtzeitig greift (die Untergrenze und der Faktor sind Vermutungen); wie viel Speicher das 1.7B tatsächlich braucht.

## Etappe 80d — dritter Lauf auf dem Gerät: die wirkliche Ursache und der eigene Download (2026-11-19)

- **Gerätebericht des Owners (Spike 0.3, Xiaomi 15):** Die Diagnose lief; das Protokoll der Laufzeit (eigene logcat-Zeilen, Android 16) enthält die Ursache des Ladefehlers:
  `E GenieXSdk: [/workspace/third-party/geniex-qairt/models/dispatch.h:72:bundleFactsOf] dispatch: cannot read metadata.json: llm_spec_loader: metadata.json missing 'model_files' object`,
  `E GenieXSdk: [plugins/qairt/src/llm.cpp:113:create] Failed to create QAIRT LLM pipeline from bundle: …/files/geniex/models/qualcomm/Qwen3-4B`,
  `E GenieXSdk: [JNI] create() failed, error code: -100201` (create mit `model_path` …/part4_of_4.bin, `tokenizer_path` null, plugin qairt). **Das SDK 0.10.0 lehnt das Metadaten-Format des Pakets ab, bevor der Chip
  überhaupt angesprochen wird.** Der Rest war gesund: `libcdsprpc` und `libadsprpc` in `/vendor/lib64` und in `/vendor/etc/public.libraries.txt`, alle sieben Ladetests der Bibliotheken ok, 4,1 GB RAM frei, Paket vollständig
  (17 Dateien, 3,0 GB, 4 `.bin`-Teile), gebaut mit QAIRT 2.51.0.260929181845, Laufzeit v2.50.40, SoC 69, DSP v79. H2 bis H5 sind damit widerlegt, H1 bleibt als zweites Risiko.
- **Zwei Fehler der Version 0.3:** (1) Löschen löschte nicht: „Gelöscht: …“, danach sofort „Vorhandenes Paket … 2.51.0“; die Dateien blieben (Ursache im SDK nicht geklärt, `remove` lieferte 0). (2) Die Festlegung der Ausgabe v0.66.0 über
  `GENIEX_AIHUBVERSION` hatte keine Wirkung: beide Pulls lieferten ein Paket mit QAIRT 2.51 (die App meldete das, wie vorgesehen, als Fehler). Außerdem zeigte der Bericht den Ordner `qualcomm/Qwen3-4B` bei einer Beschriftung „Instruct-2507“:
  Das SDK legt „ai-hub-models/X“ im Ordner „qualcomm/X“ ab, und die App beschriftete das Paket nach der zuletzt angefragten Kennung statt nach den Dateien.
- **Schreibtischprüfung (Qualcomm-Server und Quelltext, nichts auf dem Gerät):** Die Metadaten-Datei beider Modelle (for_galaxy, GENIEX_QAIRT, w4a16) der Ausgaben v0.64 bis v0.67 per Bereichsabfrage aus den Zip-Dateien gelesen (v0.63 hat die Datei für Qwen3-4B nicht):

| Ausgabe | Modell | `model_files` | QAIRT | Größe der Zip-Datei |
| --- | --- | --- | --- | --- |
| v0.67.0 | Instruct-2507 | **Liste** | 2.51.0.260929181845 | 2 665 337 667 |
| v0.67.0 | Qwen3-4B | **Liste** | 2.51.0.260929181845 | 2 666 196 166 |
| v0.66.0 | Instruct-2507 | Objekt | 2.50.0.260828221209 | 2 659 737 495 |
| v0.66.0 | Qwen3-4B | Objekt | 2.50.0.260828221209 | 2 660 599 539 |
| v0.65.0 | Instruct-2507 | Objekt | 2.50.0.260828221209 | 2 529 557 705 |
| v0.65.0 | Qwen3-4B | Objekt | 2.50.0.260828221209 | 2 530 270 573 |
| v0.64.0 | Instruct-2507 | Objekt | 2.45.0.260326154327 | 2 534 543 150 |
| v0.64.0 | Qwen3-4B | Objekt | 2.45.0.260326154327 | 2 535 418 960 |

  Unterschiede der Struktur: In v0.67.0 ist `model_files` eine Liste mit `filename`, die Tensoren sind Listen mit `name` und `io_type`, dtype heißt `DTYPE_UINT16` (vorher `uint16`), runtime `RUNTIME_GENIEX_QAIRT` (vorher `geniex_qairt`),
  precision `PRECISION_W4A16`, `supplementary_files` eine Liste, neu `aihm_version` und `genie.supports_streaming`. **Was das 0.10.0-Plugin verlangt:** `model_files` als Objekt (Zeichenkette „metadata.json missing 'model_files' object“
  in `libgeniex_plugin_qairt.so`; Quelltext `parseQAIRTMetadata` in `core/src/llm/llm_spec_loader.cpp` des Plugin-Repositorys, Zeilen 177 bis 232: `model_files`, je Graphdatei `inputs` und `outputs` mit `shape`, ein erkennbarer Shard-Name
  wie `part1_of_4.bin`); `main` akzeptiert „object or array“ (Zeile 180) und liest die Einträge mit `forEachNamed(…, "filename")`. Das Format ist also neuer als das Android-SDK. Ob `main` (0.11) das Paket v0.67.0 lädt, ist damit
  erwartet, aber nicht geprüft; eine Android-Fassung 0.11 gibt es nicht (Maven 404, kein AAR in Qualcomms Veröffentlichung).
- **Kompatibilitäts-Metadaten (Option, kein Download):** Die Umwandlung der Datei von v0.67.0 ins alte Format ergibt `model_files` und `supplementary_files` **identisch** zu den echten Dateien von v0.66.0 (alle 4 Graphdateien, alle Tensornamen, Formen,
  dtype und Quantisierungsparameter; Test `RealMetadataCompatTest` mit den echten Dateien). Meine Sicherheit, dass das 0.10.0-Plugin damit die Metadaten akzeptiert: etwa 90 Prozent (die Quelle des Plugins liest nur diese Felder; nicht ausgeführt). Ob die mit QAIRT 2.51 gebauten
  `.bin`-Programme auf der Laufzeit 2.50.40 laufen, ist unbekannt (etwa 50 Prozent, keine Doku); dort bleibt das Risiko H1.
- **Änderung (Version 0.4-spike, versionCode 4):** (B) Die Kandidaten sind die Ausgabe **v0.66.0** (Instruct-2507, dann Qwen3-4B); die App lädt die Zip-Datei selbst (fortsetzbar, Bytezahl, CRC32 aller Dateien; keine Prüfsumme bei Qualcomm) und übernimmt sie über
  `HubSource.LOCALFS` mit dem Namen `local/…`; der Speicher wird vorher geprüft (Zip, entpackt, Reserve). (C) Löschen prüft nach und löscht übrig gebliebene Ordner im privaten Speicher der App selbst; „Gelöscht“ steht nur noch, wenn nichts mehr da ist. Die Beschriftung kommt aus den Dateien.
  (A) Option „Kompatibilitäts-Metadaten (kein Download)“, nach einem Ladefehler durch das Format auch als Dialog neben „Ältere Ausgabe laden“. (D) Alle Diagnosezeilen bleiben; neu die Hypothese H6 (Format).
- **Tests (JVM):** 122 von 122 grün (`DownloaderTest` 15 mit einem lokalen HTTP-Server: Voll-Download, Fortsetzen mit Range, Server ohne Range, abgerissene Verbindung, falsche Größe, 404, Abbruch, Zip-Prüfung; `MetadataCompatTest` 8, `RealMetadataCompatTest` 2,
  `SpikeRunnerTest` 44, `PullPlannerTest` 15, `LoadDiagnoseTest` 13, `ErrorTextTest` 9, `ReportFormatterTest` 9, `MetricsTest` 7). Rotprobe: dtype-Umwandlung entfernt, Anhängen beim Fortsetzen durch Neubeginn ersetzt und die eigene Löschprüfung entfernt: 7 Tests rot; zurückgesetzt, alle grün.
- **APK 0.4:** gleiche Signatur wie 0.1 bis 0.3 (Zertifikat-SHA-256 `ba38b227…c1ad`, Debug-Schlüssel des Containers), also ein Update. **Nicht geprüft:** der Download von Qualcomms Server von einem Telefon aus (gegen einen lokalen Server geprüft), der Import mit `LOCALFS` für diese Zip-Datei,
  ob das Modell mit dem Paket v0.66.0 lädt und läuft, ob die Kompatibilitäts-Metadaten genügen.

## Etappe 80c — zweiter Lauf auf dem Gerät und Diagnose des Ladefehlers (2026-11-19)

(Die Hauptvermutung H1 dieses Abschnitts ist durch 80d überholt: Die Ursache war das Metadaten-Format, siehe oben.)

- **Gerätebericht des Owners (Spike 0.2 auf dem Xiaomi 15, Android 16, Update über 0.1 ging):** Chip-Kennung laut SDK (lokal gelesen) `SM8750-AC`, obwohl
  `Build.SOC_MODEL` `SM8750` sagt. Pull von `ai-hub-models/Qwen3-4B-Instruct-2507` mit `SM8750-AC` über WLAN: „Download fertig in 291 s“. Danach bei Test 2 und
  3 (dreimal gleich): „FEHLER bei Schritt: Modell auf der NPU laden … java.lang.RuntimeException … Llm create failed: Model loading failed“, ohne Code und
  ohne weiteres Detail, kein Absturz. Der Knopf „Paketliste“ lief: 21 Modelle; Qwen3 0.6B, 1.7B, 4B, 4B-Instruct-2507 und 8B nennen alle `8-elite-for-galaxy`.
  RAM 10,9 GB, 222 GB frei. **Das Laden auf der NPU ist damit auf dem Gerät gescheitert; Ursache offen.**
- **Recherche (aus Qualcomms Dateien gelesen, nichts auf dem Gerät):** (a) Neueres `geniex-android` gibt es nicht auf Maven Central: neueste Fassung 0.10.0
  (maven-metadata, 2026-10-28), 0.11.0 und 0.10.1 antworten 404. Qualcomms Veröffentlichungsliste auf S3 kennt v0.11.0 (2026-11-12), enthält aber nur CLI- und
  SDK-Pakete für Linux und Windows, kein Android-AAR (die erratenen AAR-Namen antworten 403). Eine neuere Laufzeit ist so nicht zu bekommen.
  (b) Versionsregel: Das Plugin lädt QNN über die versionierte C-Schnittstelle mit Untergrenze QNN C API 2.27 („older and newer QAIRT runtimes load without ABI
  breaks“, Notizen `run.md` des GenieX-Repositorys); gebaut gegen QAIRT 2.50.40. Eine Prüfung der Paketversion gegen die Laufzeit steht in keiner Doku. In
  `libgeniex_core.so` stehen die Fehlerzeilen, die beim Laden entstehen können („Could not create context from binary“, „Failed to map context Binary“, „Device
  Creation failure“, „Unrecognized system context binary info version“). Ob „Model loading failed“ mit Laufzeit 2.50.40 und einem 2.51-Paket der erwartete Ausgang ist,
  ist nirgends belegt; es ist die Hauptvermutung H1. (c) Ältere Ausgaben liegen noch auf S3 (HEAD 200) für beide Modelle, Galaxy-Paket, Laufzeit `GENIEX_QAIRT`: v0.67.0
  mit QAIRT 2.51.0 (das gescheiterte Paket), **v0.66.0 und v0.65.0 mit QAIRT 2.50.0**, v0.64.0 und v0.63.0 mit 2.45.0; Größen Instruct-2507 v0.66.0 2 659 737 495 Bytes,
  v0.65.0 2 529 557 705; Qwen3-4B v0.66.0 2 660 599 539, v0.65.0 2 530 270 573. Die Dateien im Paket sind gleich aufgebaut (`metadata.json`, `genie_config.json`,
  `htp_backend_ext_config.json` von v0.66.0 und v0.67.0 per Bereichsabfrage gelesen: gleiche Konfiguration, SoC 69, DSP v79; nur die Version unterscheidet sich). Das SDK
  wählt die Ausgabe über die Umgebungsvariable `GENIEX_AIHUBVERSION` (Quelltext: ohne Variable liest es `releases/latest`, mit Variable `releases/<Ausgabe>`; die Listen
  `releases/v0.66.0/` und `v0.65.0/` bestehen). (d) Die Doku nennt „Model loading failed“ nicht. Nächstliegende Zeilen der Fehlerhilfe: „Qualcomm AI Engine Direct
  load fails with ‚unknown model name‘ — The model id returned by Qualcomm AI Hub must match an entry in the Qualcomm AI Engine Direct runtime's registry
  (`qwen3_4b_instruct_2507`, `qwen2_5_vl_7b_instruct`, etc.)“ und für die Konfiguration „Qualcomm AI Engine Direct rejects `nGpuLayers != 0` and `nCtx != 0` with
  `PARAM_NOT_SUPPORTED`“ (beides ist hier eingehalten: die Konfiguration setzt beide auf 0, der Name ist der registrierte).
- **Leitende Vermutung H1:** Das Paket der Ausgabe v0.67.0 ist mit QAIRT 2.51 gebaut, die Laufzeit der App ist 2.50.40; die Ausgabe v0.66.0 ist mit der Version der
  Laufzeit gebaut. Die Ausgabe v0.67.0 erschien nach dem AAR 0.10.0 (2026-10-28), die Anleitung und das AAR gehören also vermutlich zu v0.66.0. Bestätigt wird H1 durch (1) der Bericht
  nennt Paket 2.51.0 gegen Laufzeit 2.50.40 und (2) nach dem Ersetzen durch v0.66.0 lädt das Modell. Widerlegt wäre H1, wenn auch v0.66.0 mit demselben Fehler scheitert.
  Konkurrierend: H2 (Systembibliotheken des KI-Chips für die App nicht sichtbar), H3 (Chip-Zugriff, die Zeilen „Device Creation failure“ im Protokoll), H4 (Speicher),
  H5 (Dateien beschädigt, wenig wahrscheinlich nach „Download fertig“).
- **Änderung (Version 0.3-spike, versionCode 3):** Knopf 2 führt vor dem Laden Befunde auf den vorhandenen Dateien aus (kein neuer Download, nichts wird gelöscht): Dateiliste
  mit Größen, QAIRT-Version des Pakets (Metadaten-Datei) gegen die Laufzeit (aus `libQnnHtp.so`), HTP-Konfiguration, Herstellerbibliotheken und deren öffentliche Listen,
  DSP-Ordner, Speicher, Ladetests der Bibliotheken des KI-Chip-Teils (die Java-Schnittstelle des SDK hat keinen Chip-Selbsttest ohne Modell), dann den Ladeversuch mit
  Marker im eigenen Protokoll und danach Prozessumgebung (`ADSP_LIBRARY_PATH`, geladene Bibliotheken) und „Protokoll der Laufzeit“ (gefilterte eigene logcat-Zeilen);
  jede Gruppe nennt die Vermutung, die sie prüft. Die Protokollstufe lässt sich in Java nicht ändern (`JNI_OnLoad` setzt Stufe 4); `GENIEX_LOG=trace` wird per
  `Os.setenv` versucht. Kandidatenliste neu: Instruct-2507 und Qwen3-4B, je Ausgabe **v0.66.0** (QAIRT 2.50); scheitert das Laden eines Pakets, das neuer als die Laufzeit
  ist, bietet die App per Dialog das ältere Paket an (ersetzt das vorhandene; 2,7 GB; nur nach Tipp).
- **Tests (JVM):** 83 von 83 grün (`LoadDiagnoseTest` 13, `PullPlannerTest` 12, `SpikeRunnerTest` 33, `ErrorTextTest` 9, `ReportFormatterTest` 9, `MetricsTest` 7). Rotprobe: Richtung des
  Versionsvergleichs vertauscht und den Filter für die festen Prüftexte entfernt: 8 Tests rot; zurückgesetzt, alle grün.
- **APK 0.3:** gleiche Signatur wie 0.1 und 0.2 (Zertifikat-SHA-256 `ba38b227…c1ad`, Debug-Schlüssel des Containers), also ein Update. **Nicht geprüft:** alles davon auf einem Telefon: ob
  `logcat` aus der App Zeilen liefert, ob `GENIEX_AIHUBVERSION` die Ausgabe wirklich festlegt (die App prüft die Version nach dem Pull und meldet sonst einen Fehler), ob v0.66.0 lädt.

## Etappe 80b — erster Lauf auf dem Gerät und Korrektur (2026-11-19)

- **Gerätebericht des Owners (Xiaomi 15, Android 16 / API 36, Chip laut System QTI SM8750, RAM 10,9 GB, 222 GB frei):** SDK-Start in
  Ordnung (SDK 0.10.0, QAIRT-Plugin 2.50). Schritt 1 mit `ai-hub-models/Qwen3-4B`, Chipset `SM8750`: ein vom Nutzer abgebrochener
  Versuch, danach zweimal `PullEvent.Error`, SDK-Code `-100015`, Text „geniex_model_pull failed (rc=-100015)“. Das ist der erste echte
  Geräteteil; Test 2 und 3 liefen noch nicht, nichts wurde geladen.
- **Bedeutung von -100015 (aus dem Quelltext von Qualcomms GenieX gelesen):** `GENIEX_ERROR_COMMON_CHIPSET_UNAVAILABLE`
  (Quelltext des SDK, Datei types im Ordner sdk/model-manager/src/ffi). Ursache: `SM8750` ist in Qualcomms Qualcomms Chipliste kein Alias eines Chips; nur `sm8750-ac`
  (`qualcomm-snapdragon-8-elite-for-galaxy`) ist bekannt. Das SDK findet also für `SM8750` nie ein Paket, bei keinem Modell. Auf dem
  Gerät nicht gegengeprüft, aber die Kette (Manifest, Alias-Suche, Fehler) ist im Quelltext eindeutig. Die erste Fassung der App erkannte den
  Fall nicht, weil sie auf Texte statt auf den Code schaute; der Text enthält nur den Code.
- **Paketprüfung auf Qualcomms Server (HEAD, nichts geladen; Muster `qaihub-public-assets.s3.us-west-2.amazonaws.com/qai-hub-models/models/<id>/releases/v0.67.0/<id>-geniex_qairt-w4a16-<chip>.zip`):**
  Qwen3-4B, `qualcomm_snapdragon_8_elite`: 403 (gibt es nicht); Qwen3-4B, `…_8_elite_for_galaxy`: 200, 2 666 196 166 Bytes;
  Qwen3-4B-Instruct-2507, `…_8_elite`: 403; Qwen3-4B-Instruct-2507, `…_8_elite_for_galaxy`: 200, 2 665 337 667 Bytes. Auch Modellliste
  und die Paketliste beider Modelle (Laufzeit `RUNTIME_GENIEX_QAIRT`) kennen für den 8 Elite nur die Galaxy-Pakete.
- **Änderung (Version 0.2-spike, versionCode 2):** Die Liste der Pakete (`PullPlanner.CANDIDATES`): 1. Qwen3-4B-Instruct-2507 / `SM8750-AC`,
  2. Qwen3-4B / `SM8750-AC`. Nach jedem Fehlschlag zeigt die App Fehler (mit Namen des SDK-Codes) und bietet über einen eigenen Dialog das nächste
  Paket (Name, Größe, Unterschied, „kann scheitern“) oder, wo es sinnvoll ist, dasselbe noch einmal (Fortsetzen) an; Abbruch durch den Nutzer ist
  kein Fehler. Bei Rückfall und Fehlern zeigt der Bildschirm, welches Paket aktiv ist und welche mit welchem Fehler aufgegeben wurden. Knopf „Modell /
  angefangenen Download löschen“ erklärt, wann er dran ist. Neu: Knopf „Paketliste bei Qualcomm abfragen“ (kleine Liste, kein Modell), Chip-Kennung
  laut SDK im Bericht, je Versuch Modell-ID, Chipset-ID, freier Speicher und Netzart (Berechtigung `ACCESS_NETWORK_STATE`). Weiter gilt: jeder Download
  ist ein eigener Tipp mit Dialog. Das Denken bleibt aus; Instruct-2507 denkt ohnehin nicht (laut Doku ist `enable_thinking=False` dort ein No-op).
- **Tests (JVM):** 61 von 61 grün (`MetricsTest` 7, `ErrorTextTest` 9, `PullPlannerTest` 11, `ReportFormatterTest` 9, `SpikeRunnerTest` 25).
  Rotprobe: In `PullPlanner` die Folge von `-100015` auf „Wiederholen sinnvoll“ gesetzt und `next` um eins verschoben: 6 Tests rot; zurückgesetzt, 61 grün.
- **APK 0.2:** 97 103 306 Bytes, gleiche Signatur wie 0.1 (Debug-Schlüssel des Containers, Zertifikat-SHA-256 `ba38b227…c1ad`), also als Update
  installierbar. **Nicht geprüft:** ob eines der Galaxy-Pakete auf dem Xiaomi 15 lädt oder läuft; ob `remove` angefangene Downloads löscht; die
  neuen Dialoge auf einem Telefon.

## Etappe 80 — GenieX-Spike (Begleit-App)

(Stand der ersten Fassung 0.1; der erste Lauf auf dem Gerät und die Korrektur stehen oben unter 80b. Die Aussage zur Chip-Kennung `SM8750` in dieser Fassung ist überholt: sie ist bei Qualcomm unbekannt.)

**Auf einem Gerät ist NICHTS gelaufen.** Weder die App noch das SDK noch das Modell wurden auf einem Telefon, einem
Emulator oder sonst irgendwo ausgeführt. Alles unten ist aus den Dateien gelesen oder von der JVM-Prüfung der eigenen Logik.

- **Stand:** 2026-11-19, Arbeitsbranch `wt-companion-80`, nicht gepusht. Auftrag: kleine getrennte App `companion/`, die
  Qualcomms fertiges Qwen3-4B über GenieX (`com.qualcomm.qti:geniex-android:0.10.0`) auf der NPU des Xiaomi 15 laufen lassen
  soll und dem Owner zeigt, ob und wie schnell. Keine Änderung an `app/`, `agent-core/` oder dem Haupt-Build; nur
  `scripts/docs_sync.json` (Quellmuster für `companion/`) und Docs.
- **Aus den Dateien belegt:** Jeder SDK-Aufruf wurde mit `javap` gegen das AAR (0.10.0) geprüft und kompiliert: `GenieXSdk.getInstance().init(Context, InitCallback)`,
  `getSdkVersion`, `getPluginVersion`, `getQairtRuntimePath`; `ModelManagerWrapper.pullFlow(ModelPullInput)`, `getPaths`, `remove`;
  `ModelPullInput(model_name, hub, chipset)`; `LlmCreateInput(model_path, tokenizer_path, config, runtime_id, compute_unit)`;
  `ModelConfig(nCtx, nGpuLayers)`; `LlmWrapper.builder().llmCreateInput(..).build()`, `applyChatTemplate(Array<ChatMessage>, tools, enableThinking, ..)`,
  `generateStreamFlow(prompt, .., config)`, `stopStream`, `destroy`; `GenerationConfig(maxTokens)`; `ProfilingData`. Vollständige Liste im
  Bericht des Lead und in `docs/ARCHITECTURE.md` → Begleit-App. Das Beispiel der Doku für `generateStreamFlow` passt in 0.10.0 nicht
  (P322); die Namen der Parameter bestätigt erst der Compiler.
- **Gebaut:** `./gradlew -p companion :app:testDebugUnitTest :app:assembleDebug` endet mit BUILD SUCCESSFUL. APK etwa 97 MB, Paket
  `dev.personal.secondhand.companion`, targetSdk 35, nur `arm64-v8a`, Berechtigung nur `INTERNET`, 52 native Bibliotheken des SDK
  (darunter `libgeniex_plugin_qairt.so`, `libQnnHtp.so`, `libQnnHtpV79*.so`, `libnpu_jni.so`), `extractNativeLibs=true`.
- **Tests (JVM, JUnit 4, ohne SDK):** 48 von 48 grün: `MetricsTest` 7, `ErrorTextTest` 7, `PullPlannerTest` 7,
  `ReportFormatterTest` 9, `SpikeRunnerTest` 18 (Fake des Ports `NpuPort`). Rotprobe: Faktor in `Metrics.tokensPerSecond` von 1000 auf 100
  und die Bedingung in `PullPlanner.afterPullFailure` auf `false` gesetzt: 7 Tests rot (je 2 in `MetricsTest`, 1 in `PullPlannerTest`,
  1 in `ReportFormatterTest`, 3 in `SpikeRunnerTest`); beides zurückgesetzt, danach 48 von 48 grün. Diese Tests belegen die Rechnung,
  die Entscheidung „zuerst SM8750, dann SM8750-AC anbieten“, die Fehlertexte und den Ablauf gegen einen Fake, nicht das Verhalten des SDK.
- **Hauptrisiken (alle nur auf dem Gerät klärbar):** (1) Für das Xiaomi 15 gibt es von Qualcomm kein Bundle für `SM8750`; die
  Erkennung des Fehlers beruht auf Strings aus `libgeniex.so`, nicht auf einem beobachteten Fehler. (2) Das Galaxy-Bundle (`SM8750-AC`)
  läuft auf einem Nicht-Galaxy-SM8750 vielleicht nicht. (3) Bundle QAIRT 2.51 gegen die gebündelte Laufzeit 2.50: Laden scheitert,
  Absturz im nativen Code oder falsche Ausgabe bei voller Geschwindigkeit. (4) Ob `enableThinking = false` bei Qwen3-4B den Denkblock wirklich
  verhindert, ist nicht belegt. (5) Ob die Rechnung auf der NPU läuft, kann die App nur über Laufzeitkennung und Tempo vermuten (P325).
  (6) Nicht geprüft: Aussehen auf dem Telefon, Speicher- und Wärmeverhalten, Rotation (die App ist auf Hochformat fixiert), Abbruch mitten im
  Download oder in der Erzeugung, der Name der Fehlerklassen des SDK.
- **Nicht geprüft:** `FEATURES.md` führt die Begleit-App nicht (keine Tastaturfunktion).
## Etappe 79 — Autofill-Vorschläge robust

- **Prüfer (lesend, 2026-11-20, Lebenszyklus gegen die AOSP-Quellen von Android 11 gelesen):** kein Befund ab
  mittlerer Schwere. Offen, nicht behoben: (1) eine leere Antwort des Systems („Chips löschen“) wird wie vor der
  Etappe ignoriert und macht laufende Chips nicht ungültig; (2) bei einer erneuten Anfrage fürs selbe Feld kann
  kurz eine unvollständige Chip-Reihe stehen bleiben; (3) die größte Breite ist jetzt Leistenbreite minus 66 dp
  (auf einem 1080-px-Telefon etwa 900 statt 740 px), ein Passwortmanager mit maximal breiten Chips füllt damit
  fast die Leiste; (4) die Verdrahtung in `LatinIME` und `createView` deckt kein Test ab, und der Gerätetest mit
  drei Chips beweist die Reihenfolge der Anzeige, nicht den Umgang mit vertauschter Ankunft.

- **Gelesen und bestätigt (Code, nicht Gerät):** Die vier gemeldeten Schwächen waren alle richtig. (W-a) Feste Breite 100/740 px, dreimal derselbe Wert
  (`InlineAutofillUtils.java`, `createInlineSuggestionRequest`). (W-b) `createView` fügte jedes Chip-Bild im Rückruf mit `container.addView(view)` an,
  also in der Reihenfolge der Fertigstellung; ein `null`-Bild fiel still weg. (W-c) Weder `onInlineSuggestionsResponse` noch der Rückruf prüften Feld
  oder Eingabeende; `onFinishInput`/`onStartInput` rührten Autofill nicht an. (W-d) Nichts gab die Ansichten frei; die Prüfung per `javap` auf `android.jar`
  (API 34 und 37, nur Stubs, keine Rümpfe) zeigt aber, dass `InlineContentView` und `InlineSuggestion` keine Freigabe-Methode haben: also
  nichts zu beheben, dokumentiert in P320. Richtlinie (nur festgehalten, Verhalten unverändert): Die Chips erscheinen in Passwortfeldern und im
  Inkognito-Modus (nur der Schalter „Vorschlagsleiste aus“ blendet sie aus); gewollt für Passwortmanager.
- **Geändert (je ein Commit):** W-a `InlineAutofillSizing` (Breite aus Leiste oder Anzeige und Dichte, Mindestbreite 40 dp); W-b `InlineAutofillSlots` (Chip an
  der Stelle seines Index, Fehlschlag oder fehlender Rückruf blockiert nicht); W-c `InlineAutofillGeneration` (Token, `open`/`close`/`invalidate`/`beginResponse`).
  Geänderte Upstream-Dateien: `InlineAutofillUtils.java`, `LatinIME.java` (kleine Stellen), `InputLogic`/`RichInputConnection`/`PointerTracker` unberührt.
- **Getestet (Robolectric/JUnit, lokal, Stand `ce006a1` plus Docs):** `InlineAutofillSizingTest` 10, `InlineAutofillSlotsTest` 9, `InlineAutofillGenerationTest` 10, alle grün.
  Abgedeckt: Breite für Telefon, kleines Telefon, Tablet, Querformat, Dichte, Leiste noch nicht gelayoutet, nichts bekannt, Maximum nie unter Minimum; Reihenfolge bei allen
  24 Ankunftsfolgen von vier Chips, Fehlschlag, nie ankommender Chip, doppelter Rückruf, unbekannter Index; Antwort ohne Eingabe, nach Eingabeende, neue Anfrage,
  neue Antwort, Schließen, veralteter Rückruf.
- **Rot-Nachweis:** Mit sabotierten Helfern (Breite fest 740, Einfügestelle immer am Ende, `isCurrent` immer wahr und `beginResponse` ohne Eingabeprüfung)
  schlugen alle drei Klassen fehl (Generation 9 von 10, Sizing 8 von 10, Slots 5 von 9, XML gelesen); danach zurückgesetzt, im Endstand alle grün.
- **Bestehende Tests, die Leiste oder `LatinIME` berühren** (`InputLogicTest`, `InputTest`, `FieldEndHooksTest`, `BatchDeliveryTest`, `SuggestTest`, `FlatStyleTest`,
  `FormatGuardChipsTest`, `ScreenshotChipTest`, `UpdateChipTest`, `StripRequestsTest`, `LastFieldTest`, `FieldSuggestionChipsTest`, `SmartPasteChipsTest`, `KeyboardCommandsTest`,
  `ClipCommandTest`, `LiveLockGateTest`, `FlatMenuTest`, `FlatPanelTest`, `KeyNodePositionTest`): 539 Tests mit den neuen, 1 Fehler: der geerbte
  `InputLogicTest.insertLetterIntoWordHangulFails`. Kein bestehender Test und keine Assertion geändert.
- **Gerätetest-Erweiterung (geschrieben, nicht gelaufen):** `FakeAutofillService` bietet drei Datensätze („Test 73c“, „Test 73c-2“, „Test 73c-3“); `autofill_inline`
  prüft zusätzlich, dass die Titel-Knoten (`autofill_inline_suggestion_title`) in der Leiste von links nach rechts in dieser Reihenfolge stehen, und tippt den linken Chip; die
  bisherigen Prüfungen und der Kontrolllauf sind unverändert. Die Test-App kompiliert (`./gradlew -p tools/devicetest :app:assembleDebug`), das Skript besteht `py_compile`.
  Ungeprüft: ob die Titel-Knoten im Emulator lesbar und eindeutig dem Streifen zugeordnet sind, ob der Dienst drei Datensätze mit den drei Spezifikationen so ausliefert,
  und ob der Tipp auf den linken Chip weiter trifft.
- **Gerätelauf und Korrektur (Stand 1972217, drei Emulatoren, Android 14):** Auf zwei Emulatoren bestand `autofill_inline` mit allen drei Titeln in
  der Reihenfolge; ein Emulator scheiterte zweimal (beim ersten Versuch liefen die Szenarien dort gar nicht an) mit „… got ['Test 73c', 'Test 73c-2']“
  nach den 12 s: ein Chip kam nie. Ursache (aus dem Code geschlossen, nicht am Gerät gesehen): `InlineAutofillGeneration.open()` erhöhte die Generation;
  ein zweiter `onCreateInlineSuggestionsRequest` oder ein `onStartInputInternal` (Neustart derselben Eingabe) zwischen Antwort und letztem Rückruf machte die Rückrufe
  der noch gültigen Antwort ungültig, und ohne neue Antwort blieb eine halbe Reihe stehen. Welcher der beiden Wege es auf dem langsamen Emulator war, ist nicht belegt; beide sind behoben. Vor Etappe 79 wäre der
  späte Chip einfach hinzugekommen (Regression durch die Generationslogik, vom Prüfer als gering vorhergesagt). Regel jetzt: Die Generation ändert sich nur bei einer neuen nicht
  leeren Antwort, `close()` und `invalidate()`; `open()` öffnet nur eine geschlossene Generation. Neue Tests `aRestartOfTheSameInputKeepsTheResponseInFlightCurrent`,
  `aSecondRequestForTheSameFieldKeepsTheResponseInFlightCurrent`, `lateCallbacksOfAValidResponseStillAddTheirChipsAfterARestart` (rot mit der alten Fassung: 3 von 12 fehlgeschlagen, XML gelesen; jetzt
  `InlineAutofillGenerationTest` 12/12, Sizing 10/10, Slots 9/9). Geändert, weil sie die falsche Regel festschrieben: `aFieldThatStartsWithoutAFinishInBetweenAlsoMakesOldCallbacksStale` und
  `aNewRequestMakesTheOldResponseStale` (ersetzt durch die ersten beiden neuen Tests; „ein Feld nach einem Ende macht alte Rückrufe ungültig“ steht weiter als `aFieldThatStartsAfterAFinishMakesOldCallbacksStale`).
  Das Szenario schreibt jetzt je Abfrage mit, wie viele Titel sichtbar waren („1@0.8s 2@1.6s 2@12s“), damit ein langsamer dritter Chip von einem fehlenden unterscheidbar ist; die Prüfung und die 12 s sind unverändert.
  Der Gerätelauf mit der Korrektur steht aus.
- **Nicht geprüft:** echte Passwortmanager, ein echtes Telefon, Drehen mit offenen Chips (ob das System dann eine neue Anfrage stellt), das Verhalten
  der Plattform bei einer Antwort zwischen Ende und Start der Eingabe, die echte Freigabe der Oberflächen, Aussehen der breiteren Chips (Tablet, Querformat), die Verdrahtung in
  `LatinIME`/`createView` selbst (nur die Entscheidungslogik ist getestet; `InlineSuggestion` lässt sich ohne Plattform nicht erzeugen).

## Etappe 77b — Umbenennung in „Ablage“

- **Änderung (nur Wortlaut, keine Logik):** Die Prompt-Ablage heißt „Ablage“, ein Prompt „Eintrag“
  (Entscheidung des Owners: mit Ordnern ist sie eine dauerhafte, allgemeine Ablage). Geändert:
  `values/` und `values-de/agent_prompt_strings.xml`, `backup_restore_message` in `values/` und
  `values-de/strings.xml`, Suchbegriffe (`agent_search_kw_agent_prompts` behält „prompt“),
  `tools/devicetest/devicetest.py` (Texte der Szenarien `prompt_store` und `prompt_folders`; die
  Gegenprobe im Passwortfeld sucht „ablage in der komma-taste“ und weiter „prompt“), Tests mit
  Klartexten (`PromptsScreenTest`, sechs Zeilen), Docs. Namen von Ressourcen, Klassen, Dateien,
  Testmarken und das Speicherformat sind unverändert.
- **Tests (Robolectric, lokal):** `PromptStoreTest`, `PromptsScreenTest`, `PromptsWindowTest`,
  `BackupPromptsTest`, `SettingsSearchTest`, `SettingsBarAreaTest`: Zahlen im Bericht des Leads. Kein
  Gerätetest: Die Emulator-Szenarien sind nur angepasst und nicht gelaufen.

## Etappe 77 — Ordner in der Prompt-Ablage

- **Emulator (2026-11-20, Android 14):** neues Szenario `prompt_folders` über die echten Einstiege: Ordner
  „Arbeit73“ auf der Einstellungsseite anlegen (Name auf der echten Tastatur getippt), im Fenster der Tastatur
  die Zeile „Alle / Arbeit73 / Ohne Ordner“, Kopiertes im Ordner speichern und einfügen, zweiten Text ohne Ordner
  speichern, Filter prüfen. Lauf 48 (a689d7f): 23 von 23. Lauf 49 (drei Emulatoren): alle drei grün.
  Kontrolllauf 50 (drei Emulatoren): grün, das heißt jedes Szenario wurde auf jedem Emulator rot (nur die
  Job-Ergebnisse gelesen, nicht die einzelnen Zeilen). Läufe 46 und 47 scheiterten am Skript: ein Wisch über
  eine Zeile einer Liste, die nicht scrollt, fügte die Zeile ein und schloss das Fenster; das Skript wischt
  jetzt nur noch, wenn die Liste überläuft. Ob ein kurzer Wisch auf einem Telefon ebenso als Tipp zählt, ist
  nicht geprüft (vermutlich normales Android-Verhalten innerhalb der Zeile). Kein Vergleich wurde geändert.
- „SecondHand Tests“ Lauf 142 (0add48d) und Lauf 145 (a689d7f) grün, je vier Jobs. Test-Build 36 (0add48d).
- Weiter nicht geprüft: Aussehen und Scrollen der Ordner-Zeile mit vielen oder langen Namen, Ziehen beim
  Sortieren, TalkBack, Querformat, ein echtes Telefon.

Stand: 2026-11-19, Arbeitsbranch `wt-folders-77` (Commits siehe Bericht des Lead). Auftrag des Owners: „Kannst du bitte Ordner im prompt
space möglich machen? Dann wird er von prompt space zur dauerhaften, universellen Ablage“. Betroffen: `PromptStore` (Ordner, Format 2),
`PromptsView` (Chip-Reihe), `AgentEditorController` (`showPromptFilter`, `saveClipAsPrompt`), `AgentPromptsScreen` (Chips, Ordner-Editor,
Ordner-Wähler), `BackupRestorePreference` (unverändert; `decodeBackup` liefert jetzt eine `PromptLibrary`). Kein `InputLogic`,
`RichInputConnection`, `PointerTracker`.

- Tests (Robolectric, XML der Läufe gelesen): `PromptStoreTest` 47 von 47 (vorher 25), `PromptsScreenTest` 53 von 53 (vorher 29),
  `PromptsWindowTest` 35 von 35 (vorher 25), `BackupPromptsTest` 23 von 23 (vorher 18), `RestoreSafetyTest` 15 von 15. Die 97 bestehenden Tests blieben
  unverändert und liefen vor den neuen grün; keine Assertion geändert, entfernt oder geschwächt.
- Geprüft: Migration einer Datei im Format 1 (Bytes eines Stands von 74, laden, Prompts ohne Ordner, Schreiben ergibt dieselben Bytes,
  Ausgabe der Sicherung gleich der Datei); Format 1 bleibt, solange es keinen Ordner gibt, Format 2 mit Ordnern, zurück zu Format 1 nach
  dem letzten Löschen; Ordner anlegen (getrimmt, hinten), umbenennen (Platz und Prompts bleiben), löschen (Prompts bleiben, Plätze und
  Zahl der verschobenen), sortieren; Namensregeln (leer, nur Leerraum, 40/41 Zeichen auch mit Surrogatpaar, Steuerzeichen, einzelne
  Surrogate, gleich ohne Beachtung der Schreibweise, Umbenennen auf den eigenen Namen); 50 Ordner; 200 Prompts insgesamt und die
  Grenzen für Titel, Text und Datei auch in Ordnern; Prompt in einen Ordner legen und verschieben (Platz bleibt); Sortieren in einem
  Ordner tauscht nur dessen Plätze (Reihenfolge der übrigen bleibt); abgelehnte Änderungen ändern weder Bytes noch `version`; 17 Dateien,
  die der Leser ablehnt (fehlender Ordner, Version 3, falsche Schlüssel je Format, doppelte Ids, Namen außerhalb der Regeln, 51
  Ordner, ...) sind unbrauchbar, bleiben byte-gleich und lassen jeden Schreibvorgang mit `IO` scheitern; „zurücksetzen“ ist der Ausweg;
  gesperrtes Gerät; Sicherung mit Ordnern (nur mit mindestens einem Prompt; ein Speicher nur mit Ordnern hat keinen Eintrag, ein handgemachter Eintrag mit Ordnern und ohne Prompts ist `NO_ENTRY` und lässt Prompts und Ordner byte-gleich), alte Sicherung (Format 1) stellt wie vorher her und ersetzt die Ordner, kaputte
  Einträge bleiben `CORRUPT`. Fenster: keine Chip-Reihe ohne Ordner, Chips in der Ordnerreihenfolge, „Ohne Ordner“ nur bei Bedarf,
  Bedienungshilfe-Texte und Zustand „Ausgewählt“, Filter, leerer Ordner, Einfügen aus gefilterter Liste, Speichern in den gezeigten Ordner
  (auch „Schon gespeichert“ je Liste), gemerkter Chip ohne Schreiben (Datei und Einstellungen unverändert), Rückfall auf „Alle“, Chip-Tipp
  nach Sperre, Geheimnis und gesperrtes Feld bleiben abgelehnt, gelöschter Ordner speichert nichts. Seite: keine Chips ohne Ordner,
  Anlegen/Umbenennen/Löschen/Sortieren, Namensprüfung beim Tippen und im Speicher, 50. Ordner, Rückfrage mit Zahl, Ordner-Wähler,
  Standard-Ordner für neue Prompts, Verschieben im Editor, Zurück zählt den Ordner als Änderung, gelöschter Ordner im offenen Editor,
  Zustand nach Neustart der Aktivität, unbrauchbare Datei mit fehlendem Ordner.
- Rot-Beweise (je ein Lauf mit gleichzeitig eingebauten Fehlern in den Produktionsdateien, danach `git checkout` der Dateien): (1)
  `deleteFolder` löscht die Prompts des Ordners: `PromptStoreTest.deletingAFolderKeepsItsPromptsInNoFolderAndInTheirPlaces`
  „nothing deleted, nothing moved in the order expected:<[p4, p3, p2, p1]> but was:<[p4, p2]>“, dazu zwei Tests der Seite
  („no prompt was deleted“, `deletingTheLastFolderRemovesTheChipRowAndKeepsEveryPrompt`). (2) `encode` schreibt immer Format 2:
  `anOldFileWithoutFoldersLoadsUnchanged…` (zeigt den Unterschied in den Bytes) und `aFileWithoutFoldersIsWrittenInTheOldFormat…`,
  dazu der bestehende Test `BackupPromptsTest.aBackupOfAnEmptyListHasNoEntry`
  (`expected:<{"storageVersion":[1],"prompts":[]}> but was:<{"storageVersion":[2,"folders":[]],"prompts":[]}>`) und
  `anOldBackupWithoutFoldersRestoresAsBefore` („Array sizes differ“). (3) `exportBytes` prüft nur Prompts: `theBackupCarriesFolders…`
  („a folder without prompts is worth saving. Actual: null“) und `aBackupWithOnlyFoldersIsSavedAndRestored`. (4) `saveClipAsPrompt`
  speichert ohne Ordner: `PromptsWindowTest.saveCopiedTextGoesIntoTheFolderShown` („expected:<586638c0-…> but was:<null>“). (5) Chip-Reihe auch
  ohne Ordner: `withoutFoldersThereIsNoChipRowAndTheWindowLooksAsBefore` („expected:<8> but was:<0>“, also sichtbar statt GONE). (6) Die
  Seite zeigt immer alle Prompts statt des Filters: `aChipFiltersTheListAndAllShows…` und `sortingInsideAFolderListsOnlyItsPrompts…`
  („only the prompts of the shown folder are in the dialog“). Danach: Dateien zurückgesetzt, letzter Lauf auf dem Endstand (siehe Zahlen oben).
- Nachprüfung (Prüfer-Befunde, gleicher Stand): (1) Ordner allein werden nicht gesichert und ersetzen beim Wiederherstellen nie etwas
  (`exportBytes` null ohne Prompts, Eintrag ohne Prompts `NO_ENTRY`); mein eigener Test „a folder without prompts is worth saving“ (neu in 77, kein
  älterer Test) wurde zu `theBackupCarriesFoldersWithPromptsButAFileWithOnlyFoldersHasNoEntry` und `aBackupWithOnlyFoldersIsSavedAndRestored` zu
  `aStoreWithOnlyFoldersHasNoBackupEntry`; neu `anEntryWithFoldersButNoPromptsNeverReplacesAStoreWithPromptsAndFolders`. (2) Der Leser lehnt zwei Namen, die
  sich nur in der Schreibweise unterscheiden, nicht mehr ab (`twoFolderNamesThatDifferOnlyInCaseAreReadAndStayWritable`: Datei mit „Arbeit“ und „ARBEIT“, Hinzufügen,
  Ändern, Sortieren gehen; Anlegen und Umbenennen prüfen weiter). (3) Löschdialog liest die Zahl frisch, Seite lädt bei `ON_RESUME` neu
  (`theFolderDeleteDialogCountsWhatTheStoreHoldsWhenItOpens`, `thePageReloadsTheStoreWhenItResumes`). (4) Ordner-Editor fragt vor dem Verwerfen
  (`aChangedFolderNameAsksBeforeCancelAndBackDiscardAndUnchangedClosesAtOnce`). (5) Schreibmarke am Ende (der Test erwartet jetzt „Ax“ statt „xA“). (6) Der erste Teil des
  Fenster-Tests war leer; er prüft jetzt, dass ein Chip eines versteckten Fensters `rememberedFilter` nicht ändert, und die Produktion hat die Sperre
  (`this@PromptsView.visibility`); die zweite Hälfte (Chip-Tipp nach Sperre) blieb. Neu: ein Speicher knapp unter 2 MiB, der den ersten Ordner bekäme,
  gibt `FILE_FULL` und bleibt byte-gleich (`aStoreNearTheFileLimit…`). Rot-Beweise (alle Sabotagen in einem Lauf, danach zurückgesetzt): `expected:<NO_ENTRY> but was:<APPLIED>`;
  `expected:<[preferences.json]> but was:<[preferences.json, agent/agent_prompts.json]>`; Namenskollision: `expected:<READY> but was:<UNUSABLE>`;
  `FILE_FULL`-Prüfung entfernt: `expected:<FILE_FULL> but was:<null>`; Schreibmarke bei 0: `expected:<[Ax]> but was:<[xA]>`; Sperre des Chips entfernt: „a tap in a hidden
  window moved the remembered filter“; alte Zahl im Löschdialog, Neuladen bei Resume entfernt und Verwerfen-Rückfrage entfernt: je `assertExists` fehlgeschlagen.
- Nicht geprüft: kein Gerät, kein Emulator (Aussehen der Chip-Reihe, Scrollen mit vielen oder langen Ordnernamen, Querformat, Tablets,
  flacher Stil, TalkBack mit den Chips, echtes Ziehen im Dialog „Ordner sortieren“: die Tests drücken dort „OK“ ohne Ziehen und prüfen die Speicher-Logik
  getrennt über `confirmFolderOrder` und `confirmPromptOrder`); die echte Wiederherstellung im Dialog (braucht eine Activity, wie in 76); ein Prüfer
  hat den Stand noch nicht gelesen; der Pfad „Ordner zwischen Lesen und `add` gelöscht“ im Fenster (der Speicher gibt dann `FOLDER_NOT_FOUND`,
  im Controller nicht eigens getestet); Laden von 200 Prompts in 50 Ordnern; ein Start der App mit einer Datei von Etappe 74 auf einem Gerät.

## Gerätetests 73b und 73c — Abschluss (2026-11-19)

- Lauf 40 (c8f0023, drei frisch gestartete Emulatoren, Android 14): 22 von 22 Szenarien bestanden, dreimal
  (66 von 66). Darin erstmals `autofill_inline` (73c): Der Vorschlag „Test 73c“ des Test-Dienstes erscheint in
  der Leiste (Knoten `autofill_inline_suggestion_title`), ein Tipp füllt Benutzername und Passwort; ohne
  gewählten Dienst erscheint kein solcher Knoten. Der Test-Dienst liegt nur in der Test-App (der Workflow
  prüft, dass kein Testcode in der Tastatur-APK ist).
- Kontrolllauf 41 (019a898): 21 von 22 rot; `prompt_store` blieb grün (ein Text des vorigen Szenarios lag noch
  in der Zwischenablage). Skript korrigiert (2205ba7: der Kontrolllauf kopiert dort einen anderen Text).
  Kontrolllauf 43 (2205ba7, drei Emulatoren): grün, das heißt alle 22 Szenarien wurden auf allen dreien rot.
- Der normale Ablauf von `prompt_store` ist in 2205ba7 unverändert; ein normaler Lauf auf genau 2205ba7 lief
  auf dem Arbeitsbranch nicht (Lauf 42 wurde vom Kontrolllauf abgelöst).
- „SecondHand Tests“: Lauf 139 (91be80e) und Lauf 140 (2205ba7) grün, je vier Jobs.
- Prüfer (lesend) für die Korrekturen an Pille, Sperrzustand und Logging (`git diff 3a68719..019a898 -- app/`):
  kein Befund ab mittlerer Schwere. Offen notiert: Die Pille zeigt in Feldern mit sichtbarem Passwort weiter
  Klartext (wie vorher); `FormatGuardChips` und `ScreenshotChip` fragen den Sperrzustand nur beim Feldstart.
- Unzuverlässigkeit: `autocorrect_typo_in_sentence` scheiterte in Lauf 38 auf einem von drei Emulatoren und
  bestand in den Läufen 26, 31–36 und 40 (dreimal). Ursache nicht geklärt.
- Nicht geprüft: echte Passwortmanager, ein echtes Telefon, Autofill-Schwächen der Tastatur (feste Breite 740 px,
  Reihenfolge der Chips, Freigabe der Ansichten, verspätete Antworten) sind nur gemeldet, nicht behoben.
- Ein Emulator ist kein Telefon: grün heißt „diese Szenarien, in diesem Emulator“.

## Bestandsprüfung Datenschutzregeln und zwei Korrekturen (2026-11-19)

- Lesende Prüfung der Regeln (Netz nur nach Freigabe, kein Logging von Inhalten, kein automatisches Ersetzen,
  sensible Felder und Sperrzustand, Schlüssel nur in der App, keine Erweiterung durch Modellantwort oder Import)
  durch einen Prüfer; kein schwerer Befund. Nicht geprüft: `PointerTracker`/`InputLogic`, Laufzeitverhalten,
  ob Lernspeicher in der Sicherung landen, `agent-core` über `ExecutionPolicy` hinaus.
- Behoben: Sperrzustand in `KeyboardCommands.isBlocked` (P309; `LiveLockGateTest` 2/2, Rot-Nachweis ohne die
  Korrektur: beide Tests „Expected value to be true“) und Logging in `ScreenshotChip` (P310, fünf Stellen, ohne Test).
  Tests der berührten Klassen grün laut Bericht des Agenten (ScreenshotChipTest 15, EmojiMix* 29, CommandSystemTest 27,
  UrlCommandTest 13, QrCommandTest 7); der GitHub-Lauf für diesen Stand steht aus.
- Offen, nicht behoben: Debug-Modus aus dem Upstream loggt Wörter (`InputLogic.java`, `Suggest.kt`, nur mit
  eingeschaltetem Debug-Schalter); Wiederherstellen schreibt jeden Einstellungsschlüssel aus der Sicherung;
  Update-Download folgt Weiterleitungen zu jedem HTTPS-Host (Prüfsumme und Signatur werden geprüft);
  Emoji-Mixer lädt beim Wählen des zweiten Emojis. Die Update-Abfrage beim Öffnen ist eine Owner-Entscheidung (56).

## Gerätetests — Stand nach Lauf 38 (2026-11-19)

- Lauf 36 (1f730fe): 20 von 21 bestanden; `clipboard_not_readable_in_password` PASS (Korrektur P308 bestätigt).
- Lauf 38 (4a11fb9, drei Emulatoren, 22 Szenarien): 20, 21 und 21 bestanden. `prompt_store` 3/3 PASS.
  `autofill_inline` 3/3 FAIL: Ursache in der Test-App (P311), nicht in der Tastatur.
  `autocorrect_typo_in_sentence` 1/3 FAIL („… es idr “ blieb stehen, Leiste zeigte noch die Vorschläge für „id“);
  in den Läufen 26 und 31–36 bestanden. Ursache nicht geklärt (Vermutung: Vorschläge kamen im langsamen Emulator
  zu spät); gilt als unzuverlässig, nicht als bestanden.
- „SecondHand Tests“ Lauf 138 (4a11fb9): alle vier Jobs grün.

## Korrektur — Pille im Passwortfeld zeigt Sternchen (2026-11-19)

- Befund aus den Gerätetest-Läufen 26 und 31–35 (`clipboard_not_readable_in_password` FAIL): Der Text der Pille war
  im Passwortfeld als Klartext im Accessibility-Knoten lesbar. Ursache im Code nachgelesen: `isClipSensitive`
  endete ab API 24 immer mit `false` (P308). Der Fehler stammt aus dem Upstream-Code.
- Korrektur: `ClipboardHistoryManager.isClipSensitive` (vier Zeilen).
- Tests: `SmartPasteChipsTest` 18/18 grün (XML gelesen). Neu: `aPasswordFieldShowsAnUnmarkedClipAsStarsInThePill`
  und `aNormalTextFieldShowsAnUnmarkedClipInTheClear`. Rot-Nachweis: ohne die Korrektur
  `expected:<[***********************]> but was:<[Noch ein kopierter Text]>`.
- Emulator: Bestätigung ausstehend (nächster Lauf nach diesem Push).
- Gerätetest-Skript: `popup_of` hebt den Finger jetzt weit oberhalb der Tastatur ab, statt die Berührung abzubrechen
  (Läufe 34/35: nach dem Abbruch stand der kopierte Text im Passwortfeld; Ursache nicht bewiesen).

## Etappe 76 — Prompt-Ablage in Sichern

Stand: 2026-11-19, Arbeitsbranch (Commits ec97390, 9cbda22, 2d985db, 0db099a). Auftrag: „Behebe alles“ (Owner), die
Idee „Prompts in Sichern“ aus Etappe 74. Betroffen: `PromptStore.exportBytes`, `replaceAll`, `decodeBackup`,
`BackupRestorePreference.kt` (Eintrag `agent/agent_prompts.json`, `PromptsEntryCollector`, `restorePromptsFromBackup`,
`promptsRestoreMessage`), Texte `backup_restore_message` und `restore_prompts_*`.

Belegliste (Behauptung → Beleg):

| Aussage | Beleg |
| --- | --- |
| Die Sicherung enthält den Eintrag nur bei lesbarem, gültigem, nicht leerem Speicher und entsperrtem Gerät | `BackupPromptsTest` (18 Tests, 0 Fehler); Rot-Beweis: Eintrag aus der Sicherung weggelassen |
| Ein ungültiger Eintrag wird vor dem Schreiben abgelehnt, die Prompts bleiben | `BackupPromptsTest`; Rot-Beweis: Prüfung übersprungen |
| Ein fehlender Eintrag löscht keine Prompts | `BackupPromptsTest`; Rot-Beweis: Prompts bei fehlendem Eintrag gelöscht |
| Eine leere Liste wird weder exportiert noch angewendet | `BackupPromptsTest`; Rot-Beweis: leere Liste exportiert, leere Liste angewendet |
| Gesperrtes Gerät gibt die Meldung „… Das Gerät ist gesperrt.“ | `BackupPromptsTest`; Rot-Beweis: Zuordnung der Meldung `LOCKED` entfernt |
| Zu große, beschädigte und unlesbare Fälle lassen die Prompts auf dem Telefon | `BackupPromptsTest` (Entscheidungsfunktion, Sammler), `PromptStoreTest` (25, 0 Fehler) |
| Das bestehende Wiederherstellen ist unverändert sicher | `RestoreSafetyTest` (15, unverändert, 0 Fehler) |
| Prompts werden ganz zuletzt geschrieben, ein gescheitertes Wiederherstellen berührt sie nicht | Prüfer (Sonnet, hoch) hat es am Code gelesen und bestätigt; `restorePromptsFromBackup` am Ende des Blocks von `restoreWithRollback` |
| Eine ältere App-Version überspringt den Eintrag | am Code der bisherigen Schleife gelesen (ein unbekannter Name trifft keinen Zweig und wird übersprungen); nicht mit einer älteren App ausprobiert |

Befunde des Prüfers (Sonnet, hoch), beide in 0db099a behoben: Eine leere Liste in einer Sicherung hätte später
angelegte Prompts gelöscht; ein gescheitertes Wiederherstellen der Prompts war still.

Annahmen des Leads (der Owner kann sie ändern):

1. Ein Eintrag mit leerer Liste (und eine Datei ohne Eintrag) lässt die vorhandenen Prompts auf dem Telefon, statt sie
   zu leeren; wer die Prompts per Sicherung leeren wollte, kann das so nicht.
2. Beim Wiederherstellen ersetzt ein gültiger Eintrag alle Prompts auf dem Telefon, es wird nicht gemischt.
3. Über eine unlesbare Prompt-Datei auf dem Telefon wird kein Backup gespielt (erst zurücksetzen; die Meldung sagt es).

Nicht geprüft: die echte Wiederherstellungsschleife im Dialog (sie braucht eine Activity; getestet sind die
Entscheidungsfunktion und der Sammler), ein Gerätetest, ein Emulator-Lauf, das Verhalten mit einer echten
älteren App-Version, die zweite Meldung als Toast auf dem Bildschirm.

## Etappe 75 — Buchstabendreher

Stand: 2026-11-19, Arbeitsbranch (erste Fassung 5ae9924, d506372, f2bba34; zweite Fassung 899c017). Anlass: Die
Emulator-Tests (Etappe 73b) zeigten, dass „idr“ mit den echten Wörterbüchern nicht zu „dir“ wurde, obwohl die Docs seit
Build 32 es sagten (die Leiste bot „IDE, ist, die“); das deutsche Wörterbuch gibt „dir“ nur die Häufigkeit 108 von 255.

Die Regel, wie gebaut: Das getippte Wort ist in jedem aktiven Wörterbuch in jeder Schreibweise unbekannt und wird von
der Engine nicht als dasselbe Wort angeboten; 3 bis 5 Buchstaben, kein Großbuchstabe nach dem ersten; genau ein Tausch
benachbarter Buchstaben ergibt genau ein Wort, dessen Häufigkeit im Wörterbuch der Tastatursprache mindestens 105
(Deutsch), 150 (Englisch) oder 130 (andere) beträgt; nur wenn die Engine keine eigene Korrektur hat oder dieselbe;
gelernte Paare, die Verb-Bevorzugung (72), die Slang-Liste (71), eigene Wörter, behaltene Fremdwörter und verworfene
Paare gehen vor; bei jeder Korrekturstärke; nicht beim Gestentippen; Schalter Tippen & Korrektur → Regeln →
„Buchstabendreher“, anfangs an; die Rücktaste nimmt sie zurück wie jede Korrektur.

Belegliste (Behauptung → Beleg):

| Aussage | Beleg |
| --- | --- |
| Erste Fassung: 86 Tests grün in fünf Klassen, drei Rot-Beweise | lokale Läufe vor dem Review |
| Die erste Fassung war unsicher | unabhängiger Prüfer (Opus, hoch) hat die echten Wörterbücher entschlüsselt: „ort“ → „rot“, „rest“ → „erst“, „bsi“ → „bis“ wären falsch korrigiert worden, eine deutsche Tastatur hätte zu englischen Wörtern korrigiert („titel“ → „title“, „foto“ → „foot“), „idR“ → „dir“, und die Regel überstimmte die eigene Korrektur der Engine. Ursache des blinden Flecks: Das Test-Double des Wörterbuchs ignorierte die Schreibweise (P302) |
| Zweite Fassung: Tests grün | SuggestTest 63, SwappedLettersTest 10, InputLogicTest `revert*` 2, 0 Fehler (der Lead hat die Ergebnisdateien gelesen) |
| Die Bedingungen sind wirksam | vier Rot-Beweise: Prüfung „in jeder Schreibweise bekannt“ entfernt; Bedingung „Engine zuerst“ entfernt; Häufigkeit wieder über alle Sprachen; Großbuchstaben im Wort wieder erlaubt |
| Rücktaste nimmt die Korrektur zurück, das Paar wird als verworfen gemerkt | `InputLogicTest` „revert swapped letters autocorrect on delete“ |
| Schalter, Autokorrektur aus, sanfteste Stärke, Gestentippen, gelerntes Paar | `SuggestTest` „stage 75 the switch, …“ |

Annahmen des Leads (der Owner kann sie ändern):

1. Die Regel ist bei jeder Korrekturstärke aktiv, auch bei der sanftesten (sie ist eng und deterministisch).
2. Die Schwellen 105, 150 und 130 sind an einzelnen Wörtern der echten Wörterbücher gemessen („dir“ 108, „mir“ 125, „dich“ 112,
   „ich“ 139, „ebd“ 101; „the“ 222, „and“ 212, „hub“ 119, „sub“ 131); „dir“ liegt nur 3 über der deutschen Schwelle (P304).
   Die Schwelle 130 für andere Sprachen ist nicht an deren Wörterbüchern geprüft.
3. Kandidaten zählen nur im Wörterbuch der Tastatursprache, nicht in den anderen aktiven Sprachen (P303).

Nicht geprüft: das Verhalten mit den echten Wörterbüchern im Emulator („Und idr “ → „Und dir “; „ort“, „rest“, „titel“, „idR“
bleiben richtig). Die Szenarien dafür sind in den Gerätetests ergänzt, das Ergebnis ist ausstehend. Kein zweites Review der
Fassung 899c017, kein Gerätetest, keine Sprachen außer Deutsch und Englisch.

## Etappe 73 — Emulator-Testlabor auf GitHub (73a Gerüst)

Stand: 2026-11-19, Arbeitsbranch, Commit f28c9f8. Vom Owner als „Etappe 72“ beauftragt; die Nummer 72
war schon vergeben (satzbezogene Autokorrektur), deshalb 73. Gebaut ist nur 73a; 73b (Szenarien) und 73c
(Autofill) stehen aus. Ein Emulator ist kein Telefon: grün heißt „diese sechs Szenarien, in diesem
Emulator“ (Android 14, API 34, `google_apis`, x86_64, Profil `pixel_6`, 1080 × 2400, Software-Grafik).

Belegliste (jede Aussage mit Beleg; Läufe des Workflows `device-tests.yml`, Nummer = Laufnummer):

| Aussage | Beleg |
| --- | --- |
| Emulator startet auf dem GitHub-Runner mit KVM, Systemsprache Deutsch, Tastatur installiert und aktive Eingabemethode, Dienst der Test-App gebunden | Zeilen `INFO …` der Läufe 10 und 12; erstmals Lauf 2 |
| Sechs Szenarien tippen über die echte Tastatur, der Feldinhalt stimmt: „A“; „Hallo du“; „Hallo“ → „Hal“; Passwort „geheim“; E-Mail „test@web.de“; Zahl „12345“ | [Lauf 10](https://github.com/Tra1c0/SecondHand/actions/runs/44441180576) (ein Emulator, grün), `RESULT PASS`-Zeilen |
| Erfolgsquote ohne Eingriff: 4 von 4 Emulator-Durchgängen grün (24 von 24 Szenarien) | Lauf 10 und [Lauf 12](https://github.com/Tra1c0/SecondHand/actions/runs/44444545192) (drei frisch gestartete Emulatoren, alle grün) |
| Die Szenarien können scheitern: ohne das letzte getippte Zeichen sind 18 von 18 rot, jeweils mit echtem Unterschied im Feld („Hallo d“, „gehei“, „test@web.d“, „1234“, „Hall“, leer). Das belegt je Szenario den ersten Vergleich, der vom Getippten abhängt, nicht jeden: in `delete_key` wird das Löschen selbst („Hal“) im Kontrolllauf nie erreicht, in `typing_password` der Blick ins Nachbarfeld auch nicht | [Lauf 11](https://github.com/Tra1c0/SecondHand/actions/runs/44442405267), `--control`, drei Emulatoren, Zeile `CONTROL 6 of 6 …` je Emulator |
| Ohne Ergebnisdatei ist der Lauf rot (kein scheinbares Grün nach einem Absturz) | Lauf 1 (Schritt „Results“: „no results.json“) |
| Fehlt die Aufnahme, ist der Lauf rot | nur im Trockenlauf gegen ein nachgebautes `adb` gesehen (`PROBLEM no screen recording`), nicht in einem GitHub-Lauf |
| Aufnahme und Screenshots entstehen und werden hochgeladen | Dateiliste am Ende des Jobs, z. B. Lauf 10: `video-01.mp4` 1 995 352 Byte, sechs PNG; vom Lead nicht angesehen (der Artefakt-Download ist hier gesperrt, HTTP 403) |
| Von Hand starten geht auch auf dem Arbeitsbranch | Läufe 11 und 12 (`workflow_dispatch`) |
| Die ausgelieferte App ist durch 73 unverändert | `git diff --name-only 74ed58c f28c9f8` nennt außerhalb von `tools/devicetest/`, `docs/` und dem neuen Workflow nur `scripts/docs_sync.json`; `settings.gradle`, `build.gradle.kts`, `app/build.gradle.kts`, `agent-core/build.gradle.kts`, `gradle.properties` haben dieselbe SHA-256 wie vorher; lokal gebaute APK (`assembleDebugNoMinify`, x86_64) vor und nach: 1267 Einträge, 1263 inhaltsgleich, verschieden nur die drei Signaturdateien und `META-INF/version-control-info.textproto` (Commit-Nummer) |
| Der Hilfsdienst steckt nur in der Test-App | `settings.gradle` und `app/build.gradle.kts` nennen `tools/devicetest` nicht (gelesen, auch vom Prüfer). Zusätzlich sucht der Schritt „Collect the APKs“ den Paketnamen im Code der Tastatur-APK (`classes*.dex`) und bricht bei einem Treffer ab; lokal an beiden APKs ausprobiert (Test-App: gefunden, Tastatur: nicht). Die erste Fassung der Suche (nur Dateinamen, Läufe 1–13) konnte nie anschlagen (Prüferbefund) |
| Workflow ohne Geheimnisse, nur `contents: read`, Actions per Commit-Prüfsumme festgelegt | `.github/workflows/device-tests.yml` |

Neun rote Läufe bis zum ersten Grün (Lauf 10), alle wegen Fehlern im Testaufbau, keiner wegen der Tastatur: falsche
Version der Emulator-Action (1), Prüfung des Dienstes am falschen Merkmal (3), `am force-stop` deaktivierte
den Dienst (2, 4, 5), erfundene `am`-Option (6), falsche Tastenposition (7–9). Lauf 11 scheiterte zweimal
schon beim Bau (Gradle fand Bibliotheken nicht, „Could not find …“, ohne Statuscode; derselbe Commit baute
davor und danach) und lief beim dritten Versuch.

Annahmen des Leads:

1. Systemsprachen `de-DE,en-US` per `settings`/`setprop` und Neustart des Android-Frameworks (braucht Root,
   den das Abbild `google_apis` hat). Deutsch kam in jedem Lauf an, Englisch als zweite Sprache nur in den
   Läufen 6 und 9: für den Sprachwechsel in 73b noch nicht verlässlich.
2. `settings put secure speak_password 1`, damit die Tasten im Passwortfeld ihre Namen behalten. Das ändert
   nur, was die Tastatur Bedienungshilfen meldet, nicht das Tippen.
3. Ein Bedienungshilfen-Dienst ohne „Tippen zum Erkunden“ ist aktiv. Laut Code hängt alles, was das Tippen
   ändert, an `isTouchExplorationEnabled`. Das ist nur am Code gelesen: einen Vergleichslauf ohne Dienst gibt
   es nicht und kann es so nicht geben (ohne Dienst findet das Skript keine Tasten).
4. Die Tasten werden an der Ansicht ausgerichtet, die sie zeichnet, weil die Tastatur ihre Positionen im
   Emulator teils 128 Pixel zu hoch meldete (P294). Stimmt die Annahme „der Tastenblock füllt die Ansicht bis
   zum unteren Rand“ in einem Layout nicht, treffen die Tipps daneben; das Szenario wird dann rot, nicht grün.
5. Die geprüfte APK ist `tools/dev.py build --abi x86_64` mit dem Wegwerf-Schlüssel des Runners: derselbe
   Code wie der Build des Owners, aber andere Signatur, andere Versionsnummer und nur die x86_64-Bibliothek.
6. Die Erwartungen („Hallo du“ mit großem H, kleines „du“ ohne Korrektur) sind am beobachteten Verhalten
   geprüft und entsprechen der Regel „Satzanfang groß“.

Nicht geprüft / nicht abgedeckt: alles aus 73b und 73c (Autokorrektur, Slang, Sprachwechsel, Emoji,
Zwischenablage-Pille, Passwortfeld ohne Lernen, Autofill); Gestentippen, langes Drücken, Leiste, Panel, Rad,
KI; die Prompt-Ablage (74); Querformat, andere Bildschirmgrößen, andere Android-Versionen. Was ein Emulator
grundsätzlich nicht zeigt: Tippgefühl, Latenz, Vibration, Akku, echte Apps (WhatsApp, Instagram), echte
Passwortmanager, das Verhalten des Xiaomi-Telefons.

**73b (Szenarien), Stand 2026-11-19 (zeitweise angehalten im Sparmodus des Owners, die Szenarien laufen wieder).** Im Emulator mit den echten
Wörterbüchern belegt ([Lauf 19](https://github.com/Tra1c0/SecondHand/actions/runs/44456920998), grün: 13 bestanden, 2 bekannte Befunde): „hallo. du“ →
„Hallo. Du“; „nciht“ → „nicht“ (Kontrollfall der Autokorrektur); „jungs“ → „Jungs“; „gecovert“, „lowkey“,
„neee“ bleiben; „geil“ und Tipp auf 🔥 in der Leiste → „Und 🔥“; `@lang` und Tipp auf „🌐 English (US)“ →
Layout ohne „ü“, „the“ → „The“ (Rückweg auf Deutsch erst in Lauf 21 belegt); „Zwischenablagen-Inhalt
vorschlagen“ über die Einstellungsseite eingeschaltet, kopierter Text als Pille in der Leiste, Tipp fügt
ihn ein. **Befund an der Tastatur** (Läufe 17–21, jedes Mal gleich): „idr“ wird nicht zu „dir“, weder nach
„Und“ noch in „wie geht es idr“; die Leiste bietet „IDE“, „ist“, „die“. Etappe 71 hatte das nur mit
vorgegebenen Wörterbuch-Treffern geprüft. Die beiden Szenarien standen bis Etappe 75 als `KNOWN` in
`KNOWN_FINDINGS` (`devicetest.py`); seit Etappe 75 (Buchstabendreher) ist die Liste leer, und „idr“ → „dir“ wird
wieder erwartet. Ob es mit den echten Wörterbüchern im Emulator klappt, ist ausstehend (kein Lauf seit Etappe 75
ausgewertet, und das Szenario `autocorrect_typo` steht wieder als Erwartung, nicht als bekannter Befund).
Nicht belegt: dass die Pille im Passwortfeld wegen des Passwortfelds fehlt (in Lauf 19 war sie nach dem
ersten Tipp ohnehin verbraucht; die Tastatur bietet denselben Text nur einmal an, Lauf 21; die Fassung mit
drei verschiedenen Texten ist noch nicht grün gelaufen); „kein Lernen im Passwortfeld“ (noch kein grüner
Lauf; die Leiste zeigt ein unbekanntes getipptes Wort nicht als Vorschlag, Lauf 21). Diese beiden Prüfungen
standen zeitweise in `PARKED` in `devicetest.py` (Läufe 20–22 rot, Lauf 22 nicht mehr ausgewertet, belegten
nichts). Sie sind zurück in der Liste `SCENARIOS` (jetzt als `clipboard_not_readable_in_password` und
`learning_not_in_password`; die Pille hatte die Ursache aus Punkt 3 unten, ein Fehler der Tastatur, nicht des
Testaufbaus); `SCENARIOS` hat im Stand dieses Branches 21 Szenarien, darunter neu `key_positions_reported`,
`autocorrect_typo_in_sentence`, `autocorrect_noun`, `swapped_letters_keep_nouns`, `swapped_letters_keep_caps`,
`clipboard_pill` und `prompt_store`. Ergebnisse der Läufe nach Lauf 23: ausstehend, bis dahin belegt keines
dieser Szenarien etwas. Nicht gemacht:
Dreifach-Lauf und Kontrolllauf für die 73b-Szenarien, Prüfer für 73b. Beobachtung: Der Chip „⬆ Build 33
verfügbar“ stand auch im Passwortfeld in der Leiste (laut Code so gebaut, nur bei gesperrtem Gerät nicht).
Behoben am 2026-11-19 (`UpdateChip.build`, Commits 7221afa und 34b85b9): Test
`UpdateChipTest.neverInAPasswordField` mit vier Passwort-Varianten grün (lokal UpdateChipTest 4, UpdateOnOpenTest 7,
0 Fehler), ohne die Prüfung rot („expected null, but was:<22>“). Chip und Prüfung beim Öffnen (`UpdateOnOpen`)
teilen jetzt die eine Prüfung `UpdateChip.isPasswordField`. Kein Prüfer, kein Emulator-Lauf dazu.

Weitere Korrekturen, die die Gerätetests angestoßen haben (Etappe 73, Nachweis jeweils ein Einheitentest, Emulator
ausstehend):

1. **Zwischenablage-Pille** (9421ec0, 400e313): `ClipboardHistoryManager.onPrimaryClipChanged` setzt „nicht
   vorschlagen“ jetzt auch ohne Zwischenablage-Verlauf zurück. Vorher war bei ausgeschaltetem Verlauf (Standard) und
   eingeschaltetem „Zwischenablagen-Inhalt vorschlagen“ die erste getippte oder geschlossene Pille die letzte bis zum
   Neustart der Tastatur (Verhalten von HeliBoard; gefunden in den Läufen 20–22). Test
   `SmartPasteChipsTest.aNewClipIsOfferedAgainAfterAPillWasTappedAlsoWithoutTheHistory` (16 Tests in der Klasse,
   0 Fehler), rot mit der alten Bedingung („a new clip is offered“). Prüfer: Der Clip-Listener ist immer angemeldet,
   keine Datenschutzregel hängt an dem Flag. Nicht geprüft: Bestätigung im Emulator (ausstehend).
2. **Update-Chip im Passwortfeld**: siehe oben.
3. **Tastenpositionen für Bedienungshilfen** (681fa4e, 3267fa9): `KeyboardAccessibilityNodeProvider.createAccessibilityNodeInfo`
   liest die Lage der Ansicht jetzt für jeden Tastenknoten. Vorher nur beim Aufbau des Wurzelknotens; der Emulator
   meldete die Tasten oben am Bildschirm oder 128 Pixel zu hoch, was einen Screenreader fehlleiten könnte. Test
   `AT/KeyNodePositionTest` (1 Test, rot ohne den Aufruf je Knoten). Die Ursache ist damit durch den Einheitentest
   gezeigt (vorher „vermutet, nicht belegt“); die Bestätigung im Emulator (Szenario `key_positions_reported`) ist ausstehend.

Prüfer (73a, lesend, auf 8cea091): kein Gegenbeispiel für ein fälschlich grünes Szenario; mittlere Befunde,
alle bearbeitet: die Suche nach Testcode in der Tastatur-APK war wirkungslos (jetzt im Code der APK); ein
Vergleich in `keyboard_is_secondhand` war immer wahr (entfernt); der Kontrolllauf belegt je Szenario nur
einen Vergleich (oben so eingeschränkt); Großbuchstaben hätten bei schon großgestellter Tastatur klein getippt
(das Skript sieht jetzt nach, statt Umschalt blind zu drücken) und die Eingabetaste heißt je Feld anders
(Namen ergänzt); `tools/dev.py` löste keinen Lauf aus (ergänzt); ein Kontrolllauf war auch bei einem
Gerätefehler rot (jetzt: grün genau dann, wenn alle Szenarien an einem Vergleich scheitern). Niedrig: Wettlauf
beim Beenden der Aufnahme, kein Zeitlimit am Emulator-Schritt (25 Minuten gesetzt), Warten auf die neue
Seite an der Überschrift. Diese Korrekturen liefen danach auf GitHub (Commit c6526bf):
[Lauf 14](https://github.com/Tra1c0/SecondHand/actions/runs/44447534846) normal, ein Emulator, grün; [Lauf 15](https://github.com/Tra1c0/SecondHand/actions/runs/44450446195) Kontrolle auf drei
Emulatoren, nach der neuen Regel grün (jeder Emulator-Job endet nur dann grün, wenn alle sechs Szenarien an
einem Vergleich scheitern; die `CONTROL`-Zeilen dieses Laufs hat der Lead nicht einzeln gelesen). Lauf 13
(Stand mit der Prompt-Ablage, vor den Korrekturen) war ebenfalls grün. Erfolgsquote normaler Durchgänge
damit 6 von 6 (Läufe 10, 12 ×3, 13, 14).

## Etappe 74 — Prompt-Ablage

Nachtrag Etappe 76: Die in diesem Abschnitt genannte Grenze „nicht in der Sicherung“ gilt nicht mehr; seit 76 nimmt „Sichern“ die Prompts mit (Abschnitt „Etappe 76“ oben).

Nachtrag 2026-11-19: Der GitHub-Lauf „SecondHand Tests“ [115](https://github.com/Tra1c0/SecondHand/actions/runs/44447534762) auf c6526bf ist grün
(Agent, Upstream, Lint, Build), und es gibt den signierten Test-Build 34 (Lauf https://github.com/Tra1c0/SecondHand/actions/runs/44450442570; vom Lead
geladen und nachgesehen: SHA-256 9710b857…4c2a9a wie in der `.sha256`, Zertifikat des Owners d56e8f00…63602a,
Versionscode 34, nicht debuggable, `PromptsView` im Code, kein Testcode der Gerätetests). Weiter offen:
Gerätetest, Emulator-Szenario für die Prompt-Ablage, Prüfer für 5faced3.

Stand: 2026-11-19, Arbeitsbranch, Commits 41fc3c3 bis bad8d4f. Alles Folgende ist nur in Robolectric
und per Prüfer-Lesen belegt; nichts davon lief auf einem Gerät.

Belegt:

- Speicher und Einstellungsseite (74a, Commits 41fc3c3, 9a14f97, 859602c, 85cc997, 9c58b70): `PromptStoreTest`
  (25 Tests: Dauerhaftigkeit, Reihenfolge, Grenzen, gesperrt, kaputte und zu große Datei, Datei voll,
  Surrogate, `state`, `reset`, `reorder`) und `PromptsScreenTest` (28 am 2026-11-19 auf f16848b, 29 auf
  bad8d4f: Editor-Karte, Zurück und Abbrechen mit Rückfrage, Wiederherstellung nach Aktivitäts-Neustart,
  Löschen, Sortieren, gesperrt, Zurücksetzen, Einfügen aus der Zwischenablage, Vorschau).
- Symbol im Komma-Popup und Fenster (74b, Commits a71ffc2, d66ed9a, 931d285, f16848b, e5689c9, bad8d4f):
  `PromptsWindowTest` (12 auf f16848b, 24 auf bad8d4f, 25 auf 5faced3, 0 Fehler im Lauf des Leads vom 2026-11-19: Popup-Taste und ihre Bedingungen, Zeilen,
  Einfügen genau einmal, Markierung, Sperre nach dem Öffnen, Doppeltipp, „Verwalten“, „Kopiertes
  speichern“ mit allen Ablehnungen).
- Lokale Läufe (Robolectric, Cloud-Container, 2026-11-19): auf f16848b 9 Klassen, 166 Tests, 0 Fehler
  (PromptStoreTest 25, PromptsScreenTest 28, PromptsWindowTest 12, CharArtWindowTest 26,
  SettingsBarAreaTest 11, SettingsSearchTest 6, FlatStyleTest 10, ParserTest 46, KeySpecParserTest 2).
  Auf bad8d4f der letzte Lauf des Build-Agenten (der Lead las die Ergebnisdateien): PromptsWindowTest 24,
  PromptsScreenTest 29, PromptStoreTest 25, CharArtWindowTest 26, ClipVaultTest 21, 0 Fehler.
- Rot-Beweise (Code absichtlich kaputt gemacht, die benannten Tests wurden rot, danach zurückgesetzt):
  `reorder` nimmt alles an; `load` ignoriert die Sperre; `add` hängt hinten an statt vorn einzufügen;
  Einfügen aus der Zwischenablage ohne Längenprüfung; die Bedingung „gesperrt“ im Popup-Symbol entfernt;
  ein Tipp auf die Zeile fügt den Titel statt des Textes ein; die Geheimnisprüfung entfernt (zweimal, mit
  der alten und der neuen Regel); die Ablehnung des Öffnens bei Passwortfeldern entfernt; „Abbrechen“ ohne
  die Verwerfen-Frage; „Zurücksetzen“ ohne erneutes Lesen; die Prüfung auf Duplikate entfernt; `close()`
  blendet das Fenster nicht aus.
- Prüfer-Lesen: 74a durch zwei Prüfer, nur lesend. Erster Prüfer: drei mittlere bis hohe Befunde zu den
  Tests und zwei mittlere zum Code, alle behoben. Zweiter Prüfer: alle acht Korrekturen bestätigt, zwei neue
  mittlere Befunde (Editorzustand ging beim Drehen oder mit Zurück verloren; Zurücksetzen konnte eine
  lesbare Datei löschen), behoben in den Commits von 74b. 74b durch einen Prüfer: kein hoher Befund; mittlere
  Befunde: die Geheimnisregel war nicht die des Zwischenablage-Verlaufs (behoben, es gilt
  `ClipVault.isSecretClip`) und fehlende Tests (ergänzt; sie deckten zwei echte Fehler auf, die behoben
  wurden: ein Tipp nach dem Sperren ließ das Fenster offen, ein zweiter oder veralteter Tipp auf eine
  verborgene Zeile konnte erneut einfügen).
- Regel für „Kopiertes als Prompt speichern“ (5faced3): abgelehnt wird, was der Verlauf draußen hält, also markiert oder vom Tresor
  beim Kopieren als Geheimnis sortiert (`ClipVault.isSecretClip`) sowie Geheimnis oder bloßer Einmalcode
  (`ClipGuard …keepsOutOfHistory`). Anlass: Die zweite Prüfung zeigte, dass Alltags-Prompts wie „Write Python code
  that prints 10000 random numbers“ als Einmalcode abgelehnt wurden. Neu bzw. umbenannt: `aBareOneTimeCodeIsRefused`,
  `aPromptThatMentionsCodeAndANumberIsStoredLikeTheHistoryKeepsIt`. Rot-Beweis des Leads: Mit der alten Regel
  (Kategorie OTP) wurde der zweite Test rot („Write Python code that prints 10000 random numbers expected:<1> but was:<0>“),
  danach zurückgesetzt.
- Zweite Prüfung der letzten Korrekturen (e5689c9, bad8d4f), erledigt: bestätigt sind die Regel des Verlaufs, die
  Ablehnung eines Duplikats und die erneute Prüfung von `insertPrompt` beim Tipp. Befunde: mittel, falsche Ablehnung
  kurzer Code-Prompts (behoben in 5faced3); mittel, die Grenze beim Neustart (siehe unten, angenommen und dokumentiert,
  nicht behebbar); niedrig, auf Android-Versionen ohne Zeitstempel am Clip kann der Abgleich der Kopierzeit im Tresor nicht greifen
  (gleiche Schwäche wie im Verlauf); niedrig, die Tests „Sperre nach dem Öffnen“ und „Doppeltipp“ würden vermutlich auch ohne die
  neuen Schutzzeilen bestehen, weil die Editor-Sitzung schon ablehnt: Sie halten das Verhalten fest, nicht die Zeilen.
- Berührte Upstream-Dateien: `KeyCode.kt`, `TextKeyData.kt`, `KeyboardIconsSet.kt`,
  `KeyCodeDescriptionMapper.kt`, `KeyboardActionListenerImpl.kt`, `InputView.java`,
  `main_keyboard_frame.xml`, `SettingsNavHost.kt`. `InputLogic`, `RichInputConnection` und
  `PointerTracker` sind unverändert.
- Docs-Prüfung: `python3 -I scripts/docs_sync.py --check` ohne Fehler.

Nicht geprüft:

- Die Regeländerung 5faced3 hat kein Prüfer gelesen.
- Kein Gerätetest und kein Emulatortest: Komma-Taste lange drücken, Darstellung des Popups, Aussehen und
  Einfärbung des Symbols, das Fenster im Querformat, auf Tablets und im flachen Stil, Geschwindigkeit beim
  Laden von 200 langen Prompts.
- Der GitHub-Lauf „SecondHand Tests“ (volle Agent-Suite, Upstream-Suite, Lint, Build) lief für diesen Code
  noch nicht. Es gibt noch keinen signierten Build.
- Die Läufe oben betreffen nur die genannten Klassen, nicht die ganze Suite.

Nicht abgedeckt, bekannte Grenzen:

- Nach einem Neustart des Tastatur-Prozesses weiß der Tresor nicht mehr, wo ein Clip kopiert wurde; ein harmlos
  aussehender Text (nicht geheim nach seiner Form), der vorher in einem Passwortfeld kopiert wurde, kann dann als
  Prompt gespeichert werden. Der Verlauf hat dieselbe Markierung nur im Speicher.
- Auf Android-Versionen ohne Zeitstempel am Clip kann der Abgleich der Kopierzeit nicht greifen.

Annahmen des Leads (der Owner kann sie ändern):

1. Sortiert wird auf der Einstellungsseite (Ziehen im Dialog „Sortieren“), nicht im Fenster der
   Tastatur.
2. Das Symbol fehlt auch in Feldern, die Lernen verbieten.

## Etappe 72 — Satzabhängige Autokorrektur

- Sieben Kernprüfungen mit Kotlin 2.4.0 und JUnit bestanden. Sie prüfen mehrere Verbformen,
  Buchstabendreher, Modalverben, die mitgelieferte Infinitivliste, Verwechslungen mit Possessiven
  und fehlenden Kontext.
- `SuggestTest` prüft die automatische Auswahl, die Vorschlagsleiste und das Abschalten der
  Regel mit festen Wörterbuchtreffern. `InputLogicTest` und `TypedWordFirstTest` prüfen die
  Rücktaste und die Rücknahme an der Wortposition.
- Unabhängige Codeprüfung mit Nachprüfung. Die Kontextabfrage ist an Editor und Cursor gebunden,
  und eine langsame Antwort pausiert weitere Abfragen.
- [SecondHand Tests auf GitHub](https://github.com/Tra1c0/SecondHand/actions/runs/44349813278)
  bestand Agent, Upstream, Lint und Build für d051fe8. Der
  [Release-Lauf](https://github.com/Tra1c0/SecondHand/actions/runs/44354374291) verifizierte
  Signatur und Versionscode und veröffentlichte das öffentliche Update Build 33.
- Die Prüfung auf einem Telefon mit dem nativen Wörterbuch steht aus.

## Etappe 0 — unveränderte HeliBoard-Codebasis

Stand: 2026-11-08. Upstream-Commit siehe `upstream.lock`.

| Prüfung | Ergebnis |
| --- | --- |
| Gradle-Konfiguration (`help`) | Bestanden |
| Unverändertes `assembleDebugNoMinify`, JDK 17, ARM64 | Bestanden, 42 Tasks, 4 min 14 s |
| APK enthält native ARM64-Wörterbuchbibliothek | Bestanden, ZIP-Inhalt geprüft |
| `testDebugUnitTest`, unveränderte Quelle, Test-JVM 21 | 181 Tests: 176 bestanden, 5 geerbte Fehler |
| Software-Emulator | Installation wegen begrenztem Dateisystemplatz abgebrochen |
| Physisches Android-Gerät | Ausstehend |

Baseline-APK: `HeliBoard_4.2-debugNoMinify.apk`, 34.779.764 Bytes.

SHA-256:
`1fa0f8e36a7dd01b1e35ac4232e6bea70ec023fc5e334359d49908b5378a9ec4`

Der erste Buildversuch wurde durch eine gleichzeitige Emulatorinstallation und
ein volles Dateisystem unterbrochen. Er wurde nach Bereinigung ausschließlich
eigener temporärer Dateien erfolgreich wiederholt. Upstream-C++-Warnungen und
Gradle-Deprecations wurden nicht durch sachfremde Quellcodeänderungen behoben.

Robolectric mit SDK 36 verlangt Java 21. Der erste Testlauf auf JDK 17 konnte
deshalb neun Testklassen nicht starten. Die Wiederholung verwendete nur einen
externen Gradle-Init-Hook für die Test-JVM 21; der Anwendungsquellcode war
unverändert. Die fünf Baseline-Fehler sind:

- `InputLogicTest.insertLetterIntoWordHangulFails`: bekannte Hangul-Abweichung.
- `StringUtilsTest.detectEmojisAtEndFails`: bekannte Emoji-Abweichung.
- `XLinkTest.layoutsLinks`: externer Link liefert HTTP 404.
- `XLinkTest.readmeLinks`: externer Link liefert HTTP 404.
- `XLinkTest.knownDictionaries`: geändertes externes Datenformat.

Diese Fehler werden nicht als bestanden gewertet. Neue Fehler müssen gegenüber
dieser Baseline separat erkannt und vor dem nächsten Schritt behoben werden.

## Etappe 1 — persönlicher Fork

- App-ID `dev.personal.agentkeyboard.debug`, Name `Agent Keyboard Lab` aus
  der tatsächlich gepackten ARM64-APK mit `aapt2 dump badging` geprüft.
- Build bestanden. Die drei neuen Manifest-/Provider-Tests bestehen.
- Unabhängiges Astra-Review fand noch alte Namen in Debug-Ressourcen; beide
  Varianten sind korrigiert und die sichtbare Identität ist nun mitgeprüft.
- Vollständiger Regressionslauf: 184 Tests, fünf Baseline-Fehler und ein
  zusätzlicher Test, der personalisierte Vorschläge implizit voraussetzte.
  Dieser Test aktiviert nun gezielt die Personalisierung für sein Szenario.
  Seine Erwartungswerte bleiben unverändert.
- Anschließend alle 29 Suggestion-Tests und drei Fork-Tests bestanden.
- Kompilierung weiterhin Java 17; Testprozesse verwenden automatisch Java 21.
- Keine Internetberechtigung, automatische Backups einschließlich Transfer
  ausgeschlossen. Physischer Installationstest weiterhin offen.

## Etappe 2 — unabhängiger Kern

- 16 JVM-Tests bestanden: sensible Editoren, Größen-/Unicode-Grenzen,
  Sitzungswechsel, zwischenzeitliche Änderungen, Einmal-Token und lokale Aktionen.
- Kern ohne Android- oder Netzwerkabhängigkeit, JDK 17.
- Unabhängiges Review: Tokens enthalten zusätzlich eine zufällige Besitzer-ID,
  damit ein neuer IME-Service kein Ergebnis seines Vorgängers übernehmen kann.
  Ein eigener Regressionstest deckt diesen Fall ab.
- ARM64-App-Build mit eingebundenem Kern bestanden.
- `ModelProvider` ist nur ein Vertrag; es gibt noch keinen echten Anbieteranschluss.

## Etappe 3a — Designprofil

- Profilseite in den Einstellungen; je Bereich zunächst ein gespeicherter Stand.
- Designprofil umfasst Tastenstil, Ränder und Schriftgröße. Bestehende Farb-/Layouteditoren bleiben verfügbar.
- Sieben Agent-Tests bestanden, darunter vier Profilprüfungen: Bereichstrennung,
  Reset ohne Verlust des gespeicherten Profils, ungültige Imports ohne Mutation
  und Export ohne fremde Einstellungen/Zugangsdaten.
- App-Build bestanden. Visuelle Geräteprüfung steht noch aus.

## Etappe 3b — Tastenanordnung

- Separater Stand für Zahlenreihe, Emoji- und Sprachtaste.
- Acht Agent-Tests und App-Build bestanden. Ein zusätzlicher Test prüft,
  dass Wiederherstellung Design und Sprachlayouts nicht verändert.
- Sprachen und eigene Layoutdateien bleiben im vorhandenen Layouteditor.

## Etappe 3c — Gestenprofil

- Separater Stand für horizontale/vertikale Leertasten-Gesten und Wischen zum Löschen.
- Neun Agent-Tests und App-Build bestanden. Nicht unterstützte Aktionen werden
  vor jeder Änderung abgewiesen; Cursorbewegung bleibt die horizontale Voreinstellung.
- Profilformat 1 speichert je Bereich einen Stand. Änderungen der Feldlisten
  brauchen eine explizite Formatmigration; unbekannte Daten werden nicht still übernommen.

## Etappe 4 — Android-Editoradapter

- 20 Kernprüfungen und 29 gezielte Android-/Integrationstests bestanden.
- Quellenzugriff ausschließlich auf begrenzten markierten Text; sensible Flags
  werden vor jedem Textzugriff geprüft. Editorwechsel, Eingaben, Auswahländerungen
  und neue IME-Instanzen machen alte Übernahmen ungültig.
- Einmalige direkte Ersetzung mit Cache-Abgleich, ohne TLD-/Autospace-Verarbeitung.
  Unklare Ergebnisse verwerfen Cache und erwartete Positionen; kein automatischer Retry.
- Echte InputLogic-Tests prüfen exakte Ersetzung, danach einzelnes Löschen und
  unterdrücktes Lernen bis zu einer neuen Framework-Editorsitzung.
- Unabhängiges Review fand und korrigierte unsichere Cache-Koordinaten,
  Callback-Reentranz und die Worker-/UI-Lücke verspäteter Swipe-Ergebnisse.
  Tokens verfallen sofort; reine UI-Beobachter laufen im nächsten Main-Loop-Turn.
- Generation-geprüfte Swipe-Ergebnisse bleiben bis zur tatsächlichen UI-Verarbeitung
  gesperrt. Drei zusätzliche Produktionstests prüfen den echten Zustellungsweg.
- ARM64-App-Build bestanden. Physische Editor-/Geräteprüfung bleibt offen.

## Etappe 5 — lokale Aktionsoberfläche

- 36 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Drei lokale Aktionen mit Quell-/Ergebnisvorschau, separater Übernahme und
  ausdrücklichem Kopieren. Keine neue Activity oder editierbare Vorschau.
- Gerenderte helle/dunkle Vorschau geprüft; das Panel scrollt auf kleinen Flächen.
- Vollständige Regression: 215 Tests, ausschließlich dieselben fünf Baseline-Fehler.
- Unabhängiges Review fand zwei Integrationsfehler: Vollbild-IME-Geometrie und
  Accessibility-Eingaben unter dem Panel. Beide sind korrigiert und durch
  Layout-/Messungs- sowie Produktionseingabetests abgedeckt; erneutes Review ohne P1.
- Overlay-Größe folgt der ursprünglichen Keyboard-Engine, niemals dem Vollbildfenster.
  UNKNOWN blockiert Text-, Tasten-, Inhalts-, Swipe- und Vorschlagseingaben bis
  zur Cache-Erholung mit autoritativen Cursorpositionen.
- Erste Lint-Prüfung: ein neuer Ressourcenindexfehler korrigiert; Forktexte sind
  vorerst Deutsch/Englisch mit englischem Fallback. 68 Übersetzungslücken sind
  nach byteweisem Vergleich mit dem Upstream-Pin separat baseliniert.
- Abschließendes Lint bestanden: keine neuen Fehler, 105 Warnungen und ein Hinweis;
  68 geerbte Übersetzungslücken bleiben in der Baseline sichtbar.
- Alte Hintergrundwarnung im Robolectric-Lauf bleibt zu untersuchen.
  Physische Touch-/TalkBack-/Editorprüfungen bleiben offen.

## Etappe 6 — Aktionsrad

- 40 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Radiale echte Buttons, Tastatur-/TalkBack-Semantik, kompakte Anordnung bei
  schmaler/niedriger Tastatur. Zielgrößen und überlappungsfreie Bounds geprüft.
- Gerenderte Vorschau visuell geprüft. Ein Produktionstest durchläuft Wheel →
  lokale Aktion → Vorschau → explizite Ersetzung im echten InputLogic.
- Öffnen/Schließen erfasst keinen Editorinhalt und startet keine Aktion.
- Geräteprüfung mit TalkBack/Rotation/Floating Keyboard bleibt offen.

## Etappe 7 — optionale Leertastengeste

- 20 Kernprüfungen und 49 gezielte Android-/Integrationstests bestanden; ARM64-Build bestanden.
- Standard ausgeschaltet, getrennte Einstellung im Gestenprofil. Live-Prüfung erst
  beim Langdruck; keine Änderung an Cursor-/Sprachwischkonfiguration oder Timing.
- Echte TimerHandler-/PointerTracker-Sequenzen prüfen Hold → UP, Hold → CANCEL,
  nächste Taste, Swipe-Abbruch, normale/Auto-Popups, Globe-Picker, Callback-Fallback
  und Mehrfingerpakete mit Pointer-IDs. Keine Aktion beim bloßen Öffnen des Rads.
- Unabhängiges Review ohne blockierende Befunde; die dort genannten Testlücken
  zu Fallback/Auto-Popups/Mehrfingerpaketen anschließend geschlossen.
- Profilformat 2: explizite Migration aus Format 1. Neue Geste bleibt dabei aus;
  unpassende Schlüssel/Versionen werden vor Mutation abgewiesen.
- Physische Touch-/TalkBack-/Mehrfingerprüfung bleibt offen.

## Etappe 8 — verschlüsselte Zugangsdaten

- 61 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- AES-256-GCM, zufällige IVs, authentifizierte Slotbindung, begrenzte atomare
  Dateien im CE-No-Backup-Speicher; Keystore erst bei explizitem Zugriff.
- Sperrstatus wird vor Zugriff geprüft, unbekannte Systemdienste sperren.
  Keine automatische Schlüsselregeneration bei vorhandenen Geheimtextdateien.
- Formular maskiert und nicht saveable; ON_STOP/Verlassen/Speichern leert es,
  FLAG_SECURE bleibt während der Seite gesetzt. Mutable Kopien werden gelöscht.
- Read-only-Sicherheitsreview durch Sol: Speicherpfade für Emoji-Suche und
  Dateianbieter sowie Formular-Lifecycle korrigiert. Astra-Review konnte wegen
  des gemeldeten Nutzungslimits nicht laufen.
- Produktionsnahe Provider-Tests öffnen eine DE-Clipboard-Datei nach Attach aus
  CE und weisen CE-Zugangsdaten außerhalb beider Freigabewurzeln ab.
- Vollständiger Lauf: 240 Tests, 7 Fehler. Zwei bekannte Textabweichungen, fünf
  externe Prüfungen: vier Links liefern HTTP 504 und ein Dictionary-Formatfehler.
  Damit zwei zusätzliche externe Timeout-Fälle gegenüber der ursprünglichen
  Fünfer-Baseline; keine Abschwächung der Assertions oder Änderung der Baseline.
- Erster Lint-Lauf brach mit einem Kotlin-FIR-/ProviderPermissionDetector-Fehler
  ab; Wiederholung auf unverändertem Stand bestanden: 110 Warnungen, ein Hinweis,
  keine neuen Fehler, weiterhin 68 geerbte Übersetzungsfehler separat baseliniert.
- API 21 wird von Robolectric 4.16 nicht unterstützt. Die Capability-Grenze
  (Schlüssel ab API 23) ist separat geprüft; kein API-21-Gerätetest behauptet.
- Algorithmustests verwenden einen injizierten AES-Schlüssel. Echte Android-
  Keystore-, Direct-Boot-, Formular- und Emoji-/Freigabe-Gerätetests bleiben offen.
- Einzelheiten zur erhaltenen Engine-Speicherbasis siehe `STORAGE.md`.

## Etappe 9a — echter OpenAI-Transport

- 69 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Fester Responses-HTTPS-Ursprung, kein Redirect, keine automatischen POST-Retries,
  10-Sekunden-I/O- und 45-Sekunden-Gesamtfrist einschließlich Warteschlange.
- Ein aktiver Lauf pro Providerinstanz, tatsächliches Call.cancel bei Abbruch,
  maximal 1 MiB Antwortkörper und 16.384 Ergebniszeichen.
- Strikte JSON-Texttypen, vollständige Nachrichtenblöcke, keine Refusal-/Thinking-
  oder unvollständigen Ergebnisse. Neutrale Fehler ohne fremde Fehlerkörper.
- Sicherheitsreview fand HTTP-503-Wiederholung trotz retryOnConnectionFailure(false):
  RequestBody ist nun zusätzlich one-shot. Ein echter Loopback-HTTP-Test bestätigt
  exakt einen POST bei 503 + Retry-After:0. Kein echter Provideraufruf.
- Weitere Reviewfunde (Warteschlangenfrist, JSON-Zahl als Text, synchrone Fehler)
  korrigiert; erneutes Read-only-Review ohne Transportblocker.
- OkHttp 5.3.2 gepinnt, Square-POM und AAR-Minimum API 21 geprüft.
  Automatischer HTTP-Startup-Initializer entfernt. Produktionseingabetest bestätigt,
  dass normales Tippen den Cloud-Client nicht initialisiert.
- INTERNET nun bewusst vorhanden; Klartexttransport auf APK-Ebene ausgeschaltet.
  Das Panel startet noch keinen Provideraufruf; Verkabelung folgt in 9b.

## Etappe 9b — bestätigte KI-Korrektur

- 74 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden.
- Panel zeigt Provider, Modell und Umfang. Erst der separate Senden-Knopf startet
  eine Anfrage. Ergebnisvorschau und Editorübernahme bleiben getrennte Aktionen.
- Tatsächlicher InputLogic-Integrationstest mit simuliertem Provider: Vorschau →
  Sendefreigabe → Antwortvorschau → bewusste Ersetzung; vorher bleibt Text unverändert.
- Runner prüft Sitzungen und Generationen. Tests mit absichtlich nicht kooperativem
  Anbieter verwerfen Ergebnisse nach Abbruch/Editorwechsel und schützen neue Läufe.
- Abbruch bei veraltetem Kontext, Schließen, Editorende oder Servicezerstörung.
  Anbieterinstanz bleibt pro Controller erhalten; kein automatischer Retry.
- Read-only-Review ohne Einfüge-/Datenschutzblocker. Die gefundenen UI-Punkte
  (lokale Aussage eingrenzen, Aktionen nach Antwort wieder freigeben) sind korrigiert.
- Lint fand zunächst die fehlende Startup-Klasse im Compile-Klassenpfad. Android-AAR
  und Startup-Runtime sind nun explizit eingebunden; Gradle bestätigt androidJvm-
  Variante. HTTP-Initializer bleibt entfernt, öffentlicher manueller Einstieg wird
  ausschließlich beim expliziten Cloudstart verwendet.
- Echte API-Schlüssel, Live-Anfragen und physische Geräteprüfung weiter ausstehend.

## Etappe 9c — Initialisierung ohne blockierte Tastatur

- Lazy Factory hält nur den App-Kontext. HTTP-/TLS-Client und Call werden erst
  nach Sendefreigabe im IO-Kontext aufgebaut. Secret-Zugriff bleibt ebenfalls in IO.
- Transporttest prüft tatsächlich unterschiedliche Threads für Aufrufer und
  Call-Aufbau. Alle 74 gezielten Tests und ARM64-Build bestanden.

## Etappe 10a — Übersetzen

- 21 Kernprüfungen, 75 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- 14 feste Zielsprachen, separat in KI-Einstellungen gespeichert. Keine freie
  Sprachzeichenfolge wird in die Systeminstruktion importiert.
- Bestätigung zeigt Aufgabe und Zielsprache. Approval friert Modell, Aufgabe und
  Zielsprache ein. Ein echter InputLogic-/Paneltest ändert die Einstellungen nach
  der Vorschau und bestätigt, dass weiterhin die angezeigte Sprache gesendet wird.
- Auswahl, Sendefreigabe, Vorschau und Übernahme nutzen unverändert denselben
  abgesicherten Weg. Kein echter Anbieter-/Übersetzungsqualitätstest behauptet.

## Etappe 10b — Umformulieren

- 21 Kernprüfungen, 76 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Neutraler, freundlicher oder professioneller Tonfall, in Einstellungen wählbar
  und vor Sendefreigabe sichtbar. Approval friert den Tonfall ein.
- Produktionstest ändert den Tonfall nach Vorschau und bestätigt die unveränderte
  freigegebene Instruktion. Keine automatische Ersetzung; kein Qualitätsversprechen
  aus simulierten Modellantworten.

## Etappe 10c — Zusammenfassen

- 21 Kernprüfungen, 77 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Zusammenfassung als eigener ausdrücklich bestätigter Auftrag, mit Ergebnisvorschau
  und separater Übernahme. Native Integration durchläuft denselben sicheren Pfad.
- Die modellseitige Zusammenfassungsqualität bleibt eine echte API-Prüfung.

## Etappe 10d — Antwortentwurf

- 21 Kernprüfungen, 78 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Antwortentwurf mit sichtbar gewähltem, eingefrorenem Tonfall. Es wird keine
  Nachricht verschickt; erst bewusste Übernahme ersetzt den ausgewählten Editortext.
- Tatsächlicher InputLogic-/Paneltest bestätigt Sendefreigabe, Tonfallbindung und
  unveränderten Editor bis zur Übernahme. Antworten bleiben prüfbedürftige KI-Entwürfe.

## Etappe 10e — Kontextanalyse ohne Ersetzung

- 21 Kernprüfungen, 79 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Inhalt, Ton und mögliche Absichten werden als Analyse angefordert. UI kennzeichnet
  Absichten als Vermutungen; das Ergebnis kann gelesen und bewusst kopiert werden.
- Analyse sperrt Übernahme in Controller und View. Der native Test prüft sowohl
  den deaktivierten Button als auch den direkten Callback-Aufruf ohne Textmutation.
- Unabhängiges Read-only-Review der Aktionserweiterung ohne konkreten Datenschutz-
  oder Einfügungsbefund. Alte Ergebnisse, Sprach-/Tonbindung und Stale-Sperren bleiben erhalten.
- Echte Analysequalität und Gerätekontrolle sind weiterhin ausstehend.

## Härtung 9d — gesperrte KI-Einstellungen

- 80 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- AgentAiScreen konstruiert die CE-Einstellungen erst nach strikter Entsperrprüfung.
  Vor dem ersten Unlock erscheint nur ein Hinweis. Bei ON_RESUME wird erneut
  geprüft, bei ON_STOP wird das Eingabeformular entfernt.
- Settings und CredentialStore verwenden dieselbe ausfallsichere Sperrprüfung.
  Tests prüfen fehlende/fehlerhafte Systemdienste, Keyguard und User-Unlock getrennt.
- Der echte Reboot-/Settings-Lifecycle-Gerätetest bleibt ausstehend.

## Etappe 10f — kompakte Aktionsauswahl

- 80 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden.
- Sechs KI-Aktionen in zwei Spalten, getrennt von lokalen Werkzeugen.
  Anbieter-Einstellungen sind im Kopf erreichbar; Sendebestätigung steht direkt
  unter dem Auswahltext. Alle Felder bleiben nicht editierbare Views.
- Native helle Vorschau visuell geprüft. Lint: 116 Warnungen, ein Hinweis,
  keine neuen Fehler; 68 geerbte Übersetzungsfehler bleiben separat baseliniert.

## Etappe 11a — Skill-Belegungen und Dateiformat

- 21 Kernprüfungen, 84 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Drei feste Plätze, stabile Builtin-IDs, begrenzte Beschriftungen ohne Steuer-/
  BiDi-Täuschungszeichen. Keine Code-, URL- oder Zugangsdatenfelder.
- CE-No-Backup-Datei, atomare Speicherung, striktes Format 1. Ganze Datei wird
  geprüft, bevor etwas verändert wird. Unbekannte Versionen/Felder/Aktionen,
  doppelte Plätze, falsche Typen und übergroße Dateien verändern keinen Stand.
- Bei gesperrtem oder unlesbarem Speicher liefert der Tippweg eine neutrale
  unbelegte Taste; Schreibzugriffe bleiben gesperrt. Tastatureinstellungen sind getrennt.
- Native Tasten und Dateiauswahl werden im nächsten Teil verbunden.

## Etappe 11b — native Skill-Tasten

- 86 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Drei nummerierte Toolbar-/Layoutcodes mit Icons für alle drei Tastenstile.
  Belegungen und explizites Anheften sind in den Einstellungen verfügbar.
- Quelle wird vor asynchronem Konfigurationszugriff erfasst. Identität und Token
  müssen vor Vorbereitung weiterhin stimmen; Abbruch/Editorwechsel stoppen den Weg.
- Native Integrationstests: Skill 1 bereitet lokale Großschreibung ohne Mutation
  vor; Skill 2 zeigt eine KI-Sendebestätigung ohne initialisierten Cloud-Transport.
- Die alte Handler-Testattrappe liefert nun den echten Boolean-Erfolg zurück,
  statt durch Unit einen abgewiesenen Coroutine-Post vorzutäuschen. Neue Async-Tests
  stellen Runnable-Callbacks gezielt zu; bisherige Testassertionen unverändert.
- Unabhängiges Read-only-Review ohne konkreten Sicherheits-/Tippbefund.
- Vollständige Regression: 267 Tests, genau zwei bekannte Textfehler und fünf
  externe Link-/Formatfehler wie im letzten vollständigen Lauf. Keine neue
  funktionale Abweichung durch die präzisere Handler-Attrappe.
- Lint bestanden: 119 Warnungen, ein Hinweis; 68 geerbte Übersetzungsfehler baseliniert.

## Etappe 11c — Dateiimport und -export

- 91 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden.
- SAF-Dokumentauswahl für Skill-Belegungen und vorhandene Profilgruppen.
  UTF-8 wird strikt dekodiert, BOM akzeptiert, Dateigröße vor Parsing begrenzt.
- Exporte werden vor dem Öffnen/Trunkieren auf UTF-8-Bytegröße geprüft.
- Falsche Profilgruppe verändert weder gespeicherte noch aktive Profile. Import
  speichert zunächst; erst „Anwenden“ ändert die Tastatur. Skills führen nie aus.
- Keine Credentials, Editorinhalte oder Ergebnisse in diesen Dateiformaten.
- Unabhängiges lesendes Review ohne blockierenden Befund. Echte SAF-Provider-
  und Rotationsprüfung auf Android bleibt offen.

## Etappe 12a — verschlüsseltes Statusjournal

- 97 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Eigene CE/noBackup-Datei, eigenes Keystore-Alias und AAD. Höchstens 20 Einträge,
  terminale Zustände höchstens sieben Tage; aktive Absichten werden nicht verdrängt.
- Metadaten ausschließlich: Aktion, Anbieter, Modell, Zeit, Prozess, Zustand/ID.
  Keine Quelltexte, Ergebnisse, Prompts, Zugangsdaten oder Editorberechtigungen.
- Neustart markiert fremde laufende Aufträge UNKNOWN; abgeschlossene Zustände sind
  unveränderlich. Löschen der Historie erzeugt bei späterer Antwort keinen Eintrag.
- Sperre, beschädigte Verschlüsselung und ungültige Metadaten verändern keine Datei.
- Unabhängiges Review ohne Speicherblocker; bei 12b ist Beginn/ID-Übernahme gegen
  Coroutine-Abbruch zu schützen. Keystore-/Prozesskill-Gerätetest bleibt offen.

## Etappe 12b — abbrechsichere Ausführung und Statusoberfläche

- 103 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden.
- Intent und ID-Übernahme sind gemeinsam nicht abbrechbar; danach wird Abbruch
  vor jedem Providerstart geprüft. Abschluss wird vor der Ergebnisanzeige gespeichert.
- Kaputter Anfangsspeicher verhindert die Anfrage. Kaputter Abschlussspeicher
  veröffentlicht kein ungesichertes Erfolgsergebnis. Keine automatischen Retries.
- Netzwerk-/Timeout-Ausgänge sind UNKNOWN; lokaler Abbruch bedeutet ausdrücklich
  keine Zusicherung, dass der Anbieter die Anfrage noch nicht verarbeitet hat.
- Review fand Sperren→Abbruch→Entsperren im selben Prozess: RAM-Registry aktiver
  IDs erlaubt nun, fehlgeschlagene Abschlüsse nach Entsperren als UNKNOWN zu
  bereinigen. Gezielter Test plus erneutes unabhängiges Review bestanden.
- Native Textaktionen verwenden das echte Journal; Test-Provider und Testjournal
  sind unabhängig injizierbar. Alle sechs End-to-end-Flows prüfen den Abschluss.
- Entsperrte KI-Einstellungen zeigen nur Metadaten, Aktualisieren und Löschen.
  Echte Prozesskill-/Keystore-/Lock-Lifecycle-Geräteprüfung bleibt offen.

## Härtung — automatische Crashdateien entfernt

- 104 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Alter privater Crashhandler entfernt: keine automatische Persistenz roher
  Fehlermeldungen oder LastLog in External/DE. Androids Standardhandler bleibt
  erhalten, unabhängig vom Debugschalter. Regressionstest und lesendes Review.
- Dadurch ist die alte maskierte Warnung lokalisierbar: Robolectric meldet im
  Hintergrund PackageManager.NameNotFoundException aus App.kt:41 (Versionslog
  nach Test-Teardown). Dieser Ursprungsfehler wird separat korrigiert.
- Vorhandene alte Crashdateien bleiben ausdrücklich manuell exportierbar.

## Härtung — Startmetadaten ohne Paketmanager-Race

- 104 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Startlog verwendet BuildConfig-Konstanten statt spät aufgelöster Paketdaten.
  Keine asynchrone PackageManager-Abfrage nach einem Robolectric-Teardown.
- Test-XML und Laufprotokoll enthalten im erneuten Lauf keine Hintergrund-
  Exception/NameNotFoundException/NullPointerException. Kein Handler unterdrückt sie.
- Andere alte GlobalScope-View-Callbacks bleiben für eine eigene Härtung markiert.

## Etappe 13a — begrenzter Workflow-Kern

- 35 reine Kernprüfungen (14 neue Workflowfälle), 104 gezielte Android-/
  Integrationstests, ARM64-Build und Lint bestanden. Vollständige Regression: 285 Tests, genau die
  fünf ursprünglichen Baseline-Fehler; keine zusätzlichen externen Timeouts.
- Unveränderliche Definitionen, höchstens zwei Schritte/Modellaufrufe, strikte
  rückwärts gerichtete Referenzen, Anbieterprüfung vor jeder Ausführung.
- Textbudgets und UTF-16 validiert; zu großes Zwischenergebnis wird nicht an das
  nächste Modell gesendet. Analyse bleibt entlang der Abhängigkeiten nicht ersetzbar.
- ModelRequest hält ausschließlich input:String; der Snapshot-Konstruktor kopiert
  Text, übergibt jedoch keine Editorberechtigung. Nativer Send-/Apply-Weg unverändert.
- Unabhängiges Sol-Review ohne Grenzverletzung; Astra-Review von Kern und Journal ebenfalls ohne Blocker.
- Speicher, Aktivierung, Sendefreigabe, Timeout und Journal-Anbindung sind der
  nächste getrennte Teil. Aktuell kein Workflow-Start über die Oberfläche.

## Etappe 13b1 — Workflow-Konfigurationsspeicher

- 111 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- CE/noBackup, max. zehn Abläufe/32.768 Austauschbytes. Vollständige Typ-/Feld-/
  Referenzprüfung vor atomarem Schreiben. Kein Start beim Laden oder Import.
- Austauschformat 1 mit IDs/Revisionsnummern, festen Aktionen und Modellparametern.
  Lokaler Speicherwrapper hält zusätzlich einen Generationstoken.
- Review fand Same-ID/Same-Revision-Import-Race: Jede Mutation verlangt jetzt den
  gelesenen Generationstoken und erzeugt einen neuen. Stale save/delete/replaceAll
  werden auch nach Import, Leerung und Delete/Recreate abgewiesen. Nachtest und
  unabhängiges Rereview ohne weiteren Befund.
- Defekte Dateien sind keine leere Sammlung; Sperre/ungültige Daten verändern nichts.
  Austauschformat enthält den internen Generationstoken nicht.

## Etappe 13b2 — manuelle Workflow-Einstellungen und Dateivorschau

- 115 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden.
- Neuer Einstellungen-Einstieg: bis zwei Schritte erstellen/bearbeiten/löschen;
  Modell, Sprache, Ton und ursprüngliche Auswahl/vorheriges Ergebnis festlegen.
- Import validiert und zeigt sämtliche Schritte. Erst „Konfiguration aktivieren“
  ersetzt den gespeicherten Stand, ohne Ausführung. Export enthält Konfiguration.
- Neuer Compose-/Robolectric-Test: Datei wählen, Activity stoppen/fortsetzen,
  Importvorschau anzeigen, gespeicherten Stand vor Aktivierung unverändert prüfen,
  danach den aktivierten Stand. Native Bitmap-Vorschau des Dialogs visuell geprüft.
- ON_STOP entfernt CE-Oberfläche. SaveableStateHolder erhält ausschließlich die
  SAF-Auftragsmetadaten/Launcherkeys; keinerlei Editorinhalt oder Credential.
- Review fand Capture-Race zwischen altem Card-Inhalt und neuer Generation; alle
  UI-Callbacks erfassen jetzt Definitionen und Generation gemeinsam aus demselben
  dargestellten Snapshot. Rereview ohne weiteren Befund.
- Echte SAF-Provider-/Rotations-/Lock-Geräteprüfung offen. Compose-WindowCapture
  wartete im Test auf einen nicht gelieferten Redraw; native Canvas-Aufnahme des
  Dialogs liefert die geprüfte Vorschau ohne Änderung der funktionalen Assertions.
- Start aus dem Tastaturpanel folgt als eigenständiger Schritt13b3.

## Härtung — Kopieren prüft die aktuelle Schutzgrenze

- 119 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Copy prüft denselben aktuellen Token/Datenschutzstatus wie Verarbeitung und
  Übernahme. Inkognito zwischen Vorschau und Klick sperrt auch einen direkten
  Callback, bevor die UI ihre deaktivierte Darstellung erhalten hat.
- Erkannte Staleness verwirft Quelle, Ergebnis und Freigaben; beide sichtbaren
  Vorschauen werden gelöscht. Auch Stale-Cancel und abgewiesene Übernahme tun das.
- Native Tests prüfen unveränderte Zwischenablage bei Inkognito und Stale-Cancel,
  gültige bewusste Kopie mit IS_SENSITIVE und unveränderten Editorinhalt.
- Unabhängiges Review ohne Copy-Bypass; dort genannter Cancel-Konsistenzpfad
  ebenfalls korrigiert und gezielt geprüft. Keine InputLogic-/IC-Mutation geändert.

## Etappe13b3a — journalisierter Workflow-Runner

- 127 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden.
- JournaledModelCall extrahiert die geprüften Intent-/Abschlussregeln für Einzel-
  und Workflow-Aktionen. Nach begin nochmals Abbruch und ursprünglichen Editor
  prüfen. Text wird weiterhin ausschließlich an den Provider übergeben.
- startWorkflow führt den Core unter95s-Budget aus. Checkpoints prüfen den Job
  des zeitbegrenzten Laufs. Timeout wird als Ergebnisfehler zurückgegeben und
  unbeantworteter Aufruf UNKNOWN; manuelles Cancel lokalCANCELLED. Nicht abbrechbare
  Journal-I/O kann das Budget überziehen, ohne spätere Veröffentlichung zu erlauben.
- LAZY-Job vor Ausführung zugewiesen; auch synchroner/reentranter Cancel verhindert
  Schritt2. Lokale Abläufe initialisieren keinen Provider und keinen Modellauftrag.
- Acht neue Runnerfälle plus bisherige acht Single-Action-Fälle: sequenzieller
  Datenfluss, nur Endergebnis, Sperrwechsel beim Begin, Cancel zwischen Schritten,
  Timeout, unsupported-provider-Preflight, Teilfehler und verspäteter alter Lauf.
- Unabhängiges Astra-Code-Review ohne Blocker. Einmalige Freigabe und native Panel-
  Anbindung folgen13b3b. Journal aktuell pro AI-Schritt, kein Gesamtworkflow-Resume.

## Etappe13b3b — native Workflow-Freigabe und Ergebnisvorschau

- 130 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden.
- Native Workflowliste lädt IO und bleibt an den ursprünglichen Snapshot gebunden.
  Vollständige Bestätigung nennt echte Aktionen, Anbieter/Modelle, Eingaben und
  mögliche Weitergabe von Zwischenwerten. Importierter Name ersetzt diese Angaben nie.
- Unveränderliche Definition wird vor Coroutine-Start einmalig verbraucht. Spätere
  Konfigurationsimporte ändern den genehmigten Ablauf nicht; doppelte Sendeklicks
  starten keine zweite Anfrage. Close/Cancel/Stale löschen beide Freigabetypen.
- Native Tests: lokaler Ablauf ohne Provider/Transport, separater Apply; Cloud mit
  genau freigegebenem Zwischentext trotz zwischenzeitlichem Same-ID-Import;
  Stale-Direktcallback ohne Provider. Analyse-Sperre kommt aus dem Core-Ergebnis.
- Später Cancel nach schnellem lokalen Abschluss löscht nun ebenfalls Ergebnis/
  canApply; Direkt-Apply bleibt danach ohne Wirkung. Neue Freigabe ist erforderlich.
- Unabhängiges Sol-Review ohne Consent-/Race-Befund.
- Vollständiger Lauf vor dieser letzten Cancel-Ergänzung:311 Tests, genau fünf
  ursprüngliche Baseline-Fehler. Anschließende gezielte Suite einschließlich
  zusätzlichem Cancel-Fall vollständig grün. Echte Geräte-/API-Prüfungen offen.

## Etappe13c1a — deterministische Bedingungslogik

- 43 Kernprüfungen,132 gezielte Android-/Integrationstests, ARM64-Build und Lint
  bestanden. Acht neue Kernfälle plus Freigabedarstellungs-/Speicherschutztests.
- NON_EMPTY, CONTAINS_LITERAL (case sensitive) und LENGTH_AT_LEAST (UTF-16),
  optionale Negation; kein Regex/Code. Literal höchstens128 Zeichen, gültiges UTF-16,
  keine BiDi-Steuerzeichen; Zeilenumbrüche/Tabulatoren eindeutig escaped.
- Falsch: Eingabe unverändert weiterreichen, kein Modellaufruf und kein neu
  budgetierter Ausgabetext. Vorhandene Analyse-Sperre bleibt erhalten; ein
  übersprungener Analyseschritt erzeugt keine Analyseausgabe/Sperre.
- Ergebnis enthält unveränderliche Listen ausgeführter/übersprungener IDs, keine
  zusätzliche Inhaltskopie. Native Anzeige nennt tatsächliche Modellanfragen/Skips.
- Review fand U+2028/U+2029-Zeilentrenner: ebenfalls sichtbar escaped, Regressionstest.
  Unabhängiges Rereview ohne weiteren Befund.
- Speicherformat1 lehnt bedingte Definitionen ausdrücklich ab. Bedingungen sind
  noch keine erstell-/importierbare App-Funktion; Format2 und Editor folgen13c1b.

## Etappe13c1b — Bedingungsformat und Editor

- 43 Kernprüfungen,137 gezielte Android-/Integrationstests, ARM64-Build und Lint
  bestanden. Bedingungseditor als native Bitmap visuell geprüft.
- Austauschformat2 mit condition:null oder strengem Regelobjekt. Format1 wird
  ausdrücklich bedingungslos gelesen; neue Felder in v1 bleiben unzulässig.
  Bestehender Speicherwrapper1/Generationstoken unverändert. Neue Exporte Format2.
- Unfertige Literal-/Zahleneingaben bleiben reine Drafts, Speichern erst nach
  vollständiger Core-Validierung. Importierte Regeln bleiben beim Bearbeiten erhalten.
- Compose-Test: leeres Literal sperrt Save, Text/Negation eingeben, dieselbe Regel
  nochmals wählen, Save, gespeicherten Inhalt prüfen. Review fand Same-Predicate-
  Reset; behoben und per Test gegen Datenverlust abgesichert, Rereview bestanden.
- Nativer End-to-end-Test: false AI-Bedingung initialisiert keinen Provider,
  zeigt0Modellanfragen/1Skip und verändert den Editor nicht. Alle realen Regeln
  und Fallback sind in Import-/Aktivierungs-/Ausführungsansichten sichtbar.
- Falsche Versionen, Typen, unbekannte Prädikate/Felder und v1-Bedingungsfelder
  verändern keine vorhandene Konfiguration. Gerätetests bleiben offen.

## Etappe13d1 — versionierte Skill-Verweise

- 45 Kernprüfungen,140 gezielte Android-/Integrationstests und ARM64-Build bestanden.
- Skillformat2 speichert zusätzliche workflowId:null/String. Genau WORKFLOW plus
  kanonische UUID ist erlaubt; Builtins dürfen keine versteckte Referenz tragen.
- Format1 wird ausdrücklich zu Builtin/null migriert. Neue Felder oder WORKFLOW
  unter v1, falsche UUID-/JSON-Typen und inkonsistente Kombinationen werden vor
  jeder Mutation abgewiesen. Export enthält nur Referenz, keinen Workflowinhalt.
- Workflow-Editor und Codec gestatten keine verschachtelten Workflow-Schritte.
- Unabhängiges Sol-Review ohne Format-/Capabilitybefund. UI-/Tastaturverdrahtung
  der Referenz folgt13d2; derzeit keine automatische oder implizite Ausführung.

## Etappe13d2 — Workflows auf Skill Keys

- 147 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden; Core
  weiterhin45Prüfungen. Neuer Slot-CAS-Test ergänzt die beiden Compose-/vier Nativefälle.
- Skill-Einstellungen wählen gespeicherte Workflows, speichern ausschließlich UUID
  und Alias. Default-Alias bleibt gültiges UTF-16; fehlende importierte UUID wird
  angezeigt und bei Umbenennung beibehalten statt auf ersten Ablauf umzubiegen.
- Slot-Schreibzugriff kann die angezeigte alte Belegung vergleichen; ein veralteter
  Editor überschreibt keinen zwischenzeitlichen Import. Andere Slots bleiben mergebar.
- Tastendruck lädt Belegung und Definition IO, prüft Source-Identität/Policy und
  öffnet nur die vollständige Freigabe. Lokaler Ablauf benötigt Start plus Apply;
  Cloud-Alias ersetzt niemals Anbieter/Modell/Schritte. Fehlende UUID ohne Fallback.
- Neue Nativefälle prüfen lokalen Workflow, irreführenden Cloud-Alias ohne Anfrage,
  Missing-Referenz trotz anderem gespeicherten Ablauf sowie Stale während IO.
- Compose-Fälle prüfen UTF-16-sicheren Alias, unveränderte Tastaturpräferenzen,
  gespeicherte UUID ohne Workflowkopie und Umbenennen eines fehlenden Verweises.
- Unabhängiges Sol-Review ohne Capability-/Racebefund. Echte Geräteprüfung offen.

## Etappe13e — größere Abläufe und genaue Datenverweise

- 48 Kernprüfungen,151 gezielte Android-/Integrationstests, ARM64-Build und Lint
  bestanden. Astra-Review ohne Referenz-/Migrations-/Budgetbefund.
- Format3 erlaubt bis8Schritte/max3Modellaufrufe. V1/V2 bleiben ausdrücklich bei
  höchstens2Schritten; v1keineBedingung, v2/v3strengeBedingung. Kein impliziter Upgrade.
- ManualDraft nutzt nullable inputStepIndex statt Boolean/hardcodedstep1. Import-
  Referenzen bleiben beim kanonischen Umbenennen erhalten, nur frühere Indizes erlaubt.
  AddStep nimmt zuletzt vorhandenen Schritt als Default. Editor, Karten und Freigabe
  nennen exakt das referenzierte Ergebnis von SchrittN.
- Core/Manual/Compose/Native prüfen nicht benachbarte Verweise; acht lokale Schritte,
  drei erlaubte Modellaufrufe und Ablehnung von vier. Textbudget32K/AIinput8192/
  output16384 und95s-Gesamtbudget bleiben erhalten; Höchstzahlen garantieren keinen
  Abschluss bei zu großen Zwischenwerten oder langsamen Providern.
- Erster Volltest332/23: fünf Baselinefehler plus18 TempDirectory-Initialisierungs-
  fehler wegen temporärer Festplattenbelegung; kein Produktbefund. Robolectric hält
  App-/Wörterbuchkopien bis zum Workerende. App-Tests jetzt forkEvery1 proTestklasse,
  keine Assertion abgeschwächt oder ausgeschlossen. Temporärdateien werden beim
  Workerende freigegeben; keine Benutzerdateien zur Bereinigung gelöscht.
- Wiederholung332Tests/genau5ursprünglicheBaselinefehler, keine Hintergrundexception.
  Zwei bekannte Textabweichungen und drei externe Link-/Formatfehler bleiben offen.

## Etappe13f1 — allgemeine verschlüsselte Laufmetadaten

- 156 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden; Core48.
- RunSubject unterscheidet Textaktion, Workflowdefinition/Revision und Builder.
  Textaktionen können einen streng validierten Workflow-/Run-/Step-Link tragen.
  Eltern haben keine Provider-/Modellfelder; Modellaufrufe benötigen beide.
- Journal-JSONschema2 mit expliziter v1-action→TextSubject-Migration. AES-Alias und
  AADv1 bleiben der bestehende Kryptokontext; kein Schlüsselwechsel/Regenerieren.
- GenericJournaledModelCall unterstützt Builderdaten ohne Editor-Token und prüft
  beforeCall nach dem unverlierbaren Intent. Workflow-Eltern dürfen darüber keine
  Modellanfrage starten. Neue Titel/Abschlusstexte unterscheiden die tatsächliche Rolle.
- Neue Crypto-/Legacy-/strikteSchemafälle und zwei Builder-Callerfälle grün.
  Ein erster neuer Test musste den Unit-Rückgabetyp für JUnit4 ausdrücklich machen;
  danach vollständige gezielte Suite grün. Keine Funktionsassertion abgeschwächt.
- Astra-Review ohne Krypto-/Type-/Scopeblocker. Noch keine Elternproduzenten;
  Verknüpfung im Runner folgt13f2, Builderoberfläche14. Keine Inhaltsretention.

## Etappe13f2 — Workflow-Gesamtlauf und Schrittverknüpfung

- 161 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden; Core48
  unverändert. Unabhängiges Astra-Review ohne blockierenden Befund.
- Gemeinsamer JournaledRun speichert Intent und terminale Metadaten ohne Inhalte.
  Der Elternlauf umfasst lokale und AI-Schritte; Modellaufträge referenzieren
  dessen ID sowie Definition, Revision und Step-ID. Ergebnis erst nach Parent-Finish.
- Konkreter zeitbegrenzter Job bleibt Checkpoint-Grundlage. Timeout UNKNOWN,
  manueller Cancel CANCELLED; Abbruch während begin verliert die gespeicherte ID
  nicht. Parent-Intent-/Finish-Fehler verhindern Provider bzw. Ergebnisanzeige.
- SDK21/22 führt rein lokale Workflows ohne Keystore-Metadaten aus; keine behauptete
  Persistenz. AI dort weiter gesperrt. Zusätzlicher Crypto-Test prüft Locked-Finish
  ohne Zugriff auf nicht verfügbaren CE-Verzeichnispfad; nach Unlock UNKNOWN.
- Status löst Workflow-Namen ausschließlich über passende aktuelle ID/Revision
  auf; kein persistierter historischer Name. API-/Geräteprüfungen bleiben offen.

## Etappe13g — gezielte Wiederherstellung beschädigter Konfiguration

- 165 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden; Core48
  unverändert. Sol-Read-Review ohne
  Consent-/Atomizitätsblocker; dessen Robustheitsfund (unbegrenzte Hashlesung)
  durch1MiB-Obergrenze behoben. Größere Dateien bleiben unangetastet.
- Nur eine erneut als unlesbar geprüfte Datei mit identischem SHA256 kann nach
  zweiter Dialogbestätigung durch eine gültige leere Konfiguration ersetzt werden.
  Gesunde, inzwischen reparierte/ersetzte, fehlende und gesperrte Dateien werden
  nicht zurückgesetzt. Reset betrifft keine Keys, Profile, Laufdaten oder Skills.
- Drei Storetests und ein Composefall prüfen Zugriffsschutz, Übergröße, stale
  Bestätigung, Dateierhalt bei Cancel, expliziten Reset und erneute Bearbeitbarkeit.
  Native Dialogvorschau visuell geprüft. Keine Fehlertexte/Inhalte geloggt.
- Der UI-Test fand eine Renderlücke bei null→null-Konfiguration: Recovery-/Fehler-
  und Busy-Zustände werden nun im Elternscope eingefroren. Regressionslauf zeigte
  denselben Beobachtungspfad im Skill-Screen; Parent-Captures ergänzen, ohne
  key(binding), fehlende UUIDs oder store.set(saved,binding)-CAS zu ändern.
- Diagnose- und Clock-Pumpversuche wieder entfernt. Vor roher Dialog-Bitmapaufnahme
  wartet der Test auf die sichtbare Bestätigung; fachliche Assertions unverändert.
  Abschließend vollständige gezielte Suite grün. Geräteprüfungen offen.

## Etappe14a — geschlossener Act-Builder-Vertrag

- 48 Kernprüfungen,28 relevante App-Tests (Buildervertrag, OpenAI, WorkflowStore)
  sowie ARM64-Build und Lint bestanden.
  Unabhängiges Astra-Review ohne Schema-/API-/Validierungsblocker.
- Fester Outputformat-Enum und feste Providerfähigkeit; kein frei übergebenes
  Schema. Responses text.format verwendet app-eigenes geschlossenes JSONSchema.
  Normaler Textauftrag behält seinen bisherigen HTTP-Körper, Builder4096Tokens.
- Sechs Vertragsfälle plus neuer Providerfall prüfen neue App-Identität/Revision,
  eingefrorenes Modell, unveränderte Transportgrenzen, rückwärtige Referenzen,
  Bedingungen, Typ-/Unicode-/Größen- und Schrittgrenzen sowie verbotene Felder.
- Unbekannte Identität, Provider-/Modellwahl, Prompts, URLs und Tools werden vor
  weiterer Verarbeitung abgewiesen; Decoder verwendet denselben Codec/Core.
  Keine Speicherung oder Ausführung. Noch kein UI-/Runnerproduzent; folgt14b/c.
- Ein Testfixture ersetzte zunächst auch einen Action-Namen beim Umbenennen einer
  Step-ID; präzisiert und relevant wiederholt. Keine Funktionsassertion entfernt.
  Echte Modell-/Geräteprüfungen bleiben offen.

## Etappe14b — freigegebene Entwurfsgenerierung

- 36 relevante Runner-/Vertragstests, ARM64-Build und Lint bestanden. Zehn neue
  Builderfälle; Core48 unverändert. Astra-Read-Review ohne blockierenden Befund.
- prepare friert Text/Modell ohne IO ein. start akzeptiert genau die aktuelle
  identitätsgebundene Freigabe, verbraucht sie vor Coroutine-Start und installiert
  einen LAZY-Job vor synchroner Arbeit. Feste OpenAI-/Structured-Capabilitygrenze.
- Dauerhafter Intent vor Providerkonstruktion; Validierung gehört zum gespeicherten
  Builderlauf. Ein Entwurf wird erst nach gültigem Ergebnis und erfolgreichem
  Terminalschreiben veröffentlicht. Keine Editor-, Speicher- oder Ausführungsautorität.
- Tests prüfen Doppelsenden, alte/fremde Freigaben, Cancel während begin, Privacy-
  Wechsel in begin/generate/finish, Storagefehler vor/nach Provider, ungültige
  Ausgabe, unsupported-provider und Capability, Timeout sowie nicht kooperativen
  alten Provider. Timeout UNKNOWN, lokaler Cancel CANCELLED, Fehler neutral.
- 65s Gesamtbudget kann durch nicht abbrechbare Journal-IO überschritten werden;
  Job-/Epoch-/Policy-Prüfung verhindert trotzdem späte Veröffentlichung. Host muss
  Main-Thread, Lifecycle- und Inkognito-Abbruch liefern; Oberfläche folgt14c.
  Keine Live-API-/Geräteprüfung behauptet.

## Etappe14c — Act Builder mit privater Entwurfsprüfung

- 189 gezielte Android-/Integrationstests, ARM64-Build und Lint bestanden, Core48
  unverändert. Vollständige Regression370Tests/genau5geerbteFehler, keine neue
  Hintergrundexception. Identische Baselinefälle: Hangul, Emoji, zwei externe
  Links (diesmal503statt404) und externes Dictionaryformat.
- Sechs neue Builder-UI-Fälle und ein zusätzlicher ManualDraft-Fall. Genaue
  Sendefreigabe ist vom Generieren und vom Speichern getrennt. Modell und
  Konfigurationsgeneration stammen unveränderlich aus dem beim Öffnen dargestellten
  Stand. Neue Entwürfe bleiben Revision1; Store-CAS verhindert stale Aktivierung.
- Tests belegen kein Provider vor Send, keine Konfiguration vor Save, kein zweiter
  Auftrag bei deaktiviertem Send, eingefrorenes Modell trotz Einstellungsänderung,
  unveränderte neu importierte Konfiguration, Cancellation bei Hintergrundwechsel
  und leere neue Formulare nach Rückkehr bzw. Incognito.
- SaveableStateRegistry enthält weder Prompt noch ungespeicherten Entwurfsnamen.
  Activity- und Dialog-Screenshotschutz werden geprüft. Native Sendungs-/Entwurfs-
  Bitmaps visuell geprüft. Keine Live-API-Anfrage, nur klar erkennbare Testprovider.
- Astra fand fehlenden Schutz beim Übergang zur Entwurfsprüfung. Ein gemeinsamer
  Parent hält FLAG_SECURE durchgehend, beide Dialoge SecureOn, Pause/Stop/Incognito
  verwerfen auch den ungespeicherten Entwurf. Name/Literal verwenden unmaskierte
  Passwort-IME-Eingabesemantik ohne Autokorrektur. Nachprüfung ohne Blocker.
- Zusätzlicher Regressionstest ruft den echten alten Save-OnClick nach Verwerfen,
  Incognito-Rückkehr und neu geöffnetem Builder direkt auf. Keine Speicherung:
  Identität, Proposal-Flag, Generation und Revision sind gebunden; busy/stale
  Callbacks werden vor IO verworfen. Preference-Widerruf erfolgt synchron auf Main.
  Auch Builder-Abschluss-/Dismiss-Callbacks können keine neue Sitzung verändern.
- Zwei anfängliche UI-Assertions erfassten auch das gemergte Textfeldlabel statt
  nur den leeren Inhalt. Präzise EditableText-Prüfung, keine Erwartung abgeschwächt.
  Tatsächliche IME-/Geräte-, Lock-/Rotations- und Live-API-Prüfungen bleiben offen.

## Etappe15 — Werkzeuge: Testwerkzeug und Kalenderübergabe

- Neue Toolchain in neuer Umgebung (JDK 17.0.21, SDK 37.0, Build-Tools 36.0.0, NDK 28.0.13004108).
  Vor der Änderung: Kern 48/0. Die Agent-Suite lief im ersten Versuch nur bis 164 Fälle, weil
  Robolectric die Android-16-Laufzeit nicht laden konnte (Maven-Ratelimit 429/IOException);
  nach manuellem Laden der Laufzeit mit geprüfter SHA-512 lief sie vollständig.
- Nach der Änderung: Kern 52/0 (vier neue `ToolTest`-Fälle), Agent-Suite 198/0 (189 bisherige,
  fünf `ToolRunnerTest`, drei `CalendarToolLauncherTest`, ein Journal-Fall). ARM64- und
  x86_64-Build sowie Lint bestanden.
- Kern: `Tools.prepare` ist rein und deterministisch; Titel höchstens 120, Beschreibung höchstens
  2000 UTF-16-Einheiten, nie ein halbes Surrogatpaar; ungültige Auswahl ergibt keine Anfrage;
  `toString` gibt keinen Text aus.
- Runner: Die Absicht steht im Journal, bevor der Launcher läuft (im Launcher geprüft:
  Zustand `RUNNING`). Genau ein Aufruf. Fehlende App → `FAILED` ohne Wiederholung. Veralteter
  Editor vor Start oder während des Journalschreibens → kein Aufruf, `CANCELLED`. Journal nicht
  schreibbar → kein Aufruf, Speicherfehler. Ohne dauerhaftes Journal läuft nur das Testwerkzeug.
- Intent: nur `ACTION_INSERT`, Kalender-URI, Titel, Beschreibung, `NEW_TASK`; kein Zielpaket.
- Panel: Werkzeugtasten ohne Auswahl deaktiviert; Vorschau zeigt Titel und vollständige
  Beschreibung; Senden ist ein eigener Klick; ein Bericht aktiviert nie „Ersetzen“.
- Journal: Schema 3. Zwei bestehende Assertions prüften die Formatnummer 2 und prüfen jetzt
  `RunSubjectCodec.SCHEMA` (3). Das ist die beabsichtigte Formatänderung, keine abgeschwächte
  Erwartung; Migration von Schema 1 und Ablehnung unbekannter Subjects bleiben geprüft.
- Befund beim Installieren: Die APK war test-only (`INSTALL_FAILED_TEST_ONLY`). Behoben in
  `tools/dev.py`; `aapt2 dump badging` zeigt kein `testOnly` mehr. Die APK enthält alle vier ABIs,
  beide Artefakte sind also gleich nutzbar.
- Offen: echte Übergabe an eine Kalender-App auf einem Gerät (siehe Gerätetest).

## Etappe16a/b — Anthropic und Gemini

- Agent-Suite 205/0 (198 bisherige, sieben neue in `MoreProvidersTest`), Kern 52/0 unverändert.
  Build und Lint: siehe Abschluss dieser Etappe im Build-Log.
- Der Transport wurde aus `OpenAiProvider` in `CloudTransport` herausgelöst. Alle zehn
  bestehenden `OpenAiProviderTest`-Fälle laufen unverändert weiter (fester Ursprung, One-shot-Body,
  kein Replay bei 503, Abbruch, BUSY, neutrale Fehler).
- Anthropic: fester Ursprung, Versions-Header, Body genau `model`, `max_tokens`, `system`,
  `messages`, `stream`; Schlüsselkopie nach Gebrauch gelöscht. Parser: nur `end_turn` mit Text;
  `refusal` → REFUSED; `max_tokens`, `tool_use`, `pause_turn`, Tool-Blöcke, falsche Rolle,
  Nicht-String und Überlänge scheitern.
- Gemini: Schlüssel nur im Header, nie in der URL; acht ungültige Modellnamen (Pfad, Query,
  Fragment, Doppelpunkt, Großbuchstaben) erzeugen keinen Aufruf. Parser: nur `STOP` mit genau
  einem Kandidaten; Sperrgründe → REFUSED; `MAX_TOKENS`, Funktionsaufrufe, zwei Kandidaten
  scheitern; Thought-Teile erscheinen nie im Ergebnis.
- Beide lehnen Workflow-Entwürfe vor jedem Aufruf ab. HTTP 401/429/400/529 werden neutral
  abgebildet, der fremde Fehlertext taucht nicht auf.
- Ein Test erwartete Gemini als nicht unterstützten Provider; er prüft dasselbe jetzt mit `local`.
- Ein eigener Testfall war falsch gestellt (leerer Modellname scheitert schon in `ModelRequest`)
  und wurde korrigiert, ohne eine Erwartung abzuschwächen.
- Offen: echte Anfragen bei allen drei Anbietern; Gemini-Vertrag nicht neu geprüft
  (`docs/PROVIDERS.md`); Bedienung der Anbieter-Auswahl auf einem Gerät.

## G1 — erster Gerätetest im Emulator (2026-11-11)

Umgebung: Android-Emulator 37.2.13, Abbild `system-images/android-35/default/x86_64` (Android 15,
480×800), reine Software-Emulation ohne KVM, vier Gast-Kerne. Bedienung über `adb shell input`,
Auswertung über Screenshots und `uiautomator dump --windows` (zeigt auch das Tastaturfenster).
Der Gast war stark überlastet; Zeitüberschreitungen fremder System-Apps sind kein App-Befund.

Geprüft und in Ordnung:

- Installation der APK ohne `-t`, Aktivierung und Auswahl als Standardtastatur.
- Tastatur erscheint im Textfeld der Nachrichten-App. Zehn Tastendrücke ergeben „Hallo welt“
  (automatische Großschreibung, unterstrichenes Wort in Bearbeitung, Vorschlagsleiste). Zweimal
  Löschen und Weitertippen ändern den Text wie erwartet.
- Agent-Taste öffnet das Rad; „Uppercase“ zeigt im Panel die Vorschau „HALLO WETT“; erst der
  eigene Klick „Replace selection“ ersetzt den Text im Feld; Panel schließt, Tastatur ist zurück.
- Auswahl während offener Vorschau geändert: Ergebnis verworfen, alle Aktionen gesperrt, Hinweis
  „The text or selection changed…“, Text unverändert.
- Testwerkzeug: Freigabetext, dann Bericht `chars=10 words=2 lines=1`; „Replace“ bleibt gesperrt.
- Kalenderentwurf: Vorschau mit Titel und Beschreibung; nach Klick startet Android
  `ACTION_INSERT` auf `com.android.calendar/.EditEventActivity` mit Extras (Systemlog, Start aus
  dem sichtbaren Tastaturfenster erlaubt).
- KI-Einstellungen öffnen sich aus dem Panel; Anbieter-Auswahl ist sichtbar; der Screenshot ist
  vollständig schwarz (`FLAG_SECURE` wirkt, auch über der Tastatur).
- Passwortfeld (API-Schlüssel): Panel meldet „Text actions are disabled in this protected field“.
- Schlüssel speichern mit dem echten Android Keystore: fünf Zeichen eingegeben (maskiert),
  „Save key“ → „A key is stored on this device“, Feld geleert, Datei
  `no_backup/agent_credentials/openai.sealed` mit 34 Byte (1 + 12 + 5 + 16) ohne Klartext;
  „Delete stored key“ → „No key is stored“, Ordner leer.
- Kein Absturz der Tastatur im Crash-Log über die ganze Sitzung.

Gefundene Fehler, behoben und auf dem Gerät nachgeprüft:

- Rad und Panel reichten unter die Navigationsleiste: „Clean spaces“, „Replace selection“ und
  „Copy result“ waren verdeckt und nicht antippbar. `AgentKeyboardFrame` kürzt Overlays jetzt um
  den von der Leiste verdeckten Teil. Nachher liegen alle Knöpfe sichtbar darüber.

Gefundene Fehler, behoben, nur durch Tests geprüft (nicht erneut auf dem Gerät):

- Bei Werkzeugen hieß der Abbruchknopf „Cancel AI action“; jetzt „Cancel“.
- Nach einer Übergabe blieb das Panel gesperrt, wenn die andere App nicht erschien; jetzt sind
  die Aktionen wieder frei.
- Nach verworfener Vorschau stand das Panel am unteren Ende, Hinweis und „Close“ waren erst nach
  Scrollen sichtbar; jetzt springt es nach oben.

Befunde zur Umgebung und zum Werkzeug:

- Die Kalender-App dieses Abbilds ist defekt (`ClassNotFoundException` für
  `EditEventActivity` in `Calendar.apk`). Ob Titel und Beschreibung in einer funktionierenden
  Kalender-App ankommen, ist deshalb weiter offen.
- Beim ersten Nachtest wurde eine veraltete APK installiert, weil `tools/dev.py` die Datei nach
  dem gewünschten ABI benannte, obwohl die APK alle ABIs enthält. Die Datei heißt jetzt nach
  ihrem tatsächlichen Inhalt (`…-universal.apk`).
- Start der Tastatur: beim ersten Versuch (Gast-Last 15–20) „failed to complete startup“; bei
  Gast-Last um 5 startete sie normal. Ein Startproblem der App ist damit nicht belegt.

Nicht geprüft: Rotation, TalkBack, Mehrfinger- und Wischgesten, Leertasten-Langdruck, Wechsel
zwischen Feldern und Apps unter Last, Inkognito, gesperrtes Gerät, Direct Boot (Neustart vor dem
ersten Entsperren), Compose- und WebView-Felder, Netzwerkmitschnitt beim Tippen, Profile, Skill
Keys, Workflows, Act Builder und jede echte KI-Anfrage. Ein echtes Telefon wurde nicht benutzt.

## Etappe17a — Lerndaten verwalten

- Agent-Suite 210/0 (206 nach G1, vier neue in `LearningDataTest`), Kern 52/0, Build und Lint
  bestanden.
- Pause: Voreinstellung aus; der Schalter schreibt genau einen Schlüssel und erreicht nach dem
  Neuladen `SettingsValues.mLearningPaused`; `blocksLearning` folgt ihm.
- Export: nur `format`, `version`, `languages`; je Wort nur `word` und `probability`; stabile
  Reihenfolge; ein zu großer Export (40 000 Wörter) wird abgelehnt statt gekürzt.
- Quelle: nur Verzeichnisse „UserHistoryDictionary.<Sprache>.dict“ zählen; fremde, leere oder
  ungültige Namen werden nicht geöffnet.
- Nicht durch Tests belegt: der Abbruch in `DictionaryFacilitatorImpl.addToUserHistory` selbst
  (die Tests ersetzen die Wörterbuchschicht), das Lesen echter Lerndaten über die native Engine
  und die Bedienung der Seite. Das gehört in G2.
- Geänderte Upstream-Dateien: `SettingsValues.java` (ein Feld), `DictionaryFacilitatorImpl.kt`
  (ein früher Rücksprung). `InputLogic`, `RichInputConnection` und die Touch-Verarbeitung sind
  unverändert.

## Etappe18a1 — sichere Einfügestelle

- Kern 54/0 (zwei neue `InsertionAnchorTest`-Fälle), Agent-Suite 214/0 (vier neue
  `InsertAtCursorTest`-Fälle), Build und Lint bestanden.
- Kern: Anker nur bei schlichter Schreibmarke in einem erlaubten Editor; Passwort, Inkognito,
  Lernverbot, Sperre, Komposition und Nicht-Textfelder werden abgelehnt. Einfügen wird nach jeder
  Änderung (Position, Auswahl, Token) und für leeren, zu langen oder ungültigen Text abgelehnt.
- Verbindung: genau ein Commit an der geprüften Position; verschobene Schreibmarke oder eine
  hinter dem Rücken der Tastatur entstandene Auswahl → kein Commit, nie eine Ersetzung;
  abgelehnter oder verlorener Commit → UNKNOWN ohne zweiten Versuch.
- Adapter: liest keinen Editortext; Anker wird vor dem Commit verbraucht (Doppelklick wirkungslos);
  ohne Commit-Pfad, nach Bewegung, in Inkognito und im Passwortfeld keine Einfügung.
- `InputLogic` und `RichInputConnection` wurden eng geändert: Die Nachbereitung der Ersetzung
  wurde unverändert in eine gemeinsame Methode gezogen, die bestehenden
  `SelectedTextCommitTest`- und `InputLogicTest`-Fälle laufen unverändert durch. Die Änderung
  bekommt nach Projektregel einen eigenen lesenden Review.
- Noch keine Oberfläche benutzt die Einfügestelle; das folgt mit dem Diktat (18a2).

## Lesender Review der Etappen 15–17a und Korrekturen

Ein unabhängiger, nur lesender Review über `28163d1..b992cb2` (Werkzeuge, Anbieter, Gerätetest-
Korrekturen, Lerndaten) fand keinen Blocker. Bestätigt wurden u. a.: einmalige Freigaben und kein
Doppelstart bei Werkzeugen und Cloud-Anfragen, Journal vor externer Wirkung, eigener
Schlüsselplatz je Anbieter, Schlüssel nie in der URL, unverändertes Verhalten von OpenAI nach dem
Herauslösen des Transports, Parser nehmen nur abgeschlossene Antworten, Gemini-Modell kann Host,
Pfad und Query nicht verändern, keine Layout-Schleife im Tastaturrahmen.

Sechs Befunde, alle am Code nachvollzogen und behoben:

1. Zählen und Export konnten nach 100 ms Zeitüberschreitung „0 Wörter“ bzw. eine leere Datei als
   Erfolg melden. Jetzt blockierendes Lesen mit 10 s; Zeitüberschreitung ist ein Fehler.
2. `max_tokens` 2048 bei Anthropic und Gemini konnte bei Modellen mit Thinking bezahlte Anfragen
   abgeschnitten enden lassen. Jetzt 8192, und Abschneiden wird als „zu lang“ gemeldet.
3. Nach Neuaufbau der Seite bei offenem Dateidialog blieb eine leere Exportdatei ohne Meldung.
   Jetzt wird sie entfernt und ein Fehler gezeigt.
4. Löschen warf die Wörterbücher aus dem gemeinsamen Cache; danach arbeiteten Tastatur und
   Seite auf getrennten Objekten. Jetzt wird an Ort und Stelle geleert und darauf gewartet.
5. Bei Pause wird ein getipptes Wort auch nicht von der Sperrliste genommen. Beibehalten und
   dokumentiert: Bei Pause ändert Tippen keine gespeicherten Daten.
6. Beim Wechsel des Anbieters eines Workflow-Schritts blieb die alte Modellkennung stehen, und
   eine für Gemini ungültige Kennung ließ sich speichern. Jetzt setzt der Editor das Modell des
   neuen Anbieters ein, die Umwandlung prüft je Anbieter, und das Panel weist einen Workflow mit
   unbrauchbarer Modellkennung vor der Freigabe ab.

Zusätzlich: Zwei Upstream-Fehlermeldungen der Sperrliste schrieben das betroffene Wort ins Log;
sie nennen es nicht mehr.

Nach den Korrekturen: Agent-Suite 216/0 (zwei neue Fälle, zwei erweiterte), Kern 54/0, Build und
Lint bestanden. Die Punkte 1 und 4 betreffen die native Wörterbuchschicht und sind nur am Code
geprüft, nicht durch einen Test mit echten Lerndaten.

## Lesender Review von 18a1 und Korrekturen

Der nach Projektregel nötige unabhängige Review der Änderung an `InputLogic` und
`RichInputConnection` (`cea7096`) fand keinen Blocker. Bestätigt: Die Umstellung in `InputLogic`
ist bis auf eine Zeile identisch und verhaltensgleich; `insertTextIfCursorUnchanged` hat dieselben
Schutzprüfungen, dieselbe Fehlerbehandlung und dieselbe Cache-Auffrischung wie die Ersetzung; der
Adapter verbraucht den Anker vor jedem Commit; kein veralteter Anker passiert die Policy.

Befunde, am Code nachvollzogen und behoben:

1. Fail-open: `getSelectedText` liefert `null` auch, wenn die App nicht antwortet. In einer
   eingefrorenen App hätte ein später verarbeiteter Commit eine inzwischen entstandene Auswahl
   ersetzen können. Jetzt wird vor dem Commit eine Antwort des Editors verlangt
   (`getTextBeforeCursor(1, 0) != null`), sonst gibt es keinen Commit.
2. Testlücken: Nach UNKNOWN wird jetzt geprüft, dass die Caches verworfen sind; neu sind die
   Fälle „Commit gelungen, Auffrischung gescheitert“ und „Editor antwortet nicht“; der Text nach
   verlorener Antwort wird geprüft. Drei Assertions, die auch ohne den geprüften Code bestanden
   hätten, wurden ersetzt (leerer Text und Position -1 jetzt in Zuständen, in denen nur die
   Schutzprüfung den Commit verhindert; Lesezähler statt wirkungsloser Ausnahme; exakter
   `toString`).
3. `InputLogic.insertGeneratedText` hatte keinen Aufrufer und keinen Test. Jetzt vier
   `InputLogicTest`-Fälle: Einfügen mit konsistenten Caches und einzelnem Löschen danach;
   Ablehnung während einer Komposition ohne Änderung der Lernunterdrückung; automatisches
   Leerzeichen nach gewähltem Vorschlag; gleiches Verhalten wie Tippen in Text- und URL-Feld.

Aus den Hinweisen des Reviews für 18a2 übernommen: ein ausstehendes automatisches Leerzeichen
wird beim Einfügen mitgesetzt (sonst „wordHallo“); eigene Meldungen für „keine Schreibmarke“ und
„Wort noch in Arbeit“.

Ein eigener neuer Testfall für URL-Felder ging zunächst von einer falschen Annahme über das
Upstream-Verhalten aus und wurde durch einen Vergleich mit dem Tippen im selben Zustand ersetzt.

## Etappe18a2 — Diktat auf dem Gerät

- Kern 54/0, Agent-Suite 236/0 zum Zeitpunkt des Etappen-Commits (216 zuvor; elf `DictationSessionTest`, drei `DictationUiTest`,
  zwei zusätzliche `InsertAtCursorTest`, vier `InputLogicTest`), Build und Lint bestanden.
- Ablauf (`DictationSessionTest`, reiner JVM-Test mit nachgebautem Erkenner): keine Aufnahme bei
  Auswahl, Passwortfeld, Inkognito, fehlendem Erkenner oder fehlendem Mikrofonrecht (der Erkenner
  wird in keinem dieser Fälle gestartet); Gehörtes wird nie von selbst eingefügt; Einfügen nur
  einmal; während des Zuhörens kein Einfügen; Änderung des Editors beim Zuhören stoppt das
  Mikrofon und ignoriert späte Ergebnisse; Änderung in der Vorschau verwirft den Text; Text nach
  bewegter Schreibmarke wird nicht angeboten; Abbruch, Fehler, Stille, Überlänge und ungültiger
  Text hinterlassen nichts; sofort scheiternder Erkenner lässt keine Sitzung offen; späte
  Rückrufe einer alten Erkennung erreichen keine neue; unklares Einfügen wird nicht wiederholt.
- Oberfläche (`DictationUiTest`): Panel trennt Zuhören, Vorschau und Einfügen; Beschriftungen
  fallen danach auf „Ersetzen“ zurück; auf SDK 28 ist der Erkenner „nicht verfügbar“ und ein Start
  meldet das, statt auszuweichen; Netzfehler des Erkenners werden nie zu „online wiederholen“;
  die Taste hat einen eigenen Code und ist standardmäßig nicht in der Toolbar.
- API gegen die offizielle Referenz geprüft (`docs/PROVIDERS.md` → Sprache und lokale Modelle).
- Neue Berechtigung `RECORD_AUDIO` für die ganze APK; sie wird nur auf der Seite „Diktat“
  angefragt.
- Nicht geprüft: echter Erkenner, echtes Mikrofon, ob Android dem Tastaturdienst die Aufnahme
  erlaubt, Sprachpakete, die Einstellungsseite samt Berechtigungsdialog, das Symbol der Taste.
  Das Emulator-Abbild hat keine On-device-Erkennung. Das gehört auf ein echtes Telefon (G2).

## Lesender Review von 18a (Korrektur und Diktat) und Korrekturen

Der dritte unabhängige Review (`a5acd76`, `f4d60e6`) fand keinen Blocker: kein Pfad fügt ohne
Klick ein, ersetzt eine Auswahl, committet doppelt oder erzeugt den allgemeinen Erkenner.

Behoben:

- Sperre oder Inkognito ohne Editor-Ereignis stoppte das Mikrofon nicht. Jetzt prüft jedes
  Zwischenergebnis den Editorzustand und bricht ab; das Panel hält beim Zuhören den Bildschirm an.
- Der Diktier-Knopf war auch bei vorhandener Auswahl aktiv, wo er nur scheitern konnte und ein
  vorbereitetes (bezahltes) Ergebnis verwarf. Er ist jetzt nur ohne Auswahl aktiv.
- Reihenfolge beim Abbruch: erst Zustand zurücksetzen, dann den Erkenner abbrechen; ein
  Erkenner, der aus `cancel` zurückruft, kann nichts mehr veröffentlichen.
- „Einfügen“ während des Zuhörens tut nichts mehr (vorher wurde der Änderungs-Hook entfernt).
- Nach „Fertig“ gibt es einen eigenen Zustand ohne zweiten Stopp.
- Diktat-Seite: Hinweis „nicht freigegeben“ verschwindet nach späterer Freigabe; „Mikrofon
  erlauben“ erscheint nur, wenn es eine On-device-Erkennung gibt. Sprachmeldung deckt
  „nicht unterstützt“ und „nicht installiert“ ab.

Nach den Korrekturen: Agent-Suite 238/0 (zwei neue `DictationSessionTest`-Fälle, erweiterte
Panel-Prüfungen), Kern 54/0, Build und Lint bestanden.

Bewusst offen gelassen und im Handoff vermerkt:

- Die Verdrahtung im Controller (`openDictation`, Abbruch bei `close`, Tastencode) und der
  Android-12-Pfad des Erkenners haben keinen eigenen Test.
- Das verbleibende Zeitfenster beim Einfügen (App antwortet auf die erste Abfrage und friert
  dann ein) ist nur verkleinert, nicht geschlossen.
- Zwei `InputLogicTest`-Fälle beweisen weniger, als ihr Name sagt: Der Vergleich Text-/URL-Feld
  trifft in beiden Fällen den Zweig „Leerzeichen wird gesetzt“; die Ablehnung während einer
  Komposition trennt die beiden Schutzprüfungen nicht.
- Kein Zeitlimit, falls der Erkenner nach „Fertig“ nie antwortet (Abbrechen bleibt möglich).

Gerätecheck des Stands `f4d60e6` im Emulator: Panel mit Diktier-Knopf wird korrekt dargestellt;
ein Tipp auf „Dictate“ bei einer Schreibmarke direkt an einem Wort meldet „Finish the current word
first…“, ohne Absturz. Die Erkennung selbst gibt es im Emulator nicht.

## Etappe19a — flacher Look, Tastenfläche

Auftrag des Owners vom 2026-11-12: Aussehen nach fünf Screenshots (1200 × 2670 px) nachbauen,
als Ausgangspunkt für ein eigenes Design.

- Vermessen: Tasten, Lücken, Farben, Schriftgrößen und Icons aus den Screenshots (Pixelmaße).
  Die Dichte 3,25 px je dp ist aus wiederkehrenden Maßen geschlossen (26 px = 8 dp, 19,5 px =
  6 dp, 111 px ≈ 34 dp), nicht am Gerät abgelesen.
- `FlatStyleTest` (7 Fälle): Vorlage setzt und restauriert genau ihre 18 Einstellungen, auch
  „war nicht gesetzt“; zweites Anwenden überschreibt die Sicherung nicht; Lernen, Verlauf und
  fremde Einstellungen bleiben unberührt; Höhenskala; Stil und Farbwerte; Tastengeometrie bei
  1200 × 793 px gegen die Messwerte mit höchstens 1 px Abweichung (Reihen bei 39/178/327/477/627,
  Höhen 117/123/124/124/134, Tastenbreite 102, Lücke 16, Leertaste 459); andere Stile behalten
  gleich hohe Reihen und ihre Icons.
- `FlatStyleRenderTest` (2 Fälle): zeichnet die echte `MainKeyboardView` mit nativer Grafik bei
  1200 px Breite und 3,25 px je dp und prüft Farben, 6-dp-Ecken und Pillen an Pixeln.
- Bildvergleich des gerenderten Bilds mit den beiden Tastatur-Screenshots (Skript, nicht im
  Repo): Tastenkanten in allen fünf Reihen identisch bis auf 1–2 px; Ziffernhöhe 58/59 px,
  x-Höhe 43/43 px, Hinweise 26/25 px, „?123“ 111 × 39/40 px, Leertastentext 271/266 px breit,
  Icons Umschalt 79 × 77 / 81 × 76, Löschen 92 × 75 / 92 × 74, Emoji 73/72, Enter 69 × 51 / 69 × 50
  (jeweils Nachbau / Vorlage). 4 bis 6 % der Pixel weichen deutlich ab, fast nur an
  Schriftkanten: das Bild nutzt Roboto, die Vorlage eine andere Schrift.
- Bekannte Abweichungen: Die Vorlage rundet ihre 1,5 Zellen breiten Tasten links auf 161 px und
  rechts auf 163 px und setzt die Leertaste 2 px weiter links; der Nachbau liegt auf dem
  gleichmäßigen Raster. Der Schrägstrich ist in der Vorlage schmaler.
- Agent-Suite 247/0, Build und Lint bestanden (drei neue Stilhinweise „UseKtx“ in
  `FlatPreset.kt`). Vollregression mit einem Zwischenstand dieser Etappe (Tastatur-View 780 statt
  793 px, sonst gleich): 428 Tests, 7 Fehler, dieselben wie zuvor (fünf Baseline, zwei
  Link-Tests am Netzwerkfilter).
- Nicht geprüft: kein Gerät und kein Emulator. Der Emulator dieser Umgebung startete seinen
  Systemdienst wiederholt neu (Zeitüberschreitung ohne Hardware-Beschleunigung). Offen sind
  damit: Aussehen mit der Systemschrift des Telefons, Zusammenspiel mit Leiste und
  Navigationsbereich, die tatsächliche Dichte, Druckfarbe und Tastenvorschau.

## Etappe19b/19c — flacher Look, Leiste und Menü

- 19b Leiste. `FlatStyleRenderTest` (jetzt 3 Fälle) lädt das echte `strip_container`-Layout bei
  1200 px Breite: fünf Knöpfe (Menü, Zwischenablage, Emoji, Aktionen, Diktat) in genau dieser
  Reihenfolge, je 111 px, Mittelpunkte bei x = 75,5 / 338 / 600 / 861 / 1124,5 (± 2,5 px) und
  71,5 px unter der Oberkante (± 1 px), Kreis #4B4B4B hinter dem letzten, alles nach einem
  einzigen Layout-Durchlauf. Bildvergleich mit dem Screenshot: Raster 42–108 / 42–108,
  Zwischenablage 308–366 / 308–367, Diktatkreis 1069–1179 / 1069–1179 (Nachbau / Vorlage, x in
  px); der Stift lag 3–4 px daneben und ist danach verschoben worden. `FlatStyleTest` prüft die
  fünf neuen Leisten-Einstellungen der Vorlage (jetzt 23 Einstellungen).
- 19c Menü. `FlatMenuTest` (3 Fälle): sechs Pillen und der Stift-Knopf liegen bei 1200 px
  Breite auf den Messwerten der Vorlage (Spalten 78–587 und 613–1122, Reihen 208/390/572 px
  unter der Oberkante der Leiste, je 156 px hoch, Stift 888–1122 × 806–910; ± 2 px), der
  Bereich der Leiste wird nicht übermalt; jede Pille schließt erst das Menü und meldet dann
  genau ihre Aktion; die linke Leistentaste öffnet und schließt das Menü, wechselt Icon,
  Hintergrund und Beschriftung für Screenreader, blendet nur die Tasten für Screenreader aus;
  eine Toolbar-Taste schließt das Menü vor ihrer Aktion; „Bearbeiten“ startet die
  Einstellungen mit dem Ziel „toolbar“.
- Agent-Suite 251/0, Build und Lint bestanden (138 Warnungen, ein Hinweis).
- Nicht geprüft: kein Gerät, kein Emulator. Offen sind damit das Umschalten zwischen
  Werkzeugen und Wortvorschlägen beim echten Tippen, die Wirkung der Menü-Aktionen in echten
  Apps (Rückgängig hängt von der App ab), der Einhand- und der unverankerte Modus zusammen mit
  dem flachen Stil, das Menü über der Navigationsleiste (Fallstrick P18) und TalkBack.

## Etappe19d/19e — flacher Look, Zwischenablage und Panel

- 19d Zwischenablage. `FlatClipboardTest` (7 Fälle): Abtastrate (1200 px breites Bild bei 600 px
  Ziel → 2 statt früher 0, also volle Auflösung); ein 1200 × 2670 px großes Bild wird als
  600 × 1335 px dekodiert, beim zweiten Aufruf kommt dasselbe Objekt aus dem Cache, nach
  `clear()` ein neues; Kopfzeile im echten `strip_container` bei 1200 px Breite: Kreise bei
  x 20–131, 906–1017 und 1069–1180, Titel ab x 173 (± 2 px, wie in der Vorlage); Karten in
  einer echten `RecyclerView`: Spalten 22–585 und 615–1178, quadratische Bildkarte 563 px,
  26 px Reihenabstand; die echte `ClipboardHistoryView` im flachen Stil: keine Hardware-Ebene,
  untere Tastenreihe ausgeblendet, Abschnittstitel als erstes Kind, Liste bis zum unteren Rand,
  Kopfzeile mit genau Zurück, Titel und den zwei Tasten der Vorlage, Zurück sendet
  `KeyCode.CLIPBOARD`, ein zweiter Start verdoppelt nichts; Chip: dunkle Pille, rundes
  Vorschaubild vorn, kein Kreuz, langes Drücken blendet aus, Label nur wenn übergeben.
- 19e Panel. `FlatPanelTest` (4 Fälle): alle bisherigen IDs bleiben `Button` bzw. `TextView`;
  jede Aktion ruft genau ihren Callback, Übernehmen und Senden brauchen weiter einen eigenen
  Klick; runde Knöpfe tragen ihren Namen als `contentDescription`; Zurück-Kreis x 52–163, Titel ab
  x 204, Karte x 52–1148 (wie in der Vorlage); Ergebnisblock über den Chips; Kartenrand oben
  links dunkler und gelblicher als unten rechts; „Übernehmen“ in #6A96EF; bei laufender Anfrage
  Balken in #514745 statt Text, jeder andere Zustand stellt die normale Karte wieder her; in
  einem anderen Stil bleibt das Panel unverändert. Die bisherigen Panel-Tests laufen unverändert.
- Vollregression nach 19e: 443 Tests, 7 Fehler, dieselben wie zuvor (`InputLogicTest`
  Hangul, `StringUtilsTest` Emoji, fünf `XLinkTest` an externen Hosts bzw. am Netzwerkfilter).
  Build und Lint bestanden (138 Warnungen, ein Hinweis).
- Nicht geprüft: kein Gerät, kein Emulator. Offen: echte Zwischenablage-Einträge samt Bildern
  aus anderen Apps, der Eckenbeschnitt der Bildkarten (greift nur mit Hardware-Rendering),
  Scroll-Verhalten und Speicherbedarf mit vielen Bildern, der Chip mit einem echten Clip, das
  Pulsieren der Balken und das Panel über der Navigationsleiste. Nicht durch Tests abgedeckt:
  der Aufruf `styleChip` in `ClipboardHistoryManager` und der geänderte Zweig für
  `KeyCode.AGENT_ACTIONS` in `KeyboardActionListenerImpl` (nur gelesen).

## Lesender Review der Etappen 19a–19e und Korrekturen

Fünf Prüfer, je ein Bereich (Tasten, Leiste und Menü, Zwischenablage, Panel, Vorlage/Tests/Doku),
nur lesend. Für Tasten, Leiste/Menü und Panel hat je ein zweiter Prüfer jeden Befund am Code
nachvollzogen und alle 21 bestätigt. Die Gegenprüfungen für Zwischenablage und
Vorlage/Tests/Doku brachen am Nutzungslimit ab; deren 15 Befunde hat der Lead selbst am Code
geprüft. Kein Blocker. Behoben:

- Tasten: Seitenrand wieder über die gemeinsame 8-%-Einstellung (Vorlage setzt 0,073);
  „Flach schwarz“ ohne Tastenrahmen malt keine deckenden Tasten mehr; die Einstellung
  „Akzentfarbe für das Umschalt-Icon“ wirkt; Leisten-Schalter (Inkognito u. a.) zeigen ihren
  Aus-Zustand dunkler; die wirkungslose Farbprüfung im Test ist ersetzt; die Sprachkürzel der
  Leertaste entstehen in `FlatStyle.languageCodes` und sind getestet.
- Leiste und Menü: Autofill- und Zwischenablage-Vorschläge verdrängen im flachen Stil immer
  die Toolbar (vorher blieben sie in Passwortfeldern verdeckt); ohne Vorlage sind die Werkzeuge
  über das offene Menü erreichbar; das Menü scrollt, wenn die Tastenfläche niedriger ist
  (Querformat); langes Drücken einer Leistentaste und das Ausblenden der Leiste schließen das
  Menü; angeheftete Kopien bekommen eigene Layout-Parameter; kein zweiter Layout-Durchlauf mehr;
  das Sprungziel in die Einstellungen ersetzt eine vorhandene Einstellungs-Aufgabe; der Kreis
  hinter dem X nimmt die Farbe des Farbsatzes; im Querformat (36 dp Leiste) wird nichts mehr
  abgeschnitten.
- Panel: Workflow-Chips bekommen ihre Abstände und zeigen ihren Namen ganz; feste Chips haben
  zwei Zeilen mit Auslassungspunkten; die Balken sind heller (#6A5E5A) und damit sichtbar; jeder
  Zustand nach einer laufenden Anfrage zeigt wieder die normale Karte (13 Zustände im Test).
- Zwischenablage: ohne sichtbare Leiste bleibt der alte Aufbau mit unterer Tastenreihe (vorher
  kein Weg zurück); die Kopfzeile zeigt höchstens drei Tasten; Chip-Bilder werden wieder nach
  EXIF gedreht; der Bild-Cache merkt gelöschte und ersetzte Dateien und wird beim Verlassen der
  Ansicht geleert; kein Aufstauen vor Android 8; Dateityp-Icons werden nicht mehr aufgeblasen.
- Vorlage und Doku: Die Höhenskala stimmt auch, wenn die Einstellungen quer stehen; eine
  zweite Anwendung sichert neu hinzugekommene Schlüssel; der Test prüft jetzt Farbe und Form des
  Chips; die Anleitung sagt richtig, dass die Zwischenablage-Taste bei ausgeschaltetem Verlauf
  einfügt.

Nicht behoben, bewusst: Nach einer zweiten Anwendung der Vorlage gehen Handänderungen
dazwischen beim Wiederherstellen verloren (jetzt so beschrieben). Die Flat-Zweige des echten
`ClipboardAdapter` und `ClipboardThumbnails.fromUri` laufen in keinem Test.
Danach: 30 Flat-Tests bestanden; Vollregression 449 Tests mit denselben sieben bekannten Fehlern;
Kern-Tests, Build und Lint bestanden (139 Warnungen, ein Hinweis). Ein zweiter Emulator-Versuch
mit frischen Daten bootete, ging aber mit einem Neustart der Arbeitsumgebung verloren, bevor die
APK installiert war: weiterhin kein Gerätelauf.

## Etappe20a — Autokorrektur behält Umlaut-Wörter und merkt rückgängig gemachte Korrekturen

- `CorrectionMemoryTest` (4 Fälle): Umlaut-Erkennung (mochte/möchte, schon/schön, Wurde/würde
  ja; esta/está, ne/né, nur Großschreibung nein), der Wächter blockiert nur, Speichern nur mit
  Schalter und ohne Lernpause oder Inkognito, nur-Großschreibung und leere Wörter werden nicht
  gespeichert, Richtung zählt, Grenze 500 mit Verwerfen der ältesten, Neuladen nach Neustart,
  Vergessen.
- `SuggestTest` (3 neue Fälle, durch die echte Vorschlagslogik): ohne Schalter wird „mochte“
  wie bisher zu „möchte“ korrigiert, mit Standard nicht mehr und „möchte“ bleibt Vorschlag; ein
  unbekanntes Wort wird weiter korrigiert; englisches „fur“ wird bei Deutsch weiter zu „für“;
  „Richtige Wörter nie ändern“; ein gemerktes Paar wird nicht angewendet, eine andere
  Vertippung schon, ausgeschaltet gilt das Paar nicht mehr.
- `InputLogicTest` (1 neuer Fall): Löschtaste direkt nach einer Korrektur stellt das Wort wieder
  her und merkt das Paar nur mit Schalter, nicht im Inkognito-Modus.
- Lesender Prüfer (Pflicht wegen `InputLogic`): ein Hauptbefund behoben (als „bekannt“ galt jedes
  Wort aus irgendeinem Wörterbuch, auch aus einer anderen Sprache oder dem Tippverlauf; jetzt nur
  Hauptwörterbuch derselben Sprache wie die Korrektur). Behoben: falsche Annahme zur
  Wischeingabe im Rückgängig-Pfad, nicht atomare Lese-Menge. Offen, gering: Lesen und Löschen
  der kleinen Datei auf dem UI-Thread der Einstellungsseite.
- Agent-Suite 272/0, die betroffenen Upstream-Klassen ohne neue Fehler (nur der geerbte
  Hangul-Fall), Build und Lint bestanden (142 Warnungen, ein Hinweis).
- Nicht geprüft: echtes Tippen auf dem Telefon, also ob sich die Korrektur im Alltag besser
  anfühlt.

## Etappe20b — eigene Tippfehler lernen

- `TypoMemoryTest` (9 Fälle): nur mit Schalter, nicht bei Lernpause oder Inkognito; drei gleiche
  Bestätigungen nötig, Groß- und Kleinschreibung gleich; konkurrierende Bedeutungen blockieren
  sich bis 80 %; ein echtes Wort nur im gelernten Kontext; Vervollständigungen (auch Mad →
  Mädchen, stras → Straße), Ziffern, gleiche Wörter und Einbuchstabiges zählen nicht; Großschreibung
  von Nomen bleibt, die vom Satzanfang nicht; höchstens fünf Bedeutungen je Form; Rückgängig
  vergisst das Paar; Grenze 1000 Formen und Neuladen (aus dem Speicher der Prefs, nicht von der
  Platte).
- `SuggestTest` (2 neue Fälle, echte Vorschlagslogik): gelernter Tippfehler wird korrigiert,
  auch zu einem Wort ohne Wörterbuch, mit Großschreibung bei Umschalttaste; nicht bei
  ausgeschalteter Autokorrektur, ausgeschaltetem Schalter oder gemerktem Rückgängig; ein echtes
  Wort, das zuerst aus einer anderen Quelle kommt, nur im Kontext; „Richtige Wörter nie ändern“
  gilt auch hier. `InputLogicTest` (1 neuer Fall): Auswahl aus der Leiste zählt nur mit Schalter,
  mit dem vorherigen Wort als Kontext.
- Lesender Prüfer: vier Hauptbefunde behoben (Großschreibung ging verloren, Kontextschutz über
  die Tipp-Historie umgehbar, gelernte Paare übergingen „Richtige Wörter nie ändern“, „Gelernte
  Wörter löschen“ ließ Tippfehler, gemerkte Korrekturen und Trefferzonen stehen) und die
  kleineren (fortgesetzte Wörter, Umlaut-Vervollständigung, fehlende Ausschlüsse wie bei der
  normalen Autokorrektur, Lesen ohne Sperre, unbegrenzte Bedeutungen). Bewusst entschieden: ein
  selbst beigebrachtes Paar geht der Umlaut-Regel vor (Text des Schalters sagt das). Offen:
  Paare gelten sprachübergreifend; das ganze Format wird bei jeder Auswahl neu geschrieben.

## Etappe22a — persönliche Trefferzonen mit Kalibrierung

- `TouchModelTest` (6 Fälle, echte Tastatur und echter `KeyDetector`): Wirkung erst ab 15
  Treffern, gedämpft, auf ein Drittel begrenzt, Ausreißer und Nicht-Buchstaben ignoriert; ohne
  gelernte Werte ist die Erkennung an einem Raster von 23 000 Punkten identisch mit der normalen;
  ein gelerntes Verschieben von e nach rechts macht aus einem Treffer knapp rechts der e/r-Kante
  ein e, die Mitte von r bleibt r, Umschalttaste und ferne Tasten bleiben gleich; Speichern und
  Laden; Kalibrierung gleicht „hsllo welt“ mit „Hallo Welt“ ab, zählt Löschen und Popup-Buchstaben
  nicht, misst Abweichungen vom gemeinten Tastenmittelpunkt; Nachbarverwechslungen werden
  bevorzugt zugeordnet.
- Agent-Suite 287/0, Lint bestanden (148 Warnungen, ein Hinweis).
- Nicht geprüft: echtes Tippen auf dem Telefon, die Kalibrierungsseite im Gerät, Einhand- und
  geteilte Tastatur.

## Lesender Review von 22a und Etappe22b — Lernen beim Tippen

- Prüfer zu 22a: ein Hauptbefund behoben (wer die Kalibrierung früh beendet, bekam eine falsche
  Zuordnung, weil das ungetippte Ende teurer war als ein übersprungener Anfang; jetzt kostet
  das ungetippte Ende nichts, getestet mit 20 von 168 Buchstaben). Behoben: Treffer, die
  über eine gelernte Zone erkannt wurden, fielen weg und zogen jede neue Kalibrierung zur
  Mitte; geänderte Tastatur mitten in der Kalibrierung; Löschen entfernte beliebige Treffer;
  Schaltertext versprach Lernen beim Tippen (jetzt gebaut); Umlaut-Hinweis falsch für QWERTZ+
  (Text enthält jetzt ä ö ü ß); Zähler nach Neustart 0. Offen, dokumentiert: Der
  Wörterbuch-Decoder rechnet mit den normalen Tastenpositionen.
- 22b: `TouchModelTest` (jetzt 9 Fälle): Lernen aus abgeschickten Wörtern nur mit Schalter; ein
  korrigierter Vertipper (wrrt → wert) zählt für e, gemessen vom e; andere Wörter oder Längen
  lehren nichts; Inkognito und Lernpause lehren nichts.
- Prüfer zu 22b: behoben, dass fortgesetzte Wörter (Cursor ins Wort gesetzt) mit Tastenmitten
  statt Berührungen gelernt wurden; dass automatische Korrekturen sofort zählten, obwohl sie noch
  rückgängig gemacht werden können; doppelt abgezogenes Padding (heute 0, also ohne Wirkung).
  Offen: kein Test über den echten `InputLogic`-Haken.

## Etappe23a — Symbolseiten wie Gboard

- `FlatStyleRenderTest` rendert beide Symbolseiten mit der Vorlage und prüft jede Reihe gegen
  die Screenshots des Owners: Seite 1 Ziffern, `@ # € _ & - + ( ) /`, `* " ' : ; ! ?`; Seite 2
  `~ ` | • √ π ÷ × § Δ`, `£ ¥ $ ¢ ^ ° = { } \`, `% © ® ™ ✓ [ ]`, `<` und `>` unten; die
  1234-Taste hell, keine Pfeiltaste; je vier Reihen. `FlatStyleTest` prüft weiter die Hinweise
  der Buchstaben (q zeigt %). `ParserTest` (Upstream) unverändert grün.

## Etappe23b — Emojis in der Leiste auf den Symbolseiten

- `FlatStyleRenderTest.symbolPagesShowRecentEmojisInsteadOfTheTools`: Reihe zunächst versteckt;
  mit `showRecentEmojis(true)` sichtbar, Toolbar weg, Inhalt zuerst die zuletzt benutzten
  Emojis, dann die Standardliste ohne Doppelte; Menü-Taste und angeheftete Tasten bleiben; ein
  erneutes `setToolbarVisibility(true)` holt die Toolbar nicht zurück; ein Tipp rückt das Emoji
  in `RecentEmojis` nach vorn; `showRecentEmojis(false)` stellt die Toolbar wieder her. Bild
  `strip-emojis.png` gerendert. Das Umschalten in `KeyboardSwitcher` ist nur durch den Build
  geprüft, nicht auf einem Gerät.

## Etappe23c — Laufschrift in den Menü-Pillen

- `FlatMenuTest.aLabelThatIsTooLongScrollsUnlessAnimationsAreOff`: alle sechs Pillen mit
  `TruncateAt.MARQUEE`, ausgewählt (Voraussetzung für das Laufen), in der Bedienungshilfe nicht
  als ausgewählt gemeldet; bei `ANIMATOR_DURATION_SCALE` 0 Ellipse am Ende und nicht ausgewählt.
  Dass der Text in einem Tastaturfenster wirklich läuft, ist nur auf einem Gerät prüfbar und
  dort nicht geprüft.

## Etappe23d — Screenshot-Pille

- `ScreenshotChipTest` (Robolectric, Medienspeicher durch `finder` ersetzt):
  - ohne Schalter oder ohne Berechtigung keine Pille und keine Abfrage;
  - mit beiden ein drei Minuten frischer Screenshot, danach nicht mehr; das Ergebnis wird bis
    zur nächsten Änderung gemerkt;
  - nach dem Ausblenden kommt er nicht wieder;
  - keine Pille in Passwort-, sichtbaren Passwort- und Zahlenfeldern und im Inkognito-Modus;
  - ein Tipp übergibt eine Kopie mit der Authority des eigenen FileProviders, Bildtyp und
    gleichem Inhalt und schließt die Pille; langes Drücken schließt nur.
  - keine Pille in Feldern ohne Bildtyp; ein benutzter Screenshot kommt auch nach einem
    Neustart nicht wieder; Kopien älter als 10 Minuten werden gelöscht.
- Prüfer: Befunde behoben, und zwar
  - kein Umweg über die System-Zwischenablage (Pille nur bei passendem Bildtyp);
  - Kopien nur 10 Minuten und beim Ausschalten gelöscht, DE in STORAGE vermerkt;
  - eigener Provider-Pfad statt Unterordner der Clip-Dateien;
  - Kopie im Hintergrund;
  - gedrosselte Abfrage ohne Observer;
  - Teilzugriff auf Fotos erkannt;
  - benutzte ID gespeichert;
  - Dateiendung aus dem MIME-Typ.
- Nachprüfung: acht Befunde bestätigt. Drei neue behoben: kein Einfügen nach Feldwechsel während
  der Kopie (im Test geprüft), Aufräumen auch ohne Berechtigung, die 10-Minuten-Grenze steht in
  STORAGE und ANLEITUNG.
- Bild `screenshot-chip.png` gerendert (das runde Zuschneiden zeigt Robolectric nicht).
- Nicht geprüft: die echte Abfrage des Medienspeichers, der Berechtigungsdialog und das
  Einfügen in einer echten App. Dafür braucht es einen Gerätetest.

## Etappe24a und 24b — getippte Befehle und `@math`

- `CommandSyntaxTest`: Präfix allein, angefangener Name, vollständiger Name mit und ohne
  Argument, Groß- und Kleinschreibung; keine Auslösung bei E-Mail-Adressen, Erwähnungen,
  längeren Wörtern, über Zeilen hinweg und bei Worttrenner-Präfixen; Längengrenzen.
- `MathExpressionTest`: exakte Dezimalrechnung (0,1 + 0,2 = 0,3), Rangfolge, Vorzeichen, `^`
  rechtsassoziativ, `%`, `√`, `²`; gerundete Ergebnisse mit „≈“; Fehler (Syntax, Division
  durch null, negative Wurzel, zu groß, zu lang); vier Ausgaben, Komma/Punkt, Gruppierung;
  Potenz einer Potenz geklammert; `(0,99^999)^999` wird gerundet statt Millionen Stellen zu
  rechnen.
- `KeyboardCommandsTest`: Namens-Chips vervollständigen, ein Befehl handelt erst beim Tipp;
  keine Befehle in Passwort-, Zahlen- und Telefonfeldern oder ohne Einstellungen; abgeschaltete
  Befehle und Hauptschalter; eigener Präfix, ungültiger gespeicherter Präfix fällt auf `@`
  zurück; `@math` bietet das Ergebnis im gemerkten Format und den Rechner, ohne Rechner keinen
  Chip, der den Befehl löscht.
- `CalculatorViewTest`: Start mit der getippten Rechnung, Einfügen nur auf Tipp, Tasten,
  Löschen, Leeren, Fehlermeldung, Wahl und Merken der Ausgabe, englischer Dezimalpunkt.
- `InputLogicTest.typedCommand*`: Ersetzen in einem Commit während eines getippten Worts, ohne
  das Lernen abzuschalten; Ablehnung bei anderem Text, anderer Position, Auswahl, einem Chip von
  vor dem letzten Tastendruck (das Wort bleibt im Entstehen) und unbemerkt verschobener
  Schreibmarke.
- `CommandReplaceTest` (echtes `Editable`): genau ein Commit, Löschen mit leerem Ersatz, nie
  fremder Text; ein Editor, der den Bereich ignoriert, ergibt UNKNOWN; nach einem
  gescheiterten Commit bleibt kein Composing-Bereich über dem Befehl.
- Test-Attrappe korrigiert: `Shadows.kt` lieferte bei `getTextBeforeCursor(n)` die ersten statt
  der letzten n Zeichen. Die übrigen `InputLogicTest`-Fälle laufen unverändert (nur der
  bekannte Hangul-Fehler).
- Prüfer (Engine, Datenschutz, Rechenkern): ein hoher Befund (ungebremste Stellenzahl exakter
  Potenzen konnte die Tastatur einfrieren), drei mittlere (UNKNOWN sperrte die Eingabe nicht und
  konnte einen Composing-Bereich über dem Befehl lassen; absolute Position nicht geprüft; ein
  veralteter Chip beendete das getippte Wort vor der Prüfung), dazu niedrige: Schutz vor
  Autokorrektur nur noch für Befehle, deren Argument Text ist (`@math` nicht); Chips auch bei
  offener Toolbar sichtbar und nur bei sichtbarer Tastatur; Potenz einer Potenz geklammert;
  `0^-0,5` ist Division durch null; kein „Rechner“-Chip, wenn er nicht öffnen kann; nur
  Textfelder; Ergebnis für TalkBack als Live-Region. Alle behoben und getestet, wo testbar.
  Bewusst offen: ein Komma gilt auch bei englischer Sprache als Dezimalzeichen (`1,000` = 1);
  der Chip zeigt das Ergebnis vor dem Tipp.
- Nachprüfung: alle zehn Befunde bestätigt. Vier neue, behoben:
  - Ohne URL-Erkennung gehört das Präfix nicht zum getippten Wort; die Engine sah nur `math`, die
    Korrektur dazu fiel mit dem engeren Argumentschutz weg (hoch). Jetzt schützt
    `guardsTextBefore` den Namen nach dem Text vor der Schreibmarke, auch beim Lernen, und
    `updateGuard` läuft auch ohne sichtbare Leiste (Test `typedCommandNameIsNeitherLearned…`).
  - Die Toolbar wird nur im aufklappbaren Modus für die Chips eingeklappt (mittel).
  - Ohne ExtractedText prüft das Ersetzen das Zeichen vor dem Befehl (Test).
  - Offen und nur am Gerät prüfbar: Editoren, die Änderungen verzögert anwenden (WebView), könnten
    nach dem Ersetzen den alten Stand melden. Dann sperrt die Tastatur wie bei P3 und meldet es,
    die sichere Richtung.
- Gerätetest durch den Owner (Build 1, Xiaomi): Ergebnis-Chip `@math 2*3` funktioniert; ein Tipp
  auf „Rechner“ öffnete nichts. Im Test öffnete er sich; vermutete Ursache: Löschen des Befehls
  vor dem Öffnen (P43). Geändert: Der Rechner öffnet sich ohne Änderung am Feld, „Einfügen“
  ersetzt den Befehl (`InputLogicTest.typedCommandCalculator*`). Am Gerät noch nicht bestätigt.
- Owner: Der Rechner konnte keine Wurzeln oder Funktionen (nur die `√`-Taste). Ergänzt: Funktionen,
  `π`, `e`, `!`, n-te Wurzeln, implizites Malnehmen, Taste „fx“ im Rechner;
  `MathExpressionTest.function*` (Werte, Fehler, alle Ausgaben), `CalculatorViewTest.functionKeys`.
- Nicht geprüft: alles weitere auf einem Gerät (Leiste mit Chips, Rechner über der Navigationsleiste,
  Querformat, TalkBack, Einfügen in echten Apps, WebView).

## Review-Korrekturen 24c–24f

Befunde eines lesenden Reviews der Befehle, behoben:

- `@clip` (mittel): Der Upstream-Verlauf speichert Clips ohne Vertraulich-Markierung, ein altes
  Passwort erschien nach dem nächsten Kopieren wieder. Jetzt merkt `SensitiveClips` (eigener
  Zwischenablage-Listener, Verlauf unverändert) gesalzene Hashes vertraulicher oder im Passwortfeld
  kopierter Clips; `@clip` überspringt sie. Tests `ClipCommandTest.aSensitiveClipStaysHidden…`,
  `…PasswordField…`, `…NewestHashes`. Grenze: vor diesem Stand kopierte Clips bleiben unerkannt.
- `@wf` (mittel): Ohne Markierung bereitete der Befehl nie etwas vor. Jetzt merkt sich das Panel
  den Workflow bis zum nächsten Öffnen mit Markierung im selben Feld; Toast, wenn das Panel nicht
  öffnen kann. Tests `InputLogicTest.typedWorkflowCommandIsPreparedWhenThePanelOpensAgain…`
  (getippter Befehl, Chip, Markieren, Stift; kein Cloud-Aufruf ohne Freigabe),
  `typedWorkflowChoiceIsDropped…` (Feldwechsel, Inkognito).
- `@contact` (mittel): Adressbuch-Abfragen liefen je Tastendruck auf dem Main-Thread. Jetzt im
  Hintergrund mit 150 ms Verzögerung; Tests mit steuerbarem Worker (`ContactCommandTest`).
- Niedrig: `@ort` prüft selbst `isBlocked` und liest Orte einmal je Befehl; `@url` liest
  Vorschlagsquellen einmal je Befehl und Schreibmarke, Bildschirmtreffer ohne Dubletten, Regex
  vorkompiliert; `updateGuard` vergisst Gefundenes auch ohne Leiste, ein leerer Neuaufbau zeigt
  die normale Leiste; Design-Kacheln ohne Hintergrundbild und neu bei Stilwechsel; Kommentar zu
  einzeiligen Adressen; `map.sources` umfasst `AT/commands/`.
- Geprüft (Robolectric/JVM): `:agent-core:test` und gezielte App-Tests (`*Command*`,
  `commands.*`, `DesignTilesTest`, `InputLogicTest.typed*`), alle grün; `tools/dev.py agent-tests`
  grün (415 App-Tests in 58 Klassen, 0 Fehler).
- Nicht geprüft: alles auf einem Gerät (Zwischenablage-Listener mit echten Passwort-Managern,
  `@wf`-Ablauf, Kontakte-Verzögerung, Design-Seite).

## 24f `@translate`

- Gebaut: `@translate "Text" Stil` über den Weg von `@ki` (`openQuestion` mit
  `AiTextAction.TRANSLATE_STYLED`), Anfrage aus `StyledTranslation.request`, Argument bis 500
  Zeichen nur für diesen Befehl (`Command.longArgument`, `CommandSyntax.MAX_LONG_ARGUMENT`).
- Geprüft (JVM): `:agent-core:test` grün, darin `StyledTranslationTest` (alle Anführungszeichen,
  fehlende oder leere Anführungszeichen, leerer Stil, Anführungszeichen im Stil, Apostrophe im
  Text, Anfrage mit zwei Abschnitten), `CommandSyntaxTest.onlyNamedCommandsTakeLongArguments`,
  `AiTextActionTest.styledTranslation…` (feste Anweisung, kein `BuiltinAction`).
- Geprüft (Robolectric): `TranslateCommandTest` (8, Chip, Hinweis-Chip ohne Wirkung, Kürzung,
  500-Zeichen-Grenze nur hier, gesperrte Felder, Titel der Laufliste) und
  `InputLogicTest.typedTranslation*` (6: nichts vor „Senden“, Anfrage genau wie angezeigt,
  Freigabe einmalig, Journal, „Einfügen“ ersetzt genau den Befehl in einem Commit, Einfügen an der
  Schreibmarke ohne Befehl, ohne Schlüssel, Abbruch vor und während der Anfrage, andere Aktionen
  über `openQuestion` abgewiesen); `AskCommandTest` und die Frage-Fälle von `InputLogicTest`
  weiter grün. `tools/dev.py agent-tests` grün (431 Tests in 60 Klassen, 0 Fehler), die ganze
  `InputLogicTest` grün bis auf den geerbten Fall `insertLetterIntoWordHangulFails`;
  `tools/dev.py lint` ohne neue Fehler.
- Nicht geprüft: keine echte Anfrage an einen Anbieter (kein Schlüssel, nur Test-Anbieter), also
  auch nicht, ob Modelle derbe Texte getreu übersetzen oder ablehnen; nichts auf einem Gerät
  (Chip, Vorschau, Einfügen in echten Apps, Tippen von „…“-Zeichen mit der Tastatur).

## 24f Variante A (`@ki`, `@translate` in zwei Tipps)

- Gebaut: Der Befehls-Chip ist der Senden-Knopf und nennt den Anbieter; sein Tipp erzeugt und
  verbraucht die Freigabe genau der getippten Anfrage (`sendCommandRequest`, derselbe
  `ApprovedActionRunner`). Lade-Chip mit drei Punkten (`LoadingDotsView`) und „Abbrechen“,
  Ergebnis-Chip mit „↻“ und „✕“, ein grauer Fehler-Chip (KI-Einstellungen oder Panel als
  Detailansicht). Zustand je Befehlstext und Schreibmarke, Abbruch bei Tippen, Cursorwechsel,
  Feldwechsel, Schutz und Panel. Keine Änderung an `InputLogic`, `RichInputConnection`,
  `Suggest`, `PointerTracker`.
- Geprüft (Robolectric): `AskCommandTest` (10: Chip nennt Anbieter, nichts vor dem Tipp, Tipp
  sendet genau die Frage, Kürzung nur im Label, Lade- und Abbruch-Chip, Ergebnis-Chip fügt nur
  per Tipp ein, ↻ ist ein neuer Tipp, Fehler-Chip, gesperrte Felder), `TranslateCommandTest` (8),
  `LoadingDotsViewTest` (3: läuft nur angehängt, stoppt beim Abhängen, steht bei
  `ANIMATOR_DURATION_SCALE` 0 still, Welle mit 150 ms Versatz in 1,2 s),
  `InputLogicTest.typedQuestion*`/`typedTranslation*`/`typedRequest*` (18, davon 11 neu für die
  Leiste: genau eine Anfrage mit genau dem Text, Journal, Antwort übersteht neu gebaute Leisten,
  ersetzt genau den Befehl in einem Commit erst nach Tipp, Abbrechen, Tippen mit und ohne
  Cursor-Meldung bricht ab und zeigt keine späte Antwort, Inkognito bricht ab, ↻/✕, ohne
  Schlüssel öffnet die KI-Einstellungen ohne Anfrage, Fehler öffnet das Panel mit Grund, Einfügen
  an der Schreibmarke ohne Befehl; die bisherigen Panel-Fälle laufen jetzt über `openQuestion`).
  `tools/dev.py agent-tests` grün (439 Tests in 61 Klassen, 0 Fehler; nach der letzten Änderung an
  `LoadingDotsView` nur die betroffenen Klassen erneut, grün). `tools/dev.py lint` ohne neue
  Befunde in den geänderten Dateien.
- Nicht geprüft: kein Gerät (Aussehen und Flüssigkeit der Punkte, Breite und Wischen langer
  Antwort-Chips, ob eine echte App beim Warten Leistenaktualisierungen oder Cursor-Meldungen
  schickt, die die Anfrage ungewollt abbrechen), keine echte Anfrage an einen Anbieter.
## Update-Prüfung in der App

- Gebaut: Seite „Updates“, Prüfung und Download aus dem öffentlichen Release-Repository
  `Tra1c0/AgenticKeyboard` ohne Token, täglicher Job (opt-in), Benachrichtigung, Installation über
  `PackageInstaller` nach Prüfung von SHA-256, Paketname und Signaturzertifikat; Workflow
  veröffentlicht zusätzlich dort (mit Secret `RELEASES_TOKEN`, sonst Warnung).
- Geprüft (JVM): `UpdateReleasesTest` (5: Tags, höchster vollständiger Build, Entwürfe, fehlende
  Prüfsumme, Größen, fremde Download-URLs, nur höhere Nummer, Prüfsummenzeile).
- Geprüft (Robolectric, nur mit nachgebautem GitHub über einen OkHttp-Interceptor):
  `UpdateCheckTest` (11: genaue URL ohne `Authorization`, strenges Parsen, Redirect zum
  Speicher-Host, `http`-Redirect abgelehnt, Prüfsumme falsch, fremdes Paket, fremdes oder
  zusätzliches Zertifikat, keine höhere Version, Größenfehler, Schalter aus bricht den Job ab und
  fragt nichts, Benachrichtigung einmal je Build, Benachrichtigung öffnet nur die Seite,
  Aufräumen). `tools/dev.py agent-tests` grün (442 Tests in 61 Klassen, 0 Fehler), `tools/dev.py lint`
  ohne Fehler (nur Warnungen wie im übrigen Agent-Code: `UseKtx`, `PluralsCandidate`).
- Nicht geprüft: keine echte Anfrage an api.github.com und kein echter Download (das Repository
  hatte noch kein Release); `getPackageArchiveInfo` mit echter APK, `PackageInstaller`-Session,
  Systemdialog, Recht „Unbekannte Apps installieren“, Benachrichtigungsberechtigung und der
  tägliche Job laufen nur auf einem Gerät; der Workflow-Schritt ins öffentliche Repository ist
  nicht gelaufen.

## 24f `@wecker` und `@timer`

- Gebaut: `AlarmCommand` (`ACTION_SET_ALARM`) und `TimerCommand` (`ACTION_SET_TIMER`), beide mit
  `EXTRA_SKIP_UI = false`, `FLAG_ACTIVITY_NEW_TASK`, `protectsArgument`, Entfernen erst nach
  erfolgreichem Start; `AlarmParser` (über `EventParser.parse(…, alarm = true)`) und `TimerParser`
  in agent-core; Berechtigung `SET_ALARM` im Manifest. Entscheidung zum Tag: nicht übergeben, der
  Chip zeigt „(Tag ignoriert)“, nach dem Start ein Toast; kein `EXTRA_DAYS` (das wäre ein
  wiederkehrender Wecker). Keine Änderung an `InputLogic`, `RichInputConnection`, `Suggest`,
  `PointerTracker`.
- Geprüft (JVM): `:agent-core:test` grün (139 Tests in 21 Klassen), darin `AlarmParserTest` (4:
  Beispiele, morgendliche Lesart, nackte Zahl, `abends`, en/es, `EventParser` unverändert für
  `@termin`, Tag passt oder wird ignoriert, ungültige Eingaben) und `TimerParserTest` (6: Einheiten
  de/en/es, zusammengeschriebene Formen, Hälften, mehrere Teile, nackte Zahlen, `h:mm:ss`, 24-h-
  Grenze, ungültige Eingaben, gescheiterte Teile hinterlassen nichts, Format).
- Geprüft (Robolectric): `ClockCommandsTest` (9: eingebaut, Beschreibung mit Präfix, Schutz;
  Wecker- und Timer-Intent mit genau den Extras über austauschbaren `launcher`, nichts vor dem
  Tipp, Text erst nach erfolgreichem Start entfernt; Fehlstart: Toast „Keine Uhr-App gefunden“,
  Text bleibt; Hinweis-Chip `MUTED` ohne Start und ohne Ersetzen; Tag ignoriert; Passwortfeld ohne
  Befehl). `tools/dev.py agent-tests`: 459 Tests in 63 Klassen, 1 Fehler in
  `OpenAiProviderTest.serviceRetryAfterZeroDoesNotReplayThePost` (Loopback, `NETWORK` statt
  `SERVICE`, während vier Builds parallel liefen); die Klasse allein danach grün (8/8).
  `tools/dev.py lint` erfolgreich (170 Warnungen, 0 neue Fehler), kein Befund in den neuen oder geänderten Dateien.
- Nicht geprüft: kein Gerät und keine echte Uhr-App (ob die Uhr-App Bezeichnung und Länge
  übernimmt, ob sie den Wecker trotz `EXTRA_SKIP_UI = false` sofort stellt, Verhalten am Xiaomi).
## Befehlsvorlagen

- Gebaut: `Command.templates`, `KeyboardCommands.Template`, `Chip.Kind.TEMPLATE` (umrandet,
  „Vorlage: …“ für TalkBack); bei leerem Argument erst die eigenen Chips, dann die Vorlagen; ein
  Tipp ersetzt nur den getippten Befehl durch „@name Vorlage“. Gruppen in `SymbolTable`
  (`SpecialCharacters` 8, `EmojiNames` 10, einige Zeichen und drei Emojis neu), `@conv` rechnet
  ein Paar ohne Zahl als 1 Einheit und nimmt eine Zahl dahinter als Wert. Keine Änderung an
  `InputLogic`, `RichInputConnection`, `Suggest`, `PointerTracker`.
- Geprüft (JVM): `:agent-core:test` grün, neu `SymbolTableTest.groups…`/`everyGroup…` (Gruppen
  vollständig, nur Zeichen der Tabelle, eindeutige Namen, Namenssuche unverändert) und
  `UnitConversionTest.aPairWithoutANumber…` (alle acht Paare, Zahl dahinter, Dezimalzeichen beim
  Tippen, alte Reihenfolge, Unsinn, unter dem absoluten Nullpunkt).
- Geprüft (Robolectric): `CommandTemplatesTest` (11: Vorlagen je Befehl, Tipp ersetzt genau den
  Befehlstext und führt nichts aus, Ergebnis-Chips danach für `@zeichen`, `@emoji`, `@conv`,
  `@datum` und `@termin` in de/en/es, `@translate spanisch "` zeigt den Hinweis, mit
  geschlossenem Text den Senden-Chip, `@math` mit „Rechner“ zuerst, Namens-Chip führt zu den
  Vorlagen, anderes Präfix, keine Vorlagen bei Argument oder in Passwortfeldern, Darstellung).
  Angepasst, weil leere Argumente jetzt Vorlagen zeigen (eigene Chips weiter genau geprüft):
  `MoreCommandsTest`, `DatePlaceCommandsTest`, `KeyboardCommandsTest`, `TranslateCommandTest`.
  `tools/dev.py agent-tests` grün (461 Tests in 63 Klassen, 0 Fehler), `tools/dev.py lint` ohne Fehler und ohne Befunde in den geänderten Dateien (170 Warnungen wie bisher).
- Nicht geprüft: kein Gerät (Aussehen der umrandeten Chips in beiden Stilen, TalkBack, ob die
  Leiste nach dem Tipp in echten Apps sofort die neuen Chips zeigt).
## Etappe23f2 — Design-Editor und „Meine Designs“

- Gebaut: `MyDesigns`, `DesignLook`, `AgentDesignEditor` mit Live-Vorschau, Abschnitt „Meine
  Designs“ mit Kachel „+“, eigene HeliBoard-Farbsätze unter „Farben“, eigenes Hintergrundbild.
  Upstream nur `KeyboardView.java` (ein Aufruf), dazu `FlatStyle.typeface` (Fork-Datei).
- Geprüft (Robolectric): `MyDesignsTest` (12: Speichern schreibt nur Liste und Farbsatz, Auswahl
  genau `selectionValues()` und HeliBoard liest die Farben, Ändern eines gewählten Designs
  entfernt Rundung und Schrift, Speichern eines nicht gewählten Designs ändert die Tastatur
  nicht, Löschen gewählt/nicht gewählt mit genauer Schlüsselliste, Bild ersetzt den Hintergrund
  nur während der Auswahl und das eigene Bild kommt zurück, eingebaute Kachel nimmt Rundung,
  Schrift und Bild zurück, neues Design vom aktuellen Look, ungültiges JSON, Eckenrundung an
  echten Flat- und Rounded-Drawables mit Pillen, Schrift für alle Stile) und `DesignEditorTest`
  (5: „+“ und gespeicherte Kacheln, Antippen wählt, langes Drücken und Stift öffnen den Editor,
  Editor legt ein Design an und schreibt vor dem Speichern nichts, Löschen mit Rückfrage,
  Vorschau-Pixel folgen Hintergrund- und Akzentfarbe, Höhe folgt der Tastenhöhe).
  `DesignTilesTest` weiter grün. Bilder: `app/build/reports/design-editor/editor.png` und
  `my-designs.png` (nicht versioniert, Roboto statt Systemschrift, P29).
  `tools/dev.py agent-tests` grün (467 Tests in 64 Klassen, 0 Fehler), `tools/dev.py lint` ohne
  Fehler (neue Warnung nur `PluralsCandidate` bei `agent_design_limit`).
- Nicht geprüft: kein Gerätetest. Ob die echte Tastatur Rundung, Schrift und Bild so zeigt wie
  die Vorschau, ist nur über den Unit-Test der Drawables belegt, nicht gerendert. Die
  System-Dateiauswahl und der Farbwähler-Dialog wurden im Test nicht bedient.
## Leertasten-Gesten (frei belegbar)

- Gebaut: je eine Aktion für Wischen nach links, rechts, oben, unten, Halten und Doppeltippen
  (`SpaceGestures`), Seite „Leertaste“ (Erweitert und Tastaturprofile → Gesten), Gestenprofil
  mit `INHERIT`. Ohne eigene Wahl folgen die Gesten den alten Einstellungen; nichts wird
  umgeschrieben. `PointerTracker` merkt die Startrichtung eines Wischs; Doppeltippen ersetzt bei
  belegter Aktion „Punkt plus Leerzeichen“.
- Geprüft (Robolectric): `SpaceGesturesTest` (7: Vorgaben wie vorher, Abbildung der
  HeliBoard-Einstellungen und des Rad-Opt-ins, eigener Wert gewinnt, „Standard“, ungültige
  Werte, Auswahllisten, Profile alt/neu und Version 1 ohne Rad-Einwilligung),
  `AgentSpaceGestureTest` (echter PointerTracker, 4 neue: jede Richtung erreicht ihre Geste,
  Rückwärtswischen bleibt bei der Startrichtung, Einmal-Aktion genau einmal pro Wisch und danach
  wieder Leerzeichen, ohne Wischaktion kein Swiper; die 7 bisherigen Fälle laufen weiter),
  `InputLogicTest.generatedSpace*` (7: „Punkt plus Leerzeichen“ ohne Aktion unverändert,
  Doppeltippen mit Aktion statt Punkt, nicht nach Ablauf der Zeit, nach Cursorwechsel oder nach
  einem Leerzeichen ohne Tastendruck; jede Aktion über ihren vorhandenen Tastencode bzw.
  `toggleLayout` für Wischen und Halten; Befehlsliste nur bei eingeschalteten Befehlen und nicht
  im Passwortfeld; Halten folgt dem eigenen Wert; Rad per Wischen blockiert weitere Schritte),
  `KeyboardProfileStoreTest` unverändert grün. `tools/dev.py agent-tests` grün (468 Tests in
  63 Klassen, 0 Fehler). `tools/dev.py upstream-tests`: 683 Tests, genau
  die fünf geerbten Fehler plus `XLinkTest.layoutsLinksInternal` und `XLinkTest.otherLinks` (HTTP
  403 vom Netzwerkfilter der Cloud-Umgebung). `tools/dev.py lint` ohne Fehler; neue Warnungen:
  `UnusedResources` für die nicht mehr genutzten Upstream-Texte der alten Leertasten-Zeilen
  (bewusst nicht gelöscht) und `UseKtx` wie im übrigen Agent-Code.
- Nicht geprüft: kein Gerät und kein Emulator. Offen sind das Gefühl der Schwelle (erste
  Wischstufe 10 dp, wie bisher), Overlays, die während eines Wischs aufgehen, TalkBack-Doppeltipps
  auf der Leertaste, die Tastaturauswahl und die Einstellungsseite selbst (nur kompiliert, kein
  UI-Test).

## Prüfer zur Runde nach df80dbb (Vorlagen, Wecker/Timer, Design-Editor, Leertasten-Gesten)

- Ein Prüfer hat die Änderungen df80dbb..4dd84dd gelesen, mit Schwerpunkt PointerTracker und
  Leertasten-Gesten. Kein hoher Befund.
- Behoben: (mittel) ein eigenes Hintergrundbild, das der Owner setzt, während ein Design mit Bild
  gewählt ist, wurde beim nächsten Designwechsel überschrieben oder gelöscht; jetzt merkt sich
  `MyDesigns` den Hash des eingesetzten Bildes und fasst ein geändertes Bild nicht an (neuer Test
  `MyDesignsTest.anOwnImageSetWhileADesignIsUsedIsNeverOverwrittenOrDeleted`). (niedrig) Ein Wisch
  oder Halten auf der Leertaste setzt den Doppeltipp-Zähler zurück. (niedrig) „Speichern und
  verwenden“ wählt ein schon gewähltes Design nicht ein zweites Mal (doppelte Bildkopie).
- In der Anleitung ergänzt: Was ein Design nach dem Verlassen an Einstellungen zurücklässt, und
  dass eine Zahl direkt nach einer Timer-Dauer mitzählt.
- Offen gelassen: Dateikopien beim Wählen eines Designs laufen auf dem Main-Thread (Ruckeln bei
  großen Bildern möglich, kein Absturz); Ansichtswechsel mitten im Wisch nur ohne Gerät geprüft.

## Eingebaute Emoji-Wörterbücher

- Gebaut: `emoji_de/en/es.dict` in `assets/dicts`; `DictionaryInfoUtils` entpackt sie bei Bedarf,
  `DictionaryFactory` lädt sie nur bei eingeschalteter Emoji-Einstellung.
- Geprüft (Robolectric): `BundledEmojiDictTest` (3: alle drei Dateien da; Deutsch und US-Englisch
  bekommen die passende Datei, Japanisch keine, andere Typen werden so nicht entpackt; ohne
  Emoji-Einstellung kein Emoji-Wörterbuch, mit ihr `emoji_de.dict`).
- Nicht geprüft: echte Emoji-Vorschläge mit der nativen Wörterbuch-Bibliothek (gibt es in
  Robolectric nicht) und der Dialog am Gerät.
- Prüfer: ein hoher Befund behoben. Das entpackte `emoji.dict` wurde bei jedem Aufruf neu
  geschrieben, auch auf dem Main-Thread und während ein geladenes Wörterbuch es per mmap hielt.
  Jetzt wird es wiederverwendet und nur atomar geschrieben (P52, Tests
  `anExtractedEmojiDictionaryIsReusedNotRewritten`). Ebenfalls behoben (niedrig): Emoji-Dateien
  erzeugten zusätzliche Sprachen in der Wörterbuchliste (`bundledEmojiDictionariesAddNoLanguages`).
  Anleitung korrigiert: Die Emoji-Schalter sind standardmäßig an. `BundledEmojiDictTest` 5/5 grün.
- Nachtrag: Mit dem mitgelieferten Emoji-Wörterbuch las `LatinIME.onCreate` (Inline-Emoji-Suche)
  in Robolectric einen Wörterbuch-Kopf über die native Bibliothek, die es dort nicht gibt;
  `InputLogicTest` brach komplett ab (`UnsatisfiedLinkError`). Behoben im Test:
  `ShadowBinaryDictionaryUtils.getHeaderWithOffsetAndLength` meldet „Format nicht lesbar“, und
  `InputLogicTest` nutzt diesen Shadow. Danach 146 Tests, nur der geerbte Fehler
  `insertLetterIntoWordHangulFails`. In der App gibt es die native Bibliothek; geändert hat sich
  dort nichts. Weil auch `InputTest` (und jede Klasse, die `LatinIME` startet) so abbrach, gilt
  der Shadow seit Build 11 für alle Robolectric-Tests (`app/src/test/resources/robolectric.properties`,
  `shadows=`); `SuggestTest` nutzte ihn schon vorher.

## 23g Screenshot zuerst

- Gebaut: Ein neuer Screenshot meldet sich über den Observer entprellt (500 ms) auf dem
  Main-Thread; die Pille erscheint ohne erneutes Tippen ins Feld, aber nur zwischen den Wörtern
  (keine Komposition). Zwischen den Wörtern ersetzt sie Vorhersagen bzw. neutrale Leiste
  (`LatinIME.setSuggestedWords` → `tryShowScreenshotChip`, nach den Befehlschips); beim Tippen
  eines Worts zeigt die Leiste dessen Vorschläge. Ablauf nach drei Minuten bringt die normale
  Leiste zurück. Mit eingeschaltetem Zwischenablageverlauf landet jeder neue Screenshot einmal
  als Bild im Verlauf der Tastatur (`ClipboardDao.addClipUri`, eigene Kopie in
  `files/clipboard/`), nie in der System-Zwischenablage, nicht bei gesperrtem Gerät oder im
  Inkognito-Modus; Ausschalten der Pille löscht diese Einträge außer angehefteten. `InputLogic`
  ist unverändert; geändert sind `LatinIME.java` (eine Methode, ein Aufruf),
  `ClipboardHistoryManager.kt`, `ScreenshotChip.kt`, `AgentScreenshotScreen.kt`, Texte.
  Nachträgliche Regel des Owners (2026-11-13): beim Tippen eines Worts normale Vorschläge, die
  Pille nur an Wortgrenzen; so umgesetzt.
- Geprüft (Robolectric): `InputLogicTest.screenshotChip*` (4: Pille im leeren Feld, weg beim
  Komponieren, wieder nach Leerzeichen, Punkt und neuer Zeile, weg beim nächsten Buchstaben und
  wieder nach dem nächsten Leerzeichen, nichts eingefügt; `InputLogic.mSuggestedWords` bleibt
  die gelieferte Liste, Schließen bringt sofort die Wortvorschläge zurück und der Screenshot
  kommt nicht wieder; getippter `@math`-Befehl zeigt seine Chips statt der Pille; neuer
  Screenshot über `mediaChanged` erscheint nach dem Entprellen einmal und sofort, beim
  Komponieren erst an der nächsten Wortgrenze, nach Ablauf verschwindet die Pille von selbst).
  Die verzögerte Leistenaktualisierung läuft in `InputLogicTest` nicht; der Test liefert sie
  selbst nach (getipptes Wort beim Komponieren, sonst neutrale Leiste). `ScreenshotChipTest`
  (2 neu: Entprellen und Ablaufmeldung; Verlauf nur mit eingeschaltetem Verlauf, nicht im
  Inkognito-Modus, nicht bei gesperrtem Gerät, Kopie im Verlaufsordner, System-Zwischenablage
  unverändert, jeder Screenshot einmal, Größen-/Dateiregel des Verlaufs, Kopie verschwindet mit
  dem Eintrag, Ausschalten entfernt Einträge und Kopien außer angehefteten; 4 bisherige Fälle
  unverändert grün). `InputLogicTest` gesamt: 142 Tests, nur der geerbte
  `insertLetterIntoWordHangulFails` schlägt fehl. `FlatClipboardTest` grün.
  `tools/dev.py agent-tests` (jetzt mit `InputLogicTest.screenshotChip*`) grün: 513 Tests in 67
  Klassen, 0 Fehler. `tools/dev.py lint` ohne Fehler (180 Warnungen, neue nur `UseKtx` in
  `ScreenshotChip.kt` wie im übrigen Agent-Code). `upstream-tests` nicht gelaufen.
- Nicht geprüft: kein Gerät und kein Emulator. Offen: ob der Medienspeicher auf echten Geräten
  so meldet, dass 500 ms Entprellen reichen (ausstehende Dateien, `IS_PENDING`), wie die Pille
  bei offener Symbolleiste wirkt, wie lange das Kopieren großer Screenshots in den Verlauf den
  Main-Thread braucht (wie im Upstream bei Bild-Clips), und das Zusammenspiel mit der
  Verlaufsansicht, wenn sie beim Screenshot offen ist. Kein Prüfer-Review (macht der Lead).
- Prüfer zu 23g (2026-11-13), alle Befunde behoben:
  M1 Abfrage des Medienspeichers lief bei `stale` synchron auf dem Main-Thread, dazu `listFiles`
  bei jedem `current`: jetzt auf `ScreenshotChip.background`, der Main-Thread liest nur das
  gemerkte Ergebnis, ein neues meldet `onChange` (Entprellen und Wortgrenze bleiben); Aufräumen
  nur, solange Kopien liegen können. M2 Verlaufskopie (Größe, Kopie, SHA-256, `getAll`) lief
  auf dem Main-Thread über `addClipUri`/`FileUtils` mit Latch auf `ExecutorUtils.KEYBOARD`:
  jetzt Kopie und Prüfsumme auf dem eigenen Hintergrund-Thread, Eintrag auf dem Main-Thread
  (`insertNewEntry`). M3 Sperre und Inkognito galten nur beim Aufruf, ein bei Sperre gemachter
  Screenshot kam später hinein: jetzt Entscheidung beim ersten Sehen, ausgeschlossene IDs
  bleiben draußen; bei ausgeblendeter Tastatur zählt das letzte Feld nur, wenn es bekannt und
  nicht inkognito ist (sonst ausgeschlossen); eine Änderung bei unerlaubtem Zustand sperrt auch
  ältere Aufnahmen, deren Abfrage scheiterte; der Screenshot beim Start der Tastatur (ohne
  Medienänderung) kommt nicht hinein. N1 Ablauf plant neu, solange die Wanduhr den Screenshot
  noch frisch nennt; danach holt der normale Weg (`postResumeSuggestions`) die Vorhersagen zurück
  (das tat er schon, jetzt im Test belegt). N2 `tryShowScreenshotChip` blendet bei
  `mAutoHideToolbar` die Symbolleiste aus wie der Zwischenablage-Chip (`setExternalSuggestionView`
  tat das bereits; jetzt ausdrücklich und im Test). N3 App-Vorschläge und Inline-Autofill bleiben
  vor der Pille. N4 „Zwischen den Wörtern“ heißt jetzt: keine Komposition und vor der
  Schreibmarke nichts, Leerraum oder Worttrenner. N5 Verlaufseinträge werden über ID und Zeit
  verfolgt, eine eigene Kopie desselben Bilds bleibt beim Ausschalten; ein Kopierfehler wird
  einmal wiederholt. N6 Pillen-View nur mit denselben `Colors` wiederverwendet.
  Geändert: `ScreenshotChip.kt`, `ClipboardHistoryManager.kt`, `LatinIME.java`
  (`showInlineAutofill`, `isShowingInlineAutofill`, Toolbar in `tryShowScreenshotChip`).
  Geprüft (Robolectric): `ScreenshotChipTest` 10 Tests grün (4 neu: Abfrage im Hintergrund mit
  eigenem Executor, Verlaufskopie im Hintergrund und Eintrag auf dem Main-Thread, Sperre/
  Inkognito/unbekanntes Feld/gescheiterte Abfrage/Start ohne Änderung beim ersten Sehen, eigene
  Kopie bleibt und Wiederholung nach Fehler; der bisherige Verlaufstest sieht den Screenshot jetzt
  über eine Medienänderung, und der Fall „Verlauf nimmt keine Dateien“ meldet den gestarteten
  Versuch und prüft, dass kein Eintrag entsteht; der Ablauftest prüft zusätzlich die Neuplanung).
  `InputLogicTest.screenshotChip*` 7 (3 neu: ohne Komposition nur nach Leerraum/Trenner, nicht
  direkt hinter einem Wort; App-Vorschläge und Autofill bleiben; Toolbar bei
  `mAutoHideToolbar` und neue View nach neuem `Colors`; Ablauf stößt `MSG_RESUME_SUGGESTIONS`
  an). Infrastruktur: Auf dem Stand mit eingebauten Emoji-Wörterbüchern bricht `InputLogicTest`
  schon im Konstruktor mit `UnsatisfiedLinkError` (`BinaryDictionary.openNative`, Kopfzeile
  des entpackten `emoji.dict`) ab, auch ohne diese Änderung (geprüft auf `f7aaca0`). Mit einem
  nur lokal eingefügten, nicht committeten `catch (UnsatisfiedLinkError)` in
  `DictionaryInfoUtils.getDictionaryFileHeaderOrNull` lief `InputLogicTest` ganz: 145 Tests, nur
  der geerbte `insertLetterIntoWordHangulFails` schlägt fehl. `FlatClipboardTest` 8 grün.
  `tools/dev.py agent-tests` (ohne den lokalen Eingriff): 539 Tests in 70 Klassen, 52 Fehler,
  alle der genannte `UnsatisfiedLinkError` in `InputLogicTest`; die übrigen 69 Klassen grün.
  Nicht geprüft: kein Gerät; ob echte Medienspeicher-Abfragen und große Kopien auf dem
  Hintergrund-Thread schnell genug sind, wie Inline-Autofill eines echten Passwortmanagers mit
  der Pille zusammenspielt.
## Etappe 26 — RGB-Beleuchtung (26a–26c)

- Gebaut: Rechnen im Kern (`RgbLighting.kt`: Muster, Wellenformen, Paletten, Tipp-Effekte,
  Akku-Regeln, Bildratenbegrenzung), Zeichnen über `RgbKeyPainter` in `KeyboardView`/
  `MainKeyboardView` (26a Tastenhintergrund, Tastaturhintergrund, Beschriftung, Bereiche),
  Tipp-Effekte über `MainKeyboardView.onKeyPressed` (26b), Wortvorschläge und Leistenknöpfe
  über `RgbStrip` (26c), Seite „RGB-Beleuchtung“ mit bewegter Vorschau, Designprofil. Die drei
  Teilpakete sind in einem Commit, weil sie dieselbe Engine, denselben Frame-Ablauf und dieselbe
  Einstellungsseite teilen; jedes hat eigene Tests (unten).
- Geprüft (JVM): `RgbLightingTest` (33): jede Wellenform (Werte, Symmetrie, Stufenzahl,
  Halten/Pause), jedes Muster (waagerecht, senkrecht, diagonal, rund, Atmen, statisch),
  Phase nach Dauer und ohne Sprung nach langer Pause, Richtung umkehren, Wellenbreite,
  Regenbogen und eigene Palette (Interpolation, zyklisch/hin und zurück), Sättigung/Helligkeit,
  Deckkraft, Blitz nur an der getippten Taste, „Nur beim Tippen“ mit Ausblenden, Ring wandert
  rund nach außen, Tempo-Schub, höchstens acht Tipps, HSV, Mischung, Lesbarkeit 3:1, gedrückte
  Tasten, Einstellungen (Vorgabe aus, Rundweg, feldweise Begrenzung kaputter Werte),
  `RgbRun.mode` (aus, verborgen, Energiesparmodus, Animationen aus, reaktiv, statisch mit Effekt)
  und `RgbFramePacer` (30/60 Bilder/s auf 30-, 60-, 90- und 120-Hz-Takt). Grobe Kostenmessung
  (kein Benchmark): die aufwendigste Einstellung (Kreis, Ring mit acht Tipps) braucht für 474
  Lichtwerte eines Bildes auf der Testmaschine etwa 0,24 ms; auf einem Telefon unbekannt.
- Geprüft (Robolectric, native Grafik, kein Gerätetest, P29): `RgbLightingRenderTest` (10) mit
  der echten `MainKeyboardView` im flachen Stil: ausgeschaltet, ohne Ebene oder ohne Bereich kein
  Painter und pixelgleiches Bild; Tastenfarben genau aus der Engine; nur gewählte Bereiche;
  Beschriftung in der Lichtfarbe mit mindestens 3:1; Tastaturhintergrund zwischen den Tasten;
  „Nur beim Tippen“ mit Blitz nur an der gedrückten Taste, Ausblenden verwirft die Effekte;
  Animationen aus = stehendes Bild ohne Tipp-Effekte; ohne Fenster keine Bilder; Leiste färbt
  Wörter (auch neue Vorschläge ohne Bilder) und Knöpfe und stellt sie zurück; Designprofil
  Rundweg, Begrenzung beim Import, altes Profil lässt die Beleuchtung unverändert, Zahl statt Text
  wird abgelehnt, Zurücksetzen schaltet aus. `RgbSettingsScreenTest` (4): Eintrag auf der
  Design-Seite, jede Option sofort gespeichert und genau so gelesen, Vorschau bewegt sich, Tipp
  auf die Vorschau lässt die Taste aufleuchten. Bilder unter `app/build/reports/rgb-lighting/`.
- Weiter grün: `tools/dev.py core-tests` (175), `tools/dev.py agent-tests` (521 Tests in 69
  Klassen, 0 Fehler; danach geänderte Klassen erneut: `Rgb*`, `DesignEditorTest`,
  `DesignTilesTest`, `FlatStyleRenderTest`, `KeyboardProfileStoreTest` grün), `InputTest` (6) und
  `InputLogicTest` (138, nur der geerbte Fehler `insertLetterIntoWordHangulFails`). Der volle
  Lauf `upstream-tests` wurde nicht ausgeführt. `tools/dev.py lint` ohne Fehler; neue Warnungen
  nur `UseKtx` und `PluralsCandidate` wie im übrigen Agent-Code.
- Akku und Kosten (nur begründet, nicht gemessen): Bilder gibt es nur im Modus `RUNNING`
  (Tastatur angehängt, sichtbar, Fenster sichtbar, Muster bewegt sich oder ein Effekt
  verblasst), begrenzt auf 30 bzw. 60 je Sekunde. Je Bild wird die Tastatur-View einmal ganz
  neu gezeichnet (mit Hardware-Beschleunigung zeichnet sie ohnehin bei jedem Tastendruck alle
  Tasten), dazu ein Farbfilter-Objekt je Taste und ein 24 × ≤16 Pixel großes Raster. Aus: kein
  Painter, keine Systemabfrage, kein Frame-Callback.
- Nicht geprüft: kein Gerät und kein Emulator. Offen: Flüssigkeit und Akkuverbrauch auf dem
  Telefon, Aussehen im Holo-Stil (Bild-Tasten werden einfarbig), Wechsel des Energiesparmodus
  während die Tastatur offen und das Licht stehend ist (greift erst beim nächsten Öffnen),
  TalkBack auf der neuen Seite, Querformat.
## 24g Sprachbefehle

- Gebaut: `LanguageNames`/`LanguageMatcher` (agent-core: Normalisierung, Aliasse aus
  `java.util.Locale` plus kleine Tabellen, Damerau-Levenshtein mit 0/1/2 erlaubten Fehlern,
  Präfix ab 2 Zeichen), `CommandSyntax.parse(…, fuzzyNames, claim)` (Tippfehler von Befehlsnamen
  nur zum Vervollständigen, `claim` zuletzt), `Command.claims`/`Command.load`,
  `Host.switchSubtype` (→ `LatinIME.switchToSubtype`), `LanguageCommand` (`@lang`). Keine
  Änderung an `InputLogic`, `RichInputConnection`, `Suggest`, `PointerTracker` oder einer
  bisher unveränderten Upstream-Datei.
- Geprüft (JVM): `tools/dev.py core-tests` grün (155 Tests in 22 Klassen), neu `LanguageNamesTest`
  (9: alle Beispiele des Owners, Präfixe, 18 Vornamen und Befehls-Tippfehler ohne Treffer,
  allgemeine Wörter, Abstandsregeln, Normalisierung, erzeugte Aliasse, Aliasse nah an
  Befehlsnamen nur exakt, Rangfolge) und `CommandSyntaxTest` (4 neue Fälle: `@mtah`/`@tranlate`
  nur als Namensvorschlag, nie mit Argument; `claim` für alle Beispiele inkl. `@español`,
  `@inglés`, `@Österreich`; `a@spain`, `@lewin`, `@max` nichts; Befehlsnamen und ihre Tippfehler
  gewinnen gegen jeden `claim`; beanspruchte Wörter sind Befehlswörter). Alte Fälle unverändert
  (`@mathe` ohne Option weiter `null`).
- Geprüft (Robolectric): `LanguageCommandTest` (9: eingebaut mit Beschreibung der Kürzel; Chips
  für alle Beispiele, nichts vor dem Tipp, `@sp ` mit Leerzeichen ja, `@sp hola` nein; Tipp =
  erst Ersetzen, dann Umschalten, bei abgelehntem Ersetzen kein Umschalten; keine Überdeckung von
  `@math`, `@url`, `@ki`, `@u`, `@e`; `@`-Liste mit einem Eintrag `lang`; `@mtah` vervollständigt
  nur; `@lang` listet und filtert; zwei russische Layouts = zwei Chips mit Layout; eine Sprache →
  grauer Chip, öffnet die Spracheinstellungen; Passwortfeld, Inkognito, abgeschalteter Befehl,
  kein Lernen). Der Wechsel ist dort über einen Test-Host beobachtet (echtes
  `switchToSubtype` braucht ein laufendes Eingabefeld, P54); den echten Host prüft
  `InputLogicTest.typedCommandLanguageChipRemovesTheCommandThenSwitches` (`hola @spnaish` →
  Chip über `createChipsView`, Tipp → Text „hola “, aktueller Subtyp danach Spanisch, vorher
  Deutsch). `tools/dev.py agent-tests` grün (517 Tests in 68 Klassen, 0 Fehler).
  `tools/dev.py lint` erfolgreich (179 Warnungen, 0 neue Fehler), kein Befund in den neuen oder
  geänderten Dateien.
- Nicht geprüft: kein Gerät (ob das Umschalten in echten Apps ohne Flackern sofort greift, Chip-
  Darstellung mit 🌐, Android-ICU-Namen statt JDK-CLDR-Namen der Sprachen und Länder).
- Prüfer zu 24g (sieben Befunde, alle behoben, Befund 5 nur dokumentiert):
  1 (mittel) Sprachwort oder vertippter Name im Argument eines echten Befehls übernahm: behoben.
  `CommandSyntax.parse` merkt sich schwache Treffer (`claim`, `CommandNames.fuzzy`) und gibt
  einem früheren Befehl mit exaktem Namen auf derselben Zeile den Vorrang (P56); ein
  beanspruchtes Wort mit Argument ist kein Befehl mehr. Tests: die vier Beispiele des Prüfers
  (`@ki schreib an @isa`, `@termin Treffen mit @gerd`, `@translate "…" @es`, `@ki frag @matt`)
  mit einem `claim`, der jedes Wort nimmt, plus echtem Matcher; `guardsTextBefore` schützt das
  Argument von `@termin`/`@translate` weiter. 2 (mittel/niedrig) Fehltreffer bei Erwähnungen:
  gemildert wie beschlossen. Zwei Zeichen nur exakt (Codes, Kürzel), Präfix ab 3, Tippfehler
  ab 4 Zeichen auf beiden Seiten mit gleichem Anfangsbuchstaben und nur für Sprachnamen und
  Kürzel (`AliasKind`), Länder exakt oder Präfix, Codes nur exakt, Ländercodes keine Aliasse
  mehr; nach dem Leerzeichen nur exakte Treffer; ein beanspruchtes Wort mit Argument schaltet
  nichts mehr ab. Zusätzlich (über den Beschluss hinaus): Die erlaubten Fehler richten sich nach
  dem kürzeren Wort, und bis 4 Zeichen zählt nur ein Vertauschen zweier Nachbarn; sonst blieben
  `@gerda`→german, `@lana`/`@lange`→lang, `@matt`→math, `@clio`→clip. Deutsche Umschrift
  (`@oesterreich`) ist jetzt ein eigener Alias, weil Länder keine Tippfehler mehr bekommen. Kein
  Treffer mehr: `@isa @gerd @gero @gerda @inge @ines @espen @den @uri @urs @lana @lange @matt
  @clio` und `@us @ca @co @pe @pa @ar @ch @au @me @al @an @re @ge @ne @un @ve` (`@co` beginnt
  weiter `@contact`/`@conv`, wie vor 24g). Weiter Treffer (Kompromiss, in P56 und der Anleitung
  genannt): die Codes `@de @es @en` und Kürzel `@sp @uk` am Anfang jeder Erwähnung, die mit
  ihnen beginnt; drei Buchstaben als Präfix während des Tippens (`@ger…`, `@ing…`, `@ale…`,
  `@ang…`, `@col…`, `@per…`, `@ted…`, `@ver…`, `@bri…`, `@cas…`, `@ame…`); ganze Namen
  `@alle` (Präfix von „allemand“), `@amelia` (Tippfehler von „america“), Zwischenstände wie
  `@alexan` (Tippfehler von „aleman“) und `@peru` (Land, auch nach dem Leerzeichen). Alle
  Owner-Beispiele (`@sp @spain @spanisch @spnaish @espanol @español @ger @deutsch @deustch
  @germany @eng @english @englisch @inglés @usa`, `@mtah`, `@tranlate`) treffen weiter (Tests in
  `LanguageNamesTest`, `CommandSyntaxTest`, `LanguageCommandTest`). 3 (niedrig/mittel) Matcher bei
  jedem `onStartInputView` neu: behoben, zwischengespeichert nach Sprach-Tags der aktiven Subtypen
  und Befehlsnamen (Test: zweimal laden = dieselbe Instanz, andere Sprachen oder Befehle = neu).
  4 (niedrig) Chip für die aktive Sprache: behoben, `Host.currentSubtype`; nur sie getroffen →
  grauer Chip „Schon aktiv: Deutsch (DE)“ ohne Wirkung (Test-Host und echter Host in
  `InputLogicTest`). 5 (niedrig) nicht-lateinische Schriften: nicht im Code geändert, in
  ARCHITECTURE (24g) und der Anleitung dokumentiert. 6 (niedrig) Subtyp beim Tipp nicht mehr
  aktiv: behoben, Toast „Diese Sprache ist nicht mehr aktiv“, Text bleibt (Test). 7 (niedrig)
  Aufräumen im `InputLogicTest`: behoben, `LanguageCommand.defaultSubtypes` (mit `runCatching`)
  wird genau wiederhergestellt, auch in `LanguageCommandTest`.
  Geprüft (JVM): `tools/dev.py core-tests` grün (192 Tests in 23 Klassen). Infrastruktur: Auf
  diesem Stand mit eingebauten Emoji-Wörterbüchern bricht jeder `InputLogicTest` schon im
  Konstruktor mit `UnsatisfiedLinkError` ab (wie bei der Screenshot-Prüfung festgehalten; ohne
  Eingriff hier `typedCommand*` 9 von 9 so gescheitert). Mit dem nur lokal eingefügten, nicht
  committeten `catch (UnsatisfiedLinkError)` in `DictionaryInfoUtils.getDictionaryFileHeaderOrNull`:
  ganzer `InputLogicTest` 143 Tests, nur der geerbte `insertLetterIntoWordHangulFails` rot;
  `tools/dev.py agent-tests` 547 Tests in 71 Klassen, 0 Fehler (`LanguageCommandTest` 14).
  `tools/dev.py lint` erfolgreich (186 Warnungen, 0 Fehler außerhalb der Baseline), kein Befund
  in den geänderten Dateien. Nicht geprüft: kein Gerät.
- Prüfer zu 26 (zehn Befunde und ein kosmetischer, alle behoben):
  1 (mittel) Untere Reihen von Emoji- und Zwischenablage-Ansicht übernahmen die Steuerung:
  behoben, nur `R.id.keyboard_view` bekommt einen Painter; Tipps, Sichtbarkeit und Ausblenden
  anderer Views werden ignoriert (Test `onlyTheMainKeyboardViewIsLit`).
  2 (mittel) Beim ersten Öffnen blieb das Licht wegen Breite 0 stehen: behoben mit
  `onSizeChanged` in `MainKeyboardView` (Test `theLightStartsAfterTheFirstLayout…`; ohne den
  Hook schlägt er fehl, ausprobiert).
  3 (mittel) Symbole wurden gegen die falsche Grundfarbe geprüft, der Umschalt-Akzent ging
  verloren: behoben, `setKeyIconColor` gibt den gesetzten `ColorType` zurück (Test
  `theShiftAccentIsTheBaseOfTheIconColour`).
  4 (niedrig) Leiste blieb gefärbt, wenn nur die Leistenbereiche abgewählt wurden: behoben
  (`restoreStrip`, Test `stripColoursComeBackWhenOnlyTheStripAreasAreDeselected`).
  5 (niedrig) Farbfilter auf Leistenknöpfen überdeckte Zustände: behoben mit abgeleiteter
  `ColorStateList`; nur „aktiviert“ leuchtet, ausgeschaltet und eigene Druckfarben bleiben,
  Alpha je Zustand bleibt (Test `toolbarButtonsKeepTheirStates`). Der runde Knopf im flachen
  Stil hat einen eigenen Filter auf der Drawable und bleibt jetzt unbeleuchtet.
  6 (niedrig) Kontrast ohne Alpha, Hinweis-Symbole und „…“ ohne `labelColor`: behoben, Kontrast
  mit der sichtbaren Mischfarbe, Sprachkürzel mit seinem Alpha, Hinweis-Symbol und „…“ über
  `labelColor` (Tests `contrastCountsTheAlphaOfTheLabel`,
  `semiTransparentLabelsAreReadableAsSeen…`). Hinweis-Symbole und das „…“ sind nur durch den
  Code-Pfad abgedeckt, nicht durch ein Pixelbild. Nicht behoben: Mit Hintergrundbild wird weiter
  gegen `MAIN_BACKGROUND` gerechnet; das steht jetzt ehrlich in ARCHITECTURE und ANLEITUNG.
  7 (niedrig) Vorschau ohne Breite: behoben, `drawKeyboard` bricht ab, Engine und HSV werfen bei
  NaN/Unendlich nicht (Tests `nanAndInfinityNeverThrow`, `aPreviewWithoutWidthDoesNotCrash`).
  8 (niedrig) Kosten: (a) Bilder werden erst angefordert, wenn sie fällig sind
  (`nanosUntilDue`, Test `pacerSaysWhenTheNextFrameIsDue`: 30 angeforderte = 30 gezeichnete
  Bilder auf 120 Hz); (b) die Uhr der RGB-Seite wird nur beim Zeichnen gelesen (Test
  `framesRedrawOnlyThePreview`: höchstens eine Neuzusammensetzung der Optionen in einer Sekunde,
  vorher 31, ausprobiert); (c) die Leiste sammelt ihre Views einmal je Aufbau und erzeugt
  Farbobjekte nur bei neuer Farbe; `getLocationInWindow` läuft weiter je Bild und View (ohne
  Allokation).
  9 (niedrig) Energiesparmodus im stehenden Licht nicht erkannt: behoben mit Broadcast-Empfänger
  (nur angemeldet, solange an und angehängt; Abmeldung beim Ausschalten und beim Abhängen
  geprüft), Animationsskala bei jedem Sichtbarwerden (Tests
  `theLightStartsAfterTheFirstLayoutAndFollowsPowerSaving`, `theLightOffUnregistersTheReceiver`).
  Dabei gefunden und behoben: während `onDetachedFromWindow` gilt die View noch als angehängt
  (P63).
  10 (niedrig) `background.current` konnte null sein: behoben (im Test oben mit leerer
  `StateListDrawable`).
  Kosmetisch: Licht auf durchsichtigem Tastenhintergrund wurde doppelt abgeschwächt: behoben,
  `applyLight` mischt mit vormultipliziertem Alpha (Test
  `lightOnATransparentThemeIsNotDarkenedTwice`).
  Geprüft (JVM bzw. Robolectric, kein Gerät): `RgbLightingTest` 37, `RgbLightingRenderTest` 17,
  `RgbSettingsScreenTest` 6, `tools/dev.py core-tests` (179) grün, danach `Flat*`, `Design*`
  erneut grün. `tools/dev.py agent-tests`: 541 Tests, 49 Fehler, alle in `InputLogicTest` und
  alle schon im Konstruktor (`UnsatisfiedLinkError` in `BinaryDictionary.openNative` über
  `InputLogic.updateEmojiDictionary` beim Start von `LatinIME`, also beim Laden der eingebauten
  Emoji-Wörterbücher, kein RGB-Code); auf dem Stand vor dieser Änderung nicht gegengeprüft,
  bleibt offen. `tools/dev.py lint` ohne Fehler, an den RGB-Dateien nur `UseKtx`. Weiter offen: alles aus „Nicht geprüft“
  außer dem Energiesparmodus-Wechsel bei offener Tastatur (jetzt im Robolectric-Test, nicht auf
  einem Gerät).

## 24g Korrektur: Sprachwahl übersteht den Neustart des Felds (nach Build 11)

- Befund des Owners (Xiaomi, Build 11): Deutsch → Spanisch → Englisch per Befehl ging, zurück zu
  Deutsch fehlte das „ä“ unter „a“.
- Untersucht: Befehl und Sprachtaste schalten schon gleich um (`LatinIME.switchToSubtype` mit
  einem Subtyp aus `SubtypeSettings.getEnabledSubtypes(true)`; `RichInputMethodManager`,
  `SettingsValues` und Tastatur werden neu geladen). In Robolectric de → es → en → de per Chip:
  Subtyp, `Settings.mLocale` und Popup-Tasten von „a“ (mit „ä“ nur bei Deutsch) stimmen, ohne
  Neustart des Felds also kein Fehler. Unterschied: Der Chip löscht den Befehl und leert das
  Feld; startet die App das Feld neu, wendet `onStartInputInternal` Hint-Locales und App-Subtyp
  an. Nachgestellt mit Hint „de-DE“ und „Sprache pro App“: nach `@spanisch` und `@englisch`
  sprang die Tastatur zurück (Test schlug vor der Korrektur bei „@spanisch after the restart“
  fehl, ausprobiert). Welche Sprache die App auf dem Telefon vorgibt, ist unbekannt; mit Hint
  „en“ entspräche das dem Befund.
- Gebaut: `SubtypeChoice`, `LatinIME.switchToSubtypeByCommand`, Prüfung in
  `onStartInputInternal` (P66).
- Geprüft (Robolectric): `InputLogicTest.typedCommandLanguageChoiceSurvivesTheAppRestartingTheField`
  (Rundweg, Popup-Tasten gleich wie über `switchToSubtype` direkt, anderes Feld folgt wieder dem
  Hint), `SubtypeChoiceTest` (6), `LanguageCommandTest` (14) grün. Gesamtläufe siehe Abschnitt
  zur Haptik-Kette unten.
- Nicht geprüft: auf dem Telefon; ob Android/MIUI zusätzlich `onCurrentInputMethodSubtypeChanged`
  mit einem anderen Subtyp ruft.

## Haptik-Kette für Rückgängig/Wiederholen per Leertaste (nach Build 11)

- Auftrag des Owners: „3 kurze haptische Klicks von links nach rechts pro Auslösung und
  andersrum“. Umgesetzt als Stärkeverlauf (ein Motor, P67): Wiederholen steigend, Rückgängig
  fallend, 50 ms Abstand. Nur Leertasten-Gesten; Toolbar-Tasten bewusst nicht (sie haben schon
  den Tastendruck-Impuls, eine Kette dort wäre doppelt).
- Gebaut: `A/HapticChain.kt`, zwei Zeilen in `KeyboardActionListenerImpl.runSpaceAction`.
- Geprüft (JVM): `HapticChainTest` (5: Muster und Abstände, Primitive mit Skalen, Klick als
  Ersatz, Wellenform mit Amplituden ohne Primitive und unter API 30, gleiche Pulse ohne
  Amplitudensteuerung und unter API 26).
- Geprüft (Robolectric): `InputLogicTest.generatedSpaceUndoAndRedoPlayTheirTickChainOnlyWithKeyVibration`
  (Wischen mit Rückgängig spielt fallend, mit Wiederholen steigend; die Rückgängig-Taste selbst
  keine Kette; Tastenvibration aus: keine Kette; mit Test-Vibrator).
- Gesamtläufe (A und B): `tools/dev.py core-tests` grün; `tools/dev.py lint` ohne Fehler (eine
  NewApi-Meldung in `HapticChain` behoben, keine Warnung an den neuen Dateien);
  `tools/dev.py agent-tests` nach A grün (570 Tests); nach B die betroffenen Klassen grün
  (`HapticChainTest`, `InputLogicTest.generatedSpace*`). Der volle Lauf `upstream-tests` nach B
  war bei der Übergabe noch nicht fertig (offen).
- Nicht geprüft: ob die Ticks auf dem Xiaomi zu spüren und zu unterscheiden sind, welche Stufe
  das Telefon wirklich spielt (Primitive, Wellenform, Pulse), „Bitte nicht stören“ am Gerät.

## Build 12: Prüfer zu Sprachwahl-Korrektur und Haptik-Kette

- Prüfer (lesend, Engine-Review Pflicht) zu `e5c3be0` und `a56cdab`: kein hoher Befund. Der
  Eingriff in `onStartInputInternal` ist eng begrenzt, Threading und Lebensdauer der Wahl halten.
- 1 (mittel) Ursache der fehlenden Umlaute nur Hypothese; Test bildete nur „Sprache pro App“ an
  mit Hint `de` ab: neuer Test `InputLogicTest.typedCommandGermanChoiceKeepsUmlautsWithAnEnglishHintAndNoPerAppLanguage`
  (Einstellung aus, Hint `en`, `@deutsch`, Neustart des Felds → Deutsch mit ä, ö, ü, ß). Der
  bestehende Test prüft jetzt nach `@deutsch` ä, ö, ü, ß statt nur ä. Gegenprobe: Mit
  ausgeschaltetem `holds`-Rücksprung scheitern beide Tests, mit ihm laufen sie. Am Xiaomi
  unbestätigt (kein Gerätetest), ebenso ob MIUI zusätzlich `onCurrentInputMethodSubtypeChanged` ruft.
- 2, 3 (niedrig) grobe Feldidentität (`fieldId` 0, Chats) und Drehen des Bildschirms: in P66
  dokumentiert, nicht geändert.
- 5 (mittel) Kette folgte dem System-Schalter für Berührungs-Haptik, die Tastenvibration nicht:
  behoben, `HapticChain` vibriert ohne Usage-Attribute wie `AudioAndHapticFeedbackManager.vibrate`.
- 7 (niedrig) Kette auch bei Halten/Doppeltipp und ohne etwas zum Rückgängigmachen: dokumentiert
  (ARCHITECTURE, ANLEITUNG). 6 (Tick 0,3 evtl. kaum spürbar): nur am Gerät prüfbar. 8, 9: belassen.
- Geprüft: `InputLogicTest.typedCommand*`, `InputLogicTest.generatedSpaceUndo*`,
  `SubtypeChoiceTest`, `HapticChainTest` grün. Volle Läufe: siehe Abschluss von Build 12.

## Build 12: Befunde der Nachprüfung

- Auftrag: die vier niedrigen Befunde der Nachprüfung von Build 11 (HANDOFF → Offene Punkte 0.3).
- Gebaut: (1) `ScreenshotChip.finder` liefert alle Screenshots der letzten drei Minuten,
  `deliver` entscheidet jeden zum ersten Mal gesehenen einzeln, `addToHistory` kopiert alle
  offenen Kandidaten; entschiedene IDs als Menge `agent_screenshot_history_ids` (P81).
  (2) `cleanUp` löscht Reste in `files/agent_screenshot_pending/` älter als 10 Minuten, beim
  Ausschalten alle. (3) `ClipboardHistoryManager.onDestroy` ruft `ScreenshotChip.stop`
  (Observer abmelden, Meldung, Entprellen und Ablauf entfernen). (4) `extractAssetsDictionary`
  schreibt die Zwischendatei nach `files/dicts_extracting/` und löscht sie in `finally` (P80).
  Geänderte Upstream-Dateien: `ClipboardHistoryManager.kt`, `DictionaryInfoUtils.kt` (beide
  waren schon geändert und stehen in `map.sources`).
- Geprüft (Robolectric): je ein neuer Test, jeder schlug mit dem alten Verhalten fehl
  (ausprobiert: alle vier Korrekturen zurückgenommen, die vier Tests rot, die übrigen grün) und
  ist mit der Korrektur grün: `ScreenshotChipTest.twoScreenshotsWithinTheDebounceTimeBothGoIntoTheHistory`
  (beide Einträge, jeder einmal, nach Neustart keiner doppelt; beim Gegentest wurde das alte
  Verhalten als „nur der neueste wird entschieden“ nachgebildet, weil der alte `finder` nur
  einen Screenshot kannte), `ScreenshotChipTest.copiesForTheHistoryLeftByAStoppedKeyboardAreRemoved`,
  `ScreenshotChipTest.theEndOfTheKeyboardStopsTheObserverAndEverythingPosted`,
  `BundledEmojiDictTest.theTemporaryFileIsNeverInTheLocaleFolderAndIsRemovedOnFailure` (über
  einen Test-Hook `extractedForTest` vor dem Umbenennen). Bestehende Tests nur auf `findOnly`
  umgestellt, keine Assertion geändert. `ScreenshotChipTest` 13, `BundledEmojiDictTest` 6,
  `InputLogicTest.screenshotChip*` 7, `FlatClipboardTest` 8 grün. `tools/dev.py agent-tests`:
  580 Tests in 73 Klassen, 0 Fehler.
- Nicht gelaufen: `upstream-tests`, `core-tests`, `lint`, Build (geteilte Maschine). Kein
  Prüfer-Review, kein Gerät: ob echte Medienspeicher mehrere Screenshots in einer Sekunde mit
  aufsteigender `_ID` liefern, ist ungeprüft.

- Prüfer (lesend) zu `029c7b4`: 1 (mittel, Datenschutz) Nach einem Neustart der Tastatur kam ein
  älterer, nie gesehener Screenshot (Sperrbildschirm, Tastatur lief nicht) mit einem neuen in den
  Verlauf: behoben, nur Screenshots nach dem Start des Observers (`watchingSinceMillis`). Test
  `ScreenshotChipTest.aScreenshotFromBeforeTheKeyboardWatchedNeverGoesIntoTheHistory`; Gegenprobe:
  ohne die Bedingung rot, mit ihr grün. `historyOn` im Test startet den Observer jetzt 30 s vor
  `now` (vorher zufällig mit der echten Uhr). `ScreenshotChipTest`, `FlatClipboardTest`,
  `InputLogicTest.screenshotChip*` grün.
- Nicht geändert (niedrig): ein `onChange` auf dem Binder-Thread kann kurz nach `stop` noch eine
  Abfrage auslösen (folgenlos, `onChange` ist null); ist der Schalter schon beim Start aus, bleiben
  junge Reste in `agent_screenshot_pending/` bis zu 10 Minuten; Aufräumen aus den Einstellungen
  parallel zu einer Kopie (kein Eintrag, kein Leck); nach einem Prozessende zwischen Kopie und
  Umbenennen bleiben `*.tmp` in `files/dicts_extracting/` liegen und gehen ins Backup.
## Etappe 27 — Symbole malen

- Auftrag des Owners (2026-11-13): Symbole malen ersetzt Gestenschreiben ganz (Einstellung,
  Standard aus), lokale feste Liste plus eigene Symbole, kein ML Kit, kein Netz. Gebaut auf dem
  ungetesteten Zwischenstand `wip/symbole-malen` (d924da2), in einer Arbeitskopie fertiggestellt.
- Gebaut: `C/InkRecognizer.kt` (`$P`), `C/InkSymbols.kt` (40 Symbole, 73 Vorlagen),
  `C/OwnInkSymbols.kt`, `A/SymbolInk.kt`, `A/SymbolDrawing.kt`, `AgentSymbolsScreen.kt`; Hooks in
  `PointerTracker`, `KeyboardActionListenerImpl`, `LatinIME`, `SettingsValues`, Einträge in
  `MainSettingsScreen`, `SettingsNavHost`, `SettingsContainer`, `GestureTypingScreen`.
- Nachgetragen beim Fertigstellen: „Nicht erkannt“ öffnet bei gesperrtem Gerät keine
  Einstellungen (P77); das Malen eigener Symbole ist eine Karte auf der Seite statt eines Dialogs,
  weil ein Textfeld im Compose-Dialog in Robolectric nie „idle“ wird (P78; Ursache eingegrenzt:
  ohne Textfeld wird der Dialog idle, mit angehaltener Testuhr kommt der Klick nicht an).
- Geprüft (JVM, `tools/dev.py core-tests`, 214/0): `InkRecognizerTest` (14: jede eingebaute
  Zeichnung erkennt sich selbst; 1825 künstlich verzerrte Zeichnungen 97,5 % richtig, 32
  abgelehnt, alle bei %, schwächstes Symbol % 190/225; 20 von 300 zufälligen Kritzeleien
  angenommen (Grenze 10 %); Reihenfolge und Richtung egal; Größe egal, Seitenverhältnis nicht;
  u. a.), `OwnInkSymbolsTest` (4: Hin und zurück, kaputte Zeilen, Grenzen, Textregeln).
  Laufzeit ca. 12 ms je Zeichnung gegen 73 Vorlagen (geteilter Rechner).
- Geprüft (Robolectric): `SymbolInkTest` (12, echter `PointerTracker` mit synthetischen
  Berührungen: Wischen ist Tinte, zwei Striche ergeben →, Tupfer gehören dazu (÷), andere Taste
  schreibt zuerst das Symbol, langes Drücken, Leer- und Löschtaste wischen unverändert, zweiter
  Finger verwirft, abgebrochene Berührung verwirft, Schalter aus = Gestenschreiben wie vorher,
  Schalter an schaltet `mGestureInputEnabled` aus, Passwortfeld ohne Tinte, zu viele Striche
  kein Symbol), `SymbolSettingsScreenTest` (3: Schalter Standard aus und gespeichert, alle
  eingebauten Symbole gelistet; eigenes Symbol dreimal gemalt, Text über 8 Zeichen abgelehnt,
  gespeichert, als eigenes Symbol erkannt, gelöscht; Abbrechen speichert nichts),
  `InputLogicTest.symbolDraw*` (9, echte Weiterleitung über `KeyboardActionListenerImpl`: → nach
  „Preis“ beendet das Wort ohne Gestenwort, Alternative ersetzt in einem Schritt und bietet das
  alte Symbol an, Chips enden mit der nächsten Eingabe und alte Chips ersetzen nichts, „Nicht
  erkannt“ schreibt nichts und öffnet die Seite, gesperrt öffnet es nichts, wartendes Symbol vor
  der nächsten Taste, eigenes Symbol zusammen mit den eingebauten, neuer Editor verwirft).
- Gesamtläufe: `tools/dev.py agent-tests` 600/0. Gezielt `InputLogicTest` komplett,
  `AgentSpaceGestureTest`, `SymbolInkTest`, `BatchDeliveryTest`: 183 Tests, nur der geerbte
  Fehler `insertLetterIntoWordHangulFails`. Ein Lauf davor (gleiche Klassen) hatte zusätzlich
  `typedWorkflowChoiceIsDroppedWhenTheEditorChanges` rot (Senden-Knopf sichtbar), allein grün;
  danach zwei Test-Lecks behoben (statischer Passwortmodus von `PointerTracker` aus
  `SymbolInkTest`, gesperrte Werte im `Settings`-Singleton aus dem Sperr-Test), seitdem zweimal
  grün. Ob eines der Lecks die Ursache war, ist nicht bewiesen. `tools/dev.py build`:
  erfolgreich (ARM64, debugNoMinify). Die volle `upstream-tests`-Suite lief in dieser Arbeitskopie nicht (macht der Lead).
- Nicht geprüft: kein Gerätetest (echte Finger, Tempo, ob HeliBoards Gestenerkennung langsames
  Malen als Geste startet, Spur, Schwellen, Malfeld der eigenen Symbole am Telefon, TalkBack);
  kein Prüfer-Review der `PointerTracker`-Änderung (Pflicht vor dem Merge).
## 25a Emoji-Mix

- Gebaut: Paartabelle als Asset (`tools/emoji_mix_table.py`, 48 690 Byte, aus `metadata.json`
  mit SHA-256 `73a7a2a6…1804`, am 2026-11-13 erneut geladen und gleich), `C/EmojiMix.kt`,
  `EmojiMixer`/`EmojiMixClient`, `@mix`, Leisten-Chip nach zwei Emojis, Mixer in der
  Emoji-Ansicht (untere Reihe: „Emojis suchen“ und „Emoji-Mixer“ gleich breit), Einstellungen.
  Geänderte Upstream-Dateien: `EmojiPalettesView.java`, `KeyLabel.kt` (neu geändert),
  `emoji_bottom_row*.json` (neu geändert), `KeyCode.kt`, `KeyboardActionListenerImpl.kt`,
  `clipboard_provider_path.xml`. Keine Änderung an `InputLogic`, `RichInputConnection` oder
  `PointerTracker`; die Leiste ersetzt über den vorhandenen `replaceCommandText`.
- Generator: prüft das URL-Muster an allen 293 586 `isLatest`-Einträgen (0 Abweichungen), zwei
  Läufe ergeben dieselbe Datei (SHA-256 `28a06b84…a556`).
- Geprüft (JVM): `CT/EmojiMixTest` (9: echte Tabelle 619/147 000, Reihenfolge und umgekehrtes
  Paar 🐱🐶 → `u1f436_u1f431`, FE0F ❤/❤️, Hautton auf Basis, ZWJ 😮‍💨, Cluster, Partner, kaputte
  Dateien, URL-Prüfung gegen fremde Hosts/HTTP/Query, LRU-Cache, PNG-Signatur).
- Geprüft (Robolectric, nachgebauter Server per OkHttp-Interceptor): `AT/commands/EmojiMixCommandTest`
  (10: Chips und Partner ohne Anfrage, ein Tipp = genau eine Anfrage ohne Cookie/Authorization,
  zweiter Tipp während des Ladens nichts, Ergebnis-Chip mit Vorschaubild, Einfügen über den
  Provider und erst danach Entfernen des Befehls, gecachtes Bild ohne Netz, Teilen, geänderter
  Text → nichts, 404 → „Keine Mischung“ ohne zweite Anfrage, Fehler → nur neuer Tipp, Leisten-Chip
  nur direkt an der Schreibmarke und nur für Paare der Tabelle, Ersetzen der zwei Emojis, Schalter,
  gesperrte Felder/Inkognito/Sperre, Client: fremde Hosts nie angefragt, Weiterleitung nicht
  verfolgt, falscher Typ, zu groß, 404, 500, Zeitlimit; echte Ein-Commit-Ersetzung der zwei
  Emojis mit `RichInputConnection` für Surrogate, FE0F und ZWJ) und `AT/EmojiMixPaletteTest` (anfangs 7:
  Leiste an/aus, Seiten geben ihre Höhe ab, Auswahl höchstens zwei, Laden genau einmal je Paar,
  Vorschau und Einfügen, Partner ohne Netz, gesperrt bleibt aus; echte Emoji-Ansicht aus
  `KeyboardSwitcher`: beide Hälften genau gleich breit, Zurück/Löschen bleiben, Taste schaltet den
  Mixer, Verlassen beendet ihn; auch im flachen Stil).
- Fertigstellung aus dem ungetesteten Zwischenstand `wip/emoji-mix` (Arbeitskopie, nach dem
  Merge auf den Arbeitsbranch): Stand gelesen, kompiliert, die 9 + 10 + 7 Tests liefen schon grün.
  Ergänzt: Der Mixer lädt je Wahl höchstens einmal ohne neuen Tipp (`requestedKey`, P74; vorher
  hätte eine Neuzeichnung nach Verlust des Zustands erneut geladen) und prüft vor jeder Anfrage
  aus Partner-Tipp und Wiederholen das Feld (gesperrt → Modus aus, keine Anfrage); neuer Text
  „Tippen, um die Mischung von Google zu laden“. Testnaht `EmojiMixer.toMain` (P73). Schwache
  Prüfung `requests.size <= 2` durch die genaue Liste ersetzt; die Hälften-Prüfung verlangt jetzt
  die Taste „Emojis suchen“ (mit eingebautem Emoji-Wörterbuch) statt die Leertaste zuzulassen.
- Neu geprüft (Robolectric): `AT/EmojiMixPaletteTest` jetzt 10 (neu: Neuzeichnung lädt dieselbe
  Wahl nicht erneut, erst der Tipp; ein Emoji-Tipp in `EmojiPalettesView.onReleaseKey` wählt im
  Mixer-Modus aus statt zu tippen, auch Emojis aus mehreren Codepunkten, nur `onReleaseKey` an den
  Listener; gesperrt gewordenes Feld beendet den Mixer beim Partner-Tipp ohne Anfrage) und
  `InputLogicTest.typedEmojiPairOffersTheMixAndReplacesItOnlyAfterTwoTaps` (echter Host über
  `KeyboardCommands.createChipsView`: „Na 🐶🔥“ getippt → Chip ohne Anfrage → Tipp = genau die
  eine URL, Feld unverändert → Sticker-Chip → Tipp fügt ein und entfernt die zwei Emojis in einem
  Commit, Verbindung konsistent; „🐶x🔥“ → kein Chip, keine Anfrage). `agent-tests` nimmt
  `InputLogicTest.typedEmoji*` jetzt mit.
- Generator am 2026-11-13 erneut laufen lassen: Eingabe-SHA-256 gleich (`73a7a2a6…1804`,
  98 873 872 Byte), Ausgabe Byte für Byte gleich dem Asset (`28a06b84…a556`).
- Gesamtläufe: `tools/dev.py core-tests` grün (`EmojiMixTest` 9/9); `tools/dev.py agent-tests`
  grün (597 Tests in 75 Klassen, 0 Fehler, 0 übersprungen); `tools/dev.py build` erfolgreich, die
  APK enthält `assets/emoji_mix_pairs.bin` (48 690 Byte). `upstream-tests` (voller Lauf) und
  `lint` nicht in dieser Arbeitskopie gelaufen (Auftrag: macht der Lead).
- Nicht geprüft: www.gstatic.com ist aus der Cloud-Umgebung nicht erreichbar (Proxy lehnt ab,
  am 2026-11-13 erneut versucht), es wurde also nie ein echtes Bild geladen (Muster nur gegen die
  Metadatei geprüft); kein Gerätetest (Einfügen in echte Chat-Apps, Mixer-Leiste und Animation,
  Lesbarkeit der Tastentexte, ob der Leisten-Chip nach Emojis aus der Emoji-Ansicht beim
  Zurückwechseln erscheint, ob die Leiste nach getippten Emojis auf dem Gerät neu aufgebaut
  wird – der Test ruft `createChipsView` direkt). Kein Prüfer gelesen. Lizenz der Paarliste: nur
  mündliche Zustimmung, Lizenzdatei später zu prüfen (`docs/BUILD.md`).

## Build 12: Prüfer zu Etappe 27 (Symbole malen, Engine-Review)

- Prüfer (lesend) zu `79f99b5..71c9f20`: kein hoher Befund. Mit ausgeschaltetem Schalter ist
  `PointerTracker` nach Codelesung unverändert (`startsInk` kehrt vor Rauschfilter-Zustand und
  Warteschlange zurück); belegt durch Test nur für Wischen und Tippen.
- Mittel: Ein wartendes Symbol wurde nach dem Ausblenden der Tastatur (Zurück, Bildschirm aus)
  oder dem Ende der Eingabe noch ins Feld geschrieben. Behoben: `SymbolDrawing.reset` auch in
  `onFinishInputInternal` und `onFinishInputViewInternal`. Test
  `InputLogicTest.symbolDrawWaitingDrawingIsDroppedWhenTheKeyboardHides`; Gegenprobe ohne die
  zwei Zeilen rot, mit ihnen grün; `symbolDraw*` und `SymbolInkTest` grün.
- Niedrig, offen: Ein Buchstabentipp innerhalb von 500 ms nach einem Strich wird zum Tupfer
  (Buchstabe fehlt, in der Anleitung genannt); ein Wortvorschlag in diesem Fenster landet vor dem
  Symbol; ein verworfener Strich zeichnet weiter Spur; `mUpTime` im Tintenzweig nicht gesetzt;
  „Gestenschreiben“ bleibt sichtbar an, wirkt aber nicht; `DrawingPad` ohne Punktgrenze und ohne
  Hinweis bei mehr als 12 Strichen; Surrogates in manipulierten Prefs. Kein Test von Berührung bis
  Text in einem Stück (SymbolInkTest mit nachgebautem Listener, InputLogicTest ohne PointerTracker).

## Build 12: Layout nach dem Update (Rückmeldung des Owners)

- Befund des Owners: Nach dem Update auf Test-Build 12 hatte sein eigenes Design große
  Tastenabstände. Ursache (P84): `AppUpgrade` lief bei jedem Update HeliBoards alte Migrationen;
  `oldVersion <= 3901` setzt die Abstände auf 1,75. Betraf jedes Update seit Build 1.
- Behoben: `FORK_UPGRADES_ONLY` überspringt die Versions-Migrationen; beim Update von Build 12
  oder älter einmalige Reparatur der Abstände, die genau den Wert der Migration haben.
- Der Owner bestätigte die Ursache: „Design bearbeiten, nichts ändern, Speichern“ stellte das
  Aussehen wieder her (das gespeicherte Design war unverändert).
- Prüfer (lesend) zu `3e2bba2` und `6059869`: kein hoher Befund. Mittel: Die Reparatur überschrieb
  ohne Bedingung auch die Höhe und nur den Hochformat-Abstand; behoben (nur Werte 1,75/1,1, alle
  vier Ausrichtungen, Höhe unberührt, ohne eigenes Design zurück auf Standard). Mittel: weitere
  Schäden der alten Migrationen (angepinnte Leistenknöpfe zurückgesetzt, „Satzzeichen
  vorschlagen“ umgestellt) sind nicht reparierbar; in P84 und den Release-Notes genannt.
  Niedrig: „Bild eingefügt …“ erschien auch, wenn der Nutzer weitergetippt hatte; jetzt nur bei
  einem Objektzeichen vor der Schreibmarke (Test-Fall in
  `InputLogicTest.typedEmojiPairStaysWhenTheFieldDoesNotTakeTheImage`). Niedrig, nur
  dokumentiert: Unter Android 7.1 meldet `commitContent` nur die Annahme der Aktion; alte
  HeliBoard-Sicherungen; neue Upstream-Migrationen nach einem neuen Pin (P84).
- Geprüft: `ForkUpgradeTest` (4: spätere Updates lassen alles stehen; erste Reparatur nur der
  Migrationswerte; ohne eigenes Design Standard; von Hand geänderter Abstand bleibt),
  `InputLogicTest.typedEmoji*`, `typedCommandImage*`, `QrCommandTest`, `EmojiMixCommandTest`
  grün. Gegenproben: ohne Reparatur, ohne `FORK_UPGRADES_ONLY` und ohne die Objektzeichen-Bedingung
  jeweils rot. Kein Gerätetest.

## Build 12: Prüfer zu Etappe 25a (Emoji-Mix)

- Prüfer (lesend) zu 25a: zwei mittlere, vier niedrige Befunde behoben, vier niedrige offen.
  Keine Änderung an `InputLogic`, `RichInputConnection`, `PointerTracker` oder
  `KeyboardActionListenerImpl`; geänderte Upstream-Dateien nur die schon geänderten Tests
  `Shadows.kt` (`contentCommit`) und `InputLogicTest.kt`.
- Mittel 1: Der Sink meldete immer „eingefügt“ (`onContent` gibt die Antwort des Editors nicht
  weiter), auch bei blockierter Eingabe oder wenn die App das Bild ablehnte; danach wurden die
  getippten Emojis bzw. `@mix …` gelöscht. `@qr` nutzte denselben Sink. Behoben:
  `QrCommand.SYSTEM_SINK` committet selbst über `InputConnectionCompat.commitContent` und gibt die
  Antwort zurück; bei false Toast „Das Bild wurde nicht eingefügt. Der Text bleibt stehen.“ (Emoji-Mix
  und `@qr`). Tests `InputLogicTest.typedEmojiPairStaysWhenTheFieldDoesNotTakeTheImage` (echter
  Host und Sink: ablehnender Editor → Text bleibt, Toast; blockierte Eingabe → kein Commit, Text
  bleibt) und `InputLogicTest.typedCommandImageSinkReportsTheFieldsAnswer` (fremder Typ,
  Annahme, Ablehnung, kein IME-Kontext, blockiert); `QrCommandTest` prüft den Toast.
- Mittel 2: Ein Rich-Text-Editor, der das Bild als Objektzeichen an die Schreibmarke setzt, ließ
  das folgende Ersetzen scheitern, mit „Text geändert, nichts ersetzt“. Behoben (P83):
  `QrCommand.removeAfterInsert` liest beim Editor (`Host.editorTextBeforeCursor`); weicht der Text
  ab, bleibt er stehen mit „Bild eingefügt. Die App hat es anders platziert, deshalb bleibt der
  getippte Text stehen.“ Gilt für Emoji-Mix und `@qr`. Test im selben `InputLogicTest`.
- Niedrig 3: Eine `RuntimeException` im Worker ließ das Paar für immer in `Loading`. Behoben:
  jede Ausnahme → `Failed` (`Reason.INTERNAL`). Test
  `EmojiMixCommandTest.anUnexpectedErrorFailsThePairInsteadOfLoadingForever`.
- Niedrig 4: `clearCache` gegen eine eingereihte Anfrage (`Ready` auf gelöschter Datei) und ohne
  Neuzeichnen. Behoben: Zähler `generation`, Ergebnisse älterer Arbeit werden verworfen, `changed()`
  sofort. Test `EmojiMixCommandTest.clearingTheCacheDropsALoadStillQueuedAndRedrawsAtOnce`.
- Niedrig 5: Vorschaubilder blieben 534 px groß (Abtastung 1). Behoben: Abtastung plus
  Skalierung auf höchstens 320 px. Test `EmojiMixCommandTest.thumbnailsAreDecodedToTheirDisplaySize`
  (534 → 320×320, 1400×700 → 320×160, 64 bleibt, kein Bild → null).
- Niedrig 6: Codepunkte über 10FFFF oder Surrogate in der Tabelle wurden angenommen. Behoben in
  `EmojiMixTable.read` (ganze Tabelle abgelehnt) und `tools/emoji_mix_table.py`
  (`valid_codepoints`, von Hand mit gültigen und ungültigen Werten geprüft; der Generator selbst
  nicht neu gelaufen, die Eingabedatei liegt nicht vor). Test
  `EmojiMixTest.codePointsOutsideUnicodeRejectTheWholeTable`.
- Gegenproben: jede Prüfung ohne ihre Korrektur rot. EmojiMix.kt zurückgesetzt → neuer
  `EmojiMixTest` rot. Die vier Quelldateien (`EmojiMixer`, `QrCommand`, `EmojiMixCommand`,
  `KeyboardCommands`) auf den alten Stand → die drei neuen `EmojiMixCommandTest`-Fälle, die zwei
  neuen `InputLogicTest`-Fälle und der Toast in `QrCommandTest` rot. Nur die Prüfung in
  `removeAfterInsert` ausgeschaltet → `typedEmojiPairStays…` rot mit genau dem alten Toast
  „Der Text vor der Schreibmarke hat sich geändert …“.
- Gesamtläufe: `tools/dev.py core-tests` grün (224 Tests); `tools/dev.py agent-tests` grün
  (633 Tests, 0 Fehler, 0 übersprungen). Kein Build, kein voller `upstream-tests`-Lauf, kein
  Gerätetest (gemeinsam genutzte Maschine); ob echte Apps `commitContent` mit false ablehnen oder
  das Bild als Objektzeichen setzen, ist nur nachgebaut.
- Offen (niedrig, unverändert): 7 Höhe der Mixer-Leiste im Layout; 8 eine Anfrage je Tipp (kein
  Bündeln); 9 englischer Ersatztext; 10 globaler Listener je Besitzer („chips“, „palette“).

## Build 12: wackeliger Test `LearningDataTest.pauseIsOffByDefault…`

- Im GitHub-Lauf 3 (Endstand 675fb38) und im ersten lokalen Lauf rot, einzeln grün. Ursache:
  `App.onCreate` schreibt `emoji_max_sdk` aus einer Hintergrund-Coroutine
  (`SupportedEmojis.load`) zu einem unbestimmten Zeitpunkt; der Test erwartete genau einen
  Schlüssel. Behoben im Test: `@Before` ruft `SupportedEmojis.load` selbst (die Coroutine
  überspringt danach), die Prüfung bleibt gleich streng (vorher genau `emoji_max_sdk`, danach
  zusätzlich genau `agent_learning_paused`). Lokal grün; der nächste GitHub-Lauf prüft den vollen
  Satz.
- Gleiche Ursache bei `SpaceGesturesTest.defaultsEqualTheBehaviorBeforePerGestureSettings`
  (erwartet leere Einstellungen, fand `emoji_max_sdk`): `@Before` wartet jetzt bis zu 5 s auf den
  einmaligen Schreibvorgang der Start-Coroutine und leert erst dann; die Assertions sind
  unverändert. Klasse grün.
## Etappe 33 (Leertasten-Rastpunkte)

- Auftrag: ROADMAP 33 (Rückmeldung des Owners zu Build 12 mit Skizze). Seitliche Leertasten-Wische
  mit Einmal-Aktion laufen über drei Rastpunkte bei 0,8 / 1,6 / 2,65 Tastenbreiten ab dem
  Aufsetzpunkt (`mMostCommonKeyWidth`, mindestens 20 dp); je ein leichter Tick, der letzte ein
  stärkerer, längerer Impuls („Überdehnen“), erst dort die Aktion, einmal pro Wisch. Vorher
  loslassen tut nichts; 0,2 Tastenbreiten hinter einen Punkt zurück und wieder vor tickt erneut.
  Halten wird ab 6 dp klar seitlicher Bewegung abgebrochen, auch während der Schnelltipp-Sperre.
  Senkrechte Wische und fortlaufende Aktionen unverändert. Die drei Ticks direkt nach
  Rückgängig/Wiederholen (Build 12) sind entfernt, auch bei Halten und Doppeltippen.
- Annahmen des Leads (vom Owner zu bestätigen): Abstände wie oben (Startpunkt plus drei
  Rastpunkte); „den ganzen Text rückgängig“ = ein normaler Rückgängig-Schritt; Zurückziehen tickt
  erneut statt abzubrechen; gilt für alle Einmal-Aktionen links/rechts (auch Rad, Emoji …); die
  Richtung legt der erste 10-dp-Schritt fest (P100).
- Gebaut: `A/SpaceDetents.kt` (neu), `A/HapticChain.kt` (umgebaut: `Feel.DETENT`/`STRETCH` statt
  `Direction`), `KeyboardActionListenerImpl.onSpaceSwipeDistance`; Engine: `PointerTracker`
  (`onKeySwipe`: seitliche Einmal-Wische melden den Abstand zum Aufsetzpunkt bei jeder Bewegung;
  Abbruch des Haltens vor der Schnelltipp-Sperre), `KeyboardActionListener`
  (`onSpaceSwipeDistance`, leere Vorgabe im `Adapter`). Fallstricke P100–P103.
- Geprüft (JVM): `SpaceDetentsTest` (9: Skizze, vorwärts, einmal vollenden bis Loslassen, früh
  loslassen, Rückweg mit Schwelle, schneller Sprung, Richtung, Einheit mit Untergrenze,
  Abbruchregel des Haltens), `HapticChainTest` (7, neu geschrieben: Primitive mit THUD, THUD erst
  ab API 31 und Klick als Ersatz, weicherer Klick ohne Tick, Wellenform statt schwerem Primitiv
  ohne Anstieg, Wellenform mit Amplituden, Pulse ohne Amplitudensteuerung oder unter API 26, der
  letzte Impuls auf jeder Stufe länger und nicht schwächer). Die fünf alten Fälle prüften die
  entfernte Drei-Tick-Kette und sind ersetzt, nicht abgeschwächt.
- Geprüft (Robolectric, echter `PointerTracker`): `AgentSpaceGestureTest` (15, davon 4 neu):
  Abstand jeder Bewegung ab Aufsetzpunkt (auch nahe dem Start, Tastenbreite 50 übergeben, kein
  `onSpaceSwipe`); echte `SpaceDetents` hinter dem Mock: Ticks bei 40/80 px, nach dem Rückweg
  erneut, Vollendung bei 135 px, früh losgelassen keine Vollendung; Halten nach 7 px seitlich
  abgebrochen, der Wisch zählt (Gegenproben im selben Test: 4 px und 7/8 px schräg halten weiter);
  Halten auch während der Schnelltipp-Sperre abgebrochen. `oneShotSwipeActionRunsOncePerSwipe`
  heißt jetzt `oneShotVerticalSwipeActionRunsOncePerSwipe` und prüft dieselben Zusicherungen mit
  einem Wisch nach oben, weil der seitliche Einmal-Wisch absichtlich anders läuft.
- Geprüft (Robolectric, echter `KeyboardActionListenerImpl`): `InputLogicTest.generatedSpace*`.
  `generatedSpaceUndoAndRedoPlayTheirTickChainOnlyWithKeyVibration` heißt jetzt
  `…PlayTheirDetentsOnlyWithKeyVibration`: statt drei Ticks nach der Aktion prüft er nichts vor
  dem ersten Punkt, Tick, Tick, Vollendung (links und rechts), nichts danach; Toolbar-Taste und
  Halten mit Rückgängig ohne Kette; Tastenvibration aus: nichts. Neu:
  `generatedSpaceUndoAndRedoRunOnlyAtTheLastDetent` (Rückgängig erst am letzten Punkt, genau
  einmal, früh loslassen nichts, Rückweg, Richtung, `NONE`),
  `generatedSpaceSideSwipeRunsEveryOneShotActionAtTheLastDetent` (alle Tastencodes und
  Layoutwechsel beider Seiten erst bei 2,7 statt 2,6),
  `generatedSpaceSideSwipeOpensTheWheelAtTheLastDetentAndStopsThere` (offenes Rad blockiert,
  danach wieder Rückgängig). `generatedSpaceGestureActionsUseTheExistingKeyCodes` unverändert
  (prüft die Zuordnung über `onSpaceSwipe`, das `PointerTracker` seitlich nur noch für
  fortlaufende Aktionen ruft).
- Gegenproben (Code vorübergehend zurückgedreht, danach byte-gleich wiederhergestellt): ohne
  Abbruch des Haltens und mit Aktion am ersten Rastpunkt scheitern die beiden Halten-Tests und
  die drei neuen `InputLogicTest`-Fälle (5 rot); mit der Wischlogik aus Build 12 in
  `PointerTracker` scheitern die drei neuen Wisch-Tests in `AgentSpaceGestureTest`; ohne
  Rückweg-Schwelle und ohne Sperre nach der Vollendung scheitern die zwei passenden
  `SpaceDetentsTest`-Fälle.
- Gesamtläufe: `tools/dev.py agent-tests` grün (655 Tests, 79 Klassen, 0 Fehler).
  `InputLogicTest` komplett: 165 Tests, nur der geerbte Fehler `insertLetterIntoWordHangulFails`.
  Nicht gelaufen (gemeinsam genutzte Maschine): `upstream-tests`, `lint`, `build`, `core-tests`
  (`agent-core` unverändert).
- Nicht geprüft: kein Gerätetest. Ungeprüft sind das Gefühl der Rastpunkte (Abstände, ob Tick und
  letzter Impuls unterscheidbar sind), welche Haptik-Stufe das Xiaomi spielt, ob 6 dp als
  Abbruch des Haltens zu empfindlich ist, Querformat (breitere Tasten, längerer Weg). Kein
  Prüfer-Review der `PointerTracker`-Änderung (Pflicht vor dem Merge).


- Prüfer (lesend, Engine-Review Pflicht) zu `2779492`: kein hoher Befund; `PointerTracker` für alles
  außer seitlichen Einmal-Wischen auf der Leertaste verhaltensgleich. Behoben: (mittel) In
  Ziffern-, Telefon- und Zahlenblock (Tasten ≈ ¼ der Breite) lag der letzte Rastpunkt bei ⅔ der
  Bildschirmbreite: Tastenbreite jetzt höchstens ein Siebtel der Tastatur (`SpaceDetents.keyWidth`,
  Test `theDetentsCountInLetterKeyWidthsAlsoOnNumberPads`). Ein Rechtswisch von der Leertaste am
  rechten Rand des Ziffernblocks bleibt aus Platzgründen kaum möglich. (mittel/niedrig) Abbruch
  des Haltens erst ab 10 dp statt 6 dp (rollender Finger); `AgentSpaceGestureTest` angepasst (10 px
  bricht ab, 8 px behält das Halten). (niedrig) Der starke Impuls kommt nur, wenn die Aktion etwas
  getan hat (Test mit ausgeschalteten Befehlen; Gegenprobe ohne die Bedingung rot). Offen,
  niedrig: ein gemeinsamer Zustand für zwei gleichzeitig wischende Finger; Zustand nach Ausblenden
  ohne Finger-hoch bis zum nächsten Loslassen; Dichte zweimal gelesen; Testlücken (Mehrfinger,
  Abbruch mitten im Wisch, RTL, geteilte Tastatur). Geprüft: `SpaceDetentsTest`, `HapticChainTest`,
  `AgentSpaceGestureTest`, `InputLogicTest.generatedSpace*` grün.
## Etappen 28 und 32

Etappe 28 (Haptik und Rastpunkte für alle Schieberegler) und 32 (Emoji-Mix: zuletzt gemischt),
gebaut in einer eigenen Arbeitskopie, ohne Prüfer (steht noch aus). Keine Änderung an
`InputLogic`, `RichInputConnection`, `PointerTracker`, `KeyboardActionListenerImpl` oder
`HapticChain`. Neu geänderte Upstream-Dateien: `SliderDialog.kt`, `SliderPreference.kt`,
`KeyboardScalePreference.kt`, `ColorPickerDialog.kt` (in `map.sources` und unter „Geänderte
Upstream-Dateien“).

- Annahmen des Leads (vom Owner änderbar): Die Impulse folgen „Vibration bei Tastendruck“ und
  „Bitte nicht stören“ wie die Haptik-Kette, nicht der Android-Einstellung für Berührungs-Haptik.
  Rastpunkte je Regler = Standardwert, Enden, runde Werte nach der Regel in ARCHITECTURE.md →
  Einstellungen und Profile (Fangzone 1,5 % je Seite, Ticks 20–40 über den Bereich, höchstens
  alle 25 ms). Als „gemischt“ zählt ein Sticker, sobald er nach einem Tipp fertig ist, und wieder
  beim Einfügen oder Teilen.
- Übernommene Regler: `SliderDialog` (damit jede `SliderPreference`: Zwischenablage-Aufbewahrung
  und -Größe, Vibrationsdauer, Lautstärke, Schrift-, Hinweis- und Emoji-Größe,
  Autokorrektur-Schwelle, Langdruck-Verzögerung, Sprachwechsel-Wischweg, Touchpad-Empfindlichkeit,
  Android-Version (Debug), Gestenschreiben-Pause und Spurdauer), `KeyboardScalePreference`
  (Trennabstand, Tastenabstand, Tastaturhöhe, untere Reihe, Abstand unten und seitlich),
  `ColorPickerDialog` (Deckkraft, Helligkeit) und `AgentDesignEditor` (Eckenrundung, Abstand,
  Höhe). Nicht übernommen: `AgentRgbScreen.kt` (wird parallel in 29 neu gebaut).
- Tests: `SliderFeelTest` (8: Tick-Abstand und Rastpunkte für zehn echte Regler, langsamer Zug
  10 Ticks + 10 Rasten, 25-ms-Grenze, Fangen/Halten/Loslassen/Wiederscharfstellen, Start neben
  und auf einer Rast, Sprung über eine Rast, Stufen-Regler, leerer Bereich), `AgentSliderTest`
  (7, Compose: Zug fängt genau 0,5 und kein Wert in der Zone, feiner Wert nach dem Zurückziehen,
  Ende genau 100, TalkBack setzt 0,49 und 0,505 ohne Impuls, `SliderDialog` rastet auf 50 und
  spielt Klick und Tick auf der Vibrator-Attrappe, ohne Tastenvibration still, Einstellungen und
  „Bitte nicht stören“, Stufen der Geräte), `EmojiMixRecentsTest` (6: höchstens 12, neueste
  zuerst, Wiederholung nach vorn, kaputte Einstellung; nur Bilder im Cache, keine Anfrage,
  gelöschtes Bild verschwindet; Tipp fügt über die Senke ein und rückt nach vorn; gesperrtes
  Feld fügt nichts ein; neue Mischung wird gemerkt, im Inkognito-Modus nichts; Löschen leert
  die Liste). `DesignEditorTest` (5) unverändert grün.
- Gegenproben (danach per `git checkout` zurückgesetzt): `AgentSlider` lässt jeden Wert durch
  `SliderDrag` (auch TalkBack) → `talkBackSetsExactValuesWithoutSnappingOrImpulses` rot;
  `EmojiMixRecents.recording()` ohne Inkognito-/Sperrprüfung → `aNewMixIsRecordedButNotInIncognitoMode`
  rot; `shown` ohne Cache-Filter → `theRowShowsOnlyCachedStickersAndLoadsNothing` rot.
- Gesamtlauf: `tools/dev.py agent-tests` grün (658 Tests in 81 Klassen, 0 Fehler, 0 übersprungen), darin alle
  Emoji-Mix-Tests (`EmojiMixPaletteTest`, `EmojiMixCommandTest`, `InputLogicTest.typedEmoji*`) und
  `DesignEditorTest`. `python3 -I scripts/docs_sync.py --check` grün.
- Nicht geprüft: Gerätetest (Stärke und Gefühl der Impulse, Fangzone mit echtem Finger, Tippen
  auf die Leiste eines Reglers: erreicht unter Robolectric nicht einmal einen unveränderten
  Material-Slider, P86), Farbwähler-Leisten nur kompiliert, nicht im Test bedient; Höhe der
  Reihe „Zuletzt gemischt“ in der Emoji-Ansicht; Einfügen in echte Apps. Kein Build, kein voller
  `upstream-tests`-Lauf, Lint nicht gelaufen (gemeinsam genutzte Maschine).
## Etappen 30 und 31

- Auftrag (Lead, 2026-11-13): 30 Diagnose-Seite, 31 Feinschliff Symbole malen (niedrige Befunde aus
  „Build 12: Prüfer zu Etappe 27“). Gebaut in einer Arbeitskopie, kein Prüfer-Review.
- 30 gebaut: `A/Diagnose.kt`, `A/SubtypeSwitchLog.kt`, `K/settings/screens/AgentDiagnoseScreen.kt`,
  `agent_diagnose_strings.xml`; Einträge in `MainSettingsScreen.kt` (nach „Erweitert“) und
  `SettingsNavHost.kt`; `HapticChain.deviceFor` jetzt `internal`; `SubtypeChoice.holds` meldet
  eine behaltene Wahl. Engine: vier Einzeilen-Hooks in `LatinIME` (P98). Der Sprachwechsel wird nur
  im Speicher gehalten (Grund, Zeit, Sprach-Tag, letzte fünf), ohne Paketnamen. Kein
  Schlüsselstatus auf der Seite, kein `FLAG_SECURE`.
- 31 gebaut: Tipp-Regel `C/InkDots.kt` mit `SymbolInk.onInkUp` und zwei Zeilen in
  `PointerTracker.onUpEvent` (Down nachholen, P96); `moveInk` zeichnet nach dem Verwerfen keine
  Spur (eine Zeile); Wortvorschlag im Fenster `SymbolDrawing.beforeSuggestionPick` (eine Zeile in
  `LatinIME.pickSuggestionManually`, P97); ausgegrauter Gestenschalter (`GestureTypingScreen.kt`);
  `DrawingPad` mit 4096 Punkten und Hinweis über 12 Striche. Befund `mUpTime`: nicht geändert,
  weil Upstream ihn nirgends setzt (gegen den Upstream-Commit geprüft, P95).
- Regel der Tipps und Abwägung: ARCHITECTURE → Symbole malen. Kalibrierung (Versuch auf dem JVM,
  nicht eingecheckt, Radius 0,3, Grenze 1,3, vor Schritt 4): erster Punkt von ÷ 390/400 und beide
  Punkte 380/400 angenommen; zufällige Tipps rund um andere Symbole 106/7200 als Punkt, fast alle
  nach nur dem ersten Strich (ein Strich) oder nach Pfeilen. Nach Schritt 4 nimmt
  `InkDotsTest` Tipps an den ÷-Stellen nach fertigen →, ←, ↔, ⇒, =, ≠, ≈, ~ in höchstens 5 % als
  Punkt (Test grün). Die volle Erkennung in Schritt 4 läuft nur für solche Kandidaten.
- Geprüft (JVM): `CT/InkDotsTest` (7: ÷ ≥ 95 % beider Punkte, Tipps abseits der Punkte eines
  Strichs, nach Symbolen ohne Striche ≤ 1 %, nach fertigen Strich-Symbolen ≤ 5 %, ohne
  Punkt-Symbole nie, eigenes „!“ auch nach Speichern und Lesen, frühere Punkte zählen nicht zum
  Strich), `InkRecognizerTest` 14 grün.
- Geprüft (Robolectric): `SymbolInkTest` 16 (neu: Tipp im Fenster schreibt erst das Symbol, dann
  den Buchstaben mit Tastendruck und Loslassen; Tipp nach → ist Buchstabe; ohne ÷ ist der Tipp an
  der ÷-Stelle Buchstabe; keine Spur nach Verwerfen durch zweiten Finger; ÷ mit zwei Tipps weiter
  ÷). `tooManyStrokesAreNoSymbol` bekam statt Tipps kurze Striche als Eingabe (Tipps sind jetzt
  Buchstaben), die Assertions sind unverändert. `SymbolSettingsScreenTest` 7 (neu: Gestenschalter
  ausgegraut mit Hinweis, Klick ändert nichts, eigener Wert bleibt, Optionen weg, Ausblendzeit
  bleibt; ohne Malen normal; Malfeld: 12 Striche gehen, der 13. sperrt „Weiter“ mit Hinweis, „Neu
  malen“ hebt ihn auf; 4200 Bewegungen zeigen „Zu lange gemalt“). `DiagnoseScreenTest` 6 (Werte mit
  Test-Vibrator, Sprachbefehl als Grund, echte Paartabelle, keine Anfrage ohne Tipp, keine
  Geheimnisse aus Zwischenablage und Einstellungen auf der Seite oder in der Kopie, kein
  `FLAG_SECURE`; „Kopieren“ = genau die angezeigten Werte; „Test“ spielt einmal; „gstatic
  erreichbar?“ = genau ein GET an www.gstatic.com ohne Cookie/Authorization, Bild nicht im Cache;
  gesperrtes Netz → „nicht erreichbar: Netzwerkfehler“; Eintrag in der Hauptliste).
  `InputLogicTest.symbolDraw*` neu 2 (Vorhersage im Fenster kommt nach dem Symbol; Korrektur des
  Worts davor ersetzt es, Symbol dahinter), `InputLogicTest.subtypeSwitch*` 3 (Tastatur vs. System,
  kein Eintrag ohne Wechsel, Sprachtaste; Befehl und behaltene Wahl bei zwei Neustarts als ein
  Eintrag; App-Hinweis, Ende des Hinweises, Sprache pro App).
- Gegenprobe (alle Korrekturen in einem Lauf zugleich zurückgenommen, danach wiederhergestellt):
  Down-Nachholen in `PointerTracker`, `moveInk`-Zeile, `beforeSuggestionPick`, `internalSwitch`,
  `expectFromStart`, `onKept`, Schritt 4 in `InkDots`. Rot wurden genau die neuen Tests:
  `InkDotsTest` (Strich-Symbole), `SymbolInkTest` (Tipp im Fenster, Tipp nach →, Punkte nur mit
  Punkt-Symbolen, keine Spur), `symbolDrawPredictionPicked…`, alle 3 `subtypeSwitch*`; die übrigen
  blieben grün. Eine Zuordnung je Korrektur gibt es damit nicht.
- Gesamtläufe: `InputLogicTest` komplett 167 Tests, nur der geerbte Fehler
  `insertLetterIntoWordHangulFails`; `SubtypeChoiceTest` 6, `HapticChainTest` 5 grün.
  `tools/dev.py agent-tests`: 656 Tests, 1 Fehler: `SpaceGesturesTest.defaultsEqualTheBehaviorBeforePerGestureSettings`
  fand `emoji_max_sdk` in den Einstellungen (geschrieben von `SupportedEmojis.load` aus der
  Hintergrund-Coroutine in `App.onCreate`, ein Wettlauf mit dem Leeren der Einstellungen im Test,
  nicht von diesen Etappen); allein wiederholt grün, ebenso `DiagnoseScreenTest` 6.
  `tools/dev.py core-tests` 231/0. Nicht gelaufen: `upstream-tests`, `lint`, Build (geteilte
  Maschine, macht der Lead).
- Nicht geprüft: kein Gerätetest (Tipp-Regel mit echten Fingern, Haptik-Stufe und „Test“ auf dem
  Xiaomi, echter Sprachwechsel durch MIUI, echte Erreichbarkeit von www.gstatic.com, Kopieren in
  echte Apps); kein Prüfer-Review der Hooks in `LatinIME` und `PointerTracker` (Pflicht).
  Der Punkt-Bound des Malfelds ist nur über den Hinweis geprüft, nicht über die Punktzahl.
- Prüfer und Korrekturen (2026-11-13): Ein lesender Engine-Prüfer las 30/31 (Stand `e083b61`),
  zwei mittlere und fünf niedrige Befunde; korrigiert in einer Arbeitskopie, nicht gepusht.
  - M1 Zwei Daumen im Wartefenster: Daumen B setzte auf, bevor der Tipp von Daumen A (Tinte)
    losließ; `startsInk` verwarf die ganze Zeichnung und A tippte nichts. Jetzt
    `SymbolInk.onSecondFinger`: Ist As Strich noch ein Tipp (≤ 10 dp), wird das Symbol sofort
    geschrieben und A über `PointerTracker.inkTapBecomesKey` ein normaler Tastendruck an seiner
    Aufsetzstelle; nur ein echter Strich wird verworfen (P104). Tests
    `SymbolInkTest.twoThumbsInThePauseTypeBothLettersAfterTheSymbol` (A hebt zuerst ab: Symbol, a, b)
    und `…KeepTheirOrderWhenTheSecondLiftsFirst` (B zuerst: weiter Symbol, a, b; A einmal gedrückt).
    `secondFingerDropsTheDrawingAndIsHandledAsUsual` lässt den ersten Finger jetzt vor dem zweiten
    21 px weit ziehen (ein echter Strich); ohne das wäre er nach der neuen Regel ein Tastendruck.
    Seine Assertions sind unverändert.
  - M2 Punkt-Zone zu groß: statt eines Kreises mit 0,3 Symbolgrößen jetzt in Richtung des Punkts
    höchstens 0,12 seitlich und 0,25 näher oder weiter, ein schräger Strich bis 20° gerade gedreht
    (ohne Drehung fiel der bestehende ÷-Test mit ±8° Neigung auf 263/300). Messung mit festem Seed
    (`InkDotsTest`, Tastatur 10 × 36 dp, Reihen 55 dp, Striche über 3–6 Tasten, Tipps auf alle
    Tasten der Nachbarreihen ±8 dp): 826/8000 Tipps werden Punkt, vorher 1972/8000; was bleibt, ist
    die Taste genau über oder unter der Mitte (die Abwägung bleibt). ÷ auf diesen Maßen 294/300 mit
    beiden Punkten, in umgekehrter Reihenfolge ebenso 294/300; der bestehende verzerrte ÷-Test 297
    erster Punkt, 294 beide (Grenze ≥ 95 % unverändert). Die übrigen Raten: nach Symbolen ohne
    Striche 0/1720, nach fertigen Strich-Symbolen 0/960. Nicht umgesetzt, weil sie nicht trägt: die
    vorgeschlagene dritte Bedingung „Strich plus Tipp gleicht ÷ klar besser als –“. Mit `$P` ist sie
    schief: Strich plus Tipp darüber ÷ 0,45 vor – 0,66, darunter – 0,65 vor ÷ 0,89, also wäre jeder
    erste Punkt unter dem Strich ein Buchstabe. Auch mit Teilvorlagen (Strich plus ein Punkt) und
    Faktor 1 nahm sie mit unterem Punkt zuerst nur 185/300 ÷ an und sortierte kaum Buchstaben aus
    (809 statt 827/8000 im Versuch, nicht eingecheckt); Faktor 1,5 bzw. 2 nahm unten zuerst 1 bzw. 0
    an. Neue Tests: `lettersBesideTheMiddleOfADashAreLetters` (Nachbartasten der Mitte in beiden
    Nachbarreihen Buchstaben, die Taste genau darüber Punkt), `lettersTappedAroundADrawnDashAreRarelyDots`
    (≤ 12 %), `aDivisionSignDrawnOverTheKeysKeepsBothDots` (beide Reihenfolgen ≥ 95 %).
  - N1 Der nachgeholte Down nahm die Taste an der Up-Stelle; ein Tipp, der bis 10 dp auf die
    Löschtaste rutschte, löschte. Jetzt die Aufsetzstelle (`mInkDownX/Y`). Test
    `aTapThatSlidesALittleTypesTheKeyWhereItTouchedDown`.
  - N2 Ein in Schritt 4 abgelehnter Tipp rechnete zwei volle Erkennungen im Hauptthread.
    `InkRecognizer` merkt sich die letzte Zeichnung mit Ergebnis, und `SymbolDrawing` gibt `InkDots`
    seinen eigenen Erkenner; das Schreiben danach rechnet nicht neu. Zähler `recognitions`; Tests
    `InkDotsTest.aTapThatIsNoDotIsRecognizedOnceAndTheWrittenDrawingIsFree` und
    `InputLogicTest.symbolDrawTapInThePauseThatIsNoDotMatchesTheDrawingOnce` (echte Verdrahtung, 1
    statt 2; die Zeichnung ist verschoben, weil derselbe Pfeil aus einem anderen Test der Klasse
    sonst schon im Merker läge).
  - N3 „Behalten“ wurde bei jedem Neustart notiert, auch wenn die App gar nicht umgeschaltet hätte.
    Jetzt nur, wenn `getSubtypeForLocales` einen anderen Subtyp liefert. Gefragt wird mit dem neuen
    Parameter `peek` (Upstream-Datei `SubtypeUtils.kt`, zwei Zeilen), denn der normale Aufruf
    setzt `overriddenByLocale` und schaltete später zurück (P98). In `LatinIME` bleibt es die eine
    bestehende Prüfung, sie bekommt nur die Abfrage als dritten Wert. Test
    `InputLogicTest.subtypeSwitchLogNotesAKeptChoiceOnlyWhenTheFieldWouldHaveSwitched` (ohne
    Hinweis und mit spanischem Hinweis kein Eintrag, mit deutschem einer; danach Sprachtaste und
    Feld ohne Hinweis: keine Rückschaltung).
  - N4 Die Diagnose-Seite baute alle Abschnitte bei jeder Neuzusammensetzung neu, samt Auflisten
    der Wörterbuch-Dateien im Hauptthread. Jetzt einmal, „Symbole malen“ über `Dispatchers.IO`.
    Test `DiagnoseScreenTest.theSectionsAreBuiltOnceAndTheDictionaryFilesListedOffTheMainThread`
    (eine Abfrage trotz gstatic-Prüfung, nicht im Hauptthread).
  - N5 Das Malfeld meldete schon bei genau 4096 Punkten „Zu lange gemalt“, die Tastatur nimmt 4096.
    Jetzt nimmt das Feld bis 4097 auf und meldet erst über 4096. Test
    `SymbolSettingsScreenTest.drawingPadTakesExactlyAsManyPointsAsTheKeyboard` (4096 gehen, 4097
    nicht). Damit ist der Punkt-Bound jetzt auch über die Punktzahl geprüft.
  - Bewusst unverändert, dokumentiert in ARCHITECTURE → Symbole malen: der Randfall eines
    Wortvorschlags im Fenster bei einbuchstabiger Vorhersage bzw. Satzzeichen-Leiste; langes Halten
    eines Buchstabens im Fenster tippt beim Loslassen den Grundbuchstaben (Tinte hat keinen
    Langdruck-Timer).
  - Gegenproben: Alter `PointerTracker` ganz: rot genau die beiden Zwei-Daumen-Tests und der
    Rutsch-Test. Nur die Zeile der Aufsetzstelle zurück: rot nur der Rutsch-Test. Alte
    `InkDots`/`InkRecognizer` (nur mit Zähler und Konstruktor, damit der Test übersetzt): rot genau
    die beiden Buchstaben-Tests (Taste 3 in Reihe 1 Punkt; 1972/8000) und der Zähler-Test (2 statt 1).
    In einem Lauf zugleich der Merker aus, `onKept` ohne Bedingung, alte Diagnose-Seite und altes
    Malfeld: rot genau die vier neuen Tests dazu (N2 App, N3, N4, N5), die übrigen grün.
  - Läufe: `SymbolInkTest` 19, `SymbolSettingsScreenTest` 8, `DiagnoseScreenTest` 7,
    `SubtypeChoiceTest` 6, `InputLogicTest.symbolDraw*` und `subtypeSwitch*` zusammen 17, alle grün.
    `tools/dev.py core-tests` 235/0. `tools/dev.py agent-tests` 704 Tests, 1 Fehler: wieder
    `SpaceGesturesTest.defaultsEqualTheBehaviorBeforePerGestureSettings` (`emoji_max_sdk`, derselbe
    Wettlauf wie oben, nicht von diesen Korrekturen); allein wiederholt 7/7 grün. Nicht gelaufen:
    `upstream-tests`, `lint`, Build
    (geteilte Maschine).
  - Nicht geprüft: kein Gerätetest (zwei Daumen, Punkt-Zone mit echten Fingern); kein
    Prüfer-Review der neuen Änderungen in `PointerTracker` (`startsInk`, `inkTapBecomesKey`,
    Aufsetzstelle), `LatinIME` (dritter Wert der `holds`-Prüfung) und `SubtypeUtils.kt` (Pflicht).

## Zusammenführung der Runde (Etappen 28–33 ohne 29)

- Etappen 30/31 nach 33 gemergt: Die Diagnose-Seite nutzte noch die alte `HapticChain`-API
  (`Direction`); angepasst an `Feel` (`Diagnose.chain`): Rastpunkt-Tick und letzter Rastpunkt mit
  je eigener Stufe (der letzte braucht `quick_rise`/`thud` und kann tiefer liegen), „Test“ spielt
  den letzten Rastpunkt. `DiagnoseScreenTest` an die neuen Texte angepasst (gleiche Prüfungen,
  zusätzlich die Stufe des letzten Punkts) und grün.
- Prüfer (lesend) zu `51ca775` (28, 32): kein hoher Befund. Behoben (mittel): Ein Bereichsende
  neben einer runden Rast war per Ziehen nicht erreichbar (Vibrationsdauer −1 = Systemstandard,
  Tastenton −0,01, Zwischenablage-Größe 1001 = kein Limit). Runde Rasten in der Fangzone eines
  Endes oder des Standardwerts entfallen, und am Bereichsende gewinnt immer das Ende. Test
  `SliderFeelTest.anEndNextToARoundValueIsReachedByDragging` (Gegenprobe ohne die Korrektur rot);
  die Erwartung der Rasten von −1..100 ist entsprechend ohne 0. Offen, niedrig: Tipp auf die
  Leiste am Gerät ungeprüft; jedes Merken in „Zuletzt gemischt“ lädt die Einstellungen neu
  (`Settings.reloadOnChanged`); bis zu 12 Dateiprüfungen im Hauptthread; Testlücken (gesperrt,
  No-Learning beim Merken).
- Agent-Tests auf dem Stand vor 30/31 (9363dc3): grün.
## Etappe 29 (RGB-Überarbeitung)

Auftrag des Owners vom 2026-11-13 (ROADMAP 29a–29d mit Referenzbildern; Nachträge: alle sechs
Muster bewegt und Pflicht, Muster je Element wählbar mit „Gleiches Muster überall“ als Vorgabe).
Gebaut in einer Arbeitskopie, ohne Prüfer (folgt durch den Lead), ohne Gerätetest.

- **29a Seite:** große Live-Vorschau oben (runde Ecken), Karten je Gruppe, Muster als
  Bildergalerie, Kurven-Editor, Wahl des Elements. Geprüft in Robolectric
  (`RgbSettingsScreenTest`: alle bisherigen Optionen speichern weiter, Kurve per Touch, eigene
  Looks, bewegte Vorschau aller sechs neuen Muster) und durch Ansehen der Bilder
  `app/build/agent-previews/rgb-settings-top.png` und `rgb-settings-curve.png`.
- **29b Weichheit:** gemessen in `RgbPatternsTest`: größter Sprung zwischen benachbarten Werten
  bei 96 Spalten (von 255) Rauten 12, Raster 11, Höhenlinien 19, Lamellen 22 (ohne ihre gewollte
  Kante), LED 25, Tinte 43; je Bild bei 30 s Dauer alle Muster höchstens 3, Lamellen an der
  wandernden Kante 8. Regenbogen: zweite Differenz der Kanäle bei 3°-Schritten 3 statt 13 (HSV).
  Rot–Blau in OKLCH heller und farbiger als in sRGB. Render-Test: weiches Licht in der Taste
  entspricht dem gerechneten Raster (±4 je Kanal), Kantensprung zwischen q und w kleiner als ein
  Drittel des Sprungs bei einfarbigen Tasten.
- **29c Muster:** sechs Texturmuster, deterministisch, bewegt (Kern- und Vorschau-Test), mit
  Merkmalstests (Tinte mit dunklen und hellen Flächen, Lamellen mit Farbwechsel > 90° an der
  Kante, Raster mit dunklen Ecken und Schraffur auf der Taste, LED-Blende auf Tasten und im
  Spalt, Kacheln nahtlos). Selbst mit den Referenzbildern verglichen (Bilder unten): Rauten,
  Lamellen, Raster, LED-Punkte und Höhenlinien kommen den Vorlagen nahe; die Tinte ist weicher
  und gröber als die Vorlage, weil das Farbfeld nur im 48er-Raster gerechnet wird (schärfere
  Ränder zeigten Blöcke, P93). Ein Kachel-Versuch für feinen Rauch sah wie Risse aus und wurde
  verworfen.
- **29d Kurve:** `RgbCurveTest` (Punkte, kein Überschwingen, keine Sprünge, Grenzen, Text,
  Vorlagen, Migration aller fünf alten Verläufe aus dem Text von Etappe 26, eigene Looks), Vorlagen
  gegen die alten Formen (Sägezahn und An- und Abstieg exakt, Sinus ≤ 0,02, Dreieck ≤ 0,03,
  Stufen außerhalb der 1-%-Anstiege exakt auf drei Nachkommastellen). Compose-Test: Tippen fügt
  hinzu, Ziehen verschiebt, Ende nur senkrecht, langes Drücken und Hinausziehen entfernen, „+“ und
  „Punkt entfernen“, Vorlagen, Stufen-Regler. Annahme zur Bedeutung der Achsen ist mit dem Owner
  noch zu bestätigen.
- **Kosten je Bild** (`RgbPatternsTest.oneFrameOfEachPatternFitsTheBudget`, JVM des geteilten
  Testrechners, 1634 Werte): Wellen 0,19–0,27 ms, Rauten 0,37, Lamellen 0,36, LED 0,35,
  Raster 0,46, Höhenlinien 0,67, Tinte 1,03 ms; Kacheln einmalig 21 ms (Rauten) und 38 ms
  (Höhenlinien). Nicht gemessen: Telefon, GPU, Akku.
- **Befehle:** `python3 tools/dev.py core-tests`-Äquivalent (`:agent-core:test`): 245 Tests,
  0 Fehler. RGB-App-Tests (`--tests 'helium314.keyboard.agent.Rgb*'`): 30 Tests, 0 Fehler.
  Agent-Tests (dieselben Filter wie `python3 tools/dev.py agent-tests`): 644 Tests, 0 Fehler
  (9 min 48 s, zwei Worker). Volle Upstream-Suite nicht lokal (geteilter Rechner; GitHub-CI).
  `python3 tools/dev.py build`: erfolgreich (Debug-APK unter `artifacts/`, nicht versioniert).
  `python3 -I scripts/docs_sync.py --check`: grün.
- **Geändert am Upstream:** nur eine Zeile in `KeyboardView.java` (`drawOverBackground`), die
  Datei war schon geändert.
- **Bilder** (nicht im Repo): `app/build/agent-previews/rgb-keyboard-{ink,diamonds,slats,hatch,led,topo,own-looks}.png`,
  `rgb-preview-*.png`, `rgb-settings-*.png`, `agent-core/build/rgb-previews/*.png`.
- **Nicht geprüft:** jedes Gerät (Aussehen, Flüssigkeit, Bildkosten, Akku, TalkBack im
  Kurven-Editor), Android unter 10 (Shader-Verhalten des alten Renderers, P90), das Ziehen mit
  echten Fingern, Lesbarkeit über sehr feinen Mustern am Gerät.

## Etappe 35: Tolerantere Emoji-Vorschläge

- Gebaut (eigener Branch `ccr-6e6a4bdd-hhrd6w`, abgezweigt von `claude/build-12-completion-3unh51`
  eef5254): lokale CLDR-Stichworttabelle (`emoji_keywords.bin`, Generator reproduzierbar, Summen in
  `docs/BUILD.md`), Matcher `C/EmojiKeywords.kt` mit `C/EmojiSynonyms.kt`, Anbindung
  `A/EmojiSuggestions.kt`, Haken in `Suggest.kt`. Vom Owner gewählte Fälle: Wortformen,
  Groß/klein und Umlaute, Wortanfänge, Tippfehler, Deutsch/Englisch gemischt, Synonyme; höchstens
  zwei Emojis hinter den ersten zwei Wörtern.
- Geprüft (JVM): `CT/EmojiKeywordsTest` mit echten Fällen (Katzen, Mäuse, KAESE, Schmetterl,
  Kafee, Hnud, party, geil, gatos; Funktionswörter und häufige Wörter leer; „Tag“/„Gift“ als
  deutsches Wort ohne englische Treffer; Format, Faltung, Stamm, Editierabstand).
- Geprüft (Robolectric): `SuggestTest.emoji*` (Platz hinter den ersten zwei Wörtern, nie
  Autokorrektur, getipptes Wort in der Mitte, Zählung mit HeliBoards Emojis, Sprache des
  Wörterbuchs, keine Vorhersagen, keine Tippfehler bei echten Wörtern) und
  `InputLogicTest.typedEmojiSuggestions*` (echter Pfad InputLogic → Suggest; aus bei Schalter aus,
  Inkognito, `IME_FLAG_NO_PERSONALIZED_LEARNING`, Passwortfeldern und gesperrtem Gerät; nichts wird
  getippt).
- Gemessen (Build-Rechner, JVM, nicht das Telefon): Suche im Mittel 7–12 µs, p99 50–120 µs je
  Tastendruck über 303 Tastendrücke; Laden der Tabelle 125–135 ms (warm), einmalig auf einem
  Hintergrund-Thread; laut Prüfer etwa 5 MB Heap insgesamt.
- Prüfer: zwei Runden. Runde 1: kein hoher Befund; mittel behoben: Rangfolge (benanntes Emoji
  zuerst), Fehltreffer bei häufigen Wörtern (Teilwörter mehrteiliger Stichwörter nur exakt,
  mehr Funktionswörter), deutsch/englische Homographe; niedrig behoben: Ladegrenze im Test,
  Sperrabfrage höchstens alle 2 s, Endung „-ungen“, Test „getipptes Wort in der Mitte“.
  Runde 2: neuer mittlerer Befund behoben (englische Wörterbuchwörter beim mehrsprachigen Tippen:
  jetzt fragt die Sprache des Wörterbuchs, das das Wort kennt), „-chen“ nur an längeren Wörtern.
- Bewusst offen (niedrig): ein beliebtes, nur lose passendes Emoji kann vorn stehen („Hut“ → 🥳
  vor 🤠, „happy“ → 😂); deutsche Stamm-Fehltreffer wie „Fall“ → 🪤; bis zu 2 s nach dem Sperren
  noch Emojis; ein fehlgeschlagenes Laden der Tabelle wird bis zum Neustart nicht wiederholt;
  Gestenschreiben bekommt die neuen Treffer nicht.
- Gesamtläufe auf 6abe9ac: `core-tests` grün, `agent-tests` grün, `build` grün, `lint` grün,
  `upstream-tests` 860 Tests mit genau den 7 bekannten Fehlern (5 Baseline, `XLinkTest.layoutsLinksInternal`
  und `otherLinks` mit 403 vom Netzwerkfilter). Nicht geprüft: Gerätetest (Trefferqualität beim
  echten Tippen, Ladezeit und Speicher auf dem Telefon).

## Etappe 29: Prüfer (lesend) und Sofort-Korrektur

- Prüfer zu `b2783bb`: Absturz (mittel) beim Ziehen eines eingeklemmten Kurvenpunkts:
  `RgbCurve.move` rief `coerceIn` mit Untergrenze > Obergrenze (1 ulp bei Nachbarn im Abstand
  2 × `MIN_GAP`), die Ausnahme in der Zeiger-Coroutine hätte Einstellungen und Tastatur beendet.
  Behoben: Bei leerem Bereich bleibt der Punkt stehen. Test
  `RgbCurveTest.aSqueezedPointCanBeDraggedWithoutACrash` (751 echte Fälle; Gegenprobe ohne Fix:
  `IllegalArgumentException`). `:agent-core:test` grün.
- Die klötzchenhafte Live-Vorschau im Bild der Einstellungsseite kommt laut Prüfer von Robolectric
  (SDK 28 setzt den Filter eines `BitmapShader` fest auf aus), nicht vom Code; der Tastatur-Test
  mit SDK 36 ist weich. Die übrigen Befunde (Kacheln auf dem UI-Thread, Kachel-Cache zu klein,
  Vorschaubilder bei jeder Änderung neu, Filter ab API 33 ausdrücklich setzen, Speicher,
  TalkBack im Kurven-Editor, langes Drücken löscht sofort) werden in einer eigenen Korrektur
  behoben.
- Lokaler Agent-Lauf auf ceca94d: 698 Tests, 84 Fehler, alle `ZipException` beim Laden von
  Klassen, weil der Lead währenddessen `agent-core` neu baute (Infrastrukturabbruch, kein
  Befund). Maßgeblich ist der GitHub-Lauf.
- Korrektur der übrigen Prüfer-Befunde (eigene Arbeitskopie, ohne Gerätetest, ohne neuen Prüfer):
  - **M1 Kacheln auf dem UI-Thread:** `RgbTiles` (in `A/RgbTexture.kt`) macht die Kacheln auf
    einem Hintergrund-Thread; Zeichnen fragt nur nach (`ready`, blockiert nie) und zeichnet bis
    dahin ohne Detail, danach zeichnen Tastatur und Vorschau über einen Zuhörer neu;
    `RgbLighting.load` bestellt die Kacheln schon beim Lesen der Einstellung. Test
    `RgbTilesTest.drawingNeverWaitsAndTheTileIsMadeOffTheMainThread` (zurückgehaltener Executor:
    Zeichnen ohne Kachel, kein Bau auf dem Main-Thread, Bau auf einem anderen Thread, Zuhörer auf
    dem Main-Thread, danach Kachel da) und `theRealExecutorIsABackgroundThread`. Gegenprobe:
    Kachel wieder beim Zeichnen gebaut → „no tile before it is made“ schlägt fehl.
  - **M2 Galerie und Cache:** Cache hält alle fünf Kachel-Muster
    (`RgbTilesTest.theCacheHoldsEveryTiledPatternAndNothingIsMadeTwice`). Galeriebilder hängen
    nur an Muster und Farben, entstehen auf `Dispatchers.Default`, nach der ersten Runde erst
    nach 250 ms Ruhe, und werden gemerkt. Test
    `RgbSettingsScreenTest.theGalleryIsNotRebuiltWhileACurvePointIsDragged` (12 Zwischenstände
    eines gezogenen Punkts: kein neues Bild; andere Farben: neue Bilder, keine neue Kachel).
    Gegenprobe: Kurve im Schlüssel → 24 statt 12 Bilder, Test schlägt fehl.
  - **L1 Speicher:** Cache ohne Pixel-Array (nur Bitmap und Mittelfarbe), geleert bei
    ausgeschalteter Beleuchtung und über `LatinIME.onTrimMemory` → `RgbLighting.onTrimMemory`
    (`theTilesAreDroppedWhenTheLightIsOffOrMemoryRunsLow`, `aTileMadeBeforeAClearIsNotKept`).
  - **L2 Einfarbige Tasten:** nur noch die Lage der Kachel, kein Raster
    (`RgbLightingRenderTest.solidKeysComputeNoGridUnderTheKeys`; Gegenprobe ohne Fix: „no grid
    under solid keys“ schlägt fehl).
  - **L3 Filter:** alle `BitmapShader` über `RgbTexture.bitmapShader`, ab API 33
    `FILTER_MODE_LINEAR` (P105). `theNewPatternsMoveInThePreview` und der neue
    `thePreviewLightIsSmoothLikeTheGrid` laufen mit SDK 36: Vorschau gegen das bilineare Raster
    höchstens 4 je Kanal über 34 Pixel der Leertaste, gegen Blöcke bis 32. Gegenprobe mit SDK 28
    (Robolectric zeichnet ungefiltert): schlägt fehl (8 statt höchstens 4). Dass gerade das
    Setzen des Filtermodus den Unterschied macht, zeigt der Test nicht: Robolectric mit SDK 36
    filtert auch über die Paint-Flagge; nur am Gerät prüfbar.
  - **L4 Allokationen:** `RgbOverlay.transform` schreibt in ein festes Feld (ohne `Quad` und
    Closure), Shader je Taste in `SparseArray` (`RgbPatternsTest.theTileMatrixIsReusedAndItsDriftRepeats`).
  - **L5 Sprung im Fluss:** `RgbEngine.flow` bricht an `RgbPatterns.flowPeriod` um, wo sich das
    Farbfeld genau wiederholt (P107); die Phase verliert ab 10⁶ nur ganze `DRIFT_PERIOD`.
    Tests `theFlowRepeatsExactlyAtItsPeriod` (größte Abweichung nach einer Periode 2·10⁻⁴, Tinte)
    und `noJumpAcrossTheWrapOfTheFlow` (alle Texturen, beide Richtungen, höchstens 8 je Bild bei
    30 s; Phase über 10⁶ ohne Sprung in Farbe und Kachel). Gegenprobe mit dem alten Umbruch bei
    4096: Tinte springt um 197.
  - **L6 Kurven-Editor:** langes Drücken wählt nur noch, entfernt nichts; TalkBack-Aktionen
    hoch, runter, links, rechts (Enden nur hoch, runter) und entfernen für den gewählten Punkt;
    gewählter Punkt mit `rememberSaveable`; Galerie bekommt `look.reverse`; Kommentare berichtigt.
    Tests `theCurveIsEditedByTouch` (geändert: langes Drücken lässt 3 Punkte, „Punkt entfernen“
    entfernt) und `theSelectedPointHasTalkBackActions`. Gegenprobe mit altem Langdruck: „a long
    press removes nothing“ schlägt fehl. TalkBack selbst nicht am Gerät geprüft.
  - Sichtbar für den Owner (bleibt, steht in ANLEITUNG und Release-Notes): alte Einstellungen
    ohne `keys=` laufen weich; „Jede Taste einfarbig“ holt das alte Bild zurück.
  - **Befehle:** `python3 tools/dev.py core-tests`: 276 Tests, 0 Fehler. RGB-App-Tests
    (`--tests 'helium314.keyboard.agent.Rgb*'`): 39 Tests, 0 Fehler (Render 22, Seite 12, Kacheln 5). `python3 tools/dev.py agent-tests`:
    704 Tests, 1 Fehler:
    `SpaceGesturesTest.defaultsEqualTheBehaviorBeforePerGestureSettings` (leere Einstellungen
    erwartet; dieselbe Stelle wie der bekannte Wettlauf mit `SupportedEmojis.load`, siehe „Etappen
    30 und 31“; allein wiederholt grün; die Ursache in diesem Lauf nicht nachgelesen). Kein
    Build, keine volle Upstream-Suite. `python3 -I scripts/docs_sync.py --check`: grün.
- Rückmeldung des Owners zu Build 14 (Xiaomi: Ruckeln im RGB-Menü, besonders beim Kurven-Editor;
  Verzögerungen der Tastatur), in derselben Arbeitskopie umgesetzt, ohne Gerätetest:
  - **Raster im Hintergrund:** `RgbTexture` rechnet das Raster auf dem Thread `rgb-light` aus
    einer Kopie der Engine, doppelt gepuffert; der UI-Thread übernimmt nur fertige Raster und
    bestellt neue nur bei Änderung (stehende Muster: keins je Bild). 30 Bilder/s sind schon
    Vorgabe. Tests: `RgbTilesTest.drawingNeverWaitsAndTheTileIsMadeOffTheMainThread` (auch das
    Raster nicht beim Zeichnen), `RgbLightingRenderTest.stillPatternsComputeNothingPerFrame`
    (statischer Regenbogen 0 Raster in 10 Bildern, Welle eins je Bild, nicht auf dem
    Main-Thread), `RgbFrameStatsTest.aCopiedEngineLightsLikeTheOriginal`. Gegenproben: Raster
    wieder beim Zeichnen → „the grid is not computed while drawing either“ schlägt fehl; immer
    neu bestellen → statischer Regenbogen 10 statt 0 Raster, schlägt fehl. Alle Pixeltests
    (Weichheit gegen das bilineare Raster ±4, Texturen, eigene Looks) laufen unverändert auf dem
    Hintergrund-Raster (P108).
  - **Kurven-Editor:** Zwischenstände nur für die Vorschau (`draft`), Seite nicht neu
    zusammengesetzt, Editor zeichnet den Punkt selbst, Palettentabellen geteilt
    (`RgbFrameStatsTest.enginesWithTheSameColoursShareTheirPaletteTable`). Test
    `RgbSettingsScreenTest.draggingACurvePointDoesNotRecomposeThePage`: 24 Bewegungen in 28
    Bildern, Seite 1-mal (beim Loslassen), Vorschau 2 Engines, während des Haltens 0-mal. Gegenprobe
    mit dem alten Weg (Zwischenstand in die Seite): „no page composition while dragging“ schlägt
    fehl (1 statt 0).
  - **Selbstmessung:** `RgbLighting.frameWork()` (`RgbFrameStats`, letzte 5 s: Licht auf dem
    UI-Thread, ganzes Zeichnen der Tastatur über den neuen Hook `endDraw` in
    `KeyboardView.onDrawKeyboard`, Raster im Hintergrund). Tests
    `RgbFrameStatsTest.averageAndMaximumOverTheLastSeconds`, `uiThreadLightingWorkPerFrame`
    (misst über die API). Nicht auf der Diagnose-Seite angezeigt (Auftrag).
  - **Messung (JVM, Robolectric-Software-Zeichnen, nicht das Telefon)** mit
    `uiThreadLightingWorkPerFrame`, 60 Bilder ohne Pause, alle zwölf Muster, Tasten, Hintergrund und
    Beschriftung leuchten: Vorbereitung je Bild auf dem UI-Thread vorher (Raster auf dem
    UI-Thread) 0,15–0,9 ms im Mittel (Tinte 0,91, Höhenlinien 0,57), jetzt 0,03–0,20 ms (Tinte
    0,07); Raster im Hintergrund 0,11–0,9 ms (Tinte 0,89). Das Zeichnen des Lichts durch die
    Tastenmasken bleibt auf dem UI-Thread: hier 2,5–6 ms je Bild, Lamellen und Raster 17–18 ms,
    ganzes Zeichnen der Tastatur 7–45 ms, vorher wie nachher (Software-Rastern; am Telefon
    rastert die GPU). Ob das am Telefon ruckelt, zeigt erst `frameWork()` auf dem Gerät.
  - Nicht geprüft: jedes Gerät (Flüssigkeit beim Ziehen und Tippen, echte Bildkosten mit GPU,
    Akku); das erste Bild ohne Licht und das um ein Bild verspätete Licht nicht angesehen.
  - **Befehle auf dem Endstand:** `python3 tools/dev.py core-tests`: 279 Tests, 0 Fehler.
    RGB-App-Tests: 42 Tests, 0 Fehler (Render 24, Seite 13, Kacheln 5).
    `python3 tools/dev.py agent-tests`: 724 Tests, 0 Fehler (10 min 32 s). Kein Build, keine
    volle Upstream-Suite, kein Prüfer für den neuen Hook in `KeyboardView.java`.
    `python3 -I scripts/docs_sync.py --check`: grün.

## Diagnose: Kosten der RGB-Beleuchtung (Rückmeldung zu Build 14)

- Der Owner meldete am Telefon Verzögerungen der Tastatur und Einbrüche im RGB-Menü. Die
  Korrektur (`b9b1bfe`, `c1fd67b`) rechnet Raster und Kacheln im Hintergrund; auf der JVM bleibt das
  Zeichnen des Lichts durch die Tastenmasken der größte Posten (2,5–6 ms, gedrehte Kachel 17–18 ms
  in Robolectric-Software). Ob das am Telefon (GPU) reicht, zeigt erst eine Messung dort.
- Gebaut: Abschnitt „RGB-Beleuchtung (letzte 5 s mit Licht)“ auf der Diagnose-Seite aus
  `RgbLighting.lastFrameWork()` (`RgbFrameStats.summaryOfLastActivity`: die 5 s vor dem letzten
  Eintrag, auch wenn die Tastatur jetzt verborgen ist): gemessene Bilder, Licht im UI-Thread,
  ganzes Zeichnen der Tastatur, Raster im Hintergrund (jeweils Ø und max). Tests:
  `RgbFrameStatsTest.theLastActivityIsSummedUpAlsoLaterOn`, `DiagnoseScreenTest` (Zeile ohne
  Messung) grün.

## Etappe 36 (Erkennung Symbole malen)

- Auftrag (Lead, dringend, Rückmeldung des Owners zu Build 14 am Xiaomi): (1) ein Tipp übernimmt
  das Symbol bis dahin, der Rest wird ein neues Zeichen; (2) ⇒ wird zu ≠; (3) Zeichen werden oft
  nicht erkannt; (4) die Eingabe „glitcht“. Dazu drei niedrige Befunde des Prüfers zu `057a6d5`
  (N-a, N-b, N-c). Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Gebaut (Kern): `C/InkTiming.kt` (`InkTap`: Tipp unter 4 dp; `InkPace`: Pause 900 ms, dann
  2,5 × Median der letzten neun Lücken, 600–1500 ms), `C/PersonalInkSymbols.kt` (persönliche
  Vorlagen, 5 je Symbol, 80 Symbole, Format der eigenen Symbole), `InkRecognizer` mit Richtungs-
  und Strukturterm (`InkCloud.angles`, `lineCount`, `dotCount`, `Tuning`), Drehung nur für nahe
  Vorlagen, `CUTOFF`, neue Schwellen 1,8 / 2,3 / 2,6; `InkSymbols` 105 statt 73 Vorlagen
  (Fingervarianten), `OwnInkSymbols.encode/parse` mit Grenzen als Parameter.
- Gebaut (App): `SymbolInk` (neue Tipp-Regel, Pause nach Tempo, nur Lücken vor echten Strichen
  zählen, `Sink.onWaiting`, `takeWaiting`, `startsInkOn`), `SymbolDrawing` (Vorschau-Chip
  „✎ →“ plus zwei Alternativen, Lernen aus Korrekturen mit Verschieben und Zurücknehmen,
  persönliche Vorlagen im Erkenner), `AgentSymbolsScreen` (Schalter „Aus meinen Korrekturen
  lernen“, Liste mit Löschen, „Kalibrieren“ als Karte), `AgentPreferences.SYMBOL_LEARNING`, Texte
  in `agent_symbol_strings.xml`. `PointerTracker.java` (Touch-Verarbeitung, Prüfer Pflicht):
  `startsInk` mit `SymbolInk.startsInkOn` statt `Character.isLetter`; zweiter Finger macht den
  zeichnenden Tracker nur mit `mInInk` zur Taste, sonst `SymbolInk.cancel` (N-a); `onCancelEvent`
  beendet auch den Folgestrich eines anderen Trackers (N-a); `moveInk` nur für den malenden Zeiger.
  `LatinIME` unverändert.
- Ursachen, soweit im Code zu finden (Gerät nicht verfügbar): (1) Die Pause von 500 ms ist für
  einen Finger knapp; nach ihr geht der nächste Strich durch HeliBoards Gestenstart, und ein kurzer
  Strich wird dort ein Buchstabe. Zusätzlich begann ein Folgestrich auf einer Satzzeichen-Taste
  (Komma, Punkt; etwa der Strich unter ≤ oder der Kopf von ⇒ in der unteren Reihe) keine Tinte:
  das Symbol wurde geschrieben, der Strich war das erste eines neuen. Die 10-dp-Tipp-Grenze traf
  nur Striche unter 10 dp. (2) `$P` sieht nur Punktwolken. (3) wenige Vorlagen, Drehtoleranz
  ±10°. (4) Gefundene Zustandsfehler: N-a (Geisterbuchstabe nach `ACTION_CANCEL` an einem anderen
  Tracker), Spur eines verworfenen Strichs, während ein anderer Finger malt, Satzzeichen-Taste
  (oben). Was der Owner mit „glitcht“ meinte, bleibt ungeklärt.
- Benchmark (`CT/InkBenchmarkTest.kt` mit `CT/InkFingerModel.kt`, feste Seeds, 50 Zeichnungen je
  Symbol): Die Formen sind im Test neu geschrieben, nicht aus `InkSymbols` übernommen; je Symbol
  mehrere Arten zu malen (Kopf als Haken oder zwei Striche, Pfeil ohne Absetzen, ♥ in zwei
  Hälften, € mit einem Balken, Proportionen zufällig), dann Reihenfolge und Richtung zufällig,
  Enden bis 12 % gekürzt, Biegung, Haken beim Absetzen (jeder fünfte Strich), Zittern, ungleiche
  Abtastung, Drehung bis ±15°, Streckung bis 25 % je Achse („hart“; „mild“: ±8°, 12 %, ohne
  Kürzen, Haken und Umordnen). Die neuen Vorlagen decken dieselben Malarten ab (nicht dieselben
  Zufallswerte): Kopf als Haken oder als zwei Striche, Pfeil ohne Absetzen, ⇒ mit Balken bis unter
  einen hohen Kopf, zweiteiliges ♥, € mit einem Balken, flache und schmale °, ★ und ×, = mit
  ungleichen Balken, ≠ mit flacherem Schrägstrich, ≈ und ~ mit kleinerer Welle, ≤ mit kürzerem
  Winkel. Die 96,2 % sind also eine Messung innerhalb der Verteilung, für die die Vorlagen gebaut
  wurden, keine Aussage über die Handschrift des Owners (Prüfer M4). „Vorher“ ist
  der Code von `ec91dac` (alter Erkenner und alte Vorlagen, vorübergehend in den Test kopiert, nicht
  eingecheckt).
  - Hart: vorher 1725/2000 (86,3 %), 91 nicht erkannt, 184 falsch; nachher 1924/2000 (96,2 %),
    43 nicht erkannt, 33 falsch. Mild: vorher 1979/2000 (99,0 %), nachher 1998/2000 (99,9 %).
  - Je Symbol hart (vorher → nachher, %): → 98→98, ← 98→98, ↓ 98→100, ↑ 98→100, ↗ 92→92,
    ↘ 92→90, ↔ 78→90, ⇒ 60→88, = 74→92, ≠ 76→90, ≈ 78→82, ~ 82→98, ≤ 96→100, ≥ 92→100,
    + 98→100, ± 98→100, × 72→100, ÷ 80→100, – 100→100, | 100→100, ∞ 90→96, √ 96→94, π 96→98,
    ° 50→98, ✓ 92→98, ♥ 86→80, ★ 52→98, € 86→98, $ 90→100, § 98→98, & 82→96, @ 98→94, # 100→100,
    % 100→100, ( 98→98, ) 100→100, [ 60→100, ] 64→100, { 80→96, } 72→88. Schlechter: ↘, √, @
    (je 2 Zeichnungen) und ♥ (3, vor allem nicht erkannt).
  - Häufigste Verwechslungen vorher: ⇒→= 17, [→( 10, ≠→= 10, ÷→– 10, [→{ 9, }→| 9, ]→} 9, ★→# 7;
    nachher: ↗→↑ 3, }→| 3, je 2 √→|, }→), ♥→°, ⇒→=, @→°, ≈→=, ↘→↓.
  - Paare (hart, vorher → nachher): ⇒→≠ 0 → 0 %, ≠→⇒ 0 → 0 %, →→↗ 0 → 0 %, ↗→→ 2 → 2 %,
    =→≈ 8 → 0 %, ≈→= 12 → 4 %, ≠→= 20 → 2 %, ⇒→→ 0 → 2 %, +↔× 0 → 0 %. Mild ≠→⇒ 2 → 0 %.
  - ⇒ als ≠: Die Verwechslung des Owners wurde nie nachgestellt (Prüfer M4): vorher 0 von je 50 ⇒ im
    Benchmark (hart und mild) und 1 von 200 im eigenen Fall. Was sie verursacht hat, ist unbekannt. Eigener
    Fall „⇒ des Owners“ (Balken bis unter einen hohen, schmalen Kopf, der die Balken wie ein
    Schrägstrich kreuzt; wie der Owner wirklich malt, ist nicht bekannt), 200 Zeichnungen: vorher
    164 ⇒, 1 ≠; nachher 190 ⇒, 0 ≠. Ob ⇒ am Telefon nicht mehr zu ≠ wird, ist offen.
  - Kritzeleien (`InkRecognizerTest`, 300 zufällige Linienzüge): vorher 20 angenommen, nachher
    10. Alter Test mit künstlich verzerrten eingebauten Zeichnungen: 2583/2625 (98,4 %; vorher
    97,5 %), schwächstes Symbol wieder % (185/225, Grenze 80 %).
  - Zeit je Zeichnung (€, verschiedene Zeichnungen, JVM, geteilter Rechner): vorher 12,4 ms gegen
    73 Vorlagen, nachher 6,8 ms gegen 105 (Drehung nur für Vorlagen bis 1,6-mal die beste, im
    Benchmark ohne Unterschied in der Trefferzahl gegenüber Drehung für alle).
  - Gewichte und Schwellen aus einem Lauf über Richtungsgewicht 0–0,3, Strichgewicht 0–0,35,
    Punktgewicht 0/0,3 und Annahme 1,3–1,9 (je 30 Zeichnungen, Seed 99, nicht eingecheckt): ohne
    Richtung und Struktur, mit den neuen Vorlagen (Zwischenstand, 103) 90,4 % bei 1,3 und 74 von
    500 Kritzeleien angenommen; gewählt 0,25 / 0,25 / 0,3 mit 1,8 / 2,3 (96,5 %, 32 von 500; 1,9
    gab 97,1 % und 33, die kleinere Schwelle gewählt).
- Tipp-Regel (`CT/InkTimingTest.kt`, synthetisches Modell, keine echten Finger: Tipps 90 ms
  Median, 1,2 dp Bewegung je Achse, jeder sechste „gerollt“ mit 3 dp; absichtliche kurze Striche
  5–40 dp bei 100–600 dp/s). Falsche Striche = Tipps, die als Strich zählen (Buchstabe fehlt, die
  Zeichnung bekommt einen Strich); falsche Tipps = kurze Striche, die als Tipp zählen:
  alt (≤ 10 dp) 0,1 % / 14,4 %; vorgeschlagen (< 4 dp und < 180 ms) 12,6 % / 0,0 %; gewählt
  (< 4 dp, Dauer egal) 7,1 % / 0,0 %; zum Vergleich < 6 dp 2,2 % / 3,0 %. Die Dauer wird nicht
  verwendet (P111): Eine still gehaltene Berührung hat keine Form, als Strich wäre sie ein
  verirrter Punkt und der Buchstabe fehlte. Die 7,1 % hängen ganz am angenommenen Anteil gerollter
  Tipps; am Telefon zu prüfen, ob 4 dp Buchstaben kostet (dann 6 dp).
- Geprüft (JVM, `tools/dev.py core-tests` 290/0): `InkBenchmarkTest` 3 (hart ≥ 95 %, je Symbol
  ≥ 70 %, Paare ≤ 8 %, falsch ≤ 3 %; mild ≥ 98 %; ⇒ des Owners ≥ 90 % und ≤ 2 % ≠),
  `InkTimingTest` 4 (Grenze 4 dp, Raten der Regeln, Pause 900 → 2,5 × Median, 600/1500, ein
  Ausreißer verschiebt nichts), `PersonalInkSymbolsTest` 5 (5 je Symbol, neueste bleiben,
  80 Symbole, Format hin und zurück, eigene Symbole lesen keine 5er-Zeile, Textregeln, eine
  persönliche Vorlage gewinnt), `InkRecognizerTest` 15 (neu: Richtung ohne Vorzeichen, Punkte ohne
  Richtung, Strich- und Punktzahl; der Zeit-Test nimmt jetzt 20 verschiedene Zeichnungen, weil
  dieselbe seit 31 aus dem Merker kam und 0,1 ms maß), `InkDotsTest` unverändert grün.
- Geprüft (Robolectric): `SymbolInkTest` 28 (neu: 6-px-Strich ist Strich, Strich ohne
  Bewegungen, Strich nach 800 ms gehört dazu, Pause nach Tempo 600 ms, Buchstaben setzen die Pause
  nicht, still gehaltener Tipp ist Buchstabe, Strich ab der Punkt-Taste und Tipp darauf, Vorschau
  nach jedem Strich und leer beim Abbruch, Abbruch an anderem Tracker ohne Geisterbuchstabe);
  `InputLogicTest.symbolDraw*` 19 (neu: Vorschau-Chip „✎ –“ → „✎ →“, Tipp schreibt sofort und nur
  einmal; Chip während eines Strichs tut nichts, Verwerfen nimmt ihn weg; Alternative der Vorschau
  wird geschrieben, gelernt nur mit Schalter, danach erkennt die Tastatur die Zeichnung als sie;
  Alternative nach dem Schreiben gelernt, zweite Wahl verschiebt, Rückwahl nimmt zurück; kein
  Lernen bei Inkognito, Lernpause, Sperre; persönliche Vorlage in der Tastatur);
  `SymbolSettingsScreenTest` 11 (neu: Lernschalter Standard aus und gespeichert; Liste mit Anzahl,
  einzeln und alle löschen; Kalibrieren: zwei Zeichnungen, Überspringen, Fertig, sofort
  gespeichert).
- Angepasste Tests (alte Regeln, ehrlich offengelegt): Alle Wartezeiten von 600 ms in
  `SymbolInkTest` und `InputLogicTest` warten jetzt die längste Pause plus 100 ms
  (`SymbolInk.MAX_PAUSE_MILLIS`); sie kodierten die 500 ms. `aTapThatSlidesALittleTypesTheKeyWhereItTouchedDown`
  rutscht jetzt 3 px statt 8 px (8 px sind nach der neuen Regel ein Strich); Aussage und
  Assertions gleich. `symbolDrawTapInThePauseThatIsNoDotMatchesTheDrawingOnce` zählt jetzt ab vor
  dem Malen und erwartet 2 (eine Erkennung je Strich für die Vorschau; Punkt-Check und Schreiben
  fügen keine hinzu), vorher 1 ab nach dem Malen. Keine Assertion entfernt.
- Gegenproben: (a) in einem Lauf zugleich alte Tipp-Grenze 10 dp, feste Pause 500 ms, Folgestriche
  nur auf Buchstaben, alter `onCancelEvent`, Lernen auch bei Inkognito: rot genau
  `aStrokeMayStartOnThePeriodKeyAndATapThereTypesIt`, `thePauseFollowsThePaceOfTheStrokes`,
  `aCancelThatReachesAnotherTrackerEndsTheInkStroke`, `aStrokeAfterMoreThanHalfASecondStillBelongsToTheSymbol`,
  `symbolDrawLearnsNothingInIncognitoWhilePausedOrLocked`; `aShortStrokeInThePauseIsAStrokeNotATap`
  blieb grün, weil der Strich in der ÷-Punktzone lag; verschoben, danach mit nur der 10-dp-Grenze
  rot. (b) Lücke schon beim Aufsetzen gezählt: rot `lettersTypedInThePauseDoNotSetThePace`.
  (c) Richtungs-, Strich- und Punktgewicht 0: rot `fingerDrawingsHard` (92,4 %, 153 falsch),
  `theOwnersDoubleArrowIsNoNotEquals` (168 ⇒, 1 ≠), `scribblesAreMostlyRejected` (295/300). Danach
  alles wiederhergestellt und grün.
- Fallstrick P113 entstand hier: ein zusätzliches ÷ mit Punkten bei 25/75 machte einen Tipp genau
  auf den Strich zum Punkt (`InkDotsTest.tapsAwayFromTheDotsOfADashAreLetters` rot); entfernt.
- Gesamtläufe: `tools/dev.py core-tests` 290/0, `tools/dev.py agent-tests` 737/0 (auch der
  früher wackelige `SpaceGesturesTest` grün).
  Nicht gelaufen: `upstream-tests`, `lint`, Build (geteilte Maschine, macht der Lead).
- Nicht geprüft: kein Gerätetest (echte Finger am Xiaomi: Tipp-Grenze, Pause und Tempo, Vorschau
  beim Malen, Erkennung, ⇒/≠, Kalibrieren im Malfeld), keine echten Zeichnungen des Owners im
  Benchmark; kein Prüfer-Review der `PointerTracker`-Änderung (Pflicht). Annahme: „Aus meinen
  Korrekturen lernen“ ist opt-in (Regel in `CLAUDE.md`), der Owner muss es einschalten.
- Prüfer und Korrekturen (Pflicht-Prüfer zu `f4bc806`, ein hoher, vier mittlere, mehrere
  niedrige Befunde; korrigiert in der Arbeitskopie, nicht gepusht):
  - H1 Normales Tippen im Wartefenster verlor Zeichen, jetzt auch Ziffern und Satzzeichen (jede
    Zeichentaste begann einen Folgestrich, Tipp nur unter 4 dp, Fenster 0,9–1,5 s; „≈“, dann „3“
    mit rollendem Finger: 3 weg, Symbol verändert). Jetzt beginnt ein Folgestrich nur nahe der
    Zeichnung (`InkTap.nearDrawing`: Rechteck plus 0,6 ihrer längeren Seite, mindestens eine
    Tastenbreite); weiter weg wird das Symbol geschrieben und die Taste normal getippt. Tipp-Grenze
    6 dp statt 4 (P101: rollende Finger bewegen sich mehr als 4 dp). Modell `InkTimingTest`: 2,2 %
    falsche Striche, 3,0 % falsche Tipps (4 dp: 7,1 % / 0 %); die Grenze im Test ist jetzt ≤ 3 %
    falsche Striche statt < 12 % und ≤ 4 % falsche Tipps. Tests
    `SymbolInkTest.digitsAndPunctuationTypedAwayFromTheDrawingAreTyped` (3 mit 7 px Rollen, „.“ mit
    7 px, beide nach dem Symbol), `aShortStrokeNearTheDrawingStillJoinsAndARollingTapThereIsALetter`,
    `InkTimingTest.furtherStrokesStartOnlyNearTheDrawing`. `aShortStrokeInThePauseIsAStrokeNotATap`
    zieht jetzt 8 px statt 6 px (6 px sind mit „unter 6 dp“ gerade kein Tipp mehr; die Aussage bleibt).
  - M1 Zweiter Finger: Ob der erste Finger ein Tipp war, entscheidet wieder die großzügige 10-dp-Grenze
    (`InkTap.SECOND_FINGER_SLOP_DP`); war er ein Strich, wird die Zeichnung samt Strich geschrieben
    statt verworfen, sein Loslassen bleibt still. Tests `aSecondThumbAfterASlightlyMovedTapStillTypesBoth`
    (7 px), `secondFingerDuringAStrokeWritesTheDrawingAndIsHandledAsUsual` (vorher
    `secondFingerDropsTheDrawingAndIsHandledAsUsual`, das das Verwerfen festschrieb: jetzt „Symbol“,
    dann der Buchstabe des zweiten Fingers, die Zeichnung mit 2 Strichen; die übrigen Assertions
    gleich). `InputLogicTest.symbolDrawPreviewChipDoesNothingWhileAStrokeIsDrawnAndGoesWithTheDrawing`
    verwirft die Zeichnung jetzt über einen Abbruch statt über einen zweiten Finger.
  - M2 Hauptthread: Die Vorschau kommt erst 120 ms nach dem letzten Strich und wird auf einem eigenen
    Thread erkannt; das Ergebnis gilt nur ohne Zustandswechsel dazwischen. Persönliche Vorlagen
    höchstens 3 je Symbol und 40 Symbole (vorher 5 und 80). Zeit-Test mit allen Vorlagen, die ein
    Nutzer haben kann (105 eingebaute + 90 eigene + 120 persönliche = 315): 13,5 ms je Zeichnung auf
    dem JVM, Grenze 40 ms (`recognitionWithEveryTemplateTheUserCanHaveFitsTheMainThread`); auf dem
    Telefon nicht gemessen. Der Zähler-Test `symbolDrawTapInThePauseThatIsNoDotMatchesTheDrawingOnce`
    erwartet wieder 1 (zwei schnelle Striche: noch keine Vorschau; Punkt-Check und Schreiben teilen
    eine Erkennung). Vorschau-Tests warten 130 ms. Test `strokesInQuickSuccessionGetOnePreview`.
  - M3 Lernen und Kalibrieren behalten eine Zeichnung mit Punkt nur für ein Symbol mit Punkten
    (P113). Tests `PersonalInkSymbolsTest.aDrawingWithADotIsKeptOnlyForASymbolWithDots`,
    `InputLogicTest.symbolDrawLearnsNoDrawingWithADotForASymbolWithoutDots`.
  - M4 Aussagen in FEATURES, VALIDATION und Release-Notes abgeschwächt (oben: geteilte Malarten
    aufgezählt, 96 % innerhalb der Verteilung, ⇒/≠ nie nachgestellt; „⇒ und ≠ sind getrennt“
    gestrichen).
  - N1 ARCHITECTURE: Schritt 2 der Punkt-Regel nennt die aktuelle Schwelle, P96/P104 die aktuellen
    Grenzen. N3 Ein Tipp auf den Vorschau-Chip bei gesperrter Eingabe lässt die Zeichnung stehen
    (Test `symbolDrawPreviewChipKeepsTheDrawingWhileInputIsBlocked`); das Umschalten der ausklappbaren
    Werkzeugleiste ist unverändert (wie bei allen Chips). N4 Zurücknehmen stellt die persönlichen
    Vorlagen von vor dem Lernen wieder her, auch eine verdrängte (`Inserted.learnedOn`, Test
    `symbolDrawUndoingALearnedDrawingRestoresTheOneItPushedOut`); „Gelernte Wörter“ zeigt ihre Zahl
    und „Gelernte Wörter löschen“ löscht sie mit, ebenso das Ausschalten von „Personalisierte
    Vorschläge“ (neue Upstream-Änderung `TextCorrectionScreen.kt`, eine Zeile). Tests
    `SymbolSettingsScreenTest.theLearnedDataPageCountsAndDeletesPersonalTemplates`,
    `turningPersonalizedSuggestionsOffDeletesPersonalTemplates`.
  - `PointerTracker`: `startsInk` prüft zuerst `SymbolInk.isWaiting`, zuletzt
    `continuesInk(x, y, mMostCommonKeyWidth)`; der Zweig des zweiten Fingers ruft `onSecondFinger`
    nur für einen zeichnenden Tracker und macht ihn nur bei einem Tipp zur Taste. `LatinIME`
    unverändert.
  - Gegenproben (in einem Lauf zugleich: kein Bereich, 4 dp, zweiter Finger mit 6 dp und Verwerfen,
    Punkt-Zeichnungen für jedes Symbol, kein Sperr-Check am Chip, Lernen ohne gemerkten Stand, keine
    Lösch-Zeilen): rot genau `aShortStrokeNearTheDrawing…`, `digitsAndPunctuation…`,
    `aSecondThumbAfterASlightlyMovedTap…`, `secondFingerDuringAStroke…`, beide neuen
    `SymbolSettingsScreenTest`, `symbolDrawUndoingALearnedDrawing…`, `symbolDrawLearnsNoDrawingWithADot…`,
    `symbolDrawPreviewChipKeepsTheDrawing…` und `symbolDrawAlternativeAfterWritingIsLearnedAndMovesWithASecondPick`
    (das nachgebaute alte Zurücknehmen). Die Vorschau sofort nach jedem Strich: zuerst blieb
    `strokesInQuickSuccessionGetOnePreview` grün, weil der Test zwischen den Strichen den Hauptthread
    nicht laufen ließ; nach 60 ms Leerlauf zwischen den Strichen rot. Danach alles wiederhergestellt.
  - Läufe: `tools/dev.py core-tests` 300/0; `SymbolInkTest` 32, `SymbolSettingsScreenTest` 13,
    `InputLogicTest.symbolDraw*` 22, alle grün. `tools/dev.py agent-tests`: erster Lauf 758 Tests,
    1 Fehler: `theLearnedDataPageCountsAndDeletesPersonalTemplates` fand die Zeile „0 Zeichnungen“
    nur im ungemergten Baum (allein grün); der Test sucht sie jetzt dort, nachdem er auf das Löschen
    gewartet hat (die Prüfung der Daten selbst ist unverändert). Zweiter Lauf 758/0. Nicht gelaufen:
    `upstream-tests`, `lint`, Build.
- Nachprüfer zu `efb3939` und Korrekturen (in der Arbeitskopie, nicht gepusht):
  - F1 Veralteter Vorschau-Chip: Der Chip für Strich N, nach Strich N+1 angetippt, schrieb die alte
    Vermutung für alle Striche und lernte sie (ein Pfeil als „–“). Jetzt trägt `Waiting` die Zahl der
    Striche; `SymbolInk` meldet jeden neuen Strich (`Sink.onStrokeStarted`, der Chip wird veraltet,
    eine laufende Vorschau verworfen). Ein veralteter Chip schreibt den besten Treffer aller Striche
    und lernt nichts. Test `symbolDrawPreviewChipForFewerStrokesWritesTheWholeDrawingAndLearnsNothing`
    (über die Batch-Striche und über die `PointerTracker`-Hooks).
  - F2 Mehrteilige Symbole mit kleinem erstem Teil (% mit erstem Kreis, ≤/≥ mit dem Strich zuerst,
    Pfeilkopf zuerst) begannen beim nächsten Strich ein neues Symbol. Neuer Test `CT/InkAreaTest.kt`:
    alle eingebauten Zeichnungen in ihrer Reihenfolge und Richtung und 4800 Finger-Zeichnungen mit
    zufälliger Reihenfolge und Richtung, 2, 2,5 und 3 Reihen hoch (Taste 36 dp, Reihe 55 dp). Die
    eingebauten brauchen bis 2,58 Tastenbreiten; vom Finger-Modell brauchen mehr als 1,5 / 2 / 2,5 /
    3 / 4 Tastenbreiten 466 / 357 / 230 / 125 / 15 von 4800. Gewählt: mindestens 3 Tastenbreiten
    (`InkTap.KEY_MARGIN`), eingebaute 100 %, Finger-Modell 4675/4800 (97,4 %, Test ≥ 97 %); der Rest
    sind Zeichnungen, deren nächster Strich weit weg beginnt (vor allem Pfeilkopf zuerst, dann der
    Schaft vom anderen Ende, π, ≤). Dass jede Folgezeichnung angenommen wird, wie gewünscht, ginge
    erst mit etwa 4,6 Tastenbreiten, dann wäre fast die ganze Tastatur Malbereich und H1 hinfällig;
    darum nicht. Preis der 3 Tasten: Im Umkreis von 3 Tasten um die Zeichnung zählt ein Tipp nur
    unter 8 dp als Tipp (F3).
  - F3 Tipp-Grenze 8 dp statt 6 (Androids Touch-Slop). Modell `InkTimingTest`: 0,5 % falsche Striche
    (Tipps als Strich), 8,7 % falsche Tipps (kurze Striche 5–40 dp als Tipp; 6 dp: 2,2 % / 3,0 %,
    10 dp: 0,1 % / 14,4 %). Die Test-Grenzen sind jetzt < 1 % falsche Striche und < 10 % falsche
    Tipps, und weniger falsche Tipps als mit 10 dp (vorher: ein Drittel davon, mit 8 dp nicht mehr
    erfüllt, ehrlich gelockert). Restrisiko in ANLEITUNG und Release-Notes: direkt neben der
    Zeichnung kann ein verwackelter Tipp noch als Strich zählen. `aShortStrokeInThePauseIsAStrokeNotATap`
    zieht 9 px (8 px sind jetzt gerade ein Strich), der rollende Tipp im Bereich rollt 7 px (unter 8,
    mit 6 dp ein Strich), der Ziffern-Test tippt 15 px weiter rechts (außerhalb der 3 Tasten).
  - F4 Zeit-Test umbenannt in `jvmTimingWithEveryTemplateTheUserCanHave` (misst auf dem JVM, nicht am
    Telefon).
  - F5 `InputLogicTest` setzt den direkten Vorschau-Executor nach jedem Test auf den echten Thread
    zurück (`@AfterTest`). Neuer Test über den echten Thread:
    `symbolDrawPreviewOnTheWorkerIsShownAndALateOneIsDropped` (Vorschau kommt; nach Verwerfen kein
    Chip; nach dem Schreiben bleiben die Alternativen, keine späte Vorschau). Unter gesperrter Eingabe
    verwirft `onWaiting` eine laufende Vorschau.
  - F7 Lernen nur mit „Personalisierte Vorschläge“ (dessen Ausschalten löscht die Vorlagen). Test
    `symbolDrawLearnsNothingWithoutPersonalizedSuggestions`; der Test-Helfer für das Lernen schaltet
    beides ein.
  - Gegenproben (in einem Lauf: 6 dp, 1,5 Tastenbreiten, alter Chip schreibt seine Vermutung,
    Vorschau ohne Zustands-Prüfung, Lernen ohne personalisierte Vorschläge): rot beide Bereichs-Tests
    in `InkAreaTest`, drei `InkTimingTest`-Fälle, `aShortStrokeNearTheDrawing…`, der F1- und der
    F7-Test. Der Worker-Test blieb dabei zuerst grün (der Chip-Aufbau verwarf die späte Vorschau
    schon); auf „Schreiben, dann späte Vorschau“ umgestellt, danach mit nur der fehlenden
    Zustands-Prüfung rot. Danach alles wiederhergestellt.
  - Flaky behoben: `theLearnedDataPageCountsAndDeletesPersonalTemplates` wartet jetzt, bis die Zahl
    nach dem Löschen (IO-Thread) wieder im Hauptthread steht, statt sofort zu prüfen; das war die
    Ursache des einen Fehlers im vorigen Gesamtlauf.
  - Läufe: `tools/dev.py core-tests` 303/0, `tools/dev.py agent-tests` 761/0; nach einer letzten
    Textänderung `SymbolInkTest` 32, `SymbolSettingsScreenTest` 13, `InputLogicTest.symbolDraw*` 25
    grün. `PointerTracker` und `LatinIME` in dieser Runde unverändert. Nicht gelaufen:
    `upstream-tests`, `lint`, Build. Kein Gerätetest.

## Etappe 38a (Einstellungen: Grundlage und Start)

- Auftrag (Lead, ROADMAP 38, beschlossen 1:1 nach `docs/referenzen/einstellungen-mockup/`):
  Baukasten, neue Startseite, sieben Bereichs-Routen mit vorläufiger Zuordnung der bisherigen
  Seiten nach `Struktur.dc.html`. Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentSettingsKit.kt` (Tokens, `SettingsArea`, `cssGradient`, `AgentSettingsTheme`,
  `BackHeader`, `AreaHero`, `SectionCard`, `FeatureCard`, `SettingRow`, `SettingSwitchRow`,
  `GradientSwitch`, `ChoiceCards`, `ChipToggles`, `AreaTile`, `FooterPill`), `AgentStartScreen.kt`,
  `AgentAreaScreen.kt` (`SettingsAreas`), `agent_settings_strings.xml` (Englisch, Deutsch).
  Upstream: `SettingsNavHost.kt` (Routen `area_*`, Startseite), `MainSettingsScreen.kt` (nur noch
  die neue Startseite). Entfernt: `AgentMainSettings.kt` (Look 23e nur mit Flat), neun nicht mehr
  benutzte Icons `ic_agent_settings_*` (das Update-Icon bleibt), `MainSettingsLookTest.kt` (prüfte
  die entfernte Liste). Entscheidung: Systemschrift statt Space Grotesk/Inter (keine Schriftdateien
  im APK). Abweichungen vom Mockup für 44 dp Mindestgröße: Fußzeilen-Pillen und „Ändern“ sind
  44 dp hoch (Mockup etwa 36 bzw. 41), die Befehls-Chips 44 statt 40 dp.
- Tests (Robolectric, kein Gerätetest): `SettingsStartScreenTest` 10 Tests (Kacheln im Raster
  und ihre Routen, exakte Texte, „Ändern“ → `area_look`, Schnellschalter schreiben die echten
  Einstellungen und sind Schalter für TalkBack, Look-Karte „Abgerundet · Licht: Höhenlinien“,
  „Updates · Build <VERSION_CODE>“, Suche findet „Vibration bei Tastendruck“, alles Anklickbare
  ≥ 44 dp, alle 22 Einträge der alten Startseite und jedes Navigationsziel auf einer Bereichsseite
  oder als Unterseite, jede Bereichsseite mit Held und klickbaren Zeilen, echter `SettingsNavHost`
  mit Bereich → Über → Zurück und alter Route über `navigateTo`, Bilder mit Pixelprüfung) und
  `SettingsKitTest` 4 Tests (Schalterzeile und eigener Schalter mit Role.Switch und Zustand,
  Auswahlkarten als Radio-Buttons, Chips, Bild mit weißem Rahmen nur um die gewählte Karte und
  55 % Deckkraft der anderen). `DiagnoseScreenTest.theSettingsListLeadsToThePage` ehrlich angepasst:
  Pille „Diagnose“ der Startseite → Route `agent_diagnose`.
- `python3 tools/dev.py agent-tests`: grün, 772 Tests in 86 Klassen, 0 Fehler (2026-11-13).
  `python3 tools/dev.py build`: grün (Debug-APK lokal). `docs_sync --check`: grün.
- Bilder (nicht versioniert): `app/build/agent-previews/settings-start.png`,
  `settings-area_{look,typing,keys,gestures,bar,ai,system}.png`, `settings-kit.png`; vom Lead mit
  `Main.dc.html` und `Gesten.dc.html` verglichen: Farben, Radien, Raster, Abstände stimmen; die
  Systemschrift ist breiter als Inter, deshalb brechen die Schnellschalter wie im Mockup in zwei
  Zeilen und die Halb-Kacheln umbrechen ihren Titel.
- Offen: Prüfer-Review, Gerätetest (Aussehen am Telefon, TalkBack, Suche, Zurück), 38b–38h.

## Etappe 38c (Einstellungen: Tippen & Korrektur)

- Auftrag (Lead, ROADMAP 38c): Bereichsseite „Tippen & Korrektur“ 1:1 nach `Tippen.dc.html` mit
  dem Baukasten aus 38a, in eigener Datei; Stufen AUS/BEHUTSAM/MUTIG auf vorhandene Einstellungen.
  Gebaut in einer Arbeitskopie parallel zu anderen Bereichen, kein Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentAreaTypingScreen.kt` (`TypingAutocorrect`, Seite, `WordCounts`),
  `agent_typing_strings.xml` (Englisch, Deutsch), eine Zeile in `AgentAreaScreen.kt`.
  Zuordnung der Stufen: ARCHITECTURE.md → Einstellungen und Profile (Annahme des Leads).
  Abweichungen vom Mockup: zusätzliche Karte „Alle Korrektur-Einstellungen“ am Ende (Rest der
  alten Textkorrektur, auch „Personalisierte Vorschläge“ mit Löschwarnung); „Kontakte und
  App-Namen“ ist eine Zeile zur Korrekturseite (Berechtigung), ihr Wert nennt, was an ist;
  ausgegraute Zeilen zeigen statt des Untertitels den Grund; „Eigene Einstellung“ unter den
  Karten, wenn keine Stufe passt (im Mockup ist immer eine gewählt). Ohne Inhaltsanbieter (Tests)
  zeigt „Persönliches Wörterbuch“ keine Zahl.
- Tests (Robolectric, kein Gerätetest): `SettingsTypingAreaTest` 9 Tests (Zuordnung in beide
  Richtungen samt Bandgrenzen 0,40/0,41/0,80/0,81 und behaltener Stärke; Tipp auf eine Karte
  schreibt die Einstellungen und wählt sie, ein Regel-Schalter macht daraus „Eigene Einstellung“;
  von außen gesetzte Einstellungen wählen MUTIG; 13 Schalter schreiben ihren Schlüssel und zeigen
  den Zustand, Pause über `LearningData`, `use_personalized_dicts` bleibt unberührt; ausgegraute
  Schalter ohne Autokorrektur, ohne Vorschlagsleiste und mit Doppeltipp-Geste; Zeilen öffnen
  ihre Seiten mit echten Werten (12 Wörter über einen Test-Inhaltsanbieter, Wörterbücher wie
  `WordCounts`, „Apps“); alle Texte des Mockups; alles Anklickbare ≥ 44 dp; Bild mit Pixelprüfung).
  `SettingsStartScreenTest` 10 Tests grün (P119: die Routen von `SettingsAreas.entries(TYPING)`
  sind Zeilen der neuen Seite; Bild dieses Bereichs jetzt `settings-area_typing-top.png`).
- `python3 tools/dev.py agent-tests`: grün, 781 Tests in 87 Klassen, 0 Fehler (2026-11-14). Kein Build (geteilte Maschine).
  `docs_sync --check`: grün.
- Bild (nicht versioniert): `app/build/agent-previews/settings-area_typing.png` (ganze Seite,
  390 × 2400 dp), mit `Tippen.dc.html` verglichen: Held, Karten, Reihenfolge, Texte, Punkte und
  Schalterfarben stimmen; gewählt ist BEHUTSAM wie im Mockup. Abweichend: die Schalterzustände
  sind die echten Standardwerte (Mockup: Beispielwerte), Systemschrift (38a).
- Offen: Prüfer-Review, Gerätetest (Stufen am Telefon, TalkBack, Emoji-Hinweis ohne Wörterbuch).
## Etappe 38e (Einstellungen: Gesten & Gefühl)

- Auftrag (Lead, ROADMAP 38, 1:1 nach `docs/referenzen/einstellungen-mockup/Gesten.dc.html`): die
  Bereichsseite 04 mit dem Baukasten aus 38a, echte Werte, bisherige Dialoge. Gebaut in einer
  Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentAreaGesturesScreen.kt` (Held, Karte „Leertaste“ mit `SpaceDetentBar` und sechs
  Gesten-Knöpfen, Auswahlkarten „Über die Buchstaben wischen“, Abschnitte „Symbole malen“,
  „Vibration & Ton“, „Treffen & Wischen“, `GestureSlider`), `agent_gestures_strings.xml` (Englisch,
  Deutsch). Klein geändert: `AgentAreaScreen.kt` (eine Zeile Weiche, `SettingsAreas` für Gesten
  nur noch Symbole malen und Gestenschreiben), `AgentSettingsKit.kt` (`Choice.enabled`, gesperrte
  Karte 35 % und nicht wählbar), `AgentSpaceScreen.kt` (`titleResource`/`labelResource` `internal`),
  `AgentLearningScreen.kt` (`CalibrationDialog` `internal`).
- Zuordnung: Nichts = `agent_symbol_drawing` und `gesture_input` aus; Symbole malen =
  `agent_symbol_drawing` an (`gesture_input` bleibt gespeichert); Gestenschreiben = `gesture_input`
  an, Symbole aus, nur mit Bibliothek. Gesten-Werte über `SpaceGestures.resolve`, die Liste wie auf
  der Leertasten-Seite. Regler mit Schlüssel, Standard, Bereich, Schritten und Live-Ton/-Vibration
  der alten Zeilen.
- Abweichungen vom Mockup: Werte sind echt (z. B. „Spur anzeigen“ 0,9 s statt 0,6 s, Doppeltipp
  „Punkt + Leer“ nur bei „Punkt plus Leerzeichen“), Vibrationsdauer und „Bitte nicht stören“ nur
  bei eingeschalteter Vibration, „Lautstärke“ als eigene Zeile bei eingeschaltetem Ton,
  Touchpad-Rand und Wischweite für Sprachwechsel nur bei belegter Aktion (wie auf den alten
  Seiten), Zeile „Gestenschreiben“ unter den Karten nur mit Bibliothek, „Kalibrieren“ (Symbole)
  öffnet die Seite „Symbole malen“, nicht direkt die Kalibrierung. Langdruck-Dauer bleibt bei
  Tasten & Sprachen (38d). Systemschrift wie in 38a.
- Tests (Robolectric, kein Gerätetest): `SettingsAreaGesturesTest` 11 Tests (Aufbau und Texte des
  Mockups, Gesten im 2er-Raster mit echten Aktionen, Liste öffnet, wählt, „Standard“, Doppeltipp
  „Punkt + Leer“/„Nichts“, Auswahlkarten auf beiden Schaltern mit und ohne Bibliothek, Schalter
  schreiben die Einstellungen und zeigen den neuen Zustand, Reglerwerte und alte Dialoge mit
  „Standard“, bedingte Zeilen, Zeilen zu Symbole malen und Trefferzonen-Kalibrierung, alles
  Anklickbare ≥ 44 dp, Bild mit Pixelprüfung von Held, Leiste, Punkten und Leuchten).
  `SettingsStartScreenTest`: `agent_space` als Unterseite (P119), Gesten-Bereich prüft genau seine
  Zeilen statt „mindestens drei“. Alle 25 Tests von `Settings*` grün.
- `python3 tools/dev.py agent-tests`: grün, 681 Tests in 84 Klassen laut Ergebnisdateien, 0 Fehler
  (2026-11-14). Kein Build, keine Upstream-Suite (geteilte Maschine). `docs_sync --check`: grün.
- Bilder (nicht versioniert): `app/build/agent-previews/settings-area_gestures-full.png` (ganze
  Seite, 390 × 2200 dp) und `settings-area_gestures.png` (oberer Teil aus
  `SettingsStartScreenTest`); mit `Gesten.dc.html` verglichen: Reihenfolge, Farben, Radien, Raster
  und Punkte stimmen; wie im Mockup liegt der 42-%-Punkt am Rand von „Deutsch“.
- Offen: Prüfer-Review, Gerätetest (Dialoge, Vibration/Ton, TalkBack, Bibliothek geladen).
## Etappe 38d (Einstellungen: Tasten & Sprachen)

- Auftrag (Lead, ROADMAP 38): Bereich 03 1:1 nach `Tasten.dc.html` mit dem Baukasten aus 38a, in
  eigener Datei, alles bisher Erreichbare bleibt erreichbar. Gebaut in einer Arbeitskopie, kein
  Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentAreaKeysScreen.kt`, `agent_settings_keys_strings.xml` (Englisch, Deutsch), eine
  Zeile in `AgentAreaScreen.kt`. Abweichungen vom Mockup: Sprachkarten sind Knöpfe zur Seite der
  Sprache (keine Auswahl), hell und gerahmt ist die aktive Sprache; zusätzliche Zeilen, damit die
  alten Einträge erreichbar bleiben: Verhalten der Sprachwechseltaste, die bedingten
  Zahlenzeilen-Schalter, Emoji-Beschreibung, Hinweis-Quelle (nur mit Tasten-Hinweisen),
  funktionale Hinweise, TLD-Popups, mehr diakritische Zeichen, die vier Rückkehr-Schalter
  (aufklappend unter „Zurück zu den Buchstaben“, Wert „n von 4“) und „Weitere Optionen“ (alte
  Seite Optionen wegen Zwischenablage, Vibration, Ton bis 38e/38f). Untertitel „Reihenfolge der
  Popups“ und „Hinweis-Quelle“ = die eingeschalteten Quellen; Währungen zeigen „Standard“ ohne
  eigene Liste; lange Werte stehen im Untertitel (P129).
- Tests (Robolectric, kein Gerätetest): `SettingsKeysScreenTest` 9 Tests (Texte und
  Abschnittsfolge des Mockups, keine Karte „Seiten“; Karten aus den echten Subtypen Deutsch,
  English (US), Español mit Layout und Wörterbüchern, Role.Button, „aktiv“ nur an der gewählten,
  Tipp → `subtype/…`, Seite bleibt deutsch (P128); acht Schalter schreiben die echten Schlüssel,
  bedingte Zeilen wie auf der alten Seite; Rückkehr-Schalter mit „n von 4“; Dialoge
  Sprachwechseltaste, Währungen, Zeitstempel, Langdruck, Reihenfolge, Hinweis-Quelle, mehr
  Popup-Buchstaben schreiben ihre Werte; alle alten Optionen-/Erweitert-Einträge des Bereichs als
  Zeile vorhanden, Seiten Sprachen, Optionen, Sekundäre Layouts öffnen ihre Route; alles
  Anklickbare ≥ 44 dp; echter `SettingsNavHost` Kachel 03 → Sprachkarte → Sprachseite → Zurück;
  Bild mit Pixelprüfung). `SettingsStartScreenTest` (P119, Bereichsseiten) und `SettingsKitTest`
  unverändert grün.
- `python3 tools/dev.py agent-tests`: grün, 781 Tests in 87 Klassen, 0 Fehler (2026-11-14). Kein
  Build, keine volle Upstream-Suite (geteilte Maschine). `docs_sync --check`: grün.
- Bilder (nicht versioniert): `app/build/agent-previews/settings-area_keys.png` (aus
  `SettingsStartScreenTest`, 1180 dp hoch) und `settings-area_keys-full.png` (ganze Seite); mit
  `Tasten.dc.html` verglichen: Held, Karte SPRACHEN mit drei Verlaufskarten, Leucht-Pillen,
  weißem Rahmen, Abschnitte, Punkte, Schalter und Werte („+“, „300 ms“, „1 von 4“) stimmen;
  Systemschrift breiter als Inter, einige Titel brechen um.
- Offen: Prüfer-Review, Gerätetest (Aussehen, TalkBack, Dialoge im dunklen Schema).

## Etappe 38f (Einstellungen: Leiste & Befehle)

- Auftrag (Lead, ROADMAP 38f): Bereichsseite „Leiste & Befehle“ 1:1 nach `Leiste.dc.html` mit
  dem Baukasten aus 38a, in eigener Datei; „Symbolleiste“/„Werkzeugleiste“ → „Leiste“ in den
  deutschen Texten. Gebaut in einer Arbeitskopie parallel zu anderen Bereichen, kein
  Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentAreaBarScreen.kt` (`BarModes`, Seite, Befehls-Karte, Skill-Dialog),
  `agent_bar_strings.xml` (Englisch, Deutsch), eine Zeile in `AgentAreaScreen.kt`; Umbenennung in
  `values-de/strings.xml` (25 HeliBoard-Texte, nur Wortlaut), `values-de/agent_strings.xml`
  (Skill-Seite, Diktat, flacher Look) und `values-de/agent_settings_strings.xml` (Kachel
  „Leiste, @-Befehle, Zwischenablage“; das Mockup der Startseite sagt dort noch „Symbolleiste“).
  Zuordnung der Karten: ARCHITECTURE.md → Einstellungen und Profile (Annahme des Leads).
  Abweichungen vom Mockup: Hauptschalter „Getippte Befehle erkennen“ im Kopf der Karte
  „@-Befehle“ (im Mockup fehlt er), bei aus sind die Chips gesperrt und der Text darunter sagt es;
  eine Zeile „… braucht Zugriff auf Kontakte“ unter den Chips, solange `@contact` an ist und die
  Berechtigung fehlt; „Eigene Einstellung“ unter den Karten bei „Nur Leisten-Tasten“;
  ausgegraute Zeilen zeigen den Grund; „Knöpfe wählen und sortieren“ öffnet die bisherige
  Leisten-Seite (dort die Dialoge für Tasten, angeheftete Tasten, Zwischenablage-Tasten, Keycodes),
  „Skill-Tasten anheften“ einen eigenen Dialog mit drei Schaltern; zusätzliche Karte am Ende mit
  „Alle Befehls-Einstellungen“, „Screenshots“ (Zugriff erlaubt/fehlt) und „Weitere
  Zwischenablage-Einstellungen“ (Optionen).
- Tests (Robolectric, kein Gerätetest): `SettingsBarAreaTest` 11 Tests (Zuordnung in beide
  Richtungen samt `TOOLBAR_KEYS` = keine Karte; Tipp auf eine Karte schreibt `toolbar_mode` und
  wählt sie; „Eigene Einstellung“ verschwindet nach einer Wahl; 20 Befehls-Chips als Schalter mit
  echtem Zustand, Tipp schreibt `agent_commands_disabled`, von außen gesetzter Wert, Hauptschalter
  sperrt die Chips und behält ihren Zustand; vier Schalter, „Bilder und Dateien“ und Screenshots
  schreiben ihren Schlüssel; ausgegraute Zeilen je Modus und ohne Verlauf; „2 von 3“ und „60 min“
  aus echten Werten, Dialog heftet Skill-Taste 2 an und 3 ab, Aufbewahrung „Standard“ entfernt den
  Schlüssel; die Routen von `SettingsAreas.entries(BAR)` plus Optionen sind Zeilen (P119); alle
  Texte des Mockups und die 20 Befehle in seiner Reihenfolge; alles Anklickbare ≥ 44 dp; Bild mit
  Pixelprüfung). `SettingsStartScreenTest` 10 Tests grün (Kacheltext „Leiste, @-Befehle,
  Zwischenablage“; die Leisten-Zeile heißt „Knöpfe wählen und sortieren“ und die alte Seite
  „Leiste“; Bild dieses Bereichs jetzt `settings-area_bar-top.png`). `SettingsTypingAreaTest`
  9 Tests grün.
- `python3 tools/dev.py agent-tests` (2026-11-14): 792 Tests, 1 Fehler, `RgbSettingsScreenTest.thePreviewLightIsSmoothLikeTheGrid` (`ArrayIndexOutOfBounds` in
  `RgbTexture.gridPixel`, leeres Raster; berührt 38f nicht). Die Klasse allein danach: 13 Tests
  grün. Vermutlich reihenfolge- oder lastabhängig auf der geteilten Maschine, nicht geklärt. Kein Build (geteilte Maschine).
  `docs_sync --check`: grün.
- Bild (nicht versioniert): `app/build/agent-previews/settings-area_bar.png` (ganze Seite,
  390 × 2400 dp), mit `Leiste.dc.html` verglichen: Held, Karten, Chips, Reihenfolge, Texte, Punkte
  und Schalterfarben stimmen; gewählt ist TASTEN + VORSCHLÄGE wie im Mockup. Abweichend: echte
  Werte (z. B. „0 von 3“ statt „2 von 3“), Schalter im Kopf der Befehls-Karte, Kontakte-Zeile
  (Robolectric ohne Berechtigung), Karte am Ende, Systemschrift (38a).
- Offen: Prüfer-Review, Gerätetest (Karten am Telefon, Berechtigungsdialoge für Kontakte und
  Bilder, TalkBack, Skill-Dialog).

## Etappe 38g (Einstellungen: KI & Automationen)

- Auftrag (Lead, ROADMAP 38, 1:1 nach `docs/referenzen/einstellungen-mockup/KI.dc.html`): die
  Bereichsseite 06 mit dem Baukasten aus 38a, echte Werte, bisherige Seiten für Schlüssel,
  Skill-Belegung, Workflows und Diktat. Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein
  Gerätetest.
- Gebaut: `AgentAreaAiScreen.kt` (Held, Auswahlkarten „Anbieter“ mit Schlüsselstatus und „Ändern“,
  Karte „Skill-Tasten“ mit drei Kacheln, Abschnitte „Texte“, „Workflows“, „Diktat & Verlauf“;
  `FLAG_SECURE`, gesperrter Zustand), `agent_ai_area_strings.xml` (Englisch, Deutsch). Klein
  geändert: `AgentAreaScreen.kt` (eine Zeile Weiche, Kommentar an `SettingsAreas` für KI).
- Zuordnung: Karten in der Reihenfolge `CloudProviders.SUPPORTED` (OpenAI, Anthropic = `CLAUDE`,
  Google Gemini) ↔ `ModelSettings.provider`/`setProvider`; Hinweis = `ModelSettings.model(…)`,
  leer (Gemini ohne eigenes Modell) „Modell-ID selbst eintragen“. Schlüsselstatus nur über
  `EncryptedCredentialStore.contains` des Platzes des gewählten Anbieters. Kachel = `label`, leer
  der Name der Aktion („Nicht belegt“). Diktat: Erkenner fehlt → „Nicht verfügbar“, Mikrofonrecht
  fehlt → „Erlauben“, sonst „Bereit“.
- Abweichungen vom Mockup: Hinweise der Anbieterkarten zeigen das echte Modell („Modell:
  gpt-6-luna“ statt „Modell: eigenes oder Vorgabe“, „Modell: claude-haiku-5-5“ statt
  „Claude-Modelle“); „Ändern“ 44 dp hoch statt 40 (P120); Statuszeile hat zusätzlich „Kein
  Schlüssel gespeichert“, „wird geprüft“ und „nicht verfügbar“; „Neuer Workflow“ und „Import &
  Export“ öffnen die Workflow-Seite (dort Anlegen, Builder, Import/Export), „Auftragsstatus“ die
  Seite KI-Anbieter (dort die Liste). Gesperrt: Hinweis plus Karte „Seiten“ statt der Inhalte.
  Systemschrift wie in 38a.
- Tests (Robolectric, kein Gerätetest): `SettingsAreaAiTest` 11 Tests (Aufbau, Texte und
  Reihenfolge des Mockups, Kacheln nebeneinander, `FLAG_SECURE`; Anbieter in beide Richtungen
  inkl. Modell-Hinweisen, Modelle bleiben unverändert; Schlüsselstatus je Anbieter mit echtem,
  verschlüsseltem Testschlüssel, der in keinem Text, keiner Beschreibung erscheint und unverändert
  bleibt, „Ändern“ → `agent_ai`; gesperrtes Gerät ohne Anbieter, Status und Kacheln, die vier
  Seiten erreichbar; Kacheln mit echten Namen inkl. Workflow und „Nicht belegt“; Zielsprache und
  Ton lesen und über die Liste schreiben, Workflow-Anzahl, Zeilen öffnen ihre Seiten; Diktat
  „Nicht verfügbar“/„Erlauben“/„Bereit“; alles Anklickbare ≥ 44 dp; Bild mit Pixelprüfung von
  Held, Kachelfarben, gewählter und gedämpfter Anbieterkarte). `SettingsStartScreenTest`
  unverändert grün (P119: die vier Routen bleiben in `SettingsAreas.entries(AI)` und tragen auf der
  neuen Seite je einen `AREA_ROW_TAG`, P135).
- `python3 tools/dev.py agent-tests`: grün, 803 Tests in 89 Klassen laut Ergebnisdateien, 0 Fehler
  (2026-11-14, darin `SettingsAreaAiTest` 11 und `SettingsStartScreenTest`). Kein Build, keine
  Upstream-Suite (geteilte Maschine). `docs_sync --check`: grün.
- Bild (nicht versioniert): `app/build/agent-previews/settings-area_ai-full.png` (ganze Seite,
  390 × 2200 dp); mit `KI.dc.html` verglichen: Reihenfolge, Farben der Karten und Kacheln, Radien,
  Schlüsselzeile und Abschnitte stimmen; wie im Mockup liegt die Leucht-Pille der dritten Karte
  am Ende von „GOOGLE GEMINI“.
- Offen: Prüfer-Review, Gerätetest (FLAG_SECURE, Sperre und Entsperren mit offener Seite,
  echter Schlüssel, Diktat mit On-device-Erkenner, TalkBack).
## Etappe 38h (Einstellungen: System & Daten)

- Auftrag (Lead, ROADMAP 38): Bereich 07 1:1 nach `System.dc.html` mit dem Baukasten aus 38a, in
  eigener Datei, alles bisher Erreichbare bleibt erreichbar. Gebaut in einer Arbeitskopie, kein
  Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentAreaSystemScreen.kt`, `agent_settings_system_strings.xml` (Englisch, Deutsch),
  eine Zeile in `AgentAreaScreen.kt`; `UpdateSettings.checkedAt` (geschrieben von `Updates.check`),
  `FlatPreset.isApplied`, `KeyboardProfileStore.matchesCurrent`, `updateErrorText` aus
  `AgentUpdatesScreen.kt` herausgezogen; Upstream: Parameter `row` in `BackupRestorePreference` und
  `LoadGestureLibPreference`.
- Zuordnung (Annahme des Leads): Profilkarten = gesicherte Bereiche (Design, Tastenanordnung,
  Gesten; nur vorhandene), Flacher Look, „+ Neues Profil“ (→ Tastaturprofile); Knöpfe mit
  Rückfrage, hervorgehoben solange die Einstellungen ihnen entsprechen (P136). Die Mockup-Karte
  „ALLTAG“ (ein Profil über alle Bereiche) gibt es nicht, weil der Speicher nur getrennte Bereiche
  kennt. Abweichungen vom Mockup: Pfeil neben „UPDATES“ (Überschrift öffnet die Seite Updates),
  Knopf „Build N installieren“ nur bei einem neueren Build, zusätzliche Zeilen „Alle erweiterten
  Einstellungen“, „Alle Infos und Links“, Gestendaten (nur in der Sammelphase); Titel der
  App-Zeile ist der App-Name (im Debug-Build „Agent Keyboard Lab“).
- Tests (Robolectric, kein Gerätetest): `SettingsSystemAreaTest` 10 Tests (Texte und
  Abschnittsfolge des Mockups, keine Karte „Seiten“; `updateCardText` für Unbekannt, Aktuell,
  Verfügbar, veraltetes Ergebnis nach Update und Fehler; Karte zeigt den gespeicherten Stand, beim
  Öffnen kein Client und keine Anfrage, „Jetzt prüfen“ genau eine Anfrage an die Releases-API ohne
  `Authorization` über die Attrappe, Ergebnis und Zeit gespeichert, „Build N installieren“ →
  Updates; gesperrt nur Hinweis und Diagnose, kein Client; Profilkarten Role.Button ohne
  Auswahl, Flacher Look und gesichertes Design nach Rückfrage angewandt, Abbrechen ändert nichts,
  Hervorhebung folgt den Einstellungen, „+ Neues Profil“ → Tastaturprofile; URL-Erkennung und
  Hardware-Tastatur schreiben die echten Schlüssel; Emoji-Version zeigt „Android 14“, Dialog mit
  „Standard“ entfernt den Schlüssel; Dialoge Sichern/Wiederherstellen, Gesten-Bibliothek und
  Versteckte Funktionen öffnen; alle Seiten aus `SettingsAreas.entries(SYSTEM)` plus Debug und
  Export öffnen ihre Route; Weiterleitung aus `AgentAreaScreen`; alles Anklickbare ≥ 44 dp; Bild
  mit Pixelprüfung). `SettingsStartScreenTest` (P119), `UpdateCheckTest`,
  `KeyboardProfileStoreTest`, `FlatStyleTest` unverändert grün. Nicht geprüft: fünf Tipps auf die
  Version (im Debug-Test sind die Debug-Einstellungen immer sichtbar), Protokoll speichern und
  Lizenz-Link (Systemdialoge), Sperrwechsel während die Seite offen ist.
- `python3 tools/dev.py agent-tests`: grün, 811 Tests in 90 Klassen, 0 Fehler (2026-11-14). Kein
  Build, keine volle Upstream-Suite (geteilte Maschine). `docs_sync --check`: grün.
- Bild (nicht versioniert): `app/build/agent-previews/settings-area_system-full.png`; mit
  `System.dc.html` verglichen: Held, grün getönte Update-Karte mit hellem und umrandetem Knopf,
  Karte PROFILE mit Verlaufskarten und Leucht-Pillen, drei Zeilenkarten mit Punkten, Schaltern und
  Wert „Android …“ stimmen. Erster Entwurf schnitt Buchstaben am linken Rand ab (P137), behoben.
  Systemschrift statt Space Grotesk/Inter.
- Offen: Prüfer-Review (berührt keine Eingabepfade), Gerätetest (Aussehen, TalkBack, Dialoge im
  dunklen Schema, echte Update-Prüfung).
- Nachprüfung 38h (Befunde des Prüfers, 2026-11-14): Profilkarten, Flacher Look und
  Gesten-Bibliothek entstehen nur mit `credentialAccessAllowed`, sonst Hinweis (P145);
  `KeyboardProfileStore.matchesCurrent` wirft nicht mehr bei einem Wert außerhalb der Bindungen;
  Profilkarten nur nach Änderung bzw. `ON_RESUME` neu berechnet; Leucht-Pille `index % 3`;
  Download-/Installationsfehler als „Installation fehlgeschlagen“, „gerade eben“ unter einer
  Minute, „am <Datum>“ ab einer Woche; Debug-Untertitel „Freigeschaltet“. Neue Tests:
  `SettingsSystemAreaTest.beforeTheFirstUnlockNothingTouchesCredentialProtectedStorage` (Nutzer
  gesperrt bei offenem Sperrbildschirm, danach `ON_RESUME` zeigt die Karten),
  `aCurrentValueOutsideTheProfileBindingsDoesNotBreakThePage`,
  `KeyboardProfileStoreTest.matchesCurrentIsFalseInsteadOfThrowingForAValueOutsideTheBindings`;
  erweitert: Sperrtest prüft versteckte Profilkarten, `updateCardText` (Installationsfehler, gerade
  eben, Datum), Emoji-Version mit Wert aus dem Regler (OK → 30, „Android 11“) und „Standard“
  (Schlüssel neu gesetzt von `SupportedEmojis.load`, mindestens API 28, Zeile zeigt ihn), Zustand
  nach dem Neuzeichnen-Tipp. Gezielt (Robolectric): `SettingsLookScreenTest` 21,
  `SettingsSystemAreaTest` 12, `KeyboardProfileStoreTest` 9, `FlatStyleTest` 10,
  `SettingsStartScreenTest` 10 – 62 Tests, 0 Fehler. Kein `agent-tests`-Lauf, kein Build, kein
  Gerätetest (geteilte Maschine). Echte Direct-Boot-Prüfung auf einem Gerät steht aus.
- Zweite Nachprüfung 38h (Prüfer, 2026-11-14): Die Sperre für Profilkarten, Flachen Look und
  Gesten-Bibliothek war unnötig, denn die Einstellungen-Activity öffnet ihren Speicher mit dem
  DE-Kontext (`SettingsActivity.attachBaseContext`); nur `UpdateSettings` ist CE. Lead: Sperre
  auf die Update-Karte beschränkt, Hinweistext entfernt, P145 richtiggestellt; Test umbenannt in
  `beforeTheFirstUnlockOnlyTheUpdateCardWaits` und prüft jetzt, dass Profilkarten und
  Gesten-Bibliothek gesperrt sichtbar bleiben (Robolectric wirft bei CE-Zugriff nicht, geprüft
  wird nur das Sichtbare). Testlauf siehe Lead-Lauf vor Build 19.
## Etappe 38b (Einstellungen: Aussehen)

- Auftrag (Lead, ROADMAP 38): Bereichsseite Aussehen 1:1 nach
  `docs/referenzen/einstellungen-mockup/Aussehen.dc.html`, eigene Datei, nur Baukasten 38a, jede
  Zeile mit echtem Wert und bestehendem Dialog, alles Bisherige erreichbar. Gebaut in einer
  Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentAreaLookScreen.kt` (Designs, RGB-Karte, drei Abschnitte, letzte Zeile zur alten
  Seite), `agent_settings_look_strings.xml` (Englisch, Deutsch). Geändert: `AgentAreaScreen.kt`
  (eine Zeile Weiterleitung für LOOK, Kommentar an `SettingsAreas.entries(LOOK)`; die drei Ziele
  bleiben), `AgentRgbScreen.kt` (`targetLabel` `internal`). Upstream: `KeyboardScalePreference.kt`
  und `CustomFontPreference.kt` (optionaler Platz `row`, Standard unverändert).
- Abweichungen vom Mockup: Kacheln zeigen die echten Designs (Namen und Farben aus
  `MyDesigns`/`DesignTiles`) statt der Beispielnamen, Verlauf Hintergrund → Akzent (Tag/Nacht:
  Tag- → Nachthintergrund); zusätzlich unter dem Raster die Pille „Alle <n> Designs“ zur
  Design-Seite (die übrigen Kacheln, Farbsätze aus HeliBoards Farbeditor); „Bearbeiten“ ist ohne
  gewähltes eigenes Design ausgegraut (eingebaute Looks sind nicht bearbeitbar). Tag/Nacht und
  Navigationsleiste sind Schalter statt Wert und Pfeil (Auftrag: Schalter schreiben echte
  Einstellungen); Tag/Nacht nur ab Android 9 wie bisher. Schalter 52 × 30 dp aus dem Baukasten
  (Mockup 56 × 32). Werte: „Tastenabstand“ als Faktor „1,0“ wie im Mockup (der Dialog zeigt %),
  „Geteilte Tastatur“ nennt die eingeschalteten Lagen. Zusätzliche letzte Zeile „Alle
  Aussehen-Einstellungen“ (Stil, Symbolstil, Tastenränder, Farben, Symbole anpassen,
  Leertastentext, Höhe der unteren Reihe). Ränder, Schriftgröße, Emoji und Hintergrundbild öffnen
  eine Liste mit den Upstream-Zeilen (ein Tipp mehr), weil es je mehrere Einstellungen sind.
- Tests (Robolectric, kein Gerätetest): `SettingsLookScreenTest` 18 Tests (Texte und Reihenfolge
  des Mockups, Karte „Seiten“ weg; Standardwerte und geänderte Werte samt Dateien; Tag/Nacht,
  Navigationsleiste und RGB-Schalter schreiben die echten Einstellungen, RGB nur `enabled`;
  RGB-Zusammenfassung mit zwei und drei Zielen und 30/60 Hz; RGB-Karte, „Alle Designs“ und letzte
  Zeile öffnen genau `SettingsAreas.entries(LOOK)`; Kacheln wählen Dunkel, Flacher Look, eigenes
  Design; gewählte Kachel von der Design-Seite erscheint; „Bearbeiten“, „+ Neues Design“ und langes
  Drücken öffnen den Editor; Höhen-Dialog, vier Gruppen-Dialoge mit den Upstream-Zeilen und deren
  eigener Dialog; Geteilte Tastatur schreibt `split_keyboard_landscape` und zeigt den
  Teilungsabstand; Eigene Schrift öffnet die Dateiauswahl bzw. „Laden/Löschen“ und löscht; alles
  Anklickbare ≥ 44 dp; Bild mit Pixelprüfung). `SettingsStartScreenTest` (10) und
  `SettingsKitTest` (4) unverändert grün.
- Gezielt (Robolectric, 2026-11-14): `SettingsLookScreenTest` 18, `SettingsStartScreenTest` 10,
  `SettingsKitTest` 4, `DesignTilesTest` 4, `DesignEditorTest` 5, `MyDesignsTest` 13,
  `RgbSettingsScreenTest` 13 – 67 Tests, 0 Fehler. `python3 tools/dev.py agent-tests` lief vor der
  Korrektur P124 zweimal mit je 790 Tests: einmal rot in
  `SettingsLookScreenTest.switchesWriteTheRealPreferences` (Ursache gefunden: ungenutzter
  Parameter `version`, P124; danach mit `DesignTilesTest`/`DesignEditorTest` davor nachgestellt und
  grün), einmal rot in `DesignTilesTest.theSystemTileWritesWhatTheSwitchAndBothColourPickersWrite`
  (`emoji_max_sdk` taucht zeitabhängig in den Einstellungen auf; nicht von 38b berührt, gezielt
  grün). Der volle Lauf nach der Korrektur brach ab (Container ohne Speicher); ihn macht der Lead.
  `docs_sync --check`: grün. Kein Build (geteilte Maschine).
- Bild (nicht versioniert): `app/build/agent-previews/settings-area_look.png` (390 × 2200 dp), mit
  `Aussehen.dc.html` verglichen: Held, Karten, Radien, Raster 3 × 2, Pillen, RGB-Streifenbild,
  Abschnitte und Punktfarben stimmen; lange Kachelnamen („Systemeinstellung“) werden gekürzt.
  `SettingsStartScreenTest.renderStartPageAndAreaPages` schreibt dieselbe Datei in 1180 dp Höhe;
  maßgeblich ist der Lauf von `SettingsLookScreenTest.renderLookPage`.
- Offen: Prüfer-Review, Gerätetest (Aussehen am Telefon, TalkBack, Dialoge, Dateiauswahl).
- Nachprüfung 38b (Befunde des Prüfers, 2026-11-14): `ConfigurationCompat.getLocales` statt
  `configuration.locales` (API 24+, minSdk 21); Eigene Schrift, Emoji und Hintergrundbild zeigen
  nach Laden/Löschen den neuen Wert (P146: `ON_RESUME`, Schließen des Gruppen-Dialogs,
  `CustomFontPreference(onChanged)`, eigener Einstellungs-Listener); Gruppen-Dialoge werten ihre
  Bedingungen bei offenem Dialog neu aus (Emoji: Tastengröße ab Skalierung ≠ 1, Hautton ab
  Emoji-Version 24); „Tastenabstand“ nur mit Tastenrändern wie auf der alten Seite (vorher immer).
  Neue Tests: `SettingsLookScreenTest.keyGapRowFollowsTheKeyBorders`,
  `fileOnlyChangesShowAfterResumeDeleteAndClosingTheDialog`,
  `emojiDialogReadsItsConditionsAgainWhileOpen`; Standardwerte prüfen, dass „Tastenabstand“ ohne
  Ränder fehlt, Reihenfolge/44-dp-Test mit Rändern. Testlauf siehe Nachprüfung 38h (gleicher Lauf).

## Etappe 41 (Formatwächter)

- Auftrag (Lead, ROADMAP 41): Hinweis-Chips nur in Feldern mit eindeutigem Typ, nie automatisch,
  ein Tipp übernimmt; E-Mail (Domain-Tippfehler, fehlendes `@`, Leerzeichen), Telefon, IBAN
  (Modulo 97, grüner/roter Punkt, Viererblöcke), Dezimalzeichen (nur Hinweis); reine Funktionen
  in `agent-core`, Schalter „Formatwächter“ (an) auf Tippen & Korrektur → Regeln.
- Größenmessung libphonenumber (vor dem Einbau): Jar 9.0.40 von Maven Central 360 070 Byte
  (68 Klassen 257 KB, 545 Metadaten-Dateien 331 KB entpackt bzw. 126 KB gepackt, keine
  Abhängigkeiten). Debug-APK vorher (`tools/dev.py build`, 2026-11-14) 38 660 284 Byte. Der
  zweite Build nach dem Einbau entfiel (Speicher der geteilten Maschine, Anweisung des Leads);
  geschätzt etwa 0,35 MB mehr (Jar gepackt, Klassen als Dex), also weit unter 1,5 MB:
  libphonenumber statt eines eigenen Formatierers.
- `./gradlew :agent-core:test`: grün, 331 Tests, 0 Fehler, darin `format.FormatGuardTest` 28
  (Domain-Tippfehler von 16 Anbietern, richtige und unbekannte Domains, Groß-/Kleinschreibung,
  Punkt am Ende, Umlaut-Tippfehler und echte Umlaut-Domains ohne Hinweis, Domains beim Tippen,
  Abstandsgrenzen, zwei gleich nahe Anbieter, Leerzeichen, fehlendes `@`; gültige IBANs aus DE, AT,
  ES, CH, GB, NL, FR, ungültige Prüfziffern, falsche Längen und Formen; Telefon national →
  international für DE, AT, CH, ES, US, `00`/`+`-Normalisierung, ungültige und schon formatierte
  Nummern; Dezimalzeichen de/es/en, Tausender-Fall).
- `./gradlew :app:testDebugUnitTest` gezielt: `FormatGuardChipsTest` 9 (Feldtypen, Chips nur im
  richtigen Typ, nie in Passwort-/Zahlenpasswortfeldern, Inkognito, No-Learning, gesperrt, ohne
  Einstellungen; Schalter aus; nur ganzes Feld; Bauen ändert nichts, Tipp genau einmal; IBAN-Punkt
  grün/rot, Gruppieren nur gültig; Dezimal-Hinweis ändert nie; Sprache aus `hintLocales`),
  `InputLogicTest.formatGuardChipChangesTheFieldOnlyOnATapAndOnce` (echter Host: E-Mail, Telefon,
  IBAN, zweiter Tipp auf alten Chip abgelehnt, Schalter aus), dazu unverändert grün
  `SettingsTypingAreaTest` 9, `SettingsStartScreenTest` 10, `KeyboardCommandsTest` 5,
  `EmojiMixCommandTest` 13 (`--max-workers=1`, 2026-11-14).
- Nicht gelaufen: `tools/dev.py agent-tests` (der Lead führt die volle Suite aus), Upstream-Suite,
  Build nach dem Einbau. Keine Engine-Datei geändert (`InputLogic`, `RichInputConnection`,
  `PointerTracker` unverändert); der Ersatz geht über das vorhandene
  `InputLogic.replaceCommandText`. `docs_sync --check`: grün.
- Offen: Prüfer-Review, Gerätetest (Leiste in Telefon- und Zahlenfeldern echter Apps, Ersetzen in
  Bank- und Anmeldefeldern, TalkBack).
- Nachprüfung (Prüfer-Befunde, 2026-11-14): M1 `FormatGuardChips.isBlocked` prüft
  `IME_FLAG_NO_PERSONALIZED_LEARNING` selbst (InputAttributes zählt es nur in Textfeldern als
  Inkognito); M2 `EmailCheck`: echte TLD bleibt (nur Anbieter mit derselben TLD werden
  verglichen), eine andere TLD nur als Tippfehler einer Anbieter-TLD, Liste `KNOWN_DOMAINS` echter
  Varianten (`online.de`, `mail.com`, `hotmail.fr` …) nie mit Hinweis; N5 der Tipp prüft vor dem
  Ersetzen erneut, dass hinter der Schreibmarke nichts steht; N6 Land für Telefon: Feld, dann
  Tastatur-Subtyp, dann Systemsprache (`FormatGuardChips.country`, `systemCountry`), dann
  Sprache; N7 KDoc-Beispiel korrigiert, App-Liste im Baustein-Editor ohne Symbole. Metadaten von
  libphonenumber werden weiter beim ersten Telefon-Hinweis im Hauptthread geladen (ein
  Vorladen im Hintergrund bräuchte eine neue Leisten-Aktualisierung danach; offen als Gerätetest,
  P140). Tests: `FormatGuardTest` 29 (neu `realDomainsOfOtherCountriesOrServicesGetNoHint`: alle
  gemeldeten Domains, echte TLDs anderer Länder, TLD-Tippfehler `.cpm`/`.comm`/`.ed`/`.nte`, jede
  bekannte Domain ohne Hinweis; alle bisherigen Positivfälle unverändert grün),
  `FormatGuardChipsTest` 12 (neu: No-Learning in Telefon- und Kommazahlfeld, Land aus Subtyp,
  System (AT mit `0664`) und Feld, Tipp nach Text hinter der Schreibmarke). Befehle siehe
  Nachprüfung von Etappe 42.

## Etappe 42 (Textbausteine 2.0)

- Auftrag (Lead, ROADMAP 42): `@snip` mit Vorlagensprache in `agent-core`, Ausfüllfeldern in der
  Leiste, Cursor-Marke, App-Beschränkung, Editor mit Vorschau. Gebaut in einer Arbeitskopie, kein
  Prüfer-Review, kein Gerätetest.
- Gebaut: `C/SnippetTemplate.kt` (`SnippetTemplate`, `SnippetApps`), `SnipCommand.kt`
  (Erweiterung beim Tipp, `Filling`, `onEnter`, `SystemClipboard`, `editorPreview`),
  `SnippetStore.kt` (`storageVersion` 2, `apps`, `literal`), `AgentSnippetsSection.kt`
  (`SnippetEditor`, `AppChooser`), `KeyboardCommands.kt` (`Command.onEnter`,
  `Host.moveCursorBack`, `onEnter`, Host als eigene Funktion), `LatinIME.java` (Enter-Hook in
  `onEvent`, `moveAgentCursorBack`), `agent_snippet_strings.xml` (Englisch, Deutsch). Nicht
  geändert: `InputLogic`, `RichInputConnection`, `PointerTracker`, `AgentArea*Screen.kt`.
- Entscheidungen: Felder nutzen den vorhandenen Weg der Befehlsargumente (der Wert wird im Feld
  hinter „@snip name Feld: “ getippt, die Leiste zeigt Feld und Wert), statt Tasten in ein eigenes
  Eingabefeld umzuleiten; so bleibt die Engine unberührt und der Wert geschützt. Speicher ohne
  Umschreibung: Version 1 wird gelesen, ihre Bausteine bleiben wörtlich (`literal`).
- Tests (JVM bzw. Robolectric, kein Gerätetest): `SnippetTemplateTest` 16 (Beispiel des Owners,
  Datum über Monats-, Jahres- und Schaltjahresgrenzen mit fester Uhr, Wochen, Wochentage,
  Sprachen de/en/es und Rückfall Deutsch, Groß-/Kleinschreibung, Zwischenablage, Felder einmal
  je Name, ungültige Feldnamen, Cursor (erster zählt, UTF-16), `{{`, Unbekanntes, offene und
  verschachtelte Klammern, 2000 Zufallstexte ohne Ausnahme, wörtliche Vorlagen, keine Texte in
  `toString`, Paketnamen). `SnipCommandTest` 22 (davon 13 neu: Erweiterung erst beim Tipp,
  Tastatursprache, Cursor zurück, Beispiel des Owners über Leiste und Enter, mehrere Felder und
  gleicher Name, gescheiterter Schritt und Abbrechen, Enter ohne Feld, vergessene Werte,
  App-Beschränkung, Zwischenablage-Regeln mit Hinweis, echte Zwischenablage mit Verlauf aus,
  vertraulich gemerkt und markiert, zu lang, leer, gesperrt; Passwortfeld; alte Bausteine;
  Editor-Vorschau), `SnippetStoreTest` 8 (Version-1-Datei, Version 2 mit Apps, kaputte Dateien;
  die alte Prüfung „Version 2 ist ungültig“ prüft jetzt Version 3 und 0),
  `InputLogicTest.typedSnippetFieldTakesEnterThenInsertsAndPlacesTheCursor` (echter Host: Tipp,
  Wert getippt, Enter fügt ein statt zu senden, Datum in der Tastatursprache, Schreibmarke).
  Zusätzlich grün: `KeyboardCommandsTest`, `CommandTemplatesTest`, `ClipCommandTest`,
  `InputLogicTest.typedCommand*` (2026-11-14). `python3 tools/dev.py agent-tests` nicht gelaufen
  (Auftrag: der Lead lässt die volle Suite laufen), kein Build, keine Upstream-Suite.
  `docs_sync --check`: grün.
- Offen: Prüfer-Review (Enter-Hook, P141–P143), Gerätetest (Feldabfrage und Enter in Messengern
  mit Senden-Taste, Schreibmarke in WhatsApp/Telegram, App-Auswahl und Paketsichtbarkeit,
  Zwischenablage mit vertraulichem Clip), Enter einer Hardware-Tastatur (P142).
- Nachprüfung (Prüfer-Befunde, 2026-11-14): N2 `SnipCommand.onEnter` nimmt Enter während einer
  Feldabfrage immer (sonst schickte die App den Befehlstext), ruft aber nur `next`, wenn
  `Host.canReplaceNow` (echter Host: `LatinIME.canReplaceAgentCommand` = keine blockierte Eingabe
  und keine laufende Geste, neuer Getter `InputLogic.hasPendingBatchInput`); sonst bleibt das Feld
  gefragt, kein Hinweis „abgelaufen“. N3 Hardware-Enter (`KEYCODE_ENTER`/`NUMPAD_ENTER` ohne
  Modifikator) fragt in `KeyboardActionListenerImpl.onKeyDown` zuerst `KeyboardCommands.onEnter`,
  auch bei ausgeschalteter Hardware-Tastatur-Einstellung; Wiederholungen und das Loslassen
  derselben Taste werden mit verschluckt (P142). N4 `SnipCommand.longArgument` (500 statt 200
  Zeichen), ab 40 Restzeichen „(noch N Zeichen)“ im Feld-Chip. N1 nicht geändert: das Setzen der
  Schreibmarke nach `{cursor}` im selben Batch wie das Ersetzen bräuchte einen Umbau von
  `RichInputConnection.replaceTextBeforeCursorIfUnchanged` (Prüfung nach dem Commit); bleibt zwei
  Schritte, Gerätetest-Punkt (P147). Tests: `SnipCommandTest` 24 (neu: Enter während einer Geste
  genommen ohne Änderung, danach weiter; lange Werte bleiben Befehl, Rest-Hinweis, Einfügen),
  `InputLogicTest.hardwareEnterDuringASnippetFieldMovesOnInsteadOfSending` (echter Host: Enter
  über `LatinIME.onKeyDown` springt weiter und fügt ein, Wiederholung nur einmal, Loslassen
  genommen, ohne Feld bleibt die Taste bei der App, `checkConnectionConsistency`). Gelaufen:
  `./gradlew :agent-core:test --tests 'dev.agentkeyboard.core.format.*'` und gezielt
  `:app:testDebugUnitTest` mit `FormatGuard*`, `SnipCommandTest`, `SnippetStoreTest`,
  `*InputLogicTest`, `KeyboardCommandsTest` (`--max-workers=1`, 2026-11-14): `agent-core`-Format
  grün; App 238 Tests, 1 Fehler = geerbtes `InputLogicTest.insertLetterIntoWordHangulFails`; nach
  der letzten Änderung am Feld-Chip `SnipCommandTest` 24, `FormatGuardChipsTest` 12 und die drei
  `InputLogicTest`-Fälle (Hardware-Enter, Baustein, Formatwächter) erneut grün. Nicht gelaufen:
  volle Suite, Build, Gerätetest. Engine-Änderungen (Prüfer nötig): `InputLogic.java` (nur der
  Getter), `LatinIME.java` (`canReplaceAgentCommand`), `KeyboardActionListenerImpl.kt`
  (Hardware-Enter).

## Zweite Nachprüfung 41/42 (Lead, 2026-11-14)

- Prüfer (nur Lesen, Python-Nachbau von `EmailCheck` mit rund 80 Domains): M1, M2, N2–N7 in
  Ordnung, N1 ehrlich dokumentiert; kein hoher Befund. Vom Lead behoben: echte Domains `ymail.com`,
  `email.com`, `gm.com`, `gmc.com`, `ms.com`, `ge.com`, `cloud.com`, `weg.de`, `life.com`,
  `line.com` ohne Hinweis (`KNOWN_DOMAINS`, Test erweitert); Hardware-Enter: `onKeyUp` nimmt das
  Loslassen nach Tastencode auch mit inzwischen gedrücktem Modifikator, `agentEnterDown` wird bei
  blockierter Eingabe zurückgesetzt; Telefonland aus der Systemsprache nur, wenn sie die Sprache
  der Tastatur ist (`systemLocale`; Test: en-US-System mit deutscher Tastatur ergibt +49). Bekannte
  Lücken dokumentiert (P148: Tippfehler, die eine echte TLD ergeben; P149: Werte über 500
  Zeichen). Testlauf siehe Lead-Lauf vor Build 19.
- GitHub-Lauf auf dd28d93: Agent und Upstream grün, Lint rot (MissingTranslation in fünf neuen
  Textdateien der Bereichsseiten, P150). Behoben mit `tools:ignore`; `lintDebugNoMinify` lokal grün.

## Etappe 44 (Zwischenablage-Wächter und Tresor)

- Auftrag (Lead, ROADMAP 44, Owner 2026-11-14): jeden neuen Clip ohne Rückfrage sortieren
  (Geheimnis, Einmalcode, persönliche Daten, normal), reiner Klassifikator in `agent-core`,
  Bereich „Tresor“ und „Einmalcodes“ in der Verlaufsansicht, Geheimnisse und Codes nur im
  Speicher. Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Entscheidet die offene Frage aus `docs/HANDOFF.md` „vertrauliche Clips im normalen Verlauf“:
  nein. Vertraulich markierte Clips, Clips aus Passwortfeldern und alles, was der Wächter als
  Geheimnis oder Code erkennt, kommen nie in `ClipboardDao`; vorher gespeicherte, nicht
  angeheftete werden beim Öffnen der Ansicht gelöscht (Handoff-Eintrag aktualisiert der Lead).
- Vorher geprüft: Verlauf heute. `ClipboardHistoryManager.fetchPrimaryClip` schrieb jeden
  Text-Clip ohne Blick auf `IS_SENSITIVE` in die Datenbank (DE, Tabelle `CLIPBOARD`, Cache
  `ClipboardDao.cache`); vertraulich war nur die Anzeige im Leisten-Chip (Sternchen) und der Hash in
  `SensitiveClips` für `@clip`. Jetzt entscheidet `ClipVault.offer` vor `addClip`.
- System-Zwischenablage leeren (Frage vor dem Bau): AOSP `ClipboardService.java` (Spiegel
  `aosp-mirror/platform_frameworks_base`, Zweig `main`, gelesen 2026-11-14, `android.googlesource.com`
  war aus der Sitzung nicht erreichbar): `clearPrimaryClip` prüft `clipboardAccessAllowed(
  OP_WRITE_CLIPBOARD, …)`, dort „Writing is allowed without focus. allowed = true“, danach nur
  AppOps; eine Ablehnung gibt still zurück. Upstream ruft `clearPrimaryClip` schon bei „Verlauf
  leeren“ aus der Tastatur auf. Gebaut eng: nur nach einem Tipp auf ein Geheimnis im Tresor, nur
  wenn die Zwischenablage noch denselben Text (ab Android 8 denselben Zeitstempel) hält, danach
  zurückgelesen (P156). Auf Android 16 nicht auf einem Gerät geprüft; ob Hersteller-Verläufe
  (Samsung, Gboard-Sync) den Clip behalten, ist offen.
- Entscheidungen des Klassifikators (konservativ, Einzelheiten in `docs/ARCHITECTURE.md` →
  Kern): Geheimnis nur bei starkem Signal (Markierung, privater Schlüssel, bekannte
  Schlüsselformate und JWT überall im Clip, ein einzelnes zufälliges Token, ein passwortartiges
  Wort); Hex (Git-Hashes, SHA-256, MD5, UUIDs, Farben), Pfade, Links, E-Mail, Namen mit `@`/`#`,
  `data:`-URIs, lange Base64-Blobs (über 200 Zeichen) und Text mit Leerzeichen bleiben normal.
  Kurze Base64-Werte mit Ziffern (Schlüssel) sind Geheimnisse. Einmalcode: 4–8 Ziffern allein
  (keine Jahreszahl 1900–2099) oder in einem Satz bis 300 Zeichen mit Schlüsselwort (de/en/es).
  Bekannte Grenzen: passwortartige Produktnamen wie „iPhone15-Pro!“ gelten als Geheimnis; eine
  kopierte fünfstellige PLZ allein gilt als Code; zufällige Tokens mit wenigen Ziffern werden
  übersehen (dann normaler Verlauf).
- `./gradlew :agent-core:test`: grün, 369 Tests, 0 Fehler, darin neu `clip.ClipGuardTest` 21
  (Schlüsselformate OpenAI/Anthropic/GitHub/AWS/Slack/Google/Stripe auch in Zeilen und Code, JWT,
  privater Schlüssel, Markierung; Tokens und Passwörter; deutsche Wörter, Komposita und
  Kennungen; Links; Git-Hashes, SHA-256, MD5, UUID, Pfade, Dateinamen; Code ohne Schlüssel;
  Base64 kurz/lang/`data:`; Codes allein und in Sätzen de/en/es; Sätze ohne klaren Code
  (Datum, Telefon, Preis, zwei Zahlen, „Spinne“); IBAN DE/AT/ES mit und ohne Leerzeichen;
  Telefon DE/AT/ES; E-Mail; Adressen de/at/es/en; Maske zeigt höchstens vier Zeichen des
  Geheimnisses; `toString` ohne Text; sehr lange Clips) und `format.FormatGuardTest` unverändert
  grün (`PhoneFormat.isValid` neu).
- `./gradlew :app:testDebugUnitTest` gezielt (`--max-workers=1`, 2026-11-14): neu `ClipVaultTest` 16
  (Geheimnisse, Codes und markierte Clips nie in der Datenbank, IBAN und Text schon; Clip aus dem
  Passwortfeld nirgends; Verlauf aus: nichts behalten, `freshest` liest nur den aktuellen Clip, nie
  ein Geheimnis; gesperrt und Inkognito behalten nichts; alte Geheimnisse und Codes verlassen den
  Verlauf, angeheftete bleiben; Ablauf 2 min/10 min mit Testuhr, kein Zurückkommen beim erneuten
  Lesen; erstes Einfügen entfernt das Geheimnis, der Code bleibt; Etappe-45-Abfrage nach Art und
  Alter; Maske auf dem Bildschirm und in allen `contentDescription`s, kein Teil des Schlüssels in
  der Ansicht; Tipp fügt das Geheimnis einmal ein und leert dieselbe System-Zwischenablage, einen
  anderen Clip nicht; Tipp auf einen Code fügt nur die Ziffern ein; kein Tresor in Passwortfeld,
  Inkognito, gesperrt, Tipp nach dem Sperren fügt nichts ein; Ablauf bei offener Ansicht;
  Beschriftungen; kein Leisten-Chip für Geheimnisse), dazu unverändert grün `ClipCommandTest` 10,
  `FlatClipboardTest` 8, `ScreenshotChipTest` 14, `SnipCommandTest` 24, `FlatStyleRenderTest` 5,
  `InputLogicTest.screenshotChip*` und `generated*Copy*` 9.
- Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite und Build (geteilte Maschine, Anweisung
  des Leads), Lint. Keine Engine-Datei geändert (`InputLogic`, `RichInputConnection`,
  `PointerTracker` unverändert); geändert nur schon geänderte Upstream-Dateien
  (`ClipboardHistoryManager.kt`, `ClipboardHistoryView.kt`, `ClipboardAdapter.kt`).
  `docs_sync --check`: grün.
- Offen: Prüfer-Review, Gerätetest (Leeren der Zwischenablage auf Android 16, TalkBack in der
  Ansicht, echte SMS-Codes und Passwortmanager, Höhe der Liste mit zwei Tresorreihen).
## Etappe 43 (Symbole malen: Punkte und Start nach dem Tippen)

- Auftrag (Lead, Rückmeldung des Owners zu Build 19): (A) bei ÷, % und allen Symbolen mit einem
  getippten Punkt geht das Symbol verloren oder es kommen Symbol und Buchstabe; (B) direkt nach dem
  Tippen eines Worts erkennt die Tastatur oft keine Zeichnung. Gebaut in einer Arbeitskopie, kein
  Prüfer-Review, kein Gerätetest. Das „&“ der Rückmeldung als „und“ gelesen: seine Vorlage ist ein
  Zug ohne Punkt, unverändert.
- Ursache A (aus dem Code, im Modell gemessen): Ein Tipp in der Pause war nur dann ein Punkt, wenn
  `InkDots` ihm an der Lage zustimmte (0,12 seitlich, 0,25 näher/weiter); eingebaut hatte nur ÷
  Punkte. Sonst wurde das Symbol sofort geschrieben und der Tipp getippt („Symbol + Buchstabe“);
  ein % mit getippten Kreisen war nie möglich. Ursache B (verifiziert): HeliBoard setzt nach einem
  getippten Buchstaben 500 ms `mAfterFastTyping` (`GestureStrokeRecognitionPoints.addDownEventPoint`,
  `mGestureFastTypingCooldown`); `isStartOfAGesture` verlangt dann 6 Tastenbreiten, über 450 ms
  fallend auf 0,35. Der erste Symbolstrich läuft über genau diese Erkennung. Nachweis:
  `SymbolInkTest.drawingRightAfterTypingAWordStartsInk` mit abgeschalteter Änderung
  (`gestureTypingTime` liefert die alte Zeit) scheitert schon bei 100 ms (kein `onStartBatchInput`),
  mit Änderung grün. Die Einstellung „Schnelltipp-Sperre“ steht auf der Gestenseite nur bei
  Gestenschreiben (bei Symbole malen ausgeblendet, `GestureTypingScreen`), auf der Bereichsseite
  nie; sie wirkt beim Malen jetzt nicht mehr und bleibt deshalb ausgeblendet.
- Gebaut (Kern): `InkDots.isDot` als möglicher Punkt (Kreis `DOT_REACH` 0,5 der Größe des
  punktlosen Teils, `BASE_DISTANCE` 2,3 statt 1,8, weniger Punkte als das Symbol, Regel 4 nur
  gegen Symbole ohne Punkte), neu `InkDots.keeps` (ganze Zeichnung = Symbol mit genau so vielen
  Punkten und jeder Punkt höchstens `KEEP_REACH` 0,35 von einem eigenen Punkt); `InkSymbols`: %
  mit Strich und zwei Punkten (auch gestaucht), ‰, !, ¡, ?, ¿ (118 statt 105 Vorlagen);
  `InkTap.AFTER_TYPING_MILLIS` 500, `START_AFTER_TYPING_KEYS` 0,75. App: `SymbolInk` (mögliche
  Punkte als ein Punkt, `resolve`, `Tapper`, `takeWaiting` mit Rückruf, `onWaiting` mit
  `possibleDots`, `gestureTypingTime`), `SymbolDrawing` (`keeps` mit eigenen Vorlagen, Vorschau
  entscheidet wie das Schreiben), `PointerTracker` (siehe unten).
- Messung (`CT/InkDotFlowTest`, neu, Finger-Modell `InkFingerModel.drawDotted`: Striche zuerst,
  Punkte danach als Tipps, %○ mit halb winzigen Kreisen; 1,5–3 Reihen hoch, 2,75 px/dp; je 200),
  vorher = Stand Build 19 mit demselben Modell: ÷ 142 → 197, % (Tupfer) 0 → 195, %○ 10 → 106,
  ‰ 0 → 163, ! 0 → 180, ¡ 0 → 172, ? 0 → 173, ¿ 0 → 169 (vorher nicht eingebaut); zusammen 152 →
  1355 von 1600. Buchstaben direkt nach Symbolen ohne Punkte (je Symbol 20 Zeichnungen, dann 1–4
  Buchstaben zufällig auf der Tastatur): verloren 3 → 2 von 1875 (beide nach „|“, als ! bzw. ¡),
  Symbol geändert 0 → 2 von 760, Reihenfolge immer richtig. Abstimmung: `DOT_REACH` 0,35/0,5/0,7
  und `KEEP_REACH` 0,25/0,3/0,35 gemessen; ohne Lageprüfung in `keeps` (nur Abstand ≤ 1,0–1,4)
  wurden 20 % der Buchstabenpaare über und unter einem Strich zu ÷ (verworfen).
  `InkDotsTest.lettersTappedAroundADrawnDashAreRarelyDots` (Paare, schlimmster Fall): 770 von 8000
  Buchstaben werden Punkte, 1741 von 4000 ersten Buchstaben warten als mögliche Punkte.
  Erkennung: `InkBenchmarkTest` hart 96,4 % (36: 96,2 %; neue Symbole ‰ 90, ! 100, ¡ 98, ? 100,
  ¿ 96), mild 99,9 %, ⇒ des Owners 190/200 ⇒, 0 ≠; `InkRecognizerTest` gestörte Vorlagen 98,3 %
  (% 259/300), Kritzeleien 10/300, 3,4 ms je Zeichnung gegen 118 Vorlagen, 9,2 ms gegen 328.
  Nur synthetisch; nichts davon am Telefon gemessen.
- Abwägung (dokumentiert in FEATURES, ANLEITUNG, `InkDots`): Ein möglicher Punkt erscheint als
  Buchstabe erst nach der Pause (höchstens so viele wie das Symbol Punkte hat, danach schreibt der
  nächste Tipp sofort). Verloren ist ein Buchstabe nur als Teil eines Punkt-Symbols an den
  richtigen Stellen (zwei Buchstaben über und unter der Mitte eines Strichs: ÷; einer unter einem
  senkrechten Strich: !); vorher reichte ein Buchstabe über oder unter der Mitte. Ein Symbol, das
  mit einem Punkt beginnt (ein Tipp allein), bleibt unmöglich. % mit winzigen Kreisen (Strich, der
  kein Tipp ist, aber zu klein für die Kreis-Vorlagen) ist schwach (53 %); gemischte Vorlagen
  (ein Kreis, ein Punkt) halfen im Modell (89 %), scheiterten aber vollständig am Rauschen von
  `InkRecognizerTest` (P152) und sind entfernt. Bei `cancel` (Editorwechsel, abgebrochener Touch)
  gehen mögliche Punkte mit der Zeichnung verloren.
- Grenze nach dem Tippen (B): 0,75 Tastenbreiten vom Aufsetzpunkt innerhalb von 500 ms nach einem
  Buchstaben; danach HeliBoards üblicher Start (0,35 Tasten ab der schnellen Bewegung). Ein
  rutschender Tipp von 0,7 Tasten in 30 ms bleibt nach dem Tippen Buchstabe und ist 2 s später ein
  Strich (wie vor 43). Keine Mindestdauer: ein schnell gezogener Strich dauert nicht länger als ein
  rutschender Tipp. Ohne Symbole malen unverändert
  (`SymbolInkTest.withoutDrawnSymbolsTheFastTypingCooldownStays`).
- Geänderte Prüfungen alter Tests (Grund: sie beschrieben die strenge Regel von 31, die 43 auf
  Wunsch des Owners ersetzt): `InkDotsTest.tapsAwayFromTheDotsOfADashAreLetters`,
  `lettersBesideTheMiddleOfADashAreLetters`, `earlierDotsAreNotPartOfTheLine` prüfen jetzt das
  Ende (`isDot` und `keeps`, Hilfe `endsAsDots`) statt nur `isDot`: Tipps abseits bleiben
  Buchstaben, auch zusammen mit einem richtigen zweiten Punkt; ein einzelner Buchstabe über der
  Mitte ist nie ÷. `lettersTappedAroundADrawnDashAreRarelyDots` misst Paare über/unter dem Strich
  (Grenze 11 %, vorher 12 % einzelner Tipps). `withoutSymbolsWithDotsEveryTapIsALetter` und
  `SymbolInkTest.dotsCountOnlyForSymbolsWithDots` lassen alle Vorlagen mit Punkten weg (vorher nur
  ÷). `ownSymbolsWithDotsCount` nimmt ein eigenes „⊙“, weil ! jetzt eingebaut ist.
  `SymbolInkTest.aTapInThePauseWritesTheSymbolFirstAndThenTypesItsLetter` und
  `lettersTypedInThePauseDoNotSetThePace` tippen weit weg von den Punkten (330, 140) statt über dem
  linken Ende (jetzt ein möglicher Punkt, eigener Test `aTapNearADotOfASymbolWaitsAndIsTypedAfterIt`);
  `aTapHeldStillIsALetterNotADot` prüft nach der Pause. `InkAreaTest` (Finger) zieht Punkte am
  Anfang hinter den ersten Strich (P152). Keine Prüfung entfernt oder abgeschwächt, keine Ausnahme.
- Neue Tests: `InkDotFlowTest` (2, mit Grenzen), `SymbolInkTest` (11: möglicher Punkt wird Buchstabe,
  einzelner Tipp über der Mitte, Reihenfolge mit späterem Tipp, ÷ unterer Punkt zuerst, ÷ mit
  seitlichen Punkten, % mit Tupfern, % mit kleinem Kreis und Tupfer, ! und ?, Malen 100/200/400 ms
  nach einem Wort, rutschender Tipp, ohne Malen bleibt die Sperre), `InputLogicTest.symbolDraw*`
  (3: Buchstabe nach dem Symbol samt Vorschau „✎ –“, ÷ aus zwei Tipps, Vorschau-Chip mit möglichem
  Punkt; der Tapper dort ein Ersatz, der echte `typeInkTap` läuft in `SymbolInkTest`).
- Gelaufen (2026-11-14, `--max-workers=1`): `./gradlew :agent-core:test` grün;
  `:app:testDebugUnitTest --tests 'helium314.keyboard.agent.SymbolInkTest' --tests '*InputLogicTest'
  --tests 'helium314.keyboard.agent.SymbolSettingsScreenTest'`: alle grün bis auf das geerbte
  `InputLogicTest.insertLetterIntoWordHangulFails`. Nicht gelaufen: volle Suite, Agent-Tests über
  `tools/dev.py`, Lint, Build, Gerätetest.
- Engine-Änderungen (Prüfer Pflicht): `PointerTracker.java` (`init` setzt den Tapper, statisches
  `typeInkTap`, `onDownEvent` mit `gestureTypingTime` und `mInkAfterTyping`, Bedingung in
  `onGestureMoveEvent`). `InputLogic`, `RichInputConnection`, `GestureStrokeRecognitionParams` und
  `GestureStrokeRecognitionPoints` unverändert.

### Nachprüfung 43 (Prüfer-Befunde zu 357c9d0, 2026-11-14)

- Auftrag (Lead): Befunde M1, N1–N8 des Prüfers beheben, in einer Arbeitskopie. Kein Gerätetest.
- M1 (Buchstabenverlust nach dem Tippen, verifiziert): Ohne Sperre startete ein schneller Tipp, der
  0,75 Tasten rutscht, eine Zeichnung, der Buchstabe kam als „–“/„/“/„|“ oder gar nicht; setzte ein
  zweiter Daumen den Strich, während der erste lag, endete dessen Loslassen im `sInGesture`-Zweig
  ohne Code. Behoben: (a) liegt bei einem Aufsetzen schon ein weiterer Zeiger auf, bleibt HeliBoards
  Sperre (`onDownEvent`), und mit `mInkAfterTyping` startet eine Zeichnung nur allein
  (`onGestureMoveEvent`); (b) eine so direkt nach dem Tippen begonnene Zeichnung, die beim Schreiben
  nur ein Strich ist (mögliche Punkte, die Buchstaben werden, nicht mitgezählt) und
  `InkTap.isSlidTap` ist (weitester Punkt ≤ `SLID_TAP_KEYS` 1,5 Tastenbreiten vom Aufsetzpunkt, keine
  Abweichung über `SLID_TAP_BEND` 0,25 dieser Strecke) oder vom Erkenner nicht angenommen wird
  (`Sink.recognizes`), wird nicht geschrieben: `typeInkTap` tippt die Taste am Aufsetzpunkt, dann die
  möglichen Punkte. Die Vorschau zeigt für so einen Strich keinen Chip (sonst blitzte beim
  schnellen Tippen „✎ –“ auf); nur wenn er nicht erkannt wird, kann „✎ ?“ erscheinen. Ein Tipp auf
  einen Vorschau-Chip schreibt weiter das Symbol.
- M1c Messung (`CT/InkDotFlowTest`, neu, Rutschmodell angenommen, nicht gemessen: vier von fünf
  Tipps |N(0; 0,1)| Tastenbreiten, einer von fünf rollt 0,2–1,2 Tasten, ±35° zur Reihe, leicht
  gebogen, 1 dp Zittern; 10 000 Tipps): ab 0,35 Tasten 1727 (HeliBoards Start ohne Sperre), ab 0,75
  Tasten 923 (9,2 %, starten nach 43 eine Zeichnung), davon kommen mit (b) alle 923 als Buchstabe
  zurück (vorher 923 verloren; vor 43 wegen der Sperre 0). Preis von (b), einstrichige Symbole des
  Finger-Modells direkt nach dem Tippen, je Größe (je 680): 0,75–1 Taste 212 als Buchstabe (– und |
  80 von 80), 1–1,5 Tasten 200 (78 von 80), 1,5–2,3 Tasten 1, 2,3–4,6 Tasten (übliche Größe) 0. Bei
  üblicher Größe nicht erkannt (jetzt Buchstabe statt „Nicht erkannt“): 9 von 680. Abwägung: Ein
  kurzer – oder | direkt nach einem Wort braucht 1,5 Tasten Länge oder einen zweiten Strich.
  Offene Restlücke: Rutscht auch der nächste Tipp nahe der Zeichnung 8 dp oder mehr (im Modell 2206
  von 10 000), ist er ein zweiter Strich (P111), und beide Buchstaben werden ein Symbol; grob
  9,2 % × 22 % ≈ 2 von 1000 schnellen Tipps im Modell (nur geschätzt, nicht als Ablauf gemessen).
- N1: `typeInkTap` tippt nur, was `SymbolInk.startsInkOn` erlaubt (sonst nichts). N2: `onPressKey`
  mit festem Zeigerzähler 1 (vorher `getActivePointerTrackerCount()`, im Test 0 beim Ende über einen
  zweiten Finger). N3: P151 und KDoc präzisiert (schreibt die Tippzeit beim Schreiben, kein
  `startTypingStateTimer`, keine Haptik/Ton/Vorschau). N5: `withoutDrawnSymbolsTheFastTypingCooldownStays`
  prüft jetzt auch, dass derselbe Strich 2 s später einen Batch startet (Gestenerkennung also an).
  N6: `InkDotFlowTest` meldet Verluste nur für Tipps innerhalb von `nearDrawing`: 2 von 597 (Grenze
  1 %). N7: KDoc von `InkDots.keeps` (zählt alle kleinen Striche, nicht nur die Tipps). N8:
  FEATURES/ANLEITUNG sagen, dass solche Buchstaben erst nach der Pause oder vor der nächsten Taste
  und ohne Tastenvorschau, Vibration und Ton erscheinen.
- Neue Tests: `SymbolInkTest` (7, echter PointerTracker): gerutschter Tipp 0,8 Tasten → Buchstabe
  (ein Zeiger, keine Vorschau), dann nächster Buchstabe fern und nah in Reihenfolge, kurzer Strich mit zweitem
  Strich → „=“ und 1,6 Tasten → „–“, nicht erkannter Strich nach dem Tippen → Buchstabe (2 s später
  an die Senke), zwei Daumen (zweiter bzw. erster rutscht) → beide Buchstaben, möglicher Punkt auf
  jetzt Löschtaste → nichts, möglicher Punkt beim Ende über zweiten Finger → `onPressKey` mit 1.
  `InputLogicTest` (3, echter `KeyboardActionListenerImpl`/`InputLogic`, Tapper-Ersatz „x“):
  möglicher Punkt, dann ferne Taste → „a –xb“ samt `checkConnectionConsistency`; gerutschter Tipp
  nach „Ha“ → „Hax“, Wort läuft weiter, kein Vorschau-Chip und keine Chips danach; nicht erkannter Strich nach dem Tippen → „Hax“,
  ein Pfeil danach → „Hax→“. `InkDotFlowTest` (2 neu, N6-Grenze im bestehenden). Gegenprobe: mit
  zurückgenommenen Änderungen (M1a, M1b, N1, N2) scheitern 6 der 7 neuen `SymbolInkTest`-Tests;
  der =/–-Test ist absichtlich in beiden Fällen grün. Keine Prüfung entfernt oder abgeschwächt.
- Gelaufen (2026-11-14, `--max-workers=1`): `./gradlew :agent-core:test` grün;
  `:app:testDebugUnitTest --tests 'helium314.keyboard.agent.SymbolInkTest' --tests '*InputLogicTest'`:
  alle grün bis auf das geerbte `InputLogicTest.insertLetterIntoWordHangulFails`. Nicht gelaufen:
  volle Suite, Agent-Tests über `tools/dev.py`, Lint, Build, Gerätetest.
- Engine-Änderungen (Prüfer Pflicht): `PointerTracker.java` `onDownEvent` (Sperre bleibt bei
  weiterem Zeiger), `onGestureMoveEvent` (nach dem Tippen nur allein, `SymbolInk.onStartAfterTyping`),
  `typeInkTap` (N1-Wächter, Zeigerzähler 1, tote Zweige für `MULTIPLE_CODE_POINTS`/`NOT_SPECIFIED`
  entfernt). `InputLogic`, `RichInputConnection`, `GestureStrokeRecognition*` unverändert.
## Etappe 48 (Autokorrektur: getipptes Wort vorne, keine ungewollte Großschreibung)

- Auftrag (Lead, ROADMAP 48, Rückmeldung des Owners vom 2026-11-14): (a) nach dem Zurückgehen zu
  einer Korrektur das getippte Wort ganz links, Mitte/rechts ähnliche Wörter; (b) Ursache für
  ungewollte Großbuchstaben finden und eng beheben. Gebaut in einer Arbeitskopie, kein
  Prüfer-Review, kein Gerätetest.
- Befund vorher (dieselben neuen Tests gegen den alten Code, 2026-11-14, 7 von 8 rot): nach
  Löschtaste direkt nach „hullo“ → „hello“ zeigte die Leiste `[hull, hello, hallo]`, nach dem
  Zurücksetzen der Schreibmarke in „hello“ `[hallo, hull, –]`; das getippte Wort fehlte beide Male
  (HeliBoard blendet im Tippstil Index 0 aus, die Textmarke-Variante kennt das getippte Wort nur
  aus `SuggestionSpan`s, die viele Apps nicht zurückgeben, und die verzögerte Aktualisierung nach
  dem Zurücknehmen ersetzt auch diese). Mit Spans (Recorrection-Stil) stand das getippte Wort in
  der Mitte, die Korrektur links. (b) „essen“ wurde bei Wörterbuch-Reihenfolge „Essen“ vor „essen“
  automatisch zu „Essen“ (`SuggestTest`, Zeile mit `assertFalse(essen.mWillAutoCorrect)` rot);
  ein zurückgenommenes Paar nur mit anderer Großschreibung merkt `RejectedCorrections` nicht
  (Schlüssel klein), es kam also immer wieder. Nach „ca. “, „approx. “ und „z. B. “ schaltete die
  Auto-Großschreibung den nächsten Buchstaben groß (`CapsModeUtils`, Zustand WORD ohne
  Abkürzungsliste). Kein Fehler gefunden (Tests grün, auch alter Code): „z.B.“, „3. “ (deutsch),
  Emoji, URL, nach gewähltem Vorschlag mit automatischem Leerzeichen, klein geschriebener
  Satzteil. Absatzanfang (neue Zeile) schreibt groß, so gewollt. Felder mit
  `TYPE_TEXT_FLAG_CAP_WORDS` (die App verlangt jedes Wort groß) schreiben jedes Wort groß: wörtlich
  „groß, nur weil ein neues Wort beginnt“, aber von der App verlangt; nicht geändert, Frage an den
  Owner (ROADMAP 48). Zuordnung 38c „Großschreibung am Satzanfang“ = `auto_cap` (Standard an)
  stimmt; der Schalter schaltet HeliBoards ganze Auto-Großschreibung, also auch die Wortanfänge
  solcher Felder.
- Gebaut: `K/agent/TypedWordFirst.kt` (Korrekturen des Felds nur im Speicher, Start + Wort im
  Editor → getippte Form, höchstens 32; `arrange` setzt die getippte Form auf Index 2 im
  Tippstil = Platz links der Mitte, in RTL rechts, wie HeliBoards getipptes Wort bei anstehender
  Korrektur), `K/agent/Abbreviations.kt`, `CorrectionGuard.changesOnlyCase`. Engine:
  `InputLogic.java` (Feld `mTypedWordFirst`; `startInput` leert; `commitCurrentAutoCorrection`
  merkt Tipp-Korrekturen; `revertCommit` merkt das zurückgenommene Wort; `restartSuggestions` fragt
  nach Start und Wort und ordnet auch die Span-Liste; `getSuggestedWords` ordnet das Ergebnis für
  das unveränderte wiederaufgenommene Wort; `onPickSuggestionManually` meldet einen Tipp auf die
  getippte Form eines korrigierten Worts an `RejectedCorrections.remember` und
  `TypoMemory.forget`). `Suggest.kt` (`guardAllows`: reine Groß-/Klein-Korrektur eines Worts, das
  ein Wörterbuch kennt, bleibt Vorschlag, außer Whitelist). Upstream neu geändert:
  `CapsModeUtils.java` (bekannte Abkürzung im Zustand WORD und am Textanfang = keine
  Satz-Großschreibung). Nicht geändert: `RichInputConnection`, `PointerTracker`,
  `SuggestionStripLayoutHelper`, `WordComposer`.
- Tests (Robolectric, echte `InputLogic` und `Suggest` mit gestelltem Wörterbuch, kein Gerätetest):
  `InputLogicTest` neu 6 („typed word comes first after undoing …“, „… keeps its case …, also in
  German“ mit „Hallo“ und „iPhone“, „… cursor goes back into a corrected word …“ mit gemerktem Paar
  und ohne gelernten Tippfehler, „a word the cursor goes back to without a correction …“ mit „ok“ →
  „OK“ und neuem Feld, „automatic capitals only at sentence starts …“, „a field asking for capital
  words …“); dafür laufen in `withSimilarWords` die Nachrichten des Vorschlags-Threads wirklich
  (`dispatch`), `ShadowKeyboardSwitcher.getKeyboard` liefert nur dort eine Ersatztastatur, sonst
  wie das Original. Die Leistenplätze rechnet `stripSlots` mit
  `SuggestionStripLayoutHelper.getPositionInSuggestionStrip` aus (die Ansicht hat im Test keine
  Breite). `SuggestTest` neu 1 (Deutsch „essen“/„Esen“/„berlin“, Englisch „may“ und „i“ → „I“),
  `TypedWordFirstTest` neu 5 (Speicher, Grenze, Anordnung, unberührte Fälle, Abkürzungen Deutsch und
  Englisch mit Gegenproben „usw.“, „etc.“, „Plan B.“, „Max M.“). Gelaufen gezielt
  `:app:testDebugUnitTest` mit `*InputLogicTest`, `*SuggestTest`, `*TypedWordFirstTest`,
  `*CorrectionMemoryTest`, `*TypoMemoryTest`, `*StringUtilsTest` (`--max-workers=1`, 2026-11-14):
  272 Tests, 2 Fehler = geerbt (`InputLogicTest.insertLetterIntoWordHangulFails`,
  `StringUtilsTest.detectEmojisAtEndFails`). In einem von drei Läufen von `*InputLogicTest` scheiterte
  zusätzlich `typedWorkflowChoiceIsDroppedWhenTheEditorChanges` (Senden-Knopf sichtbar), allein und
  in den anderen Läufen grün; berührt keinen geänderten Code, vermutlich reihenfolgeabhängig.
  Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Build, Gerätetest. `docs_sync --check`:
  grün.
- Bekannte Grenzen: Ohne weiteren Vorschlag steht das getippte Wort allein in der Mitte. Wird Text
  vor dem Wort geändert, passt der gemerkte Start nicht mehr (kein Fehlgriff, nur kein getipptes
  Wort vorne). Ein Tipp auf die getippte Form nach dem Zurücksetzen der Schreibmarke nimmt das
  korrigierte Wort nicht aus dem Lernverlauf (`unlearnWord` nur bei der Löschtaste wie bisher).
  Abkürzungsliste fest (Deutsch/Englisch), „usw.“/„etc.“ bewusst nicht.

## Etappe 50 (Dynamische Trefferzonen mit Szeneprofilen)

- Auftrag: `docs/ROADMAP.md` → 50 (Owner, 2026-11-14). Drei Schichten: Basis (bleibt wie
  kalibriert), Kurzzeit, Szenen; Beförderung nur bei Regelmäßigkeit. Annahme des Leads (vom Owner
  änderbar): eigener Schalter „Dynamisch anpassen (Szenen)“, Standard aus, wirkt nur mit
  „Trefferzonen an mich anpassen“ (Lernen bleibt opt-in, `CLAUDE.md`); ausgeschaltet bleibt das
  Verhalten von 22a/22b genau gleich.
- Schwellen: Kurzzeit global Gewicht 0,1, je Region (3 × 3) 0,2, Schritt ≤ 0,03 Taste, Schicht und
  Summe ≤ ⅓ Taste; Ende nach 5 Minuten Pause oder in anderer App, anderes Feld halbiert. Szene am
  Sitzungsende ab 40 Tipps: Verschiebung ≥ 0,12 Taste, ≥ 3 Standardfehler, ≥ 75 % der 20er-Blöcke
  gleichgerichtet; oder Streuung ≥ 1,3 × (+0,04); oder Korrekturrate ≥ 1,5 × (+0,04). Erkennung
  nach 15 Tipps (Abstand ≤ 4). Beförderung: ≥ 5 Sitzungen innerhalb 0,08 Taste, ≥ 3 Tage,
  ≥ 2 Tageszeiten, Schritt = halbe Abweichung, ≤ 0,06 Taste je Achse; vorherige Basis gesichert.
- Gegen Rückkopplung: nur Wörter, die `InputLogic` schon an `learnFromWord` gibt; Berührungen
  zählen erst nach der nächsten Taste (Löschtaste oder Feldwechsel verwirft); nur Berührungen in der
  normalen Taste. Gegenprobe (2026-11-14, im Arbeitsbaum, nicht committet): mit `IN_KEY` = 0,9
  bleibt in `movedZonesDoNotTeachThemselves` eine Restverschiebung von 0,053, mit 0,5 von 0,013;
  die Grenze im Test ist 0,03.
- Neue Tests: `CT/TouchDynamicsTest.kt` (10: Anpassung in 30 Tipps, Pause/App/Feld, kurze
  Sitzungen ändern nichts, Szene entsteht und wird wiedererkannt, Szene aus Korrekturrate,
  Beförderung nur mit Regel (ein Tag / nur abends / Regel erfüllt), Grenzen und Schrittweite,
  Rückkopplungs-Simulation, Löschen, Tageszeiten), `AT/TouchZonesDynamicTest.kt` (5: Hook mit
  `KeyDetector` und Basis unverändert, gelöschtes Wort lernt nichts, Passwort/sichtbares
  Passwort/ohne Lernen/Inkognito/Pause/gesperrt/Schalter aus, Beförderung über `TouchModel` samt
  Neustart und Zurücksetzen, Kalibrierung sichert die vorherige Basis), `AT/TouchScenesScreenTest.kt`
  (3: Schalter, Szene in Worten und löschen, Zurücksetzen). `TouchModelTest` unverändert.
- Gelaufen (2026-11-14, `--max-workers=1`): `./gradlew :agent-core:test` grün (381 Tests);
  `:app:testDebugUnitTest --tests 'helium314.keyboard.agent.TouchModelTest'
  --tests 'helium314.keyboard.agent.TouchZonesDynamicTest' --tests
  'helium314.keyboard.agent.TouchScenesScreenTest'` grün (17); `SettingsAreaGesturesTest`,
  `SymbolSettingsScreenTest`, `InputLogicTest` grün bis auf das geerbte
  `InputLogicTest.insertLetterIntoWordHangulFails`. `docs_sync --check` grün. Nicht gelaufen:
  volle Suite, Agent-Tests über `tools/dev.py`, Lint, Build, Gerätetest (Schwellen mit echten
  Fingern, Tageszeiten, Akku).
- Engine-Änderungen (Prüfer Pflicht): `KeyboardActionListenerImpl.kt` (`onCodeInput`: ein Aufruf
  `TouchModel.onKeyInput`), `LatinIME.java` (`onStartInputViewInternal`: `TouchModel.load` mit
  `editorInfo`, `restarting`). `KeyDetector.java` unverändert (rechnet über `TouchModel.adjust`
  jetzt Basis plus Kurzzeit). `InputLogic`, `RichInputConnection`, `PointerTracker` unverändert.

## Nachprüfung 50 (Prüfer-Befunde zu Etappe 50, 2026-11-14)

- M1: Ausgeschaltet („Dynamisch anpassen“ oder „Trefferzonen an mich anpassen“) verwirft der
  nächste Feldstart die Sitzung mit `TouchDynamics.discardSession` statt sie auszuwerten (keine
  Szene, keine Beobachtung, keine Beförderung, kein Bezug). Die Gesten-Seite setzt
  `TouchModel.dynamic` jetzt mit. Tests `switchedOffTheNextFieldLooksAtNothing` (beide Schalter,
  fünfte Sitzung wäre befördert worden), `aDiscardedSessionLeavesNoTrace`,
  `SettingsAreaGesturesTest.switchesWriteTheRealPreferences` (erweitert).
- M2: Entscheidung: Szenen werden umgerechnet, nicht gelöscht. `replace` und `restorePrevious`
  rechnen die Szenen je Region um die mittlere Änderung der angewandten Basis zurück
  (`TouchModel.rebaseScenes` → `TouchDynamics.rebase`), Beobachtungen werden geleert, die laufende
  Sitzung verworfen (P181). Dialogtext und ANLEITUNG angepasst. Tests
  `aCalibrationAndTheStepBackMoveTheScenesWithTheBase`, `aMovedBaseRebasesScenesAndDropsObservations`.
- N1: `onKeyInput(code, isKeyRepeat, keyboard)`; Wiederholungen werden ignoriert, eine gehaltene
  Löschtaste zählt einmal. N2: `UNDO` und `CLIPBOARD_CUT` verwerfen das Wort wie die Löschtaste
  (zählen aber nicht als Löschtaste). Versetzen der Schreibmarke ohne Feldstart: dokumentiert,
  Engine unverändert. Test `aHeldDeleteCountsOnceAndUndoOrCutDropTheWord`.
- N3: `updateRegions` vergleicht die Geometrie der Buchstabentasten; ein Wechsel (Drehung, Einhand,
  geteilt, Layout) beendet die Sitzung und verwirft das wartende Wort, Umschalten und Symbole
  nicht. Ausrichtung bewusst kein Szenemerkmal (P182). Test `anotherKeyboardGeometryEndsTheSession`.
- N4: Szenezahlen mit 3 Nachkommastellen gespeichert; geschrieben wird weiterhin nur bei Änderung
  (Erkennung, Sitzungsende, Löschen, Kalibrierung), nicht je Taste; kein Hintergrund-Thread (die
  Datei ist klein, `apply()` schreibt asynchron). Test `storedSceneNumbersAreRounded`.
- N5: Beförderung nur für trainierte Buchstaben (Basis ab 15 oder 15 bestätigte Kurzzeit-Berührungen
  seit Prozessstart); nie getippte behalten Basis und Anzahl. Dokumentiert: die Basis nähert sich
  einer dauerhaften Abweichung nur bis etwa 0,12 Taste. Test: erweiterte Beförderungsprüfung
  (`samples('e')` = 45, `y` bleibt 0).
- N6: Nach einer Beförderung werden die übrigen Beobachtungen wie die Szenen verschoben. Test
  `observationsLeftAfterAPromotionMoveWithTheBase`.
- N7: „Auf vorherige Kalibrierung zurücksetzen“ erscheint nur, wenn `previous` existiert
  (`TouchScenesScreenTest`: vorher `assertIsNotEnabled`, jetzt `assertDoesNotExist`); ANLEITUNG
  erwähnt den Knopf auch außerhalb des Abschnitts „Dynamisch anpassen“.
  `restrictedFieldsAndStatesTeachAndMoveNothing` prüft zusätzlich die Kurzzeitschicht selbst
  (alle Regionen und global null), die Basis (`samples`, `baseOffsetY`) und dass im nächsten
  normalen Feld nichts nachwirkt (keine Szene, keine Beobachtung). Keine Assertion entfernt.
- Gelaufen (2026-11-14, `--max-workers=1`): `./gradlew :agent-core:test` grün (417 Tests, davon
  `TouchDynamicsTest` 13); `:app:testDebugUnitTest` mit `TouchModelTest`, `TouchZonesDynamicTest`,
  `TouchScenesScreenTest`, `SettingsAreaGesturesTest` grün (33). Nicht gelaufen: volle Suite,
  `InputLogicTest`, Agent-Tests über `tools/dev.py`, Lint, Build, Gerätetest.
- Engine-Änderungen (Prüfer Pflicht): `KeyboardActionListenerImpl.kt` (`onCodeInput`: Aufruf
  `TouchModel.onKeyInput(primaryCode, isKeyRepeat, keyboardSwitcher.keyboard)`). `InputLogic`,
  `RichInputConnection`, `PointerTracker`, `KeyDetector`, `LatinIME` unverändert.

## Etappe 45 (Feld- und Kontext-Vorschläge)

- Auftrag (Lead, ROADMAP 45, Owner 2026-11-14): aus Feld (Typ, Hinweistext, App) und Text vor der
  Schreibmarke passende Chips; E-Mail, Einmalcode, IBAN, Telefon, Adresse, Name; Kontext über eine
  lokale Gewichtung mit Schwelle; Kontext-Lernen als begrenzte Gewichte; Karte „Meine Daten“
  verschlüsselt. Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Vorher geprüft: `EditorInfo` hat `hintText`, `label`, `fieldName`, `packageName`, aber auf keiner
  API-Stufe Autofill-Kennungen (P161). `AndroidEditorAdapter.insert` lehnt Nicht-Text-Felder ab
  (`ExecutionPolicy.editorDenial` → `UNSUPPORTED_EDITOR`); der erste Versuch, leere Felder darüber
  zu füllen, schlug im echten Host fehl (`InputLogicTest`), deshalb `LatinIME.onTextInput` wie die
  Zwischenablage-Ansicht (P162). Speicher wie die KI-Schlüssel (`EncryptedCredentialStore`,
  `credentialContext`, `credentialAccessAllowed`, P134/P145).
- `./gradlew :agent-core:test`: grün, 390 Tests, 0 Fehler, darin neu `suggest.ContextSuggestTest` 21
  (Owner-Beispiel „guck mal, hier dieses Video “ mit Link von vor 2 Minuten, en/es; Hinweise je
  Sprache und Art; nichts mitten im Wort, Datenwort nur mit Doppelpunkt, keine Teilwörter, „E-Mail“
  ≠ „Mail“; Datenhinweise direkt vor der Schreibmarke, Nähe senkt Link-Hinweise; schon Getipptes
  nicht noch einmal; nur die letzte Zeile; Stärke begrenzt; Frische fällt und endet nach
  10 Minuten; ein frischer Clip allein erreicht die Schwelle nie, auch nicht mit Messenger und
  Kurznachricht; alter Link plus schwacher Hinweis nicht, Browser senkt, Messenger hebt; eigene
  Daten mit klarem Hinweis, Art muss passen; App-Kategorien; Feldziele aus Typ, Hinweis, Feldname
  und Autofill-Kennung; „Postleitzahl / ZIP code“, „Gutscheincode“, „Promo code“, „Código postal“,
  „Benutzername“, „Passwort für E-Mail“, „Vorname“ ohne Ziel; `fits`; Annehmen hebt, Übergehen
  senkt, beides innerhalb ±0,4, unbekannte Kennungen werden nicht gespeichert; Übergehen kleiner
  als Annehmen; gelernte Gewichte entscheiden Grenzfälle; Halbwertszeit 30/60 Tage, rückwärts
  laufende Uhr; Kodierung nur Kennungen und Zahlen; kaputte Daten werden verworfen).
- `./gradlew :app:testDebugUnitTest` gezielt (`--max-workers=1`, 2026-11-14): neu
  `FieldSuggestionChipsTest` 18 (Feldklassen, Passwort/URI/Datum nie; leeres E-Mail-Feld: eigene
  und frisch kopierte Adresse, Tipp fügt genau einmal ein, zweiter Tipp nichts, vor dem Tipp
  nichts; angefangener Text wird ersetzt, fremder Text und Text hinter der Schreibmarke ohne Chip;
  Code-Feld (Hinweis, Feldname, Telefonfeld mit „OTP“) bekommt nur die Ziffern aus dem Tresor,
  nie eigene Daten; Zahlenfeld nur bis 3 Minuten, mit Hinweis bis zum Ablauf nach 10 Minuten;
  Telefon, IBAN, Name, Adresse; ohne Meine Daten nur frische Clips; Owner-Beispiel im Messenger
  und in einer anderen App, ein Tipp hängt den Link genau einmal an; ohne Hinweis, mitten im Wort,
  alter Link, schon getippter Link: nichts; „meine Nummer ist “, „IBAN:“ (Leerzeichen nach dem
  Doppelpunkt), „Adresse: “, „meine Mail ist “; „Code: “ mit frischem Code; Geheimnisse aus dem
  Tresor in keinem Feld und nach keinem Hinweis; Passwortfelder, Inkognito, No-Learning auch für
  Telefon- und Zahlenfelder, gesperrt, ohne Einstellungen: nichts, Meine Daten dabei nicht
  gelesen; Schalter aus; Lernen: Tipp hebt, Übergehen senkt einmal, gespeichert nur
  „v1;Tag;id:ART=Zahl“ ohne Text, Link oder App, Löschen leert; mit Lernen aus oder pausiert
  nichts gespeichert; gelernte Gewichte entscheiden „hier “, mit Lernen aus nicht benutzt;
  Beschriftungen), `MyDataStoreTest` 5 (anfangs leer, verschlüsselt in CE `noBackupFilesDir`,
  kein Wert im Klartext der Datei oder in den Tastatureinstellungen, bereinigt; gesperrt: `LOCKED`
  vor jedem Krypto-Aufruf, Zwischenspeicher verworfen und nicht neu gelesen; Speichern und Löschen
  verwerfen ihn, leere Daten löschen die Datei; manipulierte und zu große Datei: nicht lesbar,
  bleibt liegen; Grenzen, `toString` ohne Werte), `MyDataScreenTest` 2 (Eintragen und Speichern
  verschlüsselt; gesperrt nur der Hinweis, kein Store erzeugt, Schalter bedienbar),
  `ClipVaultTest` 17 (neu: Chip „Meine Daten“ am Ende der letzten Reihe öffnet die Seite, ist
  kein Tresor-Eintrag; Hilfsfunktion `chips` lässt ihn aus, keine Assertion geändert),
  `InputLogicTest` 190 mit neu `fieldSuggestionChipInsertsOnlyOnATapAndOnce` (echter Host: leeres
  E-Mail-Feld, Hinweis „meine Nummer ist “, je zweiter Tipp ändert nichts, Passwortfeld ohne Chip);
  einziger Fehler `insertLetterIntoWordHangulFails` (geerbte Baseline). Unverändert grün:
  `FormatGuardChipsTest` 12, `KeyboardCommandsTest` 5, `EmojiMixCommandTest` 13, `ClipCommandTest`
  10, `UrlCommandTest` 13, `SettingsStartScreenTest` 10, `SettingsBarAreaTest` 11 (erwartete
  Zeilenliste um `agent_my_data` ergänzt), `SettingsTypingAreaTest` 9, `SymbolSettingsScreenTest`
  13, `EncryptedCredentialStoreTest` 11.
- Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite und Build (geteilte Maschine, Anweisung
  des Leads), Lint. Keine Engine-Datei geändert (`InputLogic`, `RichInputConnection`,
  `PointerTracker`, `LatinIME` unverändert); geändert nur die schon geänderte Upstream-Datei
  `SettingsNavHost.kt` (Ziel). `docs_sync --check`: grün.
- Offen: Prüfer-Review (`KeyboardCommands`-Host `insertAtCursor` über `onTextInput`,
  `ClipVaultSection`), Gerätetest (Code-Felder echter Apps und Browser, Hinweistexte in Messengern,
  TalkBack auf den Chips, Keystore beim ersten Speichern, Seite bei gesperrtem Gerät).
## Nachprüfung 48 (Prüfer-Befunde zu Etappe 48, 2026-11-14)

- Behoben: M1 `Suggest.guardAllows` blockierte eine reine Groß-/Klein-Korrektur, sobald irgendein
  Wörterbuch die getippte Form kannte, auch eine andere aktive Sprache („hand“ → „Hand“, „name“,
  „bank“ mit Deutsch und Englisch); jetzt nur Hauptwörterbuch oder Lernverlauf der Sprache der
  Korrektur mit genau der getippten Form. N1 `TypedWordFirst.committedAt` (aus `commitChosenWord`)
  verwirft alte Einträge am selben Start. N2 Abkürzungen: entfernt „fr“, „jh“, „jhd“ (Deutsch),
  „ms“, „st“, „jr“, „sr“ (Englisch), neu „bzgl“, „insb“, „insbes“, „lt“, „gem“, „mind“, „allg“,
  „ugs“, „eigtl“. N3 Einzelbuchstaben-Regel nur nach einem Kleinbuchstaben mit Punkt („z. B“,
  „o. ä“), nicht bei Initialen („J. K. Rowling“). N4 `reverted` merkt nur, wo eine Korrektur gemerkt
  ist (Gestenwörter werden nie gemerkt, also auch nicht zurückgenommen); keine Änderung in
  `revertCommit` nötig.
- N5 dokumentiert (P158, bekannte Grenzen): ohne weiteren Vorschlag steht das getippte Wort breit
  in der Mitte; Leisten mit 5 Plätzen nicht geprüft; RTL rechts, ohne Gerätetest.
- Tests: `SuggestTest` Fall „a known word never gets only another case“ erweitert („hand“ mit
  deutschem „Hand“ und englischem „hand“ → automatisch; beides deutsch → nicht), `TypedWordFirstTest`
  neu 2 (Abkürzungsliste mit Gegenproben und Initialen; Commit am selben Start, Rücknahme ohne
  gemerkte Korrektur), `InputLogicTest` neu 1 („a correction of text deleted since …“: gegen den
  Stand ohne `committedAt` rot, mit grün). Gelaufen gezielt `*InputLogicTest`, `*SuggestTest`,
  `*TypedWordFirstTest`, `*CorrectionMemoryTest`, `*TypoMemoryTest`, `*StringUtilsTest`
  (`--max-workers=1`, 2026-11-14): 289 Tests, 2 Fehler = geerbt
  (`InputLogicTest.insertLetterIntoWordHangulFails`, `StringUtilsTest.detectEmojisAtEndFails`).
  Nicht gelaufen: volle Suite, Build, Gerätetest. Erneute Prüfung durch einen Prüfer steht aus.

## Etappe 49 (Korrekturen merken über das ganze Feld)

- Auftrag (Lead, ROADMAP 49, Regeln mit dem Owner vom 2026-11-14): spätere Korrekturen im ganzen
  Feld; Tippfehler nur bei Nicht-Wort → echtem Wort mit Vertipp-Schritten (Nachbartaste auf dem
  aktuellen Layout, fehlender/doppelter/vertauschter Buchstabe, Umlaut/Akzent; ≤ 2, bis 4 Buchstaben
  ≤ 1), nur dieses Wort geändert; alles andere Überarbeitung; Kandidat → gelernt beim zweiten
  Vorkommen an anderer Stelle; zurückgenommene Autokorrektur sofort „nicht mehr“; Seite „Was ich mir
  gemerkt habe“. Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Gebaut: `C/CorrectionRules.kt` (`diff`, `classify`, `mistypingSteps`, `KeyAdjacency`),
  `K/agent/FieldCorrections.kt` (`FieldCorrectionWatcher`, `FieldCorrectionMemory`, Datei
  `agent_field_corrections`), `TypoMemory.meantWord`/`forget` greifen auf die gelernten Paare zu,
  `K/settings/screens/AgentMemoryScreen.kt` mit Ziel `agent_memory`, Zeile auf „Tippen & Korrektur“,
  „Gelernte Wörter löschen“ leert mit. Engine: `InputLogic.java` (Feld `mFieldCorrections`;
  `startInput` → `start`; `commitChosenWord` und `onUpdateSelection` → `checkpoint`;
  `commitCurrentAutoCorrection` → `autoCorrected`; `untrusted` in `onCodeInput` bei Markierung,
  `onTextInput`, `paste`, `applyGenerated`). Nicht geändert: `RichInputConnection`, `Suggest.kt`,
  `PointerTracker`, `KeyDetector`, `TouchModel`. Kein bisher unverändertes Upstream-File neu
  geändert.
- Tests (Robolectric, echte `InputLogic` mit gestelltem „echt“ über `isValidSpellingWord`, kein
  Gerätetest): `CorrectionRulesTest` neu 10 (Hsus → Haus, teh → the, fur → für, Haaus, Strase →
  Straße, Montag → Freitag, das → dass, Kurzwörter, Layout-Nachbarn, Diff mit einem/mehreren
  Wörtern, gelöschtem Rest, abgeschnittenem Text), `FieldCorrectionMemoryTest` neu 5 (zweites
  Vorkommen, gleiche Stelle bleibt Kandidat, andere Bedeutung, ohne Erlaubnis nichts, Löschtaste
  vergisst, Seite zeigt/übernimmt/löscht), `InputLogicTest` neu 6 („stage 49“: Korrektur nach fünf
  weiteren Wörtern und gelernt im zweiten Feld, nach Löschen über Leerzeichen, über einen Vorschlag
  im Wort und für ein per Vorschlag abgeschicktes Wort, Überarbeitungen inkl. das → dass,
  Montag → Freitag, Markieren und Überschreiben, spätere Rücknahme einer Autokorrektur, nichts bei
  Passwortfeld, Inkognito, Pause, Schalter aus). Gelaufen gezielt `:agent-core:test --tests
  '*CorrectionRulesTest*'` (10/10) und `:app:testDebugUnitTest` mit `*InputLogicTest`,
  `*SuggestTest`, `*TypoMemoryTest`, `*CorrectionMemoryTest`, `*TypedWordFirstTest`,
  `*FieldCorrectionMemoryTest`, `*SettingsTypingAreaTest`, `*SettingsStartScreenTest`,
  `*SymbolSettingsScreenTest` (`--max-workers=1`, 2026-11-14): 300 Tests, 1 Fehler = geerbt
  (`InputLogicTest.insertLetterIntoWordHangulFails`). Nicht gelaufen: `tools/dev.py agent-tests`,
  volle Suite, Lint, Build, Gerätetest. `docs_sync --check`: grün.
- Bekannte Grenzen: Ein zusätzlicher Buchstabe zählt nur, wenn er einen Nachbarbuchstaben
  verdoppelt (Regel „doppelt“ wörtlich). Ein Wort, das nur im Lernverlauf steht, zählt als echt.
  Der Vergleich deckt je 2000 Zeichen um die Schreibmarke ab. Eine Korrektur, nach der ohne
  Prüfpunkt markiert oder eingefügt wird, geht verloren (vorsichtig). Mehrere Sprachen: „echt“ in
  irgendeiner aktiven Sprache. Rücknahme-Regel erkennt das Paar am Wort, nicht an der Stelle.

### Nachprüfung 49 (Prüfer-Befunde zu f983cd7 und eine Regression aus 76155ed)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14), Engine-Änderung in `InputLogic.java` eng an den
  49er-Haken, erneutes Prüfer-Review nötig:
  - M1: In `onUpdateSelection` kein Vergleich und kein neuer Stand, solange ein Wort komponiert wird
    (`checkpoint(..., composing = mWordComposer.isComposingWord())`, der alte Stand bleibt);
    Vervollständigungen zählen nicht (`isCompletion`, ohne Akzente Anfang des neuen Worts, wie
    `TypoMemory.confirm`); die Autokorrektur des gerade abgeschickten Worts zählt nicht
    (`commitChosenWord` gibt bei `COMMIT_TYPE_DECIDED_WORD` getippt → abgeschickt mit).
  - M2: Bei `hasSlowInputConnection()` liest der Prüfpunkt nichts und verwirft den Stand; gelesen
    werden höchstens 1024 Zeichen davor (Zwischenspeicher-Größe) und 300 danach. Das Verschieben
    des Commit-Prüfpunkts hinter `endBatchEdit` ist nicht gemacht.
  - N1: Nur ein Wort, das eigene Eingabe seit dem Stand berührt hat (`ownEdit` aus `onCodeInput`
    für Zeichen und Löschtaste, aus `onPickSuggestionManually`); `UNDO`/`REDO` rufen `untrusted`.
  - N2: Nachbartasten aus der letzten Buchstaben-Tastatur, zwischengespeichert je `Keyboard`.
  - N3: Ist das Feld vor und nach der Schreibmarke leer, beginnt eine neue Feldnummer.
  - N4 (Regression aus 76155ed): `Abbreviations.isAbbreviation` kennt die Buchstabenpaare z. B.,
    d. h., u. a., o. ä., s. o., s. u., v. a., u. U., i. d. R. in jeder Schreibung; Initialen nur,
    wenn beide Buchstaben groß sind und kein bekanntes Paar („Z. B. das“ klein, „J. K. Rowling“ groß).
- Nur festgehalten (N5–N7):
  - N5: „Echt“ schließt den Lernverlauf ein; ab wann HeliBoard ein dort gelerntes Wort als gültig
    meldet (Schwelle von `isValidSpellingWord` für den Verlauf), ist nur auf einem Gerät prüfbar.
    Ein oft getippter Tippfehler kann so „echt“ werden und wird dann nie gelernt. Kein Gerätetest.
  - N6: „fur“ gilt mit Deutsch und Englisch als echt (jede aktive Sprache zählt), also wird
    „fur“ → „für“ hier nie gelernt. Das ist die dokumentierte Annahme (ROADMAP 49) und bewusst
    anders als 48 M1, wo `guardAllows` eine andere Sprache nicht zählen lässt.
  - N7: Gelernte Feld-Paare laufen über `TypoMemory.meantWord` und `Suggest.applyLearnedCorrection`,
    nicht über `guardAllows`; sie greifen nur, wenn das Getippte kein Hauptwörterbuch-Wort ist. Die
    48-Regel gegen reine Groß-/Klein-Korrekturen betrifft sie nicht, weil `classify` eine reine
    Groß-/Klein-Änderung als Überarbeitung wertet.
- Tests (Robolectric, echte `InputLogic`, kein Gerätetest): `InputLogicTest` neu 6 („stage 49“:
  kein Stand im komponierten Wort, Vervollständigung, eigene Autokorrektur, langsamer Zugang,
  Änderung der App und Rückgängig, vom Messenger geleertes Feld), `FieldCorrectionMemoryTest` neu 1
  (AZERTY-Nachbarn bleiben bei Symbolen), `TypedWordFirstTest` neu 1 (Buchstabenpaare am
  Satzanfang, Initialen). Gegenprobe: mit zurückgenommenen Korrekturen in `FieldCorrections.kt`
  schlagen die neuen 49er-Tests fehl (6 InputLogicTest-Fälle und der Nachbartasten-Test; Rückgängig über den UNDO-Haken in InputLogic nicht einzeln gegengeprüft). Gelaufen (`--max-workers=1`, 2026-11-14):
  `:agent-core:test` 417/417; `:app:testDebugUnitTest` mit `*InputLogicTest`,
  `FieldCorrectionMemoryTest`, `TypedWordFirstTest`, `*SuggestTest`: 270 Tests, 1 Fehler = geerbt
  (`InputLogicTest.insertLetterIntoWordHangulFails`). Nicht gelaufen: `tools/dev.py agent-tests`,
  volle Suite, Lint, Build, Gerätetest.

### Zweite Nachprüfung 49 (Prüfer-Befunde zu 4f2c8b9)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14). Engine-Änderung eng, erneutes Prüfer-Review
  nötig: `InputLogic.java` (neue Methode `checkpointFieldCorrectionsBeforeOwnCursorMove`, eine
  Zeile in `commitChosenWord`), `KeyboardActionListenerImpl.kt` (je ein Aufruf in
  `onMoveCursorHorizontally` und `onKeyDown`). `RichInputConnection`, `PointerTracker` unverändert.
  - 1 (mittel): Leertasten-Wischen setzt die Schreibmarke selbst, die Auswahl-Meldung ist erwartet
    und kehrte vor dem Prüfpunkt zurück; eine Korrektur nach dem Zurückwischen ging verloren
    (mehrere Änderungen) und der eigene Bereich wurde zu breit. Jetzt Prüfpunkt nach `finishInput`
    und vor `setSelection` (`composing` wie in `onUpdateSelection`).
  - 2 (gering): Das Paar getippt → abgeschickt geht nur noch an den Prüfpunkt, wenn sich das Wort
    genau geändert hat (`FieldCorrectionWatcher.keyboardCorrectionFrom`). Wirkung heute ohne
    sichtbare Folge: reine Groß-/Klein-Paare speichern `RejectedCorrections.remember` und
    `TypoMemory.confirm` ohnehin nicht (Regel aus 48); „als zurückgenommen gemerkt“ wird „ich“ ←
    „Ich“ darum auch jetzt nicht, nur die Rücknahme-Erkennung wird erreicht.
  - 3 (gering): Kein `Keyboard` mehr fest gehalten (sein `KeyboardId` hält `editorInfo` mit
    `initialSurroundingText`): nur die `KeyAdjacency` und eine `WeakReference` als Kennung, in
    `start` geleert, an jedem Prüfpunkt mit der gezeigten Tastatur verglichen (neu gebaut nur bei
    einer anderen Buchstaben-Tastatur).
  - 4, 5 (Doku): P183 sagt jetzt, dass eine Änderung der App am gerade getippten Wort (Rand
    eingeschlossen) zählt, dass Gestenschreiben kein `ownEdit` ruft und Korrekturen über das
    Rechtschreib-Menü der App (`SuggestionSpan`) nie zählen. Hardware-Strg+Z/Strg+Y rufen jetzt
    `untrusted` (vor der Abfrage „Hardware-Tastatur“, beide Wege geben die Taste an die App).
    Strg mit Z auf der Bildschirmtastatur nicht geprüft.
  - 6 (Doku): FEATURES/ANLEITUNG nennen die Grenze: fehlende Endbuchstaben („nich“ → „nicht“) sind
    eine Vervollständigung und werden nie gelernt.
- Tests (Robolectric, echte `InputLogic`, kein Gerätetest): `InputLogicTest` neu 2 (Korrektur nach
  Zurückwischen mit der Leertaste wird Kandidat, Änderung der App dazwischen nicht; Hardware-Strg+Z
  verwirft den Stand), `FieldCorrectionMemoryTest` neu 2 (Layoutwechsel AZERTY → QWERTY, Symbole
  behalten QWERTY, `start` vergisst das Layout, kein Feld vom Typ `Keyboard` oder `EditorInfo`;
  `keyboardCorrectionFrom` mit „ich“/„ich“). Gegenprobe: ohne die beiden Aufrufe in
  `KeyboardActionListenerImpl.kt` schlagen beide neuen `InputLogicTest`-Fälle fehl. Der Test zu
  Befund 2 prüft nur die Hilfsfunktion (keine sichtbare Wirkung, siehe oben). Gelaufen
  (`--max-workers=1`, 2026-11-14): `:app:testDebugUnitTest` mit `*InputLogicTest`,
  `FieldCorrectionMemoryTest`, `SpaceGesturesTest`: 241 Tests, 1 Fehler = geerbt
  (`InputLogicTest.insertLetterIntoWordHangulFails`); `:agent-core:test` 438/438. `docs_sync --check`: grün. Nicht gelaufen:
  `tools/dev.py agent-tests`, volle Suite, Lint, Build, Gerätetest.

## Nachprüfung 44/45 (Prüfer-Befunde zu Etappe 44 und 45, 2026-11-14)

- B1 (mittel): Eine im Passwortfeld kopierte PIN kam über den Live-Clip als Code in Code- und
  Zahlenfelder und als Leisten-Chip. Jetzt fragt `ClipVault.isSecretClip` (Markierung,
  `SensitiveClips`, vom Tresor als Geheimnis sortierte Kopierzeit, Inhalt); `SensitiveClips` hört
  auch mit Verlauf aus mit. Tests `ClipVaultTest.aPinCopiedInAPasswordFieldIsNeverOfferedWithTheHistoryOn`
  /`…Off`, `aClipTheVaultSortedAsSecretIsNotOfferedFromTheLiveClip`.
- B2 (mittel): Code-Schlüsselwörter nur als ganze Wörter bzw. benannte Komposita; eine Nachricht mit
  Code bleibt Verlaufstext (`ClipClass.inText`, `keepsOutOfHistory`), nachträglich gelöscht werden
  nur Geheimnisse. Negativtests „noch einmal … 2023114“, „Bestätigung Ihrer Bestellung 12345678“,
  „Barcode 40071234“, „QR-Code“, „Promo-Code“ in `ClipGuardTest.codeWordsCountOnlyAsWholeWords`.
  Geänderte Erwartungen (gewolltes neues Verhalten, keine Abschwächung): `ClipVaultTest` erwartet
  „Dein Code lautet 551177“ und ein altes „123456“ jetzt im Verlauf; der Inkognito-Fall prüft einen
  Code allein.
- B3 (mittel): `SensitiveClips` nur im Speicher (je Prozess gesalzen); die alte DE-Datei wird einmal
  zum Aufräumen des Verlaufs benutzt und gelöscht, nur Hashes angehefteter Einträge bleiben.
  `ClipCommandTest` erwartet jetzt keine Datei mehr (statt „Hash vorhanden“) und
  `theOldHashFileIsUsedOnceAndThenOnlyForPinnedEntries`. Speicher statt Keystore-HMAC, weil
  solche Clips seit Etappe 44 nie in den Verlauf kommen.
- B4 (mittel): `LatinIME.onPrivateTextInput`, `InputLogic.markPrivateText`/`nearPrivateText`
  (Tresor, Code-Chip im leeren Feld, ersetzte Werte über `Host.markPrivate`). Test
  `InputLogicTest.aPrivateTextIsNeverComposedShownOrLearned` (Leerzeichen, nächstes Wort,
  Rücktaste: nichts gelernt, nichts komponiert, Leiste ohne Geheimnis; ein normales `onTextInput`
  wird weiter komponiert).
- B5: Felder von „Meine Daten“ mit `NO_LEARNING_FIELD`, `InputAttributes` zählt es
  (`FieldSuggestionChipsTest.theMyDataFieldsAreNoLearningFields`; dass Compose die Kennung wirklich
  in `EditorInfo.privateImeOptions` schreibt, ist nicht getestet).
- B6: Passwort-Wort plus Wert = `SECRET` (`aPasswordWordWithItsValueIsASecret`; die alte Erwartung
  „Das WLAN-Passwort lautet Sommer2024“ = Text ist bewusst auf Geheimnis umgestellt).
- B7: `MyDataCache.drop` in `onFinishInputView` (`hidingTheKeyboardDropsTheDecryptedData`).
- B8: `secure_delete` + `wal_checkpoint(TRUNCATE)` beim Löschen, Bereinigung auch beim Start, danach
  einmal `VACUUM`. Nur indirekt getestet (bestehende Lösch-Tests grün); ob die Seiten auf einem Gerät
  wirklich überschrieben werden, ist nicht geprüft.
- B9: Telegram-Bot-Token, Bearer-Token, Namen wie „B2B-Shop“/„Win11-Pro“/„camelCase2_x“ bleiben
  normal (`moreKeyFormatsAndIdentifiersThatAreNone`); alte Passwort-Positive grün.
- B10: P154 um den Prozess-Neustart ergänzt (bewusst offen).
- B11: Ausschalten von „Personalisierte Vorschläge“ löscht auch die Kontext-Gewichte (eine Zeile,
  ohne eigenen Test).
- B12: Tipp prüft Sperre, Inkognito, Passwortfeld und Text hinter der Schreibmarke erneut
  (`FieldSuggestionChipsTest.aTapChecksTheFieldAgainAndMarksTheValuePrivate`); schwacher Code im
  reinen Zahlenfeld bleibt (höchstens 3 min), dokumentiert.
- Geprüft: `./gradlew :agent-core:test` grün; `:app:testDebugUnitTest` mit `ClipVaultTest` (20),
  `FieldSuggestionChipsTest` (21), `MyData*` (7), `ClipCommandTest` (11), `SnipCommandTest` (24)
  grün; `InputLogicTest` (207), `FlatClipboardTest`, `ScreenshotChipTest`, `FormatGuardChipsTest`,
  `TouchModelTest`, `EmojiMixPaletteTest` grün bis auf das geerbte
  `InputLogicTest.insertLetterIntoWordHangulFails`. Nicht gelaufen: volle Suite, Agent-Tests über
  `tools/dev.py`, Lint, Build, Gerätetest.
- Engine-Änderungen (Prüfer Pflicht): `InputLogic.java` (`markPrivateText`, `nearPrivateText`, je
  eine Bedingung in `restartSuggestionsOnWordTouchedByCursor` und
  `performAdditionToUserHistoryDictionary`, `onFreshEditorSession`), `LatinIME.java`
  (`onPrivateTextInput`, `markAgentPrivateText`, eine Zeile in `onFinishInputView`),
  `KeyboardActionListener.java`/`KeyboardActionListenerImpl.kt` (`onPrivateTextInput`),
  `InputAttributes.java` (bisher unverändert), `ClipboardDao.kt`. `RichInputConnection`,
  `PointerTracker` unverändert.

## Etappe 46 (Gedächtnis)

- Auftrag (Lead, ROADMAP 46, Owner 2026-11-14): Wortfolgen aus eigenem Text mit Häufigkeit,
  Frische und Verblassen, nächstes Wort und bei sicherem Treffer der ganze Rest als ein Chip;
  Umgangssprache wird nach wiederholter Nutzung eigenes Wort; Abkürzungs-Angebot nach eigenen
  Ersetzungen; Textbausteine über lokale Ähnlichkeit; Seite zum Ansehen, Anpinnen, Löschen und
  Ausschließen von Apps. Grenze des Owners: nie einen Satz in einen anderen verwandeln, nur auf Tipp
  hinter der Schreibmarke anhängen, nichts ersetzen, Autokorrektur bleibt bei einem Wort. Gebaut in
  einer Arbeitskopie neben 49 (gleiche Engine-Datei) und der `PointerTracker`-Korrektur (nicht
  berührt). Kein Prüfer-Review, kein Gerätetest.
- Schwellen gemessen (`CT/memory/PhraseMemoryTest`, synthetischer Schreiber: 12 Gewohnheiten, zwei
  davon mit zwei Enden 70:30 bzw. 60:40, sonst Zufallssätze aus einem Zipf-Wortschatz; 1500 Sätze
  über 60 Tage gelernt, 600 neue gemessen; je Wortgrenze ab dem zweiten Wort):
  - Nächstes Wort (ab 2-mal und 40 %): 493/509 = 96,9 %, 539/559 = 96,4 %, 514/544 = 94,5 % (drei
    Korpora).
  - Ganzer Rest (ab 3-mal und 70 %): in Gewohnheitssätzen 265/265, 309/309, 272/272 richtig (100 %);
    gefunden in 83 %, 89 %, 80 % der Gewohnheiten ab vier Wörtern; in Zufallssätzen kein einziger
    Rest-Chip.
  - Anteil-Schwelle über alle drei Korpora (Präzision / gefunden): 0,35: 94,0 % / 90,2 %; 0,5:
    94,3 % / 88,6 %; 0,6: 98,2 % / 83,9 %; 0,7: 100 % / 83,9 %; 0,8: 100 % / 83,9 %. Gewählt 0,7.
  - Verworfen: längere Folgen mit dem Gewicht ihrer Teile starten (wächst schneller): Rest 93,2 %,
    in Zufallssätzen 78 Rest-Chips mit 1 Treffer, nächstes Wort 54,6 % (P175).
  - Textbausteine (`CT/memory/MemoryRulesTest`, 8 Bausteine, 46 Sätze: 23 mit passendem Baustein,
    23 ohne, davon 7 mit zufällig gemeinsamen Wörtern): Schwelle 0,1: 23/26 Chips richtig; 0,2:
    21/24; 0,3: 20/23; 0,35: 17/17 richtig, 17 von 23 gefunden; 0,4: 17/17; 0,5: 15/15. Gewählt
    0,35 mit Abstand 0,08 zum zweiten (die Fehlgriffe lagen bei 0,31–0,34, also knapp; erweiterte
    Stoppwörter wie „vielen“, „dank“, „minuten“ nötig, sonst 19/24 bei 0,3).
- `./gradlew :agent-core:test`: grün, 419 Tests, 0 Fehler, darin neu `memory.PhraseMemoryTest` 10
  (Tokens und Satzteile, Wachsen erst nach Wiederholung, Halbwertszeit und Verstärkung, Verdrängen
  der schwächsten, nie angepinnte, Löschen samt längeren Folgen, Vorhersage nur nach Leerzeichen und
  nicht über Satzenden, zweideutige Fortsetzung ohne Rest-Chip, Kodierung mit kaputten Zeilen und
  rückwärts laufender Uhr, Präzisionsmessung, Schwellentabelle) und `memory.MemoryRulesTest` 7
  (eigenes Wort nach drei Nutzungen, Vervollständigung, Verblassen nach 90 Tagen, Nicht-Wörter;
  plausible Abkürzungen, keine Tippfehler; Ersetzung an Ort und Stelle mit einem und mehreren
  Wörtern, nicht bei nacheinander getippten Wörtern; Angebot genau einmal; Merkmale, Wortteil
  trifft andere Wortform, Trigramme allein nie; Präzisionsmessung der Bausteine).
- `./gradlew :app:testDebugUnitTest` gezielt (`--max-workers=1`, 2026-11-14): `InputLogicTest` 207
  mit 8 neuen Fällen: `memoryChipAppendsTheRestOnlyOnATapAndNeverReplaces` (20 echt getippte Sätze,
  gespeichert als lesbarer Text; „Danke. Ich melde mich “ zeigt „… sobald ich mehr weiss“, Zeigen
  ändert nichts, Tipp hängt an, zweiter Tipp nichts, mitten im Wort kein Chip, nach geändertem Text
  tut der alte Chip nichts, Schalter aus: kein Chip), `memoryNextWordForTheEngineAfterTwoWords`
  (nicht nach einem Wort, nicht im Passwortfeld), `memoryLearnsNothingInBlockedFields` (aus,
  Passwort, Inkognito, Feld ohne Lernen, Pause, ausgeschlossene App, gesperrt: nichts gelernt und
  nichts gespeichert; dieselbe App in einem normalen Feld lernt),
  `slangBecomesOwnAfterThreeUndoneCorrectionsAndIsOfferedWhileTyped` (drei mit der Löschtaste zurückgenommene Korrekturen, auch ohne
  „Rückgängig gemachte Korrekturen merken“; „kra“ bietet „krass“ nie als Korrektur an; gelöscht nicht
  mehr), `slangCommittedAsTypedThreeTimesBecomesOwn` (Autokorrektur aus; ein Wort des
  Hauptwörterbuchs nie), `abbreviationExpandedTwiceByHandIsOfferedOnceAsAQuietChip` („vlt“ mit der
  Löschtaste entfernt und „vielleicht“ getippt, zweimal; Chip ändert keinen Text, erst der Tipp legt
  an, danach nicht wieder), `anIgnoredAbbreviationOfferIsNotShownAgain`,
  `fittingSnippetIsAChipThatInsertsAtTheCursor` (fügt an der Schreibmarke ein, einmal; Baustein mit
  Feld hängt „@snip Termin“ an; nichts Passendes, Schalter aus, Passwortfeld: kein Chip); einziger
  Fehler `insertLetterIntoWordHangulFails` (geerbte Baseline). `SuggestTest` 42 mit neu `own word of
  the memory stays as typed and the correction stays a suggestion` (echter Suggest bei sehr starker
  Korrektur: „krass“ → „kraft“, als eigenes Wort nicht mehr, auch nicht über ein gelerntes
  Tippfehler-Paar, „kraft“ bleibt Vorschlag; nur mit Schalter; gelöscht: wieder korrigiert).
  `MemoryScreenTest` 3 (Schalter anfangs aus und gespeichert; Anpinnen und Lösen, Löschen entfernt
  auch längere Folgen und steht sofort im Speicher; eigenes Wort und ausgeschlossene App
  entfernen). Unverändert grün: `SettingsTypingAreaTest` 9 (öffnet jede Seite aus
  `SettingsAreas`), `SettingsStartScreenTest` 10, `KeyboardCommandsTest` 5,
  `FieldSuggestionChipsTest` 18, `FormatGuardChipsTest` 12, `SnipCommandTest` 24,
  `CorrectionMemoryTest` 4, `TypoMemoryTest` 9.
- Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Build und Lint (geteilte Maschine,
  Anweisung des Leads). Engine geändert, eng: `InputLogic.java` (ein Aufruf in
  `performAdditionToUserHistoryDictionary`), `Suggest.kt` (`addFromMemory`, je eine Zeile in
  `guardAllows` und `applyLearnedCorrection`); dazu die schon geänderte Upstream-Datei
  `SettingsNavHost.kt` (Ziel). `RichInputConnection`, `PointerTracker`, `LatinIME` unverändert.
  `docs_sync --check`: grün.
- Offen: Prüfer-Review der Engine-Änderung (Pflicht), Gerätetest (Chips beim echten Tippen, wie viele
  Wiederholungen eine Folge im Alltag braucht, Abkürzung mit echter Löschtaste und ob das
  persönliche Wörterbuch des Telefons das Kürzel, auch mit mehreren Wörtern, annimmt; Dauer von
  Lesen und Schreiben bei 2000 Folgen; Bausteine mit `{cursor}`), Zusammenführen der Seite mit
  „Was ich mir gemerkt habe“ (49).
### Nachprüfung 49 (Prüfer-Befunde zu f983cd7 und eine Regression aus 76155ed)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14), Engine-Änderung in `InputLogic.java` eng an den
  49er-Haken, erneutes Prüfer-Review nötig:
  - M1: In `onUpdateSelection` kein Vergleich und kein neuer Stand, solange ein Wort komponiert wird
    (`checkpoint(..., composing = mWordComposer.isComposingWord())`, der alte Stand bleibt);
    Vervollständigungen zählen nicht (`isCompletion`, ohne Akzente Anfang des neuen Worts, wie
    `TypoMemory.confirm`); die Autokorrektur des gerade abgeschickten Worts zählt nicht
    (`commitChosenWord` gibt bei `COMMIT_TYPE_DECIDED_WORD` getippt → abgeschickt mit).
  - M2: Bei `hasSlowInputConnection()` liest der Prüfpunkt nichts und verwirft den Stand; gelesen
    werden höchstens 1024 Zeichen davor (Zwischenspeicher-Größe) und 300 danach. Das Verschieben
    des Commit-Prüfpunkts hinter `endBatchEdit` ist nicht gemacht.
  - N1: Nur ein Wort, das eigene Eingabe seit dem Stand berührt hat (`ownEdit` aus `onCodeInput`
    für Zeichen und Löschtaste, aus `onPickSuggestionManually`); `UNDO`/`REDO` rufen `untrusted`.
  - N2: Nachbartasten aus der letzten Buchstaben-Tastatur, zwischengespeichert je `Keyboard`.
  - N3: Ist das Feld vor und nach der Schreibmarke leer, beginnt eine neue Feldnummer.
  - N4 (Regression aus 76155ed): `Abbreviations.isAbbreviation` kennt die Buchstabenpaare z. B.,
    d. h., u. a., o. ä., s. o., s. u., v. a., u. U., i. d. R. in jeder Schreibung; Initialen nur,
    wenn beide Buchstaben groß sind und kein bekanntes Paar („Z. B. das“ klein, „J. K. Rowling“ groß).
- Nur festgehalten (N5–N7):
  - N5: „Echt“ schließt den Lernverlauf ein; ab wann HeliBoard ein dort gelerntes Wort als gültig
    meldet (Schwelle von `isValidSpellingWord` für den Verlauf), ist nur auf einem Gerät prüfbar.
    Ein oft getippter Tippfehler kann so „echt“ werden und wird dann nie gelernt. Kein Gerätetest.
  - N6: „fur“ gilt mit Deutsch und Englisch als echt (jede aktive Sprache zählt), also wird
    „fur“ → „für“ hier nie gelernt. Das ist die dokumentierte Annahme (ROADMAP 49) und bewusst
    anders als 48 M1, wo `guardAllows` eine andere Sprache nicht zählen lässt.
  - N7: Gelernte Feld-Paare laufen über `TypoMemory.meantWord` und `Suggest.applyLearnedCorrection`,
    nicht über `guardAllows`; sie greifen nur, wenn das Getippte kein Hauptwörterbuch-Wort ist. Die
    48-Regel gegen reine Groß-/Klein-Korrekturen betrifft sie nicht, weil `classify` eine reine
    Groß-/Klein-Änderung als Überarbeitung wertet.
- Tests (Robolectric, echte `InputLogic`, kein Gerätetest): `InputLogicTest` neu 6 („stage 49“:
  kein Stand im komponierten Wort, Vervollständigung, eigene Autokorrektur, langsamer Zugang,
  Änderung der App und Rückgängig, vom Messenger geleertes Feld), `FieldCorrectionMemoryTest` neu 1
  (AZERTY-Nachbarn bleiben bei Symbolen), `TypedWordFirstTest` neu 1 (Buchstabenpaare am
  Satzanfang, Initialen). Gegenprobe: mit zurückgenommenen Korrekturen in `FieldCorrections.kt`
  schlagen die neuen 49er-Tests fehl (6 InputLogicTest-Fälle und der Nachbartasten-Test; Rückgängig über den UNDO-Haken in InputLogic nicht einzeln gegengeprüft). Gelaufen (`--max-workers=1`, 2026-11-14):
  `:agent-core:test` 417/417; `:app:testDebugUnitTest` mit `*InputLogicTest`,
  `FieldCorrectionMemoryTest`, `TypedWordFirstTest`, `*SuggestTest`: 270 Tests, 1 Fehler = geerbt
  (`InputLogicTest.insertLetterIntoWordHangulFails`). Nicht gelaufen: `tools/dev.py agent-tests`,
  volle Suite, Lint, Build, Gerätetest.
## Zweite Nachprüfung 44/45 (zweiter Prüfer zu den Korrekturen, 2026-11-14)

- H1 (hoch): Nach Rücktaste oder angehängtem Buchstaben merkte `onCodeInput` das Wort an der
  Schreibmarke (`mWordBeingCorrectedByCursor`), und das Wegsetzen der Schreibmarke lernte es (die
  Prüfung lief an der neuen Stelle). Jetzt wird beim Merken entschieden: berührt das Wort einen
  privaten Text, bleibt es leer. Test `InputLogicTest.aWordTouchingAPrivateTextIsNotLearnedWhenTheCursorLeaves`
  (Rücktaste bzw. „a“ angehängt, Schreibmarke auf 0: nichts gelernt, nichts komponiert, Leiste ohne Text).
- M1: Beendete die Tresor-Wahl ein autokorrigiertes Wort, stand der Text als Trenner in
  `mLastComposedWord`, und die Rücktaste setzte ihn per `revertCommit` als Kompositionswort ein.
  `markPrivateBeforeCursor` leert `mLastComposedWord` und `mEnteredText`. Test
  `aBackspaceAfterAPickThatEndedACorrectedWordDoesNotComposeIt` („hullo“ → „hello“ + Geheimnis).
- M2: `SensitiveClips.migrateLegacy` ohne `ClipboardDao` (vor dem ersten Entsperren) löschte die
  alte Hash-Datei ungenutzt; jetzt `return false`, Datei bleibt. Test
  `ClipCommandTest.withoutAReadableHistoryTheOldHashFileStays`.
- N1: bis zu drei private Texte je Feld (`PrivateRanges.MAX`); N2: Bearbeitungen der Tastatur davor
  verschieben die Marke, andere findet der Hash wieder (P185). Tests
  `severalPrivateTextsAreKeptAndFollowEditsBeforeThem` (Name, dann Adresse, dann „Hallo “ davor),
  `PrivateRangesTest` (Verschieben, Kürzen, ungemeldete Verschiebung, drei Werte).
- N3: statt 64 Zeichen zählt die Lernsperre Wörter (`MAX_PREV_WORD_COUNT_FOR_N_GRAM` + 1). Positiv-
  test `learningResumesOnceThePrivateTextIsNoLongerContext` („eins zwei drei“ nicht, „vier“ gelernt)
  und `PrivateRangesTest.theLearningContextAreTheLastWords`.
- N4: Neustart in `handleNonSeparatorEvent` nach einem Wortverbinder prüft jetzt auch
  (`privateTextAtCursor`). Kein eigener Test.
- N5: markiert wird `mEnteredText` (das Committete nach der TLD-Behandlung) statt eines
  Textvergleichs mit dem Rohtext. Test `aLongPrivateTextIsMarkedAsCommitted` (Schlüssel mit
  Zeilenumbrüchen, länger als der Hash-Kopf; die Testverbindung liest höchstens 100 Zeichen),
  `PrivateRangesTest.longValuesAreCheckedByTheirHead` (über 3000 Zeichen).
- N6: kein Klartext mehr (Position, Länge, Hash der ersten 32 Zeichen), `mLastComposedWord` leer
  (M1). `PrivateRangesTest.keepsNoTextOnlyFindsTheValueByItsHash`.
- N7: WAL-Checkpoint und `VACUUM` auf einem Hintergrund-Thread von `ClipboardDao`, `VACUUM` ohne
  `synchronized(this)` und nur bis 8 MiB Dateigröße; `runCatching` bleibt. Nur indirekt getestet
  (Lösch-Tests grün), auf keinem Gerät geprüft.
- N8: Passwort-Wort plus Wert nur mit wertartigem Wert (ab 6 Zeichen, Ziffer oder Sonderzeichen;
  nach „:“/„=“ auch Groß-/Kleinbuchstaben allein am Zeilenende; bis zur dritten Nachprüfung ließ
  der Code dort noch ein weiteres Wort zu). Test
  `ClipGuardTest.aPasswordWordNeedsAValueThatLooksLikeOne`; die alten Positive bleiben grün. Die
  nachträgliche Bereinigung läuft einmal je Versionscode, sortiert im Hintergrund, löscht auf dem
  Hauptthread (P186). Test `ClipVaultTest.theOldHistoryIsSortedOncePerVersionOffTheMainThread`;
  `oldSecretsLeaveTheHistoryPinnedOnesStay` entfernt dafür vorher den Versions-Merker (wie nach
  einem Update), die Erwartung ist unverändert.
- Etappe 46 (`Memory.onWordCommitted`): nachgeprüft in der dritten Nachprüfung (siehe unten). Der
  Aufruf steht in `performAdditionToUserHistoryDictionary` hinter der Sperre für private Texte
  (`InputLogic.java` ~1947/1975), die Wortsperre gilt also auch für das Gedächtnis.
- Geprüft: `./gradlew :agent-core:test` grün (mit `PrivateRangesTest`, 7); `:app:testDebugUnitTest`
  mit `InputLogicTest` (215, grün bis auf das geerbte `insertLetterIntoWordHangulFails`),
  `ClipVaultTest` (21), `ClipCommandTest` (12), `FieldSuggestionChipsTest` (21) grün. Nicht
  gelaufen: volle Suite, Agent-Tests über `tools/dev.py`, Lint, Build, Gerätetest.
- Engine-Änderungen (Prüfer Pflicht): `InputLogic.java` (`mPrivateRanges`/`mPrivateEditor`,
  `markPrivateText`, `markEnteredTextPrivate`, `markPrivateBeforeCursor`, `privateTextEdited`,
  `privateTextAtCursor`; je ein Aufruf in `onCodeInput` (Positionen merken, nach der Ereignisschleife
  melden, beim Merken von `mWordBeingCorrectedByCursor`), `onTextInput` (merken, vor
  `endBatchEdit` melden), `handleNonSeparatorEvent`, `restartSuggestionsOnWordTouchedByCursor`
  (nach dem Wortbereich statt in der ersten Bedingung), `performAdditionToUserHistoryDictionary`;
  `nearPrivateText` und `PRIVATE_LEARNING_DISTANCE` entfernt), `LatinIME.onPrivateTextInput`
  (`markEnteredTextPrivate`). `RichInputConnection`, `PointerTracker` unverändert.

## Nachprüfung 46 (Prüfer-Befunde zu d6ea051/2417070, 2026-11-14)

- H1 behoben: „Gelernte Wörter löschen“ (`AgentLearningScreen`) und das bestätigte Ausschalten von
  „Personalisierte Vorschläge“ (`TextCorrectionScreen`) rufen `Memory.clear`; `clear` leert auch
  Lauf, `lastTyped`, offene Rücknahme, gezählte Stellen und `MemoryChips.forget` (N6) und macht
  wartende Schreibvorgänge ungültig. Test: `SymbolSettingsScreenTest`
  `theLearnedDataPageCountsAndDeletesPersonalTemplates` und
  `turningPersonalizedSuggestionsOffDeletesPersonalTemplates` legen Wortfolge, eigenes Wort und
  gemerkte Abkürzung an und prüfen danach Speicher und neu gelesenen Zustand leer.
- M1 behoben: Abkürzungen gehen nie mehr ins persönliche Wörterbuch (`createShortcut` entfernt);
  `CREATED` = gemerkt, die Erweiterung kommt nach „Kurzform + Leerraum“ als Chip, erst der Tipp
  ersetzt genau dieses Wort (`Host.replace`), die Kurzform wird nicht automatisch korrigiert (P187).
  Keine Migration: nur Test-Build 20 hat Kürzel angelegt (STORAGE, Release-Notizen). Test:
  `abbreviationExpandedTwiceIsRememberedOnATapAndOnlyATapReplacesIt` (Angebot ändert nichts, Tipp
  merkt; „das ist vlt “ bleibt beim Leerzeichen so, auch mit „Autokorrektur-Kürzel“ an; Chip „vlt →
  vielleicht“ ersetzt nur das Wort, einmal; „Vlt“ → „Vielleicht“; „xvlt “ nichts; geänderter Text:
  nichts; verworfen: kein Chip), `SuggestTest` `remembered abbreviation stays as typed` (sehr starke
  Korrektur „mfg“ → „mag“ ohne, keine mit gemerkter Abkürzung, kein mehrwortiger Vorschlag),
  `MemoryRulesTest.aRememberedAbbreviationIsOnlyLookedUp`.
- M2 behoben: `ShortcutRules.plausible` lehnt Erweiterungen ab, die mit der Kurzform beginnen;
  `Memory` zählt eine Ersetzung nur, wenn kein Hauptwörterbuch die Kurzform kannte (`onTyped`,
  höchstens 16 Wörter je Feld). Tests: `MemoryRulesTest.continuingAWordIsNoAbbreviation` („Haus“ →
  „Hausaufgaben“, „Wo“ → „Wochenende“, „wie“ → „wieder“, „wo“ → „wo oder wann“, auch beim Lesen),
  `InputLogicTest.continuedWordsAndDictionaryWordsAreNoAbbreviations` (weitergeschrieben und bekannt:
  kein Angebot; dieselbe unbekannte Kurzform: Angebot).
- M3 behoben: `onCorrectionUndone` merkt nur vor; gezählt beim nächsten Commit, wenn das Wort dann
  noch dasteht, je „Wort@Position“ und Feld einmal (P188). Tests:
  `slangBecomesOwnAfterThreeUndoneCorrectionsAndIsOfferedWhileTyped` (jetzt drei Rücknahmen in einem
  Feld mit Weitertippen ohne `setText("")` dazwischen, nach jeder Runde genau eine Nutzung mehr, je
  Runde zweimal zusätzlich `RejectedCorrections.remember` wie der Feldvergleich von 49: zählt nichts),
  `anUndoneCorrectionTheOwnerThenChangesDoesNotCount` (nach der Rücknahme korrigiert: nichts gezählt).
- M4 entschieden und umgesetzt: `Host.insertAtCursor(text, privateText = true)`; Gedächtnis-Chips
  (Rest, Baustein, `@snip Name`) mit `false` über `onTextInput`, Tresor, „Meine Daten“ und Codes
  weiter privat. P177 und Gedächtnis-Text in ARCHITECTURE angepasst. Tests:
  `theRestOfAPhraseIsTheOwnersTextNotPrivate` (das Wort nach dem angehängten Rest wird gelernt),
  `FieldSuggestionChipsTest` prüft in der Test-Host-Methode, dass Feld-Vorschläge privat einfügen.
- N1: `onWordCommitted` bekommt den Text vor der Schreibmarke als Lambda und liest ihn erst nach
  `mayLearn` (eine Zeile in `InputLogic`); `PhraseBook` indexiert nach den ersten zwei Wörtern;
  `ownLookup` erst bei Bedarf und nur nach Änderungen; `save` kopiert unter der Sperre und kodiert und
  schreibt auf einem eigenen Thread. Gemessen (`PhraseMemoryTest.predictionWithTwoThousandPhrasesIsFast`,
  2000 Folgen, JVM des Containers): 0,076 ms je Vorhersage (Grenze 2 ms), kopieren und kodieren
  11,1 ms (Grenze 500 ms); `theIndexFollowsDeleteEvictionAndClear`. Auf dem Gerät nicht gemessen.
- N2: `memoryLearnsNothingNextToPrivateTextOrInTheKeyboardsOwnFields` (privater Text vor dem Satz,
  `privateImeOptions` = `NO_LEARNING_FIELD`; `Memory.isBlocked` prüft das jetzt selbst aus der
  `EditorInfo`; ein normales Feld lernt danach). Die bedingte Prüfung im Slang-Test wurde durch
  eine unbedingte ersetzt („krass“ ist `KIND_COMPLETION`), die echte Korrekturschwelle prüft neu
  `SuggestTest` `own word completion never takes the place of the automatic correction` (Korrektur
  bleibt an Stelle 1, eigenes Wort dahinter als Vervollständigung).
- N3: `pickPrediction` prüft `isPrediction` beim Tipp. N4: `nextWord` und `ownCompletion` fragen den
  Sperrzustand, bevor sie etwas liefern. Kein eigener Test (Robolectric-Host ohne Leiste bzw.
  `deviceLocked` live; `stripChips` mit Sperre prüft `memoryLearnsNothingInBlockedFields`).
- N5: mit 1–2 Bausteinen reichte ein gemeinsames Wort („ich muss aufpassen“ → „Hundesitter“ 0,46).
  Neu `sharesEnough`: Namenswort, 2 Wörter, 40 % der Wörter oder ab 3 Bausteinen ein Wort, das nur
  dieser Baustein hat. Messung mit 8 Bausteinen unverändert 17/17 richtig, 17 von 23 gefunden
  (0,35); ohne die Ausnahme ab 3 Bausteinen wären es 16 von 23 gewesen. Test
  `MemoryRulesTest.withFewSnippetsOneSharedWordIsNotEnough`.
- `./gradlew :agent-core:test`: grün, 443 Tests, 0 Fehler (`memory.PhraseMemoryTest` 12,
  `memory.MemoryRulesTest` 10).
- `./gradlew :app:testDebugUnitTest` gezielt (`--max-workers=1`): `InputLogicTest` 222, einziger
  Fehler `insertLetterIntoWordHangulFails` (geerbt); die 12 Fälle zu 46 grün:
  `memoryChipAppendsTheRestOnlyOnATapAndNeverReplaces`, `memoryNextWordForTheEngineAfterTwoWords`,
  `memoryLearnsNothingInBlockedFields`, `slangBecomesOwnAfterThreeUndoneCorrectionsAndIsOfferedWhileTyped`,
  `anUndoneCorrectionTheOwnerThenChangesDoesNotCount`, `slangCommittedAsTypedThreeTimesBecomesOwn`,
  `abbreviationExpandedTwiceIsRememberedOnATapAndOnlyATapReplacesIt`,
  `continuedWordsAndDictionaryWordsAreNoAbbreviations`, `anIgnoredAbbreviationOfferIsNotShownAgain`,
  `memoryLearnsNothingNextToPrivateTextOrInTheKeyboardsOwnFields`,
  `theRestOfAPhraseIsTheOwnersTextNotPrivate`, `fittingSnippetIsAChipThatInsertsAtTheCursor`.
  `SuggestTest` 44, `MemoryScreenTest` 3, `SymbolSettingsScreenTest` 13, `FieldSuggestionChipsTest`
  21, `CorrectionMemoryTest` 4, `FieldCorrectionMemoryTest` 5, `LearningDataTest` 5: grün.
- Engine: `InputLogic.java` nur die eine Hook-Zeile (Lambda statt Text); `Suggest.kt`,
  `RichInputConnection`, `PointerTracker`, `LatinIME` unverändert. Die Prüfung neben privatem Text
  (`mPrivate*`/`nearPrivateText`) ändert parallel eine andere Arbeitskopie; hier nicht berührt.
- Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Build, Lint (Speicher, Anweisung des
  Leads). Gerätetest offen (Erweiterungs-Chip mit echter Leiste, Speicherzeit auf dem Gerät).
## Dritte Nachprüfung 44/45/49 (Prüfer-Befunde zu 912624f, 2026-11-14)

- Behoben (Arbeitskopie, Lead-Auftrag). Engine-Änderung eng, erneutes Prüfer-Review nötig:
  `InputLogic.java` (neue Methode `privateTextBeforeEdit`, je ein Aufruf in `onCodeInput` und
  `onTextInput` direkt nach dem Merken der Auswahl; Überladung
  `performAdditionToUserHistoryDictionary(…, privateDecided)`, gerufen mit `true` nur in
  `onUpdateSelection` für `mWordBeingCorrectedByCursor`; `mFieldCorrections` mit
  `PrivateText`-Lambda). `RichInputConnection`, `PointerTracker` unverändert.
  - 1 (mittel): `PrivateRanges.edited` hashte bei jeder Verschiebung neu an der errechneten Stelle;
    nach einer ungemeldeten Verschiebung (gewählter Vorschlag, Geste, App) war das falscher Text,
    `stillThere` passte dann immer und die Marke lag dauerhaft um k Zeichen daneben (Ende des Werts
    ungeschützt). Jetzt: reine Verschiebung behält Hash und Kopflänge (kein Lesen, auch kein
    `getTextAfterCursor` je Taste); neu gehasht wird nur bei einer Bearbeitung im Kopf, und davor
    prüft `beforeEdit` einen Wert, dessen Kopf höchstens 32 Zeichen von der Bearbeitung liegt, und
    findet ihn nach einer ungemeldeten Verschiebung wieder.
  - 2 (mittel): `FieldCorrectionWatcher.checkpoint` verwirft eine Änderung, deren Wort
    `[wordStart, wordStart + max(alt, neu)]` einen privaten Text berührt (Prädikat
    `PrivateText` aus `InputLogic`, `mPrivateRanges.touches`). Kein Bruchstück eines Werts wird
    Kandidat oder abgelehnte Korrektur.
  - 3 (gering): `null` oder ein zu kurz gelesener Text vor der Schreibmarke vergisst nichts mehr:
    nahe Werte gelten dann als berührt; vergessen wird nur nach einem vollständigen Lesen ohne Fund
    (weniger Text nach der Schreibmarke = Feldende). Eine Bearbeitung im Kopf, die nicht gelesen
    werden kann, hält den Wert privat (`headUnread`), bis er wieder gehasht werden kann. Gelesen wird
    höchstens `READ_LIMIT` = 8192 Zeichen von der Schreibmarke; die Suche läuft um die letzte Stelle
    des Werts statt Länge + Fenster um die Schreibmarke. Den Kopf eines langen Werts vor der
    Schreibmarke erreicht `getTextBeforeCursor` nur mit dem Abstand bis zu ihm; das bleibt.
  - 4 (gering): `mWordBeingCorrectedByCursor` (ohne N-Gramm-Kontext, beim Merken geprüft) wird an
    der neuen Schreibmarke nicht mehr zusätzlich gesperrt. `Memory.onWordCommitted` liest dort Text
    vor der Schreibmarke und prüft darum weiter (`privateContext`).
  - 5 (gering): unter `MIN_RELOCATE` = 8 Zeichen wird nur 64 Zeichen um die letzte Stelle gesucht;
    mehrere Fundstellen gelten alle als privat (`ambiguous`), bis nur eine übrig ist. Abweichung vom
    Vorschlag „Mindestlänge für das Wiederfinden“: Codes mit 6 Ziffern sollen nach einem gewählten
    Vorschlag davor weiter geschützt sein (`PrivateRangesTest.aValueMovedByAnUnseenEditIsFoundAgain`
    bleibt unverändert).
  - 6 (gering): Beschluss: Doku korrigiert, Verhalten unverändert. `VACUUM` hält die schreibende
    Verbindung, Einfügen/Löschen auf dem Hauptthread wartet währenddessen; es läuft nur nach einer
    einmaligen Bereinigung bei höchstens 8 MiB (P179, KDoc `ClipboardDao.compactInBackground`).
  - 7 (Doku): Etappe 46 nachgeprüft: `Memory.onWordCommitted` steht hinter der Sperre (oben).
  - 8 (gering): `ClipGuard.passwordInSentence` lässt nach einem Wert nur aus Buchstaben kein
    weiteres Wort mehr zu („Passwort: Erfragen Sie“ bleibt Text); Komma, Semikolon oder `|`
    danach und das Zeilenende beenden den Wert weiter.
- Tests (Robolectric bzw. JVM, kein Gerätetest): `PrivateRangesTest` neu 4
  (`anEditAfterAnUnseenShiftDoesNotHashTheWrongText`, `typingFarBeforeAValueReadsNothing`,
  `anUnreadableOrShortReadForgetsNothing`, `equalTextNearbyIsPrivateTooAShortValueDoesNotJumpFar`;
  der Test-Editor ruft jetzt wie `InputLogic` `beforeEdit` vor jeder Bearbeitung), `ClipGuardTest`
  neu 1 (`aLettersOnlyPasswordValueMustEndItsLine`), `InputLogicTest` neu 3
  (`aPickedSuggestionBeforeAPrivateTextKeepsItsMarkOnIt`, `aFixInAPrivateTextIsNoFieldCorrection`
  mit Gegenprobe im normalen Text, `aWordTakenAwayFromAPrivateTextIsLearnedNextToOne`; dort setzt der
  Test `mWordBeingCorrectedByCursor` per Reflexion, weil die Testverbindung das Wort nach der
  Rücktaste sofort wieder komponiert und `onCodeInput` dann keins merkt). Gegenproben: ohne
  `beforeEdit` schlägt `anEditAfterAnUnseenShiftDoesNotHashTheWrongText` fehl, ohne die Prüfung in
  `checkpoint` `aFixInAPrivateTextIsNoFieldCorrection`, mit `privateDecided = false`
  `aWordTakenAwayFromAPrivateTextIsLearnedNextToOne`. `aPickedSuggestionBeforeAPrivateTextKeepsItsMarkOnIt`
  besteht auch mit nachgebautem altem Verhalten (ohne `beforeEdit`, Neuhashen bei jeder
  Bearbeitung): Das Lernen des gewählten Worts fragt `touches` und findet den Wert dort schon
  wieder; den Fehler (wenn beim Wählen nichts gelernt wird) belegt der Unit-Test. Gelaufen (`--max-workers=1`,
  2026-11-14): `:agent-core:test` 451/451; `:app:testDebugUnitTest` mit `*InputLogicTest`,
  `ClipVaultTest`, `FieldCorrectionMemoryTest`, `ClipCommandTest`: 275 Tests, 1 Fehler = geerbt
  (`InputLogicTest.insertLetterIntoWordHangulFails`). `docs_sync --check`: grün.
- Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Lint, Build, Gerätetest.

## Vierte Prüfung Privattext (Prüfer und Lead, 2026-11-14)

- Prüfer (nur Lesen) zu 79a66c8 und Merge 13b5526: kein hoher Befund; Schutz für den geprüften Build
  schlüssig und vollständig genug; Memory-Hook nach dem Merge korrekt (`!privateContext` plus Lambda).
  Mittel: gekürzte Antwort nach der Schreibmarke wurde als Feldende gewertet und vergaß den Wert. Vom
  Lead behoben (`PrivateRanges.find`), Test `aReadCutShortAfterTheCursorForgetsNothing`, Gegenprobe:
  ohne die Zeile rot. Niedrige Befunde als Restrisiken in P185 festgehalten; Doku-Präzisierung: „kein
  Lesen je Taste“ gilt nur weit vor einem Wert. Lauf: `:agent-core:test --tests PrivateRangesTest`
  12/12 grün.

## Zweite Nachprüfung 46 (Prüfer-Befunde zum Stand 8e14a9e, 2026-11-14)

- Vor den Korrekturen hat der Lead auf dem Merge 8e14a9e `InputLogicTest` (einziger Fehler
  `insertLetterIntoWordHangulFails`, geerbt), `SuggestTest`, `MemoryScreenTest`, `ClipVaultTest`,
  `FieldSuggestionChipsTest`, `SymbolSettingsScreenTest` und `:agent-core:test` laufen lassen: grün.
- 1 entschieden (Annahme des Leads, Owner kann ändern): Die einzige Ersetzung des Gedächtnisses ist
  der Chip einer gemerkten Abkürzung, genau das gerade getippte Kürzelwort, nur auf Tipp (ROADMAP 46,
  FEATURES, ANLEITUNG, P177).
- 2 behoben: `Memory.mayLearn` und `onCorrectionUndone` verlangen `mUsePersonalizedDicts` (wie
  `ContextLearning` und `SymbolDrawing`; das Ausschalten löscht das Gedächtnis). Tests:
  `memoryLearnsNothingInBlockedFields` mit neuem Fall „not personalized“,
  `anUndoCountsOnlyAtItsPlaceWithAKnownCursorAndWithPersonalizedSuggestions` (ohne den Schalter:
  `mayLearn` falsch, Rücknahme zählt nicht). `startMemory` schaltet ihn für die Gedächtnis-Tests an.
- 3 behoben: `ShortcutBook.note` überschreibt die Erweiterung nach `CREATED` nie, eine nach kleiner
  Kurzform aufgezeichnete Form gewinnt, die Fall-Spalte merkt „nur nach großer Kurzform“ (`v2`, `v1`
  lesbar); `MemoryChips.expansionCase`: kleine Kurzform behält die eigene Schreibung, nur am
  Satzanfang gelernt wird der Anfang klein, wenn ein Wörterbuch das erste Wort klein kennt
  (`Host.isKnownWord`). Tests: `MemoryRulesTest.theStoredExpansionKeepsTheFormOfALowerCaseShortFormAndNeverChangesOnceRemembered`,
  `InputLogicTest.aRememberedExpansionKeepsItsOwnCaseOrFollowsTheTypedShortForm` („tel “ → „Telefon“,
  „Tel “ → „Telefon“, „mfg “ → „mit freundlichen Gruessen“ eingesetzt, „Mfg “ → „Mit …“, ohne
  bekanntes „mit“ bleibt „Mit …“).
- 4 behoben: `plausible(…, shortIsWord)` lehnt „Erweiterung beginnt mit der Kurzform“ nur für echte
  Wörter ab; die App gibt dem Buch ohnehin nur Kurzformen, die kein Hauptwörterbuch kennt. Tests:
  `MemoryRulesTest.continuingAWordIsNoAbbreviation` („Haus“, „Wo“, „wie“, „wo“ mit
  `shortIsWord` abgelehnt; „Mo“ → „Montag“, „tel“ → „Telefon“, „Prof“ → „Professor“ plausibel,
  „tel“ zweimal: Angebot), `continuedWordsAndDictionaryWordsAreNoAbbreviations` („haus“ jetzt als
  bekanntes Wort gemeldet, wie es ein Hauptwörterbuch täte). Geändert nach Entscheidung des Leads:
  Die Assertions, dass „Haus“ → „Hausaufgaben“ schon `plausible` und der `ReplacementTracker`
  ablehnen und dass das Lesen „wie;wieder“ verwirft, gelten jetzt nur mit `shortIsWord` bzw. über
  `unknownCommits` (keine Abschwächung der Regel für echte Wörter).
- 5 nicht umgesetzt: keine Chips direkt hinter privatem Text. `InputLogic.privateTextAtCursor` ist
  privat und wird parallel umgebaut (`PrivateRanges`, `mPrivate*`); ein `Host`-Zugang ohne
  öffentliche Abfrage ginge nur über eine Änderung dort. Offen für den Lead nach dem Merge.
- 6 behoben: `RejectedCorrections.remember(…, at)` gibt die Stelle des getippten Worts weiter
  (`revertCommit`, Tipp von 48, Feldvergleich 49); `Memory` zählt nur ein ganzes Wort genau dort,
  nie bei unbekannter Schreibmarke oder ohne Stelle; `countedAt` ist ein `LinkedHashSet`. Tests:
  `anUndoCountsOnlyAtItsPlaceWithAKnownCursorAndWithPersonalizedSuggestions` (Stelle 5 und −1 und
  ein Weg ohne Stelle: nichts; Stelle 4: eins), `slangBecomesOwnAfterThreeUndoneCorrectionsAndIsOfferedWhileTyped`
  (die doppelte Meldung jetzt mit derselben Stelle: zählt nichts).
- 7 behoben: Rest-Risiko „bis zu 30 s nur im Speicher“ in STORAGE und ARCHITECTURE; beim
  Verlassen des Felds (`finishEditor`) schreibt `saveNow` sofort auf dem Aufrufer-Thread. Test
  `theFieldEndingWritesWhatWasLearnedAtOnce` (Hintergrund-Schreiben verworfen, nach
  `onFinishInputView` steht die Folge im Speicher).
- 8 behoben: `MemoryChips.showing` ist `@Volatile`. Kein eigener Test.
- 9 behoben: Satzreste am Ende von P177 entfernt; der Satz zu „Meine Daten“ steht jetzt in P178.
- `./gradlew :agent-core:test`: grün (`memory.MemoryRulesTest` 11).
- `./gradlew :app:testDebugUnitTest` gezielt (`--max-workers=1`): `InputLogicTest` 238, einziger
  Fehler `insertLetterIntoWordHangulFails` (geerbt); `SuggestTest` 44, `MemoryScreenTest` 3,
  `CorrectionMemoryTest` 4, `FieldCorrectionMemoryTest` 8: grün.
- Engine: `InputLogic.java` nur die zwei Aufrufe von `RejectedCorrections.remember` (Stelle
  zusätzlich), sonst nichts; `Suggest.kt`, `RichInputConnection`, `PointerTracker`, `LatinIME`
  unverändert. `FieldCorrections.kt` eine Zeile (Stelle an `remember`). Prüfer-Review nötig.
- Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Build, Lint (Speicher, Anweisung des
  Leads). Gerätetest offen.

## Etappe 37 (Bildwiederholrate als Karten)

- Auftrag (Lead, ROADMAP 37, Skizze `docs/referenzen/2026-11-13-rgb-bildwiederholrate.jpg`, „nicht
  als exakte Vorgabe, sondern mit Visualisierung“): Auf der RGB-Seite wird die Wahl 30/60 eine
  Karte „Bildwiederholrate“ mit zwei Farbflächen, leuchtendem Tropfen als Tempo (60 Hz doppelt so
  schnell), gewählte Fläche hervorgehoben, „Im Energiesparmodus anhalten“ darunter; dieselbe
  Einstellung wie bisher; Animation billig, still ohne Animationen, im Energiesparmodus und außer
  Sicht. Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein Gerätetest.
- Gebaut: `AgentRgbFrameRate.kt` (`FrameRateCard`, neu). Geändert: `AgentRgbScreen.kt` (Karte
  „Akku“ mit Chips → `FrameRateCard`, Schalter und Hinweis im Platz `below`),
  `agent_rgb_strings.xml` (Englisch, Deutsch: `agent_rgb_fps` deutsch „Bildwiederholrate“, neu
  `agent_rgb_fps_hertz`, `agent_rgb_fps_30_hint`, `agent_rgb_fps_60_hint`; das nicht mehr
  genutzte `agent_rgb_group_battery` entfernt). Keine Upstream-Datei, kein Kern, keine neue
  Einstellung: geschrieben wird wie bisher `fps` in `agent_rgb_lighting` über `RgbLighting.write`.
- Umsetzung: Flächen untereinander (nebeneinander je etwa 157 dp, zu schmal für „30 HERTZ“ in
  19 sp mit Sperrung), Auswahl wie `ChoiceCards` (Rahmen 3 dp in `onSurface`, die andere 55 %),
  Radiobuttons. Ein `rememberInfiniteTransition` für beide Flächen, nur in `drawBehind` gelesen;
  es gibt ihn nur, solange die Flächen im Bild sind und Bewegung erlaubt ist. Abweichungen von der
  Skizze (Annahmen, in ROADMAP 37 genannt): Großbuchstaben, Zusatzzeile „30 Bilder/s · spart
  Akku“ bzw. „60 Bilder/s · flüssiger“, die nicht gewählte Fläche blasser, der Tropfen wandert hin
  und her mit Spur und pulsierendem Hof.
- Tests (Robolectric, kein Gerätetest): `RgbFrameRateCardTest` 7 Tests: Karte mit Überschrift
  (Überschrift für TalkBack), beide Flächen als Radiobuttons mit „30 Hertz“/„60 Hertz“, Zusatzzeilen,
  Vorgabe 30 gewählt, Energiesparschalter in der Karte unter beiden Flächen, Flächen untereinander
  in voller Breite, Flächen und Schalterzeile ≥ 44 dp; Tipp auf 60 schreibt genau
  `RgbSettings.DEFAULT.copy(fps = 60)` (sonst nichts geändert), Taktgeber 1/60 s, Auswahl folgt,
  Tipp auf 30 entfernt die Einstellung wieder (Vorgabe, wie bisher), Energiesparschalter schreibt
  weiter; Bewegung mit manueller Uhr: in 300 ms ein Achtel der Runde (±0,02), 60 Hz doppelt so
  weit (±0,02), Bild ändert sich, Karte wird dabei nicht neu zusammengesetzt; Animationsskala 0
  und Energiesparmodus: keine Transition, Bild nach 1 s gleich, Tropfen an der Ruhestelle; Ende des
  Energiesparmodus (Broadcast) startet die Bewegung; außer Sicht (3000 dp weiter unten) keine
  Transition, hineingescrollt läuft sie, wieder hinaus steht sie; Bild mit Pixelprüfung (Rahmen
  um die gewählte, keiner um die andere, volle bzw. 55-%-Farbe, Tropfen fast weiß an der
  erwarteten Stelle). Gegenprobe: mit Transition auch außer Sicht und gleichem Tempo für beide
  schlugen 4 der 7 Tests fehl. `RgbSettingsScreenTest` (13) unverändert grün, auch
  `everyOptionIsSavedAtOnce` (Tag `agent_rgb_fps_60` jetzt auf der Fläche) und
  `framesRedrawOnlyThePreview`.
- Gezielt (Robolectric, 2026-11-14): `RgbSettingsScreenTest` 13, `RgbFrameRateCardTest` 7 – 20
  Tests, 0 Fehler. Kein voller Lauf, kein `agent-tests`, kein Build (geteilte Maschine, Auftrag);
  beides macht der Lead. `docs_sync --check`: grün.
- Bild (nicht versioniert): `app/build/agent-previews/rgb-framerate-card.png` (390 dp breit, dunkel,
  Animationen aus), mit der Skizze verglichen: Überschrift fett und gesperrt, zwei runde Flächen
  untereinander in Türkis und Gelb-Orange, gesperrte Schrift in der Fläche, leuchtender Tropfen
  oben, Schalter „Im Energiesparmodus anhalten“ darunter stimmen; anders als die Skizze ist die
  nicht gewählte Fläche blasser und die Schrift dunkel statt weiß (Lesbarkeit auf den hellen
  Flächen).
- Offen: Prüfer-Review, Gerätetest (Aussehen, Tempo und Wirkung des Tropfens, Bildkosten am
  Telefon, Energiesparmodus live, TalkBack).
- Nachprüfung 37 (Befunde des Prüfers und Entscheidung des Owners, 2026-11-14), Arbeitskopie:
  - Kontrast (mittel): Die nicht gewählte Fläche dimmte die ganze Ebene samt dunkler Schrift auf
    55 %. Neu im Baukasten `Modifier.choiceSurface` (Rahmen, Verlauf, Leucht-Pille) mit
    `choiceDim`: nur der Verlauf (und Pille bzw. Tropfen) wird gedimmt, ohne Alpha-Ebene, auf
    mindestens 70 %, so weit erhöht, dass `OnGradient` auf jedem Punkt des Verlaufs 4,5:1 (+0,1
    Rundungsreserve) hat. Benutzt von `FrameRateCard`, `ChoiceCards`, Profilkarten
    (`AgentAreaSystemScreen`) und Sprachkarten (`AgentAreaKeysScreen`); die drei Kopien von
    Rahmen und Pille sind weg. Nicht wählbare Karten bleiben als Ganzes bei 35 % (inaktiv,
    WCAG-Ausnahme). Gerechnet (WCAG, eigene Formel im Test, Hinweiszeile 12,5 sp): Bildwiederholrate
    dunkel 30 Hz gewählt 9,81, nicht gewählt 5,81, 60 Hz 8,68 bzw. 5,22; hell 9,81 bzw. 11,20,
    8,68 bzw. 9,95 (vorher mit 55-%-Ebene: dunkel 3,91/3,52, hell 3,11/2,81). Gemessen im
    Robolectric-Bild (60 Hz nicht gewählt, dunkelstes Pixel der Zeile gegen den Verlauf daneben):
    hell 10,40 (#0B0B0F auf #50D0BF), dunkel 5,43 (#0B0B0F auf #169786). Baukasten (immer dunkel,
    auf `Card`): nicht gewählt 4,60–6,83 bei 70–82 % (Blau #5B8CFF 82 %, Indigo #818CF8 79 %,
    Violett #A78BFA 75 %, Grau-Blau #94A3B8 72 %, die übrigen 70 %), gewählt 6,21–12,83.
    Neu offen (nicht Teil der Befunde, nicht geändert): Die grauen Karten des Mockups (AUS,
    NICHTS, AUSGEBLENDET #3A3A42→#6B6B76, FLACHER LOOK #3A3A42→#9C9CA6) haben mit dunkler Schrift
    auch voll nur 1,74:1; sie werden nicht weiter gedimmt (`choiceDim` = 1). Braucht helle
    Schrift oder hellere Verläufe, Entscheidung beim Lead/Owner.
  - Überschrift (niedrig): eine Zeile mit `TextAutoSize.StepBased` 12–21 sp, Sperrung in em,
    Ellipse nur als letzter Ausweg. Bei 360 dp und Schrift 130 % passt das Wort schon in 21 sp
    (538 von 588 px), weil Compose große Schrift nichtlinear skaliert; bei 200 % wäre es 776 px
    breit und bricht ohne die Änderung mitten im Wort um (Gegenprobe), mit ihr 582 von 588 px.
  - Zusatzzeile (niedrig): ein Format `agent_rgb_fps_line` „%1$d Bilder/s · %2$s“ bzw.
    „%1$d frames/s · %2$s“ statt Verkettung im Code; `agent_rgb_fps_value` entfernt.
  - Energiesparmodus (niedrig): nach `registerReceiver` noch einmal gelesen. Richtig ist:
    Android-Animationen werden beim Öffnen gelesen, der Energiesparmodus live verfolgt (Docs und
    KDoc so; die Commit-Nachricht von 0361491 sagte es ungenau).
  - Tests (niedrig): Überschrift als Nachfahre der Karte (`hasAnyDescendant`, ungemergter Baum),
    doppelte KDoc entfernt, Empfänger mit der Karte abgemeldet
    (`shadowOf(app).registeredReceivers`).
  - Entscheidung des Owners (ersetzt „60 Hz doppelt so schnell“): 30 HERTZ gelb-orange, 60 HERTZ
    türkis-grün; beide Tropfen gleich schnell, aus derselben Phase, auf derselben Bahn genau
    übereinander; `lightPhase` rastet den 30-Hz-Tropfen auf 72, den 60-Hz-Tropfen auf 144 Stellen
    je Runde von 2,4 s (33 bzw. 17 ms), unabhängig vom Display. Spur je ein 30-Hz-Bild zurück.
  - Tests (Robolectric, kein Gerätetest): `RgbFrameRateCardTest` jetzt 14: neu
    `theHeadingStaysOneLineAt360DpWithFontScale13`, `at360DpWithFontScale2TheHeadingShrinksInsteadOfBreaking`,
    `thirtyHertzMovesEvery33MsAndSixtyEvery17` (120 Bilder à 16 ms: beide lesen dieselbe Phase,
    30 Hz nur ganze 1/72-Schritte und nie zwei Bilder nacheinander, 57 ± 1,5 Schritte; 60 Hz
    ganze 1/144-Schritte, 114 ± 1,5), `theBatterySaverReceiverGoesWithTheCard`,
    `theTextOfBothAreasKeepsItsContrastInBothThemes`, `inTheLightTheme…`/`inTheDarkThemeTheTextOfTheOtherAreaIsDrawnOpaque`;
    geändert: `bothLightsRunFromOneClockAtTheSameSpeed` (beide 1/8 Runde in 300 ms ± 0,02,
    60 Hz höchstens einen 30-Hz-Schritt voraus), Ruhestelle beider Tropfen `STILL_PHASE`, Bild
    mit getauschten Farben, Tropfen übereinander (rechte Kante des Kerns, ± 1,5 dp), die
    andere Fläche mit `choiceDim` gedimmt. `SettingsKitTest` 5: neu
    `choiceTextKeepsItsContrastOnEveryColouredGradient` (zehn Verläufe der Seiten), im Bild
    Verlauf mit `choiceDim` und dunkelste Pixel der Hinweiszeile ±3 bei `OnGradient`. Kommentare
    zu „55 %“ in vier Bereichstests angepasst, keine Assertion abgeschwächt.
  - Gegenprobe (alte Ebene 55 %, alte Farben, keine Rasterung, Überschrift ohne Auto-Größe): 6 von
    19 Tests in `RgbFrameRateCardTest` und `SettingsKitTest` schlugen fehl (Überschrift bei 200 %
    zwei Zeilen, Schrift hell #706D74 statt #0B0B0F, Farben, 30-Hz-Stellen nicht ganzzahlig,
    Verlauf dunkel und im Baukasten). Die gerechneten Kontrasttests prüfen `choiceDim` selbst und
    schlagen bei der alten Ebene nicht fehl; die Bildtests decken das ab.
  - Gezielt (Robolectric, 2026-11-14): `RgbFrameRateCardTest` 14, `RgbSettingsScreenTest` 13,
    `SettingsKitTest` 5, `SettingsAreaAiTest` 11, `SettingsAreaGesturesTest` 11,
    `SettingsBarAreaTest` 11, `SettingsKeysScreenTest` 9, `SettingsLookScreenTest` 21,
    `SettingsStartScreenTest` 10, `SettingsSystemAreaTest` 12, `SettingsTypingAreaTest` 9 – 126
    Tests, 0 Fehler. Kein voller Lauf, kein `agent-tests`, kein Build (geteilte Maschine,
    Auftrag). `docs_sync --check`: grün. Bild neu: `app/build/agent-previews/rgb-framerate-card.png`.
  - Offen: Prüfer-Review dieser Nachprüfung, Gerätetest (ob das Springen bei 30 Hz am Telefon
    deutlich ist, auch bei 90/120 Hz; Lesbarkeit hell/dunkel; dynamische Farben ab Android 12),
    die grauen Karten.
- Graue Karten (Owner, 2026-11-14: „Ja“, helle Schrift): `choiceText` wählt helle Schrift
  (`Text` #F2F2F5), wo die dunkle auf dem Verlauf keine 4,5:1 hält; `choiceDim` dimmt die grauen
  Karten dann wie die anderen auf 0,7. FLACHER LOOK endet jetzt wie die übrigen grauen Karten in
  #6B6B76 statt #9C9CA6 (helle Schrift hätte dort 2,4:1). Gemessen (Test
  `greyCardsHaveLightTextWithEnoughContrast`): gewählt 4,71:1, nicht gewählt 6,92:1; dunkle Schrift
  bleibt unter 4,5:1 (darum die Wahl). Render-Test `renderKitAndCheckTheChosenCard` prüft die helle
  Schrift und den gedimmten Verlauf der Karte NICHTS. Gelaufen (2026-11-14, `--max-workers=1
  -Xmx1536m`): `:app:testDebugUnitTest` mit `helium314.keyboard.agent.Settings*` und
  `RgbFrameRateCardTest`: 114 Tests, 0 Fehler. Nicht gelaufen: volle Suite, Build, Gerätetest
  (Lesbarkeit auf dem Telefon).

## Etappe 40 (Smart Paste)

- Auftrag (Lead, ROADMAP 40, Wunsch des Owners vom 2026-11-13): für den aktuellen Clip (Pille in der
  Leiste) und je Karte des Verlaufs Typen lokal erkennen und Chips anbieten: Adresse → Karte /
  speichern, Telefon → wählen / Kontakt, IBAN → formatiert mit Prüfziffer, Sendungsnummer → Seite
  des Dienstes (feste Tabelle), Datum/Uhrzeit → Kalender, E-Mail → Mail, Link → ohne Tracking,
  Einmalcode nur aus der Zwischenablage. Nie für Geheimnisse, nie in Passwort-, Inkognito-,
  No-Learning-Feldern oder gesperrt. Gebaut in einer Arbeitskopie, kein Prüfer-Review, kein
  Gerätetest.
- Vorher geprüft: `@ort` (`PlaceCommand`, `SavedPlaces`, `Places.geoUri`) und `@termin`
  (`EventCommand.intent`, `EventParser`) gibt es, beide werden benutzt, kein neuer Befehl.
  `ClipGuard` bleibt unverändert (seine Arten bestimmen Tresor und Beschriftung aus 44/45);
  Sendungsnummern und Daten sucht Smart Paste nur in Clips, die er als `TEXT` sortiert.
  `<queries>`: nicht nötig (`startActivity` ohne Sichtbarkeitsabfrage, Manifest hat `action *`).
  Keine neue Berechtigung: Wählen, Kontakt, Kalender und Mail öffnen nur die Apps.
- Gebaut: Kern `C/clip/SmartPaste.kt`, `TrackingNumbers.kt`, `LinkCleaner.kt`, `ClipDates.kt`; App
  `A/SmartPasteChips.kt`, `agent_smart_paste_strings.xml` (`values/` mit
  `tools:ignore="MissingTranslation"`, `values-de/`), Schalter `AgentPreferences.SMART_PASTE` in
  `AgentAreaBarScreen.kt`. Geänderte, schon geänderte Upstream-Dateien:
  `ClipboardHistoryManager.kt` (Pille plus Chips, `shownView`), `ClipboardAdapter.kt`
  (`bindHistoryRow`), `ClipboardHistoryView.kt` (`History` je Besuch, `onSmartInsert`). Keine
  bisher unveränderte Upstream-Datei, keine Engine-Datei (`InputLogic`, `RichInputConnection`,
  `PointerTracker`, `LatinIME`, `Suggest` unverändert), kein Layout, `map.sources` unverändert.
- `./gradlew :agent-core:test`: grün, 479 Tests, 0 Fehler, darin neu `clip.SmartPasteTest`
  21 (Adresse → Karte und Ort, Zeilen verbunden; Telefon → Wählen und Kontakt; IBAN nur mit
  richtiger Prüfziffer in Blöcken, auch „IBAN:“ und klein geschrieben, schon in Blöcken nichts,
  falsche Prüfziffer nur der Hinweis; E-Mail mit und ohne `mailto:`; Link mit/ohne Tracking;
  Code aus Nachricht, Code allein nichts; Geheimnisse, Passwortsatz, markierte, leere und zu lange
  Clips nichts; Text mit DHL-Nummer, Datum und Link ergibt alle drei in dieser Reihenfolge;
  `toString` ohne Clip; UPS (öffentliche Beispielnummer, auch in Gruppen), Deutsche Post S10 (auch
  „RR 1234 5678 5DE“, in Klammern), DHL `00340434…` (GS1) und `JJD…`, Hermes `H…`; falsche
  Prüfziffern und S10 eines anderen Landes nichts; reine Ziffern ohne Namen des Dienstes nichts
  (Bestell-, Kunden-, 11-stellige Nummern), mit Namen DPD, Hermes, DHL, GLS (auch Track-ID), der
  zuerst genannte Dienst entscheidet; Postleitzahlen, Packstation, Hotline, Telefonnummer, Beträge,
  IBAN keine Sendung; Seiten nur aus der Tabelle, nur Großbuchstaben und Ziffern; Daten de/en/es
  („am 15.03.2027 um 14:30“, „morgen um 18 Uhr.“, „15. Dezember“, „bis 03.12.“, „am 3.12.“, ISO,
  „20.01.2027.“, „tomorrow at 6pm“, „December 24th“, „mañana a las 9 de la noche“, „el 3 de marzo
  de 2027“, „um 18:30“, „Sonntag/Samstag halb acht“); keine Daten: „Version 2.1“, „Update 1.2.3“,
  „Android 14.1.2“, „Kapitel 3.2.“, „Preis 3.10 €“, „Preis: 12.50“, „Version 2.1 um 18 Uhr“,
  „v2.1.0“, „Seite 4.11“, „bis morgen“, „Samstag“, „Guten Morgen!“, „Abfahrt 18:30“, „Fahrt 4h“,
  „see you tomorrow“, „hasta mañana“, „Ergebnis 3:21“; vergangene Daten, „Rechnung vom 03.11.“
  ohne Jahr, „gestern“, zu viele Zeilen, zu lang; Link-Reinigung behält `id`, `color`, `v`, `t`,
  `page`, `q`, Kodierung, leere Werte, Reihenfolge und Fragment, entfernt `utm_*` (jede
  Schreibweise), `fbclid`, `gclid`, `igshid`, `mc_eid`, `mc_cid`, `_hsenc`, `srsltid`, `si` nur bei
  YouTube/Spotify, lässt `utmost`, `gclidx`, `siren` stehen, nichts bei `javascript:`; Links im
  Text samt Satzzeichen und Klammern; Ortsname aus der Straße, Zähler bei gleichem Namen, Grenze
  40 Zeichen). Prüfziffern der Beispiele getrennt mit einem kleinen Python-Skript berechnet; die
  UPS-Beispielnummer `1Z999AA10123456784` ist UPS' öffentliches Beispiel.
- `./gradlew :app:testDebugUnitTest` gezielt (`--max-workers=1`, 2026-11-14): neu
  `SmartPasteChipsTest` 11 (Chips je Art mit echten Texten, Hinweis `MUTED`; nichts für Text
  ohne Typ, Code allein, Link ohne Tracking, „Version 2.1“; echte Pille: Reihe aus Pille und
  Chips, Pille zuerst mit dem Clip, Zeile ohne Befehlskennung, Karte startet `geo:` ohne
  Einfügen, Schalter aus → Pille allein; Absichten: `geo:0,0?q=…`, `ACTION_DIAL` `tel:`,
  `Insert.ACTION` mit `RawContacts.CONTENT_TYPE` und Nummer, `ACTION_SENDTO` `mailto:`,
  UPS-Seite mit `CATEGORY_BROWSABLE`, `ACTION_INSERT` Kalender mit Beginn 15.11. 18:00 Berlin und
  Titel, `FLAG_ACTIVITY_NEW_TASK`, nichts eingefügt, Manifest ohne `CALL_PHONE`, `WRITE_CONTACTS`,
  `READ/WRITE_CALENDAR` (mit `READ_CONTACTS` als Gegenprobe, dass die Liste echt ist), fehlende
  App nur Toast; Einfügen: vor dem Tipp nichts, zwei Tipps ein Einfügen und ein Ausblenden,
  bereinigter Link, nur die Code-Ziffern, Hinweis fügt nichts ein, verschobene Schreibmarke und
  gesperrt nach dem Zeigen nichts; Geheimnis, markiert, im Passwortfeld kopiert, Passwortfeld,
  Inkognito, No-Learning, Zahlenfeld, kein Feld, gesperrt, Schalter aus: keine Chips; echte Pille:
  Geheimnis und markierter Clip ohne Pille, Passwortfeld ohne Chips; „Als Ort“: Name „Musterstraße
  12“, dieselbe Adresse nur einmal, gesperrter Speicher nichts; Karten: Kurztexte, Beschreibung für
  TalkBack, Tipp fügt privat ein (`onPrivateTextInput`, nicht `onTextInput`), zweiter Tipp nichts,
  Adresse zwei Chips, normaler Text keine Reihe; Karten in Passwortfeld, Inkognito, gesperrt
  ohne Chips, Tipp nach dem Sperren nichts, im Passwortfeld kopierter Text ohne Chips; offene
  Verlaufsansicht setzt `smartPaste`, Karte mit „Anrufen“/„Kontakt“, Tipp wählt, Schließen nimmt
  es weg), `SettingsBarAreaTest` 11 (neuer Schalter `SMART_PASTE` in
  `switchesWriteTheirPreferences`: an, Tipp schreibt aus, keine Assertion geändert). Gegenprobe:
  ohne `used`, ohne Sperrprüfung und mit immer erlaubtem Verlauf schlugen 3 der 11 Tests fehl
  (`insertOnlyOnATapAndOnce`, `nothingForSecretsOrInProtectedFields`,
  `historyCardsHaveNoChipsInProtectedFieldsOrForSecrets`). Unverändert grün: `ClipVaultTest` 21,
  `FlatClipboardTest` 8, `FieldSuggestionChipsTest` 21, `ClipCommandTest` 12,
  `DatePlaceCommandsTest` 17, `FormatGuardChipsTest` 12.
- Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, `InputLogicTest` und Build (geteilte
  Maschine, Anweisung des Leads), Lint. Das Einfügen über die echte Tastatur
  (`LatinIME.onPrivateTextInput`) ist derselbe Weg wie bei Feld-Vorschlägen
  (`InputLogicTest.fieldSuggestionChipInsertsOnlyOnATapAndOnce`), für Smart Paste aber nicht mit
  echtem Host geprüft (P204). `docs_sync --check`: grün.
- Offen: Prüfer-Review, Gerätetest (die sechs Tracking-Seiten wirklich öffnen; Karten-, Telefon-,
  Kontakte-, Mail- und Kalender-App; Leiste mit langer Pille und drei Chips, Karten mit zwei
  Chips im flachen Look; TalkBack; Start aus der Tastatur heraus auf Android 14/15).

## Nachprüfung 40 (Prüfer-Befunde zu 4bd6893, 2026-11-14)

- Grundlage: die Befunde B1–B9 des Prüfers und seine Eingaben (Probe-Skript über die Kern-Klassen).
  Alle Eingaben der Befunde laufen jetzt als Tests; das Skript gegen den Stand vor der Korrektur
  zeigte die beanstandeten Ergebnisse, gegen den neuen Stand die erwarteten (Ausgaben nur in der
  Arbeitskopie, nicht versioniert).
- B1 (mittel): bloße Ziffernfolgen (DHL-Paketnummer 340434161094, SAP 4500012345, 3012345678,
  9876543210, 15123456789, „30 12345678“) wurden zu „Anrufen“/„Kontakt“. Jetzt nur, wenn der Text
  mit „+“, „00“ oder „0“ beginnt (auch nach „(“), und `tel:` wie `Insert.PHONE` bekommen die
  E.164-Form (`PhoneFormat.e164`, neu). Sonst sucht Smart Paste wie in Text (Sendung, Datum, Link).
  `ClipGuard` unverändert (Beschriftung „Telefon“ im Verlauf und Feld-Vorschläge 45 bleiben, P205).
  Tests `aPhoneNumberDialsOrMakesAContact` (Erwartung auf E.164 umgestellt, Grund: Befund),
  `bareDigitRunsAreNoNumbersToCall`; `SmartPasteChipsTest.intentsAreStandardAndNeedNoPermission`
  (`tel:`/`Insert.PHONE` = „+4915123456789“, „(030) 12345678“ → „+493012345678“, die sechs
  Ziffernfolgen ohne Anruf-Chip).
- B2 (mittel): jedes Einfügen von Smart Paste ging als privater Text ein und nahm eine der drei
  Marken des Felds (`PrivateRanges.MAX`), drei bereinigte Links verdrängten so die Marke eines
  Tresor-Geheimnisses. Jetzt `SmartAction.insertsPrivately` nur für Code und IBAN (IBAN: dieselbe
  Entscheidung wie für denselben Clip als Feld-Vorschlag 45, personenbezogen, in Blöcken sonst
  bearbeitbar); ein bereinigter Link geht in der Leiste über `onTextInput` wie die Pille, im Verlauf
  über `onTextInput` wie ein Tipp auf die Karte (`StripHost.insert(text, privateText)`,
  `History`-Rückruf mit zweitem Argument, `ClipboardHistoryView.onSmartInsert(text, privateText)`).
  P206 neu. Tests `aVaultSecretKeepsItsPrivateMarkAfterThreeSmartPasteInserts` (Geheimnis, drei
  Smart-Paste-Links im selben Feld, echtes `PrivateRanges` gefüttert wie `InputLogic`: die Marke
  bleibt; Gegenprobe im Test: drei Codes verdrängen sie, bekannte Grenze),
  `theOpenHistoryViewInsertsALinkLikeACardAndACodePrivately` (echte Verlaufsansicht),
  `insertOnlyOnATapAndOnce` (privat = IBAN ja, Link nein, Code ja),
  `onlyCodesAndIbansGoInAsPrivateText` (Kern). Der echte Weg über `InputLogic` ist für Smart Paste
  weiter nicht geprüft (P204).
- B3 (niedrig): „PHP 8.3.28 ist erschienen“, „Version 1.2.30“, „Version 2.10.27“, „App 2.3.27
  released“, „Firmware 3.1.99“, „Öffnungszeiten: Montag bis Freitag 9 bis 18 Uhr“ und „Hotline ab
  8 Uhr erreichbar“ ergaben ein Datum. Jetzt: `D.M.YY` mit einstelligem Tag oder Monat nur nach
  `DATE_LEADS` („am“, „vom“, „bis zum“, „on“, „el“ …), keine Zahl mit Punkten direkt nach
  `VERSION_WORDS` (Version, Update, Release, v, Firmware, Build, Patch …), Öffnungszeiten und
  Erreichbarkeit (`HOURS`, `WEEKDAY_RANGE`, ohne Groß-/Kleinschreibung auch für Umlaute) geben
  nichts. Tests `versionNumbersAndAmountsAreNoDates` (erweitert, positiv „am 8.3.28 um 10 Uhr“,
  „Termin 08.03.28“, „Update am 3.12.“), `openingHoursAndAvailabilityAreNoEvents` (de/en/es).
  Bekannt offen (P205): „Tabelle 10.11.30“, „Preis 12.12.“.
- B4 (niedrig): Karten übergaben `marked = false`; ein vor Etappe 44 angehefteter, beim Kopieren
  vertraulicher Eintrag (Protokoll von 24f) bekam Chips. Jetzt holt `History` einmal je Besuch
  `SensitiveClips.matcher` und übergibt `wasSensitive(text)` wie `ClipCommand.History`. Test
  `anOldPinnedEntryCopiedSensitiveGetsNoCardChips` (angehefteter Eintrag mit altem Hash: keine
  Chips; ohne Hash: „Anrufen“, „Kontakt“).
- B5 (niedrig): „GLS Bank BIC GENODEM1“, „GLS Ref AB12CD34“, „ab12cd34 GLS“, „DHL Kundennummer
  123456789012“, „Bestellung 123456789012 wird mit DHL versendet“ ergaben Sendungen. Jetzt keine
  BIC-Form als GLS-Kürzel, das 8-Zeichen-Kürzel nur mit „Track-ID“/„TrackID“ bis 20 Zeichen davor,
  kein Kandidat direkt hinter Kunden-/Bestell-/Auftrags-/Rechnungs-/Vertrags-/Steuernummer,
  „Bestellung“, „Rechnung“, customer/order/invoice number, pedido, factura. Test
  `customerOrderAndInvoiceNumbersAndBicsAreNoParcelNumbers` (auch UPS hinter „Order number“, eine
  weiter vorn stehende Kundennummer stört nicht). `FEATURES.md` sagte „Kunden- und Bestellnummern
  nie“; das stimmt so nicht (ohne Bezeichnung neben dem Dienstnamen gilt eine Nummer weiter als
  Sendung) und ist korrigiert.
- B6 (niedrig): „https://example.com/a?utm_source=x;id=2“ verlor `id=2`. Jetzt bleibt ein Teil mit
  `;` ganz, leere Teile bleiben („id=1&&&b=2“ statt „id=1&b=2“), ganz leer fällt das „?“ weg. Test
  `aPartWithASemicolonStaysWholeEmptyPartsStay`.
- B7 (niedrig): die Kartensuche nahm den ganzen Clip („Lieferadresse: …, Tel. 0151 …“) und Fließtext
  wurde als Ort gespeichert. Jetzt `AddressQuery` (in `SmartPaste.kt`): nur Straßen- und
  PLZ-Ort-Teile, Bezeichnungen, Telefon-, Mail-, Namens- und Länderzeilen fallen weg; Fließtext
  bekommt nur „In Karten öffnen“ mit herausgesuchter Straße und PLZ. Tests
  `anAddressSearchHoldsOnlyStreetAndPostcodeRunningTextGetsNoPlace` (die drei Beispiele des
  Prüfers und weitere), `anAddressOpensTheMapOrBecomesAPlace` (Erwartung für „Max Mustermann\n
  Hauptstr. 5a\n80331 München“ auf „Hauptstr. 5a, 80331 München“ umgestellt, Grund: Befund).
- B8 (niedrig): `used` stand vor `perform`; ein abgelehntes Einfügen ließ einen toten Chip. Jetzt
  setzt jeder Tipp ohne Wirkung (abgelehnt, gesperrt, keine App, voll) `used` zurück, in der Leiste
  und auf Karten; ein abgelehntes Einfügen zeigt den Toast `agent_smart_insert_refused` (neu, de/en).
  Test `aTapThatDidNothingLeavesTheChipUsable`.
- B9 (Doku): FEATURES, ANLEITUNG und `release-notes/next.md` sagen jetzt „die Tastatur sendet
  nichts; „Sendung verfolgen“ öffnet die Seite des Dienstes im Browser“ statt „ohne Netz“, nennen
  die Grenzen bei Kunden- und Bestellnummern und die ausgeschlossenen Versionsformen genau; dazu
  ARCHITECTURE (Kern, Upstream-Abschnitt, Befehle → Smart Paste, P204, P205, P206) und ROADMAP 40.
- Keine Assertion entfernt oder abgeschwächt. Zwei Erwartungen geändert, weil der Befund das
  Verhalten ändert (Telefon in E.164, Adresssuche ohne Namen); `chipsPerKind`,
  `insertOnlyOnATapAndOnce` und `historyCardsGetShortChipsThatInsertPrivately` laufen unverändert
  mit (nur ergänzt). Geänderte, schon geänderte Upstream-Datei: `ClipboardHistoryView.kt`
  (`onSmartInsert` mit `privateText`). `InputLogic`, `RichInputConnection`, `PointerTracker`,
  `LatinIME` unverändert; `map.sources` unverändert.
- Gelaufen (2026-11-14, `--max-workers=1`): `./gradlew :agent-core:test` grün (503 Tests, davon
  `clip.SmartPasteTest` 27, vorher 21); `:app:testDebugUnitTest` mit `SmartPasteChipsTest` (15,
  vorher 11), `ClipVaultTest` (21), `FieldSuggestionChipsTest` (21) grün. Gegenprobe: mit
  `insertsPrivately` für alle Einfügungen, `marked = false` auf Karten und ohne Zurücksetzen von
  `used` schlugen 5 der 15 `SmartPasteChipsTest` fehl (die vier neuen und `insertOnlyOnATapAndOnce`).
  Nicht gelaufen: volle Suite, `InputLogicTest`, Agent-Tests über `tools/dev.py`, Lint, Build
  (geteilte Maschine, Anweisung des Leads), Gerätetest. Offen: erneute Prüfung durch einen Prüfer.

## Etappe 53 (Zeichen-Kunst-Fenster)

- Auftrag: `docs/ROADMAP.md` → 53 (Owner, 2026-11-14), schließt 39 (Text-Stile) ein. Annahmen des
  Leads (vom Owner änderbar): Standardstil Braille; Profile WhatsApp, Telegram, Discord, Signal,
  Andere; Codeblock bei WhatsApp und Discord an, bei Telegram wählbar; Fenster-Tasten statt der
  Tastatur-Tasten für den Text; Bilder aus den neuesten 12 im Fenster statt System-Picker; nach dem
  Einfügen bleibt das Fenster offen, „Einfügen“ ist 8 s „Rückgängig“; „Ersetzen“ nur ohne Text
  hinter der Schreibmarke.
- Entscheidung Eingabe im Fenster: eigene Tasten (`CharArtKeys`) statt einer internen
  `InputConnection`. Die Tastatur-Tasten liegen unter dem Fenster; sie in ein eigenes Feld
  umzuleiten hätte `InputLogic`/`LatinIME` berührt (Komposition, Autokorrektur, Umschalt-Zustand,
  Gesten). So erreicht nichts davon die App, nichts wird korrigiert oder gelernt.
- Neue Tests: `CT/charart/CharArtTest.kt` (13: Braille-Kreis golden, jeder Stil golden inklusive
  Emoji-Farben und eigener Zeichen, Zellen bitgenau, Breiten 8–60 samt Grenzen, Emoji-Spalten,
  40-Zeilen-Grenze und Umbruch der Groß-Schrift, Groß-Schrift golden in Braille, Halbblöcken und
  FIGlet-artigem ASCII samt automatischer Größe und Umriss, Schriften Mini/Standard/Fett mit ß,
  Akzenten und unbekannten Zeichen, alle zehn Unicode-Familien golden samt fett, kursiv,
  Ausnahmen der Alphabete, durchgestrichen und unterstrichen kombiniert, Näherungs- und
  Emoji-Buchstaben-Meldung, Umbruch, U+2800 an/aus samt eigener Leerzeichen und Braille-Zellen,
  Rahmen Linie/Doppelt/Rund/Emoji mit Innenabstand, Anordnung unter-/nebeneinander, Text oben,
  links, Spiegeln von Bild und Text, Ziel-Apps mit Codeblock und Warnungen, `forPackage`,
  Spaltenschätzung mit Graphemen), `CT/charart/SketchTest.kt` (5: Stift, Linie, Ellipse,
  Rückgängig, Füllen innen und außen, Radierer über dem Foto, Dithering und Schwelle, Fotovorlage
  samt Umkehren nur im Foto), `AT/CharArtWindowTest.kt` (11: echter Langdruck auf die Emoji-Taste
  und Loslassen auf dem Stift öffnet das Fenster; Popup-Code und Feldtext, Feld unverändert,
  Schließen vergisst den Text, Feldwechsel schließt; kein Stift und kein Fenster in Passwortfeldern,
  ohne Lernen, mit Inkognito, bei gesperrtem Gerät, gesperrt während offen fügt nichts ein und
  kopiert nichts; Malen aktualisiert die Vorschau, Stil, App, Codeblock, Breite je App gemerkt,
  Zurück und Leeren; Einfügen nur per Tipp, genau einmal, der zweite Tipp ist Rückgängig, das
  Angebot endet nach 8 s; Ersetzen und Rückgängig, kein Ersetzen mit Text hinter der Schreibmarke;
  Fenster-Tasten schreiben nur ins Fenster, „Ohne Text“; Baustein gespeichert als `literal`; App
  des Felds wählt das Profil; Fotovorlage umwandeln/nur Vorlage/entfernen; Vorschaubild).
  Geänderter Upstream-Test: `KeyboardParserTest.emojiKey` erwartet jetzt genau das Popup „✎“.
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `./gradlew :agent-core:test` grün (476
  Tests); `:app:testDebugUnitTest --tests 'helium314.keyboard.agent.CharArtWindowTest'` grün (11);
  dazu `ParserTest`, `LayoutTest`, `InputTest`, `KeySpecParserTest`, `CalculatorViewTest`,
  `AgentPanelViewTest`, `AndroidEditorAdapterTest`, `EmojiMixPaletteTest`, `FlatStyleRenderTest`,
  `DictationUiTest`, `KeyboardCommandsTest`, `CommandReplaceTest`, `InsertAtCursorTest`,
  `SnipCommandTest`, `AgentWheelViewTest` grün und `InputLogicTest` grün bis auf das geerbte
  `insertLetterIntoWordHangulFails`. `docs_sync --check` grün. Vorschaubild:
  `app/build/agent-previews/charart-window.png` (1080 × 820 px bei Dichte 3, Zeichnung und
  Vorschau nebeneinander). Nicht gelaufen: volle Suite, Agent-Tests über `tools/dev.py`, Lint,
  Build, Gerätetest (Langdruck mit echtem Finger, Fensterhöhe, Malen, Bilder mit echter
  Berechtigung, Aussehen der Kunst in WhatsApp, Telegram, Discord und Signal).
- Engine-nahe Änderungen (Prüfer Pflicht): `TextKeyData.kt` (Popup der Emoji-Taste, bis dahin
  unverändert), `KeyCode.kt` (`AGENT_CHAR_ART`), `KeyboardActionListenerImpl.kt` (eine Zeile in
  `onCodeInput`), `InputView.java` (Overlay gezählt), `main_keyboard_frame.xml`. Der Controller ruft
  vorhandene `InputLogic`-Methoden: `commitTyped` beim Öffnen (wie `launchSettings`),
  `insertGeneratedText` über `editor.insert`, `replaceCommandText` für Ersetzen und Rückgängig.
  `InputLogic`, `RichInputConnection`, `PointerTracker` unverändert.
- Nachprüfung 53 (Prüfer-Befunde zu `959c188`, behoben 2026-11-14):
  - M1 Unbekannte App bekam WhatsApp mit Codeblock: ohne Profil gilt „Andere“ (die gemerkte App
    `agent_char_art_app` entfällt); ein Codeblock nur um Bild, Groß-Schrift, Rahmen oder
    Nebeneinander, nie um Text-Stile allein (`ArtResult.codeBlock`); die Vorschau zeigt den
    eingefügten Text samt Backticks. Geänderte Erwartungen, keine Abschwächung:
    `replaceTakesThePlaceOfTheFieldTextAndUndoBringsItBack` erwartet genau „𝐇𝐚𝐥𝐥𝐨“ (vorher „𝐇𝐚𝐥𝐥𝐨“
    nach Entfernen umgebender Backticks), `drawingUpdatesThePreview` vergleicht die Vorschau mit
    `result.text` statt mit den Zeilen, `targetAppsAndWarnings` prüft `CODE_BLOCK_FONT` mit Bild
    plus Schrift-Stil (Schrift-Stil allein hat keinen Codeblock mehr, dafür prüft
    `codeBlockOnlyWhereWidthsMatter` genau das).
  - M2 Fenster-Tasten nur halb so breit, quer winzig: beim Tippen verschwinden Optionen, Vorschau
    und untere Reihe, die Tasten nehmen die ganze Breite; ist eine Reihe unter 36 dp, gibt auch die
    Kopfzeile Platz; die ganze Zelle ist Tippfläche (`InsetDrawable` statt Außenabstand). Gemessen
    im Render-Test: hochkant 360 × 246 dp Buchstaben ≥ 32 dp breit (11 deutsche Buchstaben in
    352 dp; 35 dp bei der englischen Testtastatur), Reihen 44 dp; quer 640 × 200 dp 63 dp breit,
    41 dp hoch. 44 dp Breite ist hochkant mit elf Tasten je Reihe nicht möglich.
  - M3 Malen rechnete je Zug alles neu: behaltenes Raster der fertigen Schritte, laufender Schritt
    über `Sketch.preview`, ein Strich zeichnet nur neue Punkte; Flutfüllung auf Int-Indizes ohne
    `Pair`; Füllen erst beim Loslassen; höchstens 2000 Punkte je Strich, keine Punkte näher als
    einen halben Pixel. JVM-Zeittest: 2000 Züge über 399 Schritte plus 50 Füllungen 0,11 s
    (Grenze 5 s).
  - M4 EXIF-Drehung: Spalte `orientation` von MediaStore, Drehung mit `Matrix`; Test mit einem quer
    gespeicherten PNG und 90° über einen eigenen `media`-Provider (Robolectric hat einen eigenen).
  - N1 Hinweis „✎“ auf jeder Emoji-Taste: Entscheidung des Leads, bleibt (zeigt den Langdruck);
    in ANLEITUNG und FEATURES beschrieben; Test, dass ein kurzer Tipp weiter die Emojis öffnet und
    der Hinweis „✎“ ist (N14).
  - N2 Ersetzen: beim Öffnen `expectedSelectionStart` = gelesene Länge, beim Tipp Schreibmarke =
    Länge und nichts dahinter. N3 `onAgentTextSubmitted` nach Ersetzen und Rückgängig (kein eigener
    Test: die Wirkung, Umschalt-Zustand und Gestenrest, ist in Robolectric nicht beobachtbar).
    N4 Umbruch nimmt das Leerzeichen samt Strich mit. N5 Kopfüber und Stile auf Graphemen (VS16,
    Hautfarben, ZWJ, Flaggen, Tastenkappen bleiben). N6 Rahmen nie breiter als die Breite (Test
    aller Breiten 8–33, aller Rahmen, Innenabstände 0–2, Emojis ✨/❤️/#). N7 Groß-Schrift höchstens
    80 Zeilen mit Warnung, Kunst über 8192 Zeichen mit eigenem Hinweis statt „Das Feld hat sich
    geändert“. N8 Markierung über `editor.capture` (gedeckelt) und „Markierung ersetzen“ über
    `editor.apply`. N9 `hide` ohne offenes Fenster tut nichts. N10 Baustein prüft
    `editor.protection()`. N11 ANLEITUNG: Zurück, Drehen und Design-Wechsel schließen das Fenster.
    N12 Bilderleiste einmal je Öffnen, eigener Leer-Text. N13 Umschalt + ß = ẞ (Groß-Schrift
    zeichnet ẞ als SS), Breite erst beim Loslassen gespeichert, TalkBack-Beschreibungen für
    `AGENT_CHAR_ART`, `AGENT_ACTIONS`, `AGENT_DICTATE`, `AGENT_EMOJI_MIXER` in
    `KeyCodeDescriptionMapper.kt` (bis dahin unveränderte Upstream-Datei).
  - Neue Tests: `CharArtTest` +5 (`codeBlockOnlyWhereWidthsMatter`,
    `wrappingKeepsNoMarkAtALineStart`, `upsideDownKeepsEmojisWhole`,
    `framesStayInsideOddAndSmallWidths`, `bigLettersStopAtEightyLines`, dazu ẞ in `figletFonts`),
    `SketchTest` +2 (`keptRasterAndPreviewMatchDrawingEverythingAgain`,
    `aLongStrokeOverAFullDrawingStaysFast`), `CharArtWindowTest` +11 (`unknownAppsGetOtherAndTextStylesNoCodeBlock`,
    `typingModePortrait`, `typingModeLandscape`, `fillOnlyWhenTheFingerLifts`,
    `aSidewaysPhotoIsTurnedUpright`, `aShortTapOnTheEmojiKeyStillOpensTheEmojis`,
    `replaceOnlyWhileTheFieldIsAsRead`, `replacesTheSelection`, `tooLargeArtSaysSo`,
    `pictureStripIsReadOncePerOpening`, `capitalSharpSWidthOnLiftAndTalkBack`; dazu N10 in
    `neverInPasswordIncognitoOrLockedFields`). Vorschaubilder
    `app/build/agent-previews/charart-typing-portrait.png` und `charart-typing-landscape.png`.
  - Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `./gradlew :agent-core:test` grün (510
    Tests); `:app:testDebugUnitTest` mit `CharArtWindowTest` grün (22) und `ParserTest`
    (`KeyboardParserTest.kt`) grün (46). `docs_sync --check` grün. Nicht gelaufen: volle Suite,
    `tools/dev.py agent-tests`, Lint, Build (Speicher, parallele Agenten), Gerätetest (Tastenhöhe und
    Tippgefühl im Querformat, Zeichnen mit echtem Finger auf schwachem Gerät, gedrehte Fotos aus
    der Kamera, TalkBack, wie WhatsApp den Text ohne Codeblock zeigt), erneuter Prüfer-Lauf.
## Etappe 51 (Autokorrektur folgt der Sprache)

- Auftrag: `docs/ROADMAP.md` → 51 (Owner zu Build 21, 2026-11-14): (a) „Die Autokorrektur muss sich
  beim Umstellen der Sprache auch umstellen“ („Sprache pro App“ aus, Umschalten mit `@deutsch`,
  `@sp`); (b) „dass anderssprachige Wörter, wenn vorher bereits geschrieben, erkannt werden und die
  Tastatur sich dies merkt“.
- Nachgestellt mit der echten Engine in Robolectric: neuer Wörterbuch-Ersatz
  `latin/WordListDictionaries.kt` (`ShadowWordListDictionaries` ersetzt nur das Öffnen der
  Hauptwörterbücher durch Wortlisten; `DictionaryFacilitatorImpl`, Gruppen, Konfidenz, `Suggest`,
  `InputLogic`, Sprachbefehl-Chips laufen echt). Befund:
  - Einsprachige Subtypen (de, es): Sprachbefehl, Einstellungen (`mLocale`), Facilitator und
    Autokorrektur stellten schon vorher richtig um (`stage 51 the autocorrection follows the
    language commands, de and es`, vor und nach der Änderung grün).
  - Ursache 1 (Upstream, `getUsedLocales`): Die Sprachen kamen in einem `HashSet`, die erste Gruppe
    war die des Hashs: Spanisch mit Deutsch und Englisch mit Deutsch begannen mit Deutsch (Hauptsprache
    `de`, bevorzugt `de`). Test vorher rot: `expected:<[es, de]> but was:<[de, es]>`.
  - Ursache 2 (Upstream, `usesSameSettings`): Deutsch-mit-Spanisch → `@sp` → Spanisch-mit-Deutsch
    baute nichts neu auf (dieselben Sprachen), Deutsch blieb Hauptsprache mit seiner Konfidenz
    (Gewicht 1,0 gegen 0,7). Test vorher rot: nach `@sp` wurde „mui“ zu „Mut“ statt „muy“.
  - Ursache 3 (Fork, 20b/49): gelernte Paare waren sprachblind und setzten ihr Wort auch ein, wenn
    kein Wörterbuch es anbot. Test vorher rot: ein auf Deutsch gelerntes „dnake“ → „danke“ wurde
    nach `@sp` angewendet (`expected:<d[na]ke > but was:<d[an]ke >`).
  - Ohne (b) vorher rot: „hola“ nach einmal rückgängig gemachter Korrektur wurde im nächsten Feld
    wieder zu „hold“ (`expected:<hol[a] > but was:<hol[d] >`); „gracias“ zweimal geschrieben wurde
    nicht angeboten.
  Der Rot-Lauf (2026-11-14) lief mit den alten Fassungen von `DictionaryFacilitatorImpl.kt`,
  `Suggest.kt`, `Memory.kt`, `CorrectionMemory.kt`, `AgentEditorController.kt` und den neuen Tests:
  6 von 7 rot, nur der Grundfall grün.
- Entscheidungen je Speicher (Lead, P192): je Sprache `TypoMemory` (20b) und `FieldCorrectionMemory`
  (49), weil sie Text einsetzen; alte Einträge ohne Sprache gelten nur, wo ein Wörterbuch der
  Sprache das gemeinte Wort kennt. Sprachneutral: `RejectedCorrections` (verhindert nur, das Paar ist
  sprachspezifisch), eigene Wörter, Wortfolgen, Kürzel des Gedächtnisses (Namen und Slang des Owners,
  wirken nur als Schutz oder auf Tipp), `TypedWordFirst` (nur im Speicher je Feld). HeliBoards
  Lernverlauf und Sperrliste sind je Sprache; seit Ursache 1 lernt der Verlauf bei gleicher Konfidenz
  in der Hauptsprache (nicht getestet: `ShadowFacilitator2` schattet `addToUserHistory`, kein Test
  prüft, in welche Gruppe gelernt wird; Nachprüfung 51).
- (b) Annahmen des Leads: hängt an „Personalisierte Vorschläge“ (HeliBoards Lernschalter), nicht am
  Gedächtnis-Schalter. Schwelle: sofort bei ausdrücklichem Behalten (Rücknahme der Korrektur), sonst
  beim zweiten Commit an anderer Stelle und nur in Feldern mit Autokorrektur. Begründung
  (Präzision): Die gefährlichen Fälle sind Vertipper, die zufällig ein Wort einer anderen aktiven
  Sprache sind und die die aktuelle Sprache nicht kennt („fur“ statt „für“, „ser“ statt „der“,
  „tine“ statt „tiene“). Die Autokorrektur fängt sie normalerweise ab; unkorrigiert stehen bleiben
  sie nur, wenn der Owner darauf besteht (Rücknahme: klarer Wunsch, einmal genügt) oder die Engine
  selbst unsicher war. Für den zweiten Fall macht die zweite Stelle aus einem zufälligen Vertipper
  zwei unabhängige gleiche, während ein wirklich benutztes Wort bald wiederkommt; dieselbe Regel wie
  49 und schneller als eigene Wörter (drei Nutzungen). „Andere Sprache“ = jeder aktive Subtyp und
  seine zweiten Sprachen. Regel „fur“ (49) und Groß-/Kleinregel (48 M1) bleiben: Ein Wort, das die
  Sprache in irgendeiner Schreibung kennt, ist kein Fremdwort, Groß-/Kleinrücknahmen zählen nicht,
  und „fur“ schützt erst, wenn der Owner es behalten hat, dann nur in dieser Sprache.
- Neue Tests: `InputLogicTest` „stage 51“ (8: Grundfall de/es; Wechsel Deutsch-mit-Spanisch ↔
  Spanisch-mit-Deutsch mit Konfidenz; Hauptsprache vorne bei es+de und en+de; Paare 20b/49 und alte
  Paare je Sprache; „hola“ einmal behalten, im nächsten Feld stehen gelassen, als Vorschlag, auf
  Englisch weiter korrigiert; „gracias“ zählt erst an der zweiten Stelle, nicht an derselben, ein
  deutsches Wort nie; „hand“/„Hand“ kein Fremdwort; gesperrt: „Personalisierte Vorschläge“ aus,
  Lernpause, Inkognito, `NO_LEARNING_FIELD`, Passwort, gesperrtes Gerät), `SuggestTest` (1: „fur“ →
  „für“ bis „fur“ für Deutsch gemerkt ist, dann nur Vorschlag; gemerktes Wort hinter der Korrektur;
  nur auf Deutsch; nur mit „Personalisierte Vorschläge“), `TypoMemoryTest` (2), `FieldCorrectionMemoryTest`
  (1), `MemoryScreenTest` (1: Abschnitt „Wörter aus anderen Sprachen“, Löschen).
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `:app:testDebugUnitTest` gezielt mit
  `InputLogicTest` (249, einziger Fehler das geerbte `insertLetterIntoWordHangulFails`),
  `SuggestTest` (45), `SpellCheckerTest` (2), `CorrectionMemoryTest` (4), `FieldCorrectionMemoryTest`
  (9), `MemoryScreenTest` (4), `TypoMemoryTest` (11), `SymbolSettingsScreenTest` (13),
  `TouchScenesScreenTest` (3), `LearningDataTest` (5): 345 Tests, 1 Fehler (geerbt).
  `docs_sync --check` grün. Nicht gelaufen: `:agent-core:test` (unverändert), `tools/dev.py
  agent-tests`, volle Suite, Lint, Build (Speicher, parallele Agenten), Gerätetest (echte native
  Wörterbücher und ihre Punkte, Speicher der zusätzlich geöffneten Wörterbücher, Sprachtaste und
  Leertasten-Wisch, Laden des Wörterbuchs direkt nach dem Umschalten).
- Engine-Änderungen (Prüfer Pflicht): `DictionaryFacilitatorImpl.kt` (`usesSameSettings` mit
  Hauptsprache, `getUsedLocales` mit `linkedSetOf`), `Suggest.kt` (`applyLearnedCorrection` mit
  Sprache, `guardAllows`, `addForeignWord`). `InputLogic`, `RichInputConnection`, `PointerTracker`,
  `LatinIME` unverändert; gelernt wird über die vorhandenen Hooks (`Memory.onWordCommitted`,
  `RejectedCorrections.remember`, `AgentEditorController.startEditor`/`finishEditor`).

### Nachprüfung 51 (Prüfer-Befunde zu f262aa4, 2026-11-14)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14):
  - M1 (mittel): Nach einer späteren Änderung im Feld (49) und nach dem Antippen der getippten Form
    (48) fehlte die Frage, ob die Tastatursprache das Wort in anderer Schreibung kennt (nur der Weg
    über die Löschtaste hatte sie über `lastTyped`). Variante a: `ForeignWords.Dictionaries.find`
    prüft auf dem Worker zuerst das Hauptwörterbuch der Tastatursprache (getippt, klein, mit großem
    Anfang) und verwirft bekannte Wörter; fehlt dieses Wörterbuch, wird nichts gemerkt.
  - M2 (mittel): Ein gemerktes Wort, das der Owner durch ein anderes ersetzt, ist für diese Sprache
    vergessen (`ForeignWords.onReplaced` → `forget`, auch ein Kandidat): aus `TypoMemory.confirm`
    (anderer Vorschlag statt des getippten Worts, auch ohne „Meine Tippfehler lernen“) und aus
    `FieldCorrectionWatcher.checkpoint` (eigene Änderung im Feld). Nicht bei reiner
    Groß-/Kleinänderung, fertig geschriebenem Wort, Lernpause, gesperrtem Feld oder Gerät.
  - N1: Mit „Anstößige Wörter sperren“ zählt keine Form, deren Häufigkeit im anderen Wörterbuch 0
    ist (wie HeliBoards `addWordToUserHistory`).
  - N2: Ein erneut benutztes gemerktes Wort bekommt seine Zeit nur im Speicher (`dirty`), geschrieben
    bei `onFieldChanged(context)` (Feldwechsel, Ende der Eingabe, `destroy`), ohne Prüfung auf dem
    Worker. Die zweiten Sprachen des benutzten Subtyps (`mSecondaryLocales`) zählen nicht.
  - N3: Wörterbücher je Locale (`Dictionaries`), offen über einen Wechsel der Tastatursprache;
    geschlossen bei einer nicht mehr aktiven Sprache, in `LatinIME.onTrimMemory` (eine Zeile neben
    `RgbLighting.onTrimMemory`), in `AgentEditorController.destroy` und mit `clear`.
  - N4: Jede Aufgabe auf dem Worker in `runCatching`.
  - N5: `Suggest.addForeignWord` meldet ein Wort als bekannt, solange die Hauptsprache des
    Facilitators nicht die Tastatursprache ist oder kein Hauptwörterbuch geladen ist.
  - N6: `find` probiert auch die Form mit großem Anfang und merkt die Schreibung des Wörterbuchs
    („haus“ in spanischem Text → deutsch „Haus“).
  - N7: Variante „nichts lernen nach einem Wechsel“: `FieldCorrectionWatcher` hängt die Sprache an
    das Feld des Editors (`ForeignWords.fieldSession`, nicht an `start`, das ein Sprachwechsel über
    `InputLogic.onSubtypeChanged` auch ruft) und lernt nach einem Wechsel im selben Feld kein Paar
    mehr. Lücke (P208): startet die App das Feld nach dem Wechsel neu, gilt es als neues Feld.
  - N8: Der Commit, der eine wartende Rücknahme verbraucht, zählt sein eigenes Wort zusätzlich. Fall
    „direkt abgeschickt“ in `docs/ANLEITUNG.md` beschrieben (nach der Löschtaste genügt ein
    Leerzeichen, sonst braucht es ein weiteres Wort).
  - N9: `docs/ANLEITUNG.md` (Hauptsprache: gewinnt den Gleichstand der Konfidenz, Großschreibung,
    gelernte Tippfehler; gleich häufige Wörter können direkt nach dem Umschalten aus der zweiten
    Sprache kommen, darum keine Behauptung „bevorzugt“ und kein Test mit gleicher Häufigkeit),
    Etappe 51 oben („lernt in der Hauptsprache“ als ungetestet markiert), `docs/ROADMAP.md` (Regel
    „fur“: einmal behalten oder zweimal unkorrigiert an verschiedenen Stellen).
  - N10: „Was ich mir gemerkt habe“ zeigt bei jeder Korrektur von 49 die Sprache
    (`agent_memory_pair_in`, alte ohne Sprache wie bisher), Testmarken je Sprache
    (`memoryEntryTag`, z. B. `de_hsus`, auch bei den Wörtern aus anderen Sprachen);
    `TypoMemory.all` liefert `TypoMemory.Entry` mit Sprache.
- Neue Tests: `InputLogicTest` „stage 51 review“ (9: M1 über 49 und 48, M2 über Feld und Leiste,
  N8 über Löschtaste und Feld, N2 zweite Sprache, N2 Schreiben erst beim Feldwechsel, N1, N3, N6,
  N7), `SuggestTest` (1: N5), `TypoMemoryTest` (1: M2 auf Ebene von `confirm`, Pause, Groß/klein,
  fertig geschriebenes Wort; 1 bestehender um die Sprache in `all` ergänzt),
  `FieldCorrectionMemoryTest` (1: Sprache auf der Seite, gleiche Form in zwei Sprachen, alter
  Eintrag; der bestehende Seitentest mit Sprache in Text und Marken). `WordListDictionaries.kt`:
  `WordLists.offensive` (Häufigkeit 0), `WordLists.opened` mit Thread. Keine Assertion geschwächt;
  geänderte bestehende Assertions vergleichen jetzt zusätzlich die Sprache.
- Gegenprobe (2026-11-14): Mit der alten `ForeignWords.kt` (nur um die neuen Aufrufe als leere
  Stummel ergänzt) scheitern 8 der 9 neuen `InputLogicTest`-Fälle und der neue `TypoMemoryTest`
  an der jeweils gemeinten Stelle (M1 am 49er-Weg mit `(de, hand, en)`, N8 am 49er-Weg ohne
  „gracias“); der 48er-Weg von M1 läuft dahinter und ist nicht einzeln gegengeprüft. N7 scheiterte
  mit der alten `FieldCorrections.kt` (`(en, hpld)` gelernt), N5 mit dem alten `Suggest.kt`. Der
  erste Teil des N8-Tests (Löschtaste) war schon vorher grün: Dort verbraucht das Leerzeichen nach
  dem zurückgeholten Wort die Rücknahme.
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `:app:testDebugUnitTest` gezielt mit
  `*InputLogicTest`, `*SuggestTest`, `TypoMemoryTest`, `FieldCorrectionMemoryTest`,
  `MemoryScreenTest`: 330 Tests (`InputLogicTest` 258, `SuggestTest` 46, `TypoMemoryTest` 12,
  `FieldCorrectionMemoryTest` 10, `MemoryScreenTest` 4), 1 Fehler = geerbt
  (`insertLetterIntoWordHangulFails`). In einem früheren Lauf derselben Klassen scheiterte
  zusätzlich das bekannte reihenfolgeabhängige `typedWorkflowChoiceIsDroppedWhenTheEditorChanges`
  (Senden-Knopf sichtbar, siehe Etappe 48), im Lauf davor und danach grün. `docs_sync --check` grün.
  Nicht gelaufen: `:agent-core:test` (unverändert), `tools/dev.py
  agent-tests`, volle Suite, Lint, Build (Speicher, parallele Agenten), Gerätetest (echte
  Wörterbücher, zusätzlicher Speicher des doppelt geöffneten Wörterbuchs der Tastatursprache,
  Verhalten nach `onTrimMemory`).
- Engine-Änderungen (erneutes Prüfer-Review Pflicht): `Suggest.kt` (`addForeignWord`, N5),
  `LatinIME.java` (`onTrimMemory`, eine Zeile). `InputLogic`, `RichInputConnection`,
  `PointerTracker`, `DictionaryFacilitatorImpl` unverändert.

### Zweite Nachprüfung 51 (Restpunkte der zweiten Prüfung, 2026-11-14)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14):
  - (a) Die Wörterbücher der anderen Sprachen schließen auch bei `TRIM_MEMORY_BACKGROUND` (Android
    14+ schickt `RUNNING_LOW` kaum noch; eigener Fall in `LatinIME.onTrimMemory`) und beim ersten
    Feldwechsel nach `ForeignWords.IDLE_MILLIS` (10 min) ohne Prüfung (ohne Timer, P207).
  - (b) `LatinIME.resetSuggestMainDict` (ein Wörterbuch kam dazu oder fiel weg) schließt sie
    (`ForeignWords.closeDictionaries`), die nächste Prüfung öffnet die neuen.
  - (c) Ein Wörterbuch, das nicht geladen werden konnte, wird je Locale gemerkt und erst nach dem
    nächsten Schließen wieder versucht (vorher bei jeder Prüfung).
  - (d) `forget` erhöht je Wort einen Zähler; eine schon geplante Prüfung legt das Wort danach
    nicht wieder an.
  - (e) Nach einem Sprachwechsel im Feld vergisst die Änderung im Feld (49) kein Wort mehr für die
    neue Sprache (`ForeignWords.onReplaced` hinter `languageSwitched`, P208).
- Neue Tests: `InputLogicTest` „stage 51 second review“ (3: Schließen im Hintergrund, nach langer
  Ruhe und nach einer Wörterbuchänderung, ein fehlendes Wörterbuch nur einmal je Schließen versucht;
  vergessenes Wort durch wartende Prüfung nicht zurück; ersetztes Wort nach Sprachwechsel im Feld
  bleibt gemerkt).
- Gegenprobe (2026-11-14): Mit den alten `ForeignWords.kt` und `FieldCorrections.kt` (nur um
  `IDLE_MILLIS` ergänzt) sind alle drei rot: (c) am zweiten Öffnen des fehlenden englischen
  Wörterbuchs (`expected:<1> but was:<2>`), (d) mit `(de, gracias, es)` wieder da, (e) ohne
  `(en, hola, es)`. (a) und (b) laufen im ersten Test dahinter und sind nicht einzeln gegengeprüft.
- Gelaufen (2026-11-14): `InputLogicTest` „stage 51*“ (20, 0 Fehler) und der Lauf der Nachprüfung
  52 (Etappe 52 unten: `*InputLogicTest` 267 mit dem einen geerbten Fehler). Nicht gelaufen wie
  Nachprüfung 51; Gerätetest offen (wann Android 14+ `TRIM_MEMORY_BACKGROUND` wirklich schickt).
- Engine-Änderungen (erneutes Prüfer-Review Pflicht): `LatinIME.java` (`onTrimMemory` ein Fall,
  `resetSuggestMainDict` eine Zeile). `InputLogic`, `RichInputConnection`, `PointerTracker`,
  `Suggest`, `DictionaryFacilitatorImpl` unverändert.

## Etappe 52 (Einheitliches Befehlssystem)

- Auftrag: `docs/ROADMAP.md` → 52 (mit dem Owner festgelegt, 2026-11-14): Aufbau
  `@bereich [aktion] [angaben …]` ohne `&`/`&&`, typisierte Plätze mit Toleranz in beliebiger
  Reihenfolge, Mehrdeutiges als zwei Chips, `app:`, Englisch zuerst und Deutsch, Bereiche `@lang`,
  `@snip`, `@clip`, `@guard`, `@mem`, `@group`, Gruppen `all`/`apps` und eigene, Ketten mit `;`,
  `then`/`dann`, `→`, Vorschau in Klartext, Tipp führt aus, Enter nur bei genau einer harmlosen
  Deutung, Löschen und `all` nur per Tipp, „Rückgängig“, `@?` und `@lang ?`, Vorschläge je Platz,
  App-Sprache auch mit „Sprache pro App“ aus, Farben wie im Code-Editor, alte Befehle unverändert.
- Gebaut: `C/CommandGrammar.kt` (Wörter → Deutungen mit Rollen), `CommandSyntax` mit zweiten Namen
  und `@?`, Ketten in `KeyboardCommands.Active.parse`, `A/commands/CommandSystem.kt` (Vorschau,
  Farben, Ausführen, Rückgängig, Enter, Hilfe, Vorschläge), `A/commands/CommandAppSettings.kt`
  (Sprache und Formatwächter je App, Gruppen), `A/commands/InstalledApps.kt`,
  `A/commands/AreaCommands.kt` (`@guard`, `@mem`, `@group`); `LanguageCommand`, `SnipCommand`,
  `ClipCommand` fragen zuerst das neue System und behalten ihre alten Chips. Toleranz: dieselben
  Regeln wie die Sprachwörter (`LanguageNames.isTypo`, `allowedEdits`), für App- und Gruppennamen
  über `NameMatch`.
- Farben im Textfeld (Teil 2 des Auftrags): nicht gebaut. Grund (P202): Der Befehl müsste über
  Leerzeichen hinweg Kompositionstext bleiben; `InputLogic` schließt das Wort an jedem Leerzeichen
  und Trenner ab (Autokorrektur, Autoleerzeichen), `RichInputConnection` führt Komposition und
  Schreibmarke selbst, und ein fremder Kompositionsbereich setzt den Composer zurück. Das ist kein
  enger Eingriff. Farben gibt es in der Vorschau der Leiste (Pflichtteil). Notiz in ROADMAP 52.
- Annahmen des Leads: ROADMAP 52.
- Neue Tests:
  - `CT/CommandGrammarTest.kt` (11): Beispiele des Owners, Toleranz und beliebige Reihenfolge
    (angefangen, Tippfehler, Wort eines längeren Namens, Namen aus zwei Wörtern), Mehrdeutigkeit
    (zwei Apps, genau vor angefangen, Sprache vor App-Anfang, `app:`), Ketten mit `;`, ` ;`, `then`,
    `dann`, `→`, `->`, neues `@` ohne Trenner, leerer Schritt, deutsche Bereiche und Aktionen,
    Gruppen (Ziel, setzen, neu, Tippfehler, löschen, `all` kein Mitglied), alte Formen bleiben alt
    (`@lang spanisch`, `@lang`, `@lang xyz`, `@deutsch`, `@snip adr`, `@snip einladung Name: …`,
    `@clip termin`, `@clip on the way`, Baustein namens „Neu“), Bausteine anlegen und löschen,
    Rollen jedes Worts, Tokenizer, `NameMatch`.
  - `CommandSyntaxTest` (+2): zweite Namen (ganz, mit Umlauten, `@sp` bleibt frei, abgeschaltet,
    `isCommandWord`, bloßes `@` ohne zweite Namen), `@?`.
  - `AT/commands/CommandSystemTest.kt` (11): Kette als ein Befehl mit farbiger Klartext-Vorschau
    (Spans je Rolle, sechs verschiedene Farben je Palette), Unbekanntes rot und nicht ausführbar;
    ein Tipp führt die Kette genau einmal aus, „Rückgängig“ nur an der Schreibmarke, einmal,
    Ablauf nach 8 s mit Neuaufbau, geänderter Text verhindert alles; Enter-Regeln (harmlos läuft;
    löschen, `all`, zwei Deutungen, Gedächtnis an, Formatwächter für alle, Zwischenablage, zeigen,
    `?`, Unbekanntes nur Hinweis; Geste läuft noch; `@deutsch` schaltet; `@lang`, `@snip`, `@clip`
    lassen Enter in Ruhe); Sprache je App (Schalter aus, HeliBoards Eintrag zuerst und vom Befehl
    entfernt, App des Felds schaltet sofort, `all` mit Rückgängig, zeigen, auflisten, löschen,
    abgeschaltete Sprache); Formatwächter und Gedächtnis je App; Gruppen; Bausteine anlegen,
    ersetzen, löschen mit Rückgängig, Enter; Zwischenablage-Schalter; `@?`, `@lang ?`, Vorschläge;
    alte Formen; Passwortfeld, Inkognito, abgeschalteter Bereich.
  - `InputLogicTest` „stage 52“ (3, echter Host und Engine): Vorschau-Farben in der echten Leiste,
    ein Tipp löscht die ganze Kette in einem Commit und führt einmal aus, zweiter Tipp nichts,
    „Rückgängig“ in der Leiste; Enter (Soft- und Hardware-Enter) führt `@lang example spanish` aus
    und lässt `@lang example del` stehen, Passwortfeld ohne Befehl; mit „Sprache pro App“ aus
    startet ein Feld der App in ihrer Befehlssprache, eine andere App kehrt zurück. Gegenprobe: mit
    dem alten `mSettings.getSubtypeForApp` in `onStartInputInternal` ist der letzte Test rot
    (`expected:<…@30a6e00e> but was:<…@c9194f98>`), mit der Änderung grün.
  - Angepasst, nicht abgeschwächt: `SettingsBarAreaTest` erwartet jetzt 23 Befehle (die 20 des
    Mockups in ihrer Reihenfolge und dahinter `guard`, `mem`, `group`), weiter als genaue Liste.
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `:agent-core:test` (510 Tests, 0 Fehler);
  `:app:testDebugUnitTest` gezielt mit `agent.*Command*`, `agent.commands.*`,
  `SettingsBarAreaTest`, `FormatGuardChipsTest`, `FieldSuggestionChipsTest`, `MemoryScreenTest`,
  `DiagnoseScreenTest`, `SmartPasteChipsTest`, `InputLogicTest` und `SuggestTest`: 560 Tests, 1 Fehler (geerbt: `InputLogicTest.insertLetterIntoWordHangulFails`).
  `docs_sync --check` grün. Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Lint, Build
  (Speicher, parallele Agenten), Gerätetest (App-Namen echter Apps, Sprache beim Feldstart echter
  Apps, Farben auf hellem und dunklem Design, Enter in Messengern, Hardware-Enter).
- Engine- und Upstream-Änderungen (Prüfer Pflicht): `LatinIME.java` (`onStartInputInternal`: die
  Sprache der App an beiden Stellen über `CommandAppSettings.subtypeForApp`). `InputLogic`,
  `RichInputConnection`, `PointerTracker`, `Settings.java` unverändert. Sonst nur Fork-Dateien
  (`KeyboardCommands`, `FormatGuardChips`: Eintrag der App vor dem Schalter).

### Nachprüfung 52 (Prüfer-Befunde zu 494339b, 2026-11-14)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14):
  - 1 (mittel): Text, der nur mit einem Bereichswort beginnt („Hallo @gruppe wer kommt heute?“,
    bloßes `@group`/`@mem`), schluckte Enter und war vor der Autokorrektur geschützt. Jetzt
    `Step.looksLikeCommand` (mindestens ein Wort mit bekannter Rolle, ein neuer Gruppenname allein
    zählt nicht; das erste Wort bekannt oder höchstens ein Wort unbekannt): sonst gibt
    `CommandSystem.onEnter` null (Enter der App), und `Command.protects` (neu, Standard
    `protectsArgument`) schützt nur Befehle; Annahme des Leads: dazu bleibt ein einzelnes Wort
    hinter dem Bereichswort geschützt (eine App, die noch getippt wird oder noch nicht geladen ist),
    ab dem zweiten Wort korrigiert die Autokorrektur Text wieder (P220).
  - 2 (mittel): `@lang foo german` (auch `@lang whatsapp german`, bevor die Apps geladen sind) galt
    als alte Form, ohne Chip, Enter schickte es ab. Alte Form jetzt nur mit höchstens einem Wort oder
    ohne unbekanntes Wort; sonst graue Vorschau, Enter genommen mit „Unbekannt: … (… oder die Apps
    sind noch nicht geladen)“ (`agent_unified_unknown_app_toast`).
  - 3 (mittel): Ketten nur noch über einen Trenner oder hinter einem vollständigen früheren Befehl
    ohne unbekannte Wörter (`CommandSystem.continuesChain` in `Active.parse`); „@gruppe hey, hier
    meine Adresse: @snip adr“ ist der Baustein, seine Felder gehen mit Enter weiter (Etappe 42). In
    einer Kette sind Schritte, die nur einfügen (alte `@snip`/`@clip`) oder zeigen, unvollständig,
    mit Hinweis (`agent_unified_chain_toast`); vorher löschte ein Tipp den Text und tat nichts.
  - 4 (mittel): Mit Befehlssprache und „Sprache pro App“ aus setzte ein Neustart desselben Felds
    (`onStartInput` mit `restarting`, z. B. nach dem Senden) die App-Sprache gegen einen Wechsel mit
    der Sprachtaste durch. `CommandAppSettings.onSwitchedInField` aus
    `LatinIME.onCurrentInputMethodSubtypeChanged` merkt den Wechsel für dieses Feld wie
    `SubtypeChoice.remember` (P219); kein Überspringen bei `restarting`. `docs/ANLEITUNG.md` ergänzt.
  - 5 (mittel): Text weg, wenn eine Wirkung scheiterte. Die Grenzen (100 Apps, 50 ausgeschlossene
    Apps, 20 Gruppen, 30 Apps je Gruppe, 50 Bausteine) prüft jetzt der Plan (`complete = false`,
    `agent_unified_limit_toast`). Statt den Text danach wieder einzufügen, führt `execute` die
    Wirkungen jetzt vor dem Entfernen aus und nimmt bei einem Fehler (auch beim Entfernen) die
    gelaufenen zurück; der Text bleibt einfach stehen. Sprachwechsel und das Leeren des Verlaufs
    laufen erst danach (`Done.after`, P221). Annahme des Leads: gleichwertig zum Wiedereinfügen und
    ohne neuen Weg durch die Engine.
  - 6 (gering): Eine Gruppe überschreiben ist nur harmlos, wenn sie neu ist oder alle bisherigen
    Apps behält; sonst nur per Tipp.
  - 7 (gering): Enter auf einem Sprachwort nur bei einem genauen Namen (`exactOnly`); `@deutsc`,
    `@spanis`, `@deutsh` (Chips bleiben) schickt Enter als Text ab.
  - 8 (gering): `@clip` teilt seine Suche nicht mehr an Trennern (wie `@snip`).
  - 9 (gering): Eigener Hinweis für Deutungen, die nur zeigen (`agent_unified_show_only_toast`).
  - 10 (gering): `languageEffect`, `guardEffect`, `memoryEffect` prüfen die Grenze vor dem ersten
    Schreiben und stellen bei einem Fehler mittendrin her, was sie schon geschrieben haben.
  - 11 (gering): `CommandAppSettings.guard` liest nur den einen Schlüssel (`contains`/`getBoolean`);
    `AppName.normalized`/`parts` halten den normalisierten Namen je App (einmal je Lesen der Apps).
  - 12 (gering): `@deutsch` + Enter, wenn Deutsch schon aktiv ist oder mehrere Layouts hat: Enter
    genommen, Hinweis „Schon aktiv: …“ bzw. „Mehrere Layouts: tippe auf eines in der Leiste“.
- Neue Tests: `CT/CommandGrammarTest` (+4: Text oder Befehl, unbekannte App vor einer Sprache, Suche
  von `@clip` mit Trennern, Ketten-Trenner am Ende; dazu `NameMatch` mit `AppName`),
  `AT/commands/CommandSystemTest` (+5: Text hinter Bereichswort und Schutz, Ketten und
  Bausteinfelder hinter `@gruppe …`, Grenzen 50/20/100 und Rücknahme bei Fehler und geändertem Feld,
  Gruppe überschreiben, Enter auf Sprachwörtern), `InputLogicTest` (+2, echter Host und Engine:
  Text hinter Bereichswort mit Enter, `@lang foo spanish` mit Enter, Bausteinfelder hinter
  `@gruppe …` mit Enter; Sprachtaste im Feld und `onStartInput(…, restarting = true)`).
  Angepasst, nicht abgeschwächt: `enterRunsOnlyExactlyOneHarmlessReading` erwartet für
  `@lang whatsapp`, `@lang ?` den neuen Hinweis „zeigt nur an“ und für `@guard banking off` den
  Hinweis mit unbekannter App statt „Tippe auf die Vorschau“; `aChainIsOne…` erwartet beim Tipp auf
  den grauen Chip denselben Hinweis mit unbekannter App.
- Gegenprobe (2026-11-14): ohne die Zeile in `onCurrentInputMethodSubtypeChanged` ist
  `unifiedCommandLanguageKeySwitchInTheAppSurvivesARestartOfTheField` rot (nach dem Neustart wieder
  die App-Sprache); mit `continuesChain` immer wahr sind `aChainNeedsASeparatorOrACompleteCommandBefore`
  (`@gruppe hey, …: @snip adr` als ein Befehl) und `unifiedCommandTextAfterAnAreaWordKeepsEnterAndTheSnippetFields`
  (das Feld des Bausteins wird nicht gefragt) rot. Die übrigen Befunde nicht einzeln gegengeprüft.
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `./gradlew :agent-core:test` (532 Tests,
  0 Fehler); `:app:testDebugUnitTest` mit `*InputLogicTest`, `agent.commands.*`, `*SuggestTest`,
  `SettingsBarAreaTest`: 416 Tests, 1 Fehler = geerbt (`insertLetterIntoWordHangulFails`); dazu
  `agent.*Command*` und `FormatGuardChipsTest`: 203 Tests, 0 Fehler. `docs_sync --check` grün. Nicht
  gelaufen: `tools/dev.py agent-tests`, volle Suite, Lint, Build (Speicher, parallele Agenten),
  Gerätetest (wie Etappe 52, dazu: Sprachtaste und Senden in WhatsApp, `TRIM_MEMORY`-Stufen).
- Engine-Änderungen (erneutes Prüfer-Review Pflicht): `LatinIME.java`
  (`onCurrentInputMethodSubtypeChanged`, eine Zeile). `InputLogic`, `RichInputConnection`,
  `PointerTracker`, `Settings.java` unverändert.

## Etappe 54 (Update-Fenster)

- Auftrag: `docs/ROADMAP.md` → 54 (Owner, 2026-11-14): Variante A (Release-Repository
  `Tra1c0/SecondHandAgenticKeyboard`, nur Builds von `main`), Chip in der Tastatur immer, solange
  ein neuerer Build bekannt ist, dazu der Dialog in der App. Netz weiter nur über den bestehenden
  Schalter „täglich automatisch“ und „Jetzt prüfen“.
- Entscheidung Chip-Platz: nur auf dem neutralen Streifen (`LatinIME.setNeutralSuggestionStrip`,
  nach Befehls-Chips, Symbol-Chips und Zwischenablage-Pille, statt Satzzeichen oder leer), nie in
  `setSuggestedWords`; Wortvorschläge und Vorhersagen verdeckt er nie. Auch in Passwortfeldern und
  Inkognito (nur die Build-Nummer), nie bei gesperrtem Gerät (`mIsLocked`, live
  `credentialAccessAllowed`, beim Tipp erneut).
- Entscheidung „Installieren“: öffnet die Seite Updates und startet dort einmal `startInstall`
  (dieselben Prüfungen wie der Knopf); die Seite zeigt den Knopf seit 54 auch nach einem
  fehlgeschlagenen Download für den bekannten Build.
- Neue Tests: `CT/ReleaseNotesTest.kt` (5: Release-Text des neuesten Builds, Steuerzeichen,
  Kappung an 8 KiB an einer Zeile und nie in einem Codepunkt, einfaches Markdown),
  `AT/UpdatePromptsTest.kt` (8: Asset gleich `release-notes/next.md`, „Neu in“ einmal und nicht
  nach frischer Installation, „Build N ist da“ je Build, „Später“ je Build, weg nach der
  Installation, nicht auf der Seite Updates selbst, gesperrt und vor dem ersten Entsperren nichts,
  Compose-Dialoge mit Notizen, „Später“, „Installieren“ und Aufklappen, gekürzte Notizen mit
  Hinweis, kein `checkedAt` und kein Job), `AT/UpdateChipTest.kt` (3: Chip bei bekanntem neuerem
  Build, bleibt nach fehlgeschlagener Prüfung, weg nach Installation und nach einer Prüfung ohne
  neueren Build, gesperrt nicht, Tipp öffnet nur `SettingsActivity` mit `agent_updates`, gesperrt
  beim Tipp nichts, keine Prüfung), `InputLogicTest.updateChipShowsOnlyOnTheNeutralStripWhileANewerBuildIsKnown`
  (echte Leiste: neutral mit Chip, Wortvorschläge ohne, Befehls-Chips vor dem Chip, gesperrt ohne).
  `UpdateCheckTest` (+1: Release-Text, Kappung, verglichene Version, Fehlschlag behält, `body`
  fehlt/`null`/falscher Typ; die Fake-Releases tragen jetzt je Build einen eigenen Text statt
  „notes are ignored“, keine Assertion geändert).
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `./gradlew :agent-core:test` grün (508
  Tests); `:app:testDebugUnitTest` mit `UpdatePromptsTest` (8), `UpdateChipTest` (3),
  `UpdateCheckTest` (12), `SettingsSystemAreaTest` (12), `KeyboardCommandsTest` (5) und
  `InputLogicTest.updateChip*`, `screenshotChip*`, `formatGuardChip*` (9) grün. Der Task
  `embedDebugReleaseNotes` lief dabei vor `mergeDebugAssets`. `docs_sync --check` grün.
- Engine-nahe Änderung (Prüfer Pflicht): `LatinIME.java` (`tryShowUpdateChip`, eine Zeile in
  `setNeutralSuggestionStrip`). Dazu `SettingsActivity.kt` (ein Zweig), `app/build.gradle.kts`
  (Task `EmbedReleaseNotes`). `InputLogic`, `RichInputConnection`, `PointerTracker`,
  `KeyboardCommands` unverändert.
- Nicht gelaufen: volle Suite, Agent-Tests über `tools/dev.py`, Lint, Build, Gerätetest (Dialog
  nach einem echten Update, Chip in der Leiste auf dem Telefon, Notizen eines echten Releases).
## Etappe 34 (Eigene RGB-Lichtmuster)

- Auftrag: `docs/ROADMAP.md` → 34 (Owner, 2026-11-14: „eigene rgb lichtmuster. Vollständig
  customizable.“, XL); Vorschlag des Leads: Editor für eigene, benannte Muster neben den
  eingebauten und je Element wählbar, Ebenen mit Mischarten, Formen, Farbstopps, Bewegung, Kurve
  aus 29, Tipp-Reaktion, Farbkreis; Live-Vorschau mit echter Bildrate; Duplizieren, Umbenennen,
  Löschen; Export/Import als kleine, strenge, versionierte JSON-Datei; Rechnung im bestehenden
  Raster ohne Allokation je Bild, Kosten gemessen, Diagnose mit eigenen Mustern.
- Gebaut: `C/RgbOwnPattern.kt` (Modell, Begrenzung, Bibliothek, `RgbOwnRenderer`),
  `C/RgbPatternJson.kt` (Datei, Liste, `StrictJson`), `C/RgbLighting.kt` (`RgbLook.own`,
  `RgbSettings.own`, Text `own=<id>`, `resolve`, `ownIds`, `reactsToTaps`, `moves`, Engine mit
  `own`, `tilePattern`, `base(x, y, nowMs)`), `A/RgbOwnPatterns.kt` (Einstellung
  `agent_rgb_patterns`, Import/Export), `A/RgbLighting.kt` (auflösen, neu laden, Tipps, Kacheln),
  `A/RgbTexture.kt` (Uhr fürs Raster, keine Kachel), `K/settings/screens/AgentRgbPatternEditor.kt`
  (Editor, Galerie, Vorschau-Einstellung, Dateiname, Fehlertexte), `AgentRgbScreen.kt` (Galerie,
  Knöpfe, Dateiwähler, Editor statt Seite, Bausteine `internal`), `AgentStartScreen.kt` und
  `AgentAreaLookScreen.kt` (Name des eigenen Musters in der Zusammenfassung), `A/Diagnose.kt` und
  `AgentDiagnoseScreen.kt` (benutzte Muster, Raster je Muster gemessen), Texte
  `agent_rgb_pattern_strings.xml` (en mit `tools:ignore="MissingTranslation"`, de).
- Annahmen des Leads: ROADMAP 34.
- Neue Tests:
  - `CT/RgbOwnPatternTest.kt` (21): Goldwerte je Form (Fläche, linear in jeder Richtung mit Größe und
    Verschiebung, radial rund mit Seitenverhältnis, Kegel mit Wiederholung, Wellen, Plasma und
    Rauschen nach Formel und auf der Stopp-Tabelle, Streifen mit Lücken, Höhenlinien und Funken
    dünn besetzt, Funke hell in der Zellmitte und wieder dunkel, Ringe und Spot nach Tipps, Gleiten,
    neuester Tipp), Mischarten nach den W3C-Formeln (Normal, Addieren, Multiplizieren, Screen über
    deckender Ebene, allein, zwei halbe Ebenen = 3/4), Bewegungskurve (Stufen, Sinus), Stopp-Tabellen
    (offen, rund, Sättigung/Helligkeit), Farbkreis (Phase 0, halbe Drehung, ganze), Reaktionen Puls,
    Ring, Taste als reine Funktionen der Tipps, Determinismus und genaue Wiederholung nach 20
    Durchläufen und über den Phasenumbruch, Begrenzung jeder Zahl und des Namens, Einstellung mit
    ID, Auflösen, Rückfall, kein Erben, Bewegung und Tipps (`moves`, `reactsToTaps`, `tilePattern`,
    `hasActiveEffect`), Ausgangspunkte aller zwölf eingebauten Muster gültig und Wellen/Kreis bis
    auf 3/255 gleich, Bibliothek (IDs, Namen, voll), Kosten je Bild, keine Allokation.
  - `CT/RgbPatternJsonTest.kt` (5): Rundreise (ohne ID, stabil, größtes Muster unter 16 KiB),
    Vorgaben und Begrenzung, Ablehnungen (zu groß in Bytes, kein JSON in 14 Formen, falsches
    Format, Version als Text/Bruch/zu neu, unbekannte Felder auf jeder Ebene einschließlich Skript,
    Adresse, Werkzeug, Anbieter, Name mit Adresse/leer/Zeilenumbruch/fehlt, falsche Werte, Stopps
    1 und 9, Ebenen 0 und 5), Liste (kaputte, doppelte und unbekannte Einträge übersprungen, volle
    Liste passt), strenger Leser.
  - `AT/RgbPatternEditorTest.kt` (7): anlegen aus „Kreis von der Mitte“ (ID in der Einstellung, Editor
    offen), jede Option der Ebene gespeichert, Regler beim Loslassen, Ebenen hinzufügen/verschieben/
    entfernen, umbenennen und Adresse abgelehnt, duplizieren, löschen mit Rückfrage und Rückfall,
    wieder wählen und bearbeiten; Wahl je Element (Hintergrund eigen, Tasten nicht; Kurve und Farben
    ausgeblendet; zurück zu Tinte); Editor-Vorschau mit 60 Hz bewegt sich und leuchtet in vielen
    Farben, Bild `app/build/agent-previews/rgb-pattern-editor.png`; Export (Dateiname, Inhalt ohne
    ID, Meldung) und Import (neue ID, eindeutiger Name, Meldung), Ablehnung unbekannter Felder und
    zu großer Dateien mit Grund, nichts gewählt; Raster der Tastatur = Licht der Engine ohne Kachel,
    Neuladen bei geänderter Liste, Tipps nur mit Spot, Rückfall nach Löschen; Diagnose (Namen,
    gemessene Raster, aus = nichts, auf der Seite).
- Kosten je Bild (1634 Werte wie `RgbPatternsTest`, Testrechner, bestes von drei, zwei Läufe):
  Tinte 0,68 ms, 1 × linear 0,20–0,22 ms, Plasma + Funkeln + Ringe + Spot 0,64–0,67 ms,
  4 × Höhenlinien mit Farbkreis 0,84–0,89 ms, 4 × Rauschen 1,04–1,11 ms. Grenze im Test: höchstens doppelt so viel wie Tinte im selben
  Lauf und unter 4 ms. Am Telefon nicht gemessen; die Diagnose misst ein Raster je Muster dort.
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `:agent-core:test` (542 Tests, 0 Fehler);
  `:app:testDebugUnitTest` gezielt mit `RgbPatternEditorTest` (7), `RgbSettingsScreenTest` (13),
  `RgbFrameRateCardTest` (14), `RgbLightingRenderTest` (24), `RgbTilesTest` (5), `DiagnoseScreenTest`
  (7), `AgentDocumentIOTest` (4): 74 Tests, 0 Fehler. `docs_sync --check` grün. Nicht gelaufen:
  `tools/dev.py agent-tests`, volle Suite, Lint, Build (Speicher, parallele Agenten), Gerätetest
  (Aussehen und Bildkosten eigener Muster am Telefon, Bedienung des Editors, Dateiwähler echter
  Apps).
- Engine- und Upstream-Änderungen: keine. `InputLogic`, `RichInputConnection`, `PointerTracker` und
  alle Upstream-Dateien unverändert; nur Fork-Dateien.

### Nachprüfung 34 (Prüfer-Befunde zu c79f6eb..06bcce0, behoben 2026-11-14)

- M1 (mittel, IDs wiederverwendet): Neue IDs sind zufällig (12 Zeichen `a–z0–9`, `SecureRandom`,
  `RgbPatternLibrary.newId`), nicht mehr `max + 1`. Der Text der Einstellung nennt `<id>.<prüfung>`
  (8 Hexziffern FNV-1a über die Ebenen ohne Namen); `RgbPatternLibrary.match` nimmt ein Muster nur
  bei gleicher ID und Prüfung, sonst gilt das eingebaute Muster. Jede Änderung der Liste
  (`RgbOwnPatterns.write`) zieht Beleuchtung und gespeichertes Designprofil mit
  (`RgbSettings.restamp`, `KeyboardProfileStore.updateSavedRgb`), damit Bearbeiten ein Profil nicht
  bricht. Umstellung: `RgbOwnPatterns.migrate` (beim Laden der Tastatur und der RGB-Seite) gibt
  alten IDs (`p1` …) einmal neue, Einstellung und Profil folgen; ein Wert ohne Prüfung gilt nur für
  eine noch vorhandene alte ID. STORAGE.md korrigiert („eine neue ID nimmt nie eine benutzte“ war
  falsch).
- M2 (mittel, Umbenennen je Tastendruck): Der Name bleibt im Feld und wird bei „Fertig“,
  Fokusverlust, Zurück, Duplizieren und Exportieren gespeichert; danach steht der gespeicherte
  (eindeutige) Name im Feld, ein ungültiger geht zurück.
- M3 (mittel, Galerie je Reglerschritt): `OwnGallery` wartet nach dem ersten Bild
  `GALLERY_DEBOUNCE_MS`, der Schlüssel hat keinen Namen, die Arbeit bricht je Zeile ab
  (`ensureActive`).
- M4 (mittel, Tippfläche 36 dp ohne Namen): `ColorSwatch` (Kreis 36 dp in 48 dp, TalkBack „Farbstopp n,
  #RRGGBB“ bzw. auf der RGB-Seite „Farbe n, #RRGGBB“, de/en).
- N1: Ein verschobener Farbstopp bleibt nach dem Sortieren gewählt (`stopAfterSort`).
- N2: Kopien „<Name> (Kopie)“/„(copy)“, aus eingebauten Mustern „(eigen)“/„(own)“, gekürzt auf
  32 Zeichen ohne geteilte Surrogate (`RgbOwnPattern.fitName`, auch für „Name 2“); Rückfallname im
  Kern neutral „Pattern“, in der App übersetzt (`agent_rgb_own_default_name`).
- N3: Keine Tipps an die Engines in Passwort-/PIN-Feldern und bei Inkognito; neue `SettingsValues`
  (anderes Feld) verwerfen alte Tipps (ohne Eingriff in `LatinIME`, P223).
- N4: Zahlen werden als Double begrenzt (`1e300` → Obergrenze), `\u` nur mit genau vier
  Hexziffern, `cleanName` lehnt einzelne Surrogate, U+2028/U+2029 und Formatzeichen außerhalb der
  BMP ab.
- N5: Import: kein Datenstrom oder `IOException` → „Datei nicht lesbar“, `SecurityException`/
  `FileNotFoundException` → „kein Zugriff auf die Datei“ (vorher beides „zu groß“).
- N6: Eine gespeicherte Liste, die als Ganzes nicht lesbar ist (neuere Version, zu groß, kaputt),
  bleibt unverändert: `RgbPatternJson.readLibrary` gibt null, `RgbOwnPatterns.write` schreibt nicht,
  die Seite zeigt einen Hinweis statt Galerie, „Neu“ und „Importieren“.
- N7: `RgbPaletteTables` hält 64 statt 16 Tabellen.
- N8: keine Codeänderung; Kosten am Telefon weiter nicht gemessen (Diagnose misst dort).
- N9: `samplingDoesNotAllocate` deckt alle zwölf Formen, alle Mischarten, Reaktionen und Farbmodi
  mit verblassenden Tipps ab; Vergleich der diagonalen Welle (auf quadratischer Fläche bis 3/255
  gleich; auf anderen Seitenverhältnissen läuft die Kopie 45° auf dem Bildschirm, das eingebaute
  Muster von Ecke zu Ecke).
- N10: Die Diagnose nennt eigene Muster „eigenes Muster n“, nie mit dem Namen des Nutzers.
- N11: TalkBack-Namen der Regler (Beschriftung mit Wert) und Feldbeschriftung „Name des Musters“;
  „Mischen mit den Ebenen darunter“ fehlt bei Ebene 1; Tempo und Größe in Schritten von 0,05,
  Verschiebung 0,01.
- N12: Die Startseite liest die Beleuchtung einmal je Änderung der beiden Einstellungen
  (`remember` über die Texte).
- Neue oder geänderte Tests: `CT/RgbOwnPatternTest` (24: neu `deletingTheNewestPatternNeverHandsItsIdToTheNextOne`,
  `legacyIdsAreReplacedAndTheSettingsFollow`, `namesFitAndStayPlainText`; erweitert Einstellung mit
  Prüfung, Bibliothek, diagonale Welle, Allokation), `CT/RgbPatternJsonTest` (7: neu
  `escapesAndNamesAreExact`, `theFingerprintFollowsTheLayersOnly`; erweitert `1e300`, unlesbare
  Liste), `AT/RgbPatternEditorTest` (11: neu Galerie ohne Bild beim Umbenennen und erst nach Ruhe,
  Umstellung alter IDs mit Einstellung und Designprofil, unlesbare Liste, `stopAfterSort`;
  erweitert 48 dp und TalkBack-Namen, Stopp nach dem Sortieren, feine Regler, Mischen ab Ebene 2,
  Name erst bei „Fertig“, „(Kopie)“, kein Zugriff/nicht lesbar beim Import, Diagnose ohne Namen),
  `AT/RgbLightingRenderTest.privateFieldsFeedNoTapsAndANewFieldDropsThem`. Keine Assertion
  entfernt oder geschwächt; geänderte Erwartungen folgen dem neuen Verhalten (IDs, Namen).
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `:agent-core:test` (559 Tests, 0 Fehler);
  `:app:testDebugUnitTest` gezielt mit `Rgb*` (`RgbPatternEditorTest` 11, `RgbLightingRenderTest` 25,
  `RgbSettingsScreenTest` 13, `RgbFrameRateCardTest` 14, `RgbTilesTest` 5), `DiagnoseScreenTest` 7,
  `SettingsStartScreenTest` 10, `KeyboardProfileStoreTest` 9, `AgentDocumentIOTest` 4: 98 Tests,
  0 Fehler. `docs_sync --check` grün. Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite,
  Lint, Build (Speicher, paralleler Agent), Gerätetest (TalkBack, Tippflächen, Dateiwähler echter
  Apps, Umstellung alter IDs auf einem Telefon).
- Upstream: keine Datei geändert; `LatinIME`, `InputLogic`, `RichInputConnection`, `PointerTracker`
  unverändert.
### Nachprüfung 52, zweite Runde (Engine-Prüfung zu eda723b und cb709c9, 2026-11-14)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14):
  - 1 (mittel): `ApplyOutcome.UNKNOWN` beim Entfernen galt wie abgelehnt (Rücknahme ohne
    Rückgängig, obwohl der Text sehr wahrscheinlich weg war). Neu `Host.replaceOutcome` (Standard
    aus `replace`, der echte Host gibt die Antwort von `replaceCommandText` weiter); `execute` nimmt
    nur bei `REJECTED` zurück, bei `UNKNOWN` bleiben die Wirkungen, `after` läuft, Rückgängig kommt
    (P221). `RichInputConnection` unverändert.
  - 2 (gering): Rücknahme vor dem Entfernen schaltete die Sprache über `switchToSubtypeByCommand`
    zurück (merkte sie als Feldwahl). `Done.afterRan`; zurückgeschaltet wird nur, wenn `after` lief.
  - 3 (gering): Neuer Hinweis „Nichts geändert: „…“ ließ sich nicht ändern“
    (`agent_unified_failed_nothing`, DE und EN, mit dem Schritt); `agent_unified_failed` nur noch für
    ein gescheitertes Rückgängig („Nicht alles ließ sich zurücknehmen“).
  - 4 (gering bis mittel): `@guard google maps off`, `@lang microsoft teams german` (Apps nicht
    geladen oder nicht installiert) gingen mit Enter an die App. Ein genaues Aktionswort oder ein
    genauer Sprachname macht jetzt immer einen Befehl (`Step.exact`, P220). Angepasst, nicht
    abgeschwächt: `@lang foo bar german` war in zwei Tests als Text erwartet und ist jetzt ein
    Befehl (genau dieser Befund); die Text-Fälle prüfen dort jetzt `@lang foo bar xyz`.
  - 5 (gering): `@deutsch @guard banking off` setzte ohne Trenner keine Kette fort. Ein
    beanspruchtes Sprachwort zählt wie `@lang deutsch` (`Step.claimed`).
  - 6 (gering): `@clip on dann @lang …` / `@clip off then …` war seit der ersten Runde eine Suche.
    Steht vor den Trennern genau ein genaues `@clip`-Aktionswort, enden sie die Suche
    (`isClipAction`); `@clip pizza dann pasta` bleibt ganz.
  - 7 (gering): P219 merkte auch den automatischen Wechsel beim Feldstart. `onSwitchedInField`
    überspringt die Gründe `SubtypeSwitchLog.FIELD_START` (`lastReason`), ohne Änderung an
    `LatinIME`. Hinweis in `docs/ANLEITUNG.md`: In WhatsApp teilen sich alle Chats ein Feld.
  - 8 (gering): Eine Ausnahme mitten in `languageEffect`, `guardEffect`, `memoryEffect` umging die
    eigene Rücknahme; jetzt `try`, `restore`, Ergebnis null.
  - 9 (gering): Ein leeres Bereichswort am Ende einer Kette fiel weg (`…; @guard ` führte den ersten
    Teil aus und löschte „@guard “ mit). Jetzt ein Schritt mit `Step.bare`, in der Kette
    unvollständig (graue Vorschau, Enter „In diesem Befehl fehlt noch etwas“).
  - 10 (gering): Mehrfaches Parsen je Tastendruck: `CommandSystem.readings` hält die letzten vier
    Texte (P230, `dropReadings`); `protects`, `continuesChain`, `guardsTextBefore` in `runCatching`
    (Fehler = geschützt bzw. keine Kette). `InputLogic` unverändert.
  - 11 (gering): `CommandAppSettings.onSwitchedInField` ganz in `runCatching`.
- Neue Tests: `CT/CommandGrammarTest` (+4: genaues Wort bei zwei unbekannten, beanspruchtes
  Sprachwort, `@clip`-Schalter vor Trennwort, leeres Bereichswort in der Kette),
  `AT/commands/CommandSystemTest` (+8: `UNKNOWN` mit Rückgängig, kein Zurückschalten vor dem
  Entfernen, Enter bei zwei unbekannten Wörtern, `@deutsch @guard …`, `@clip on dann …`, leeres
  `@guard ` am Ende, Zwischenspeicher folgt Gruppen und Befehlen, Feldstart-Wechsel nicht gemerkt),
  `InputLogicTest.unifiedCommandLanguageKeySwitchInTheAppSurvivesARestartOfTheField` (erweitert:
  Hint-Wechsel beim Feldstart, Neustart ohne Hint → Sprache der App). Befund 8 ohne eigenen Test
  (keine Stelle, an der sich eine Ausnahme beim Schreiben einschleusen lässt).
- Gegenprobe: nicht einzeln gemacht.
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `:agent-core:test` (562 Tests, 1 Fehler: `RgbOwnPatternTest.ownPatternsStayWithinTheBudget`, eine
  Zeitgrenze unter Last mit parallelen Agenten; allein wiederholt 21 Tests, 0 Fehler);
  `:app:testDebugUnitTest` mit `*CommandSystemTest`, `*KeyboardCommandsTest`, `*SubtypeChoiceTest`,
  `*LanguageCommandTest`, `*ClipCommandTest`, `*SnipCommandTest`, `*InputLogicTest`,
  `*MoreCommandsTest`: 360 Tests, 1 Fehler = geerbt (`insertLetterIntoWordHangulFails`); dazu
  `agent.commands.*`, `agent.*Command*`, `FormatGuardChipsTest`, `*SuggestTest`: 268 Tests, 0 Fehler.
  `docs_sync --check` grün. Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Lint, Build,
  Gerätetest (wie Etappe 52, dazu: Sprachtaste in WhatsApp über mehrere Chats, `@guard google maps
  off` direkt nach dem Start der Tastatur, Rückgängig nach einer unklaren Ersetzung).
- Engine-Änderungen: keine. `LatinIME`, `InputLogic`, `RichInputConnection`, `PointerTracker`
  unverändert; nur Fork-Dateien und Tests.

### Lint und Zeitbudget vor Build 23 (Lead, 2026-11-14)

- GitHub-Lauf 65 (db39eed) rot: Lint 4 Fehler (`removeIf` in `FieldCorrections.kt` braucht API 24,
  `remember` ohne Rückgabe in `AgentRgbScreen.kt`, BOM-Zeichen als Literal in `RgbOwnPatterns.kt`)
  und `RgbOwnPatternTest.ownPatternsStayWithinTheBudget` (4 × Rauschen über 2 × Tinte, auch ohne
  Parallellast). Behoben in 1a739da: `removeAll`, `remember` mit Wert, `"\uFEFF"`; Rauschen und
  Höhenlinien rechnen `cos`/`sin` der Ebenenzeit einmal je Bild statt je Punkt (gleiche Werte).
- Lokal danach: Lint grün; 4 × Rauschen 0,94 ms gegen Tinte 0,70 ms (vorher ≈ 1,2 gegen 0,7);
  `RgbOwnPatternTest`, `*FieldCorrection*`, `*Rgb*`, `*TypoMemory*` grün. Assertion unverändert.
### Nachprüfung 52, dritte Runde (Prüfung zu e2cda63, 2026-11-14)

- Behoben (Arbeitskopie, Lead-Auftrag 2026-11-14):
  - 1 (mittel): `Step.exact` machte Alltagssätze zu Befehlen (Enter geschluckt). Jetzt `exactAt`:
    das genaue Wort nur als erstes oder letztes, die unbekannten Wörter in einem Stück von höchstens
    drei; dazu `TEXT_WORDS` (häufige Satzwörter, nur für unbekannte Wörter): Ist eines davon
    unbekannt, gilt weder das genaue Wort noch die Ausnahme „höchstens ein unbekanntes“ (P231).
    Annahme des Leads: Ohne diese Liste bliebe „@sprache ist weg“ ein Befehl, schon nach der Regel
    von Etappe 52 (ein unbekanntes Wort). „@guard on duty tonight“ bleibt ein Befehl (erstes Wort
    bekannt, so seit Etappe 52).
  - 2 (mittel): `UNKNOWN` heißt nicht sicher entfernt. `execute` liest den Text vor der
    Schreibmarke neu (`removed`, `Host.editorTextBeforeCursor`); endet er noch mit dem Befehl oder
    ist er nicht lesbar, alles zurück. `after` (`clearNonPinned`) nur bei bestätigtem Entfernen.
    KDoc von `Host.replaceOutcome` und P221 berichtigt. `RichInputConnection` unverändert.
  - 3 (gering): `guardsTextBefore`: Fehler in `parse` = nicht geschützt, Fehler in `protects` =
    geschützt; `updateGuard` und `find` fangen Fehler von `parse` ab.
  - 4 (gering): Nur ein genauer Sprachname als beanspruchtes Wort zählt (`@spanis @mem whatsapp aus`
    ist keine Kette). Hinweis: „@spa“ ist ein genauer Name (Sprachcode), deshalb prüfen die Tests
    „@spanis“.
  - 5 (gering): Ein Lesen nimmt eine Momentaufnahme der Apps für Schlüssel und Wortschatz;
    `AgentSnippetsSection` ruft nach Speichern und Löschen `SnipCommand.reset` (P230).
  - 6 (gering, nur Doku): P219 nennt den möglichen Wettlauf zwischen `onSwitched` und `lastReason`
    und das 2-s-Fenster der Feldstart-Notiz.
  - 7 (gering): `putBack` meldet, ob alles zurückging; sonst „Nicht alles ließ sich zurücknehmen“.
  - 8 (gering): `assertFalse(… .not())` in `CommandGrammarTest` ist ein `assertTrue`, der
    irreführende Kommentar berichtigt.
- Neue Tests: `CT/CommandGrammarTest` (+2: Alltagssätze bleiben Text, auch ohne gelesene Apps, mit
  Gegenbeispielen; nur genaue beanspruchte Sprachwörter), `AT/commands/CommandSystemTest` (+3:
  `UNKNOWN` mit Text noch da oder unlesbar, Enter bei den fünf Sätzen, `@spanis` startet keine
  Kette); `anUnclearRemovalKeepsTheChangesAndOffersUndo` liest jetzt den Feldtext ohne Befehl.
  Befund 7 und die Bausteinseite (Befund 5) ohne eigenen Test (kein Test für `AgentSnippetsSection`).
- Gegenprobe: nicht einzeln gemacht.
- Gelaufen (2026-11-14, `--max-workers=1 -Xmx1536m`): `:agent-core:test` (569 Tests, 0 Fehler);
  `:app:testDebugUnitTest` mit `*CommandSystemTest` (27), `*KeyboardCommandsTest`, `*SubtypeChoiceTest`,
  `*LanguageCommandTest`, `*ClipCommandTest`, `*SnipCommandTest`, `*InputLogicTest`, `*MoreCommandsTest`:
  363 Tests, 1 Fehler = geerbt (`insertLetterIntoWordHangulFails`). `docs_sync --check`
  grün. Nicht gelaufen: `tools/dev.py agent-tests`, volle Suite, Lint, Build, Gerätetest (wie
  zweite Runde).
- Engine-Änderungen: keine. `LatinIME`, `InputLogic`, `RichInputConnection`, `PointerTracker`
  unverändert.

### Nachprüfung 52, vierte Runde (Prüfung zu 7966766, Lead, 2026-11-14)

- Befund 1 (mittel, behoben): Ein Satzwort, das eine installierte App nur anschneidet („das“ →
  Dashlane, „wir“ → Wire), galt als bekanntes erstes Wort; „@guard das ist gut“ schluckte Enter.
  Jetzt nennt ein Wort aus `TEXT_WORDS` eine App nur mit ihrem ganzen Namen (P231). Test
  `CommandGrammarTest.aSentenceWordNamesAnAppOnlyByItsWholeName`.
- Befund 3 (niedrig, behoben): Ein unklares Entfernen (UNKNOWN), das zurückgenommen wird, zeigt jetzt
  „agent_command_expired“ wie REJECTED.
- Befund 5 (niedrig, behoben): Speichern als Baustein aus der Zeichen-Kunst ruft
  `SnipCommand.reset()` (im Hauptthread).
- Befund 2 (niedrig, so gelassen): Vor dem Lesen der Apps sind App-Namen aus Satzwörtern („Die Zeit“)
  und mehr als drei unbekannte App-Wörter Text; im Zweifel Text ist die gewollte Richtung (Enter geht
  an die App, wie vor Etappe 52). Befund 4 (niedrig, so gelassen): zufällig gleicher Text vor dem
  Befehl oder eine in Millisekunden verschobene Schreibmarke beim Nachlesen; sehr selten.
- Tests: siehe nächster Eintrag des Leads bzw. Build-Log.

## Etappe 55 (Diagnose: Letztes Feld)

- Auftrag: Owner-Entscheidung vom 2026-11-15 (`docs/ROADMAP.md` → 55) nach „Stellenweise gibt's gar
  keine Vorschläge, Groß-/Kleinschreibung, Autokorrektur etc.“. Gebaut wurde nur die Diagnose; eine
  Ursache ist damit nicht behoben.
- Neu: `C/FieldReport.kt` (Modell, Feldtyp, Flags, Urteil), `A/LastField.kt` (Aufnahme im Speicher),
  Karte „Letztes Feld“ als erster Abschnitt in `Diagnose`/`AgentDiagnoseScreen`, Texte in
  `agent_diagnose_strings.xml` (Englisch, Deutsch). Haken: eine Zeile in
  `LatinIME.onStartInputViewInternal` (`LastField.capture`, nach `loadSettings`), eine Zeile in
  `SubtypeSwitchLog.onSwitched`, ein `.also` in `KeyboardCommands.createChipsView`. `InputLogic`,
  `RichInputConnection`, `PointerTracker` unverändert. Fallstricke P232–P235.
- Neue Tests: `CT/FieldReportTest.kt` (14: alles an → „Alles an“, Flag „keine Vorschläge“, keine
  `CAP_*`-Flags, URL- und E-Mail-Feld, Suchfeld ohne Autokorrektur-Wunsch, Autokorrektur in den
  Einstellungen aus, Passwort, kein Wörterbuch bzw. nicht geladen, Inkognito und gesperrt, im
  Befehl und Chips, keine Textfelder, Namen der Variationen, keine Textfelder im Snapshot),
  `AT/LastFieldTest.kt` (6: Plattformzahlen gegen `InputType`/`EditorInfo`, Werte gleich
  `SettingsValues`, Gründe echter Felder einschließlich „Mehr Autokorrektur“ und Schalter,
  Sprachwechsel im selben Feld übernommen und für ein anderes Feld nicht, Zähler der Leiste,
  Passwort und „Meine Daten“-Feld ersetzen das Feld davor), `AT/DiagnoseScreenTest.kt` (+5: Karte
  mit App, Feldtyp, Zahlen, Urteil und Kopieren, kein Hinweistext/Label/Feldname; Feld ohne
  Vorschläge; Passwortfeld nur „Passwortfeld“; Inkognito, App-Inkognito und gesperrt „nichts
  gemerkt“; ohne Feld „noch keins“; `LastField.clear` in `setUp`/`tearDown`, keine Assertion
  geändert), `InputLogicTest.lastFieldHoldsWhatTheEngineUsedInTheField` (Weg durch LatinIME, Werte
  gleich `settingsValues`, Sprachwechsel de → es, Passwortfeld).
- Gelaufen (2026-11-15, `--max-workers=1 -Xmx1536m`): `:agent-core:test` grün (584 Tests);
  `:app:testDebugUnitTest` mit `LastFieldTest` (6), `DiagnoseScreenTest` (12) und
  `InputLogicTest.lastField*`/`subtypeSwitch*` (5) grün; `*InputLogicTest` 268 Tests, nur der
  geerbte Fehler `insertLetterIntoWordHangulFails`. Lint (`:app:lintDebugNoMinify` mit denselben
  Optionen wie `tools/dev.py lint`, aber `--max-workers=1 -Xmx1536m`): 0 Fehler; die eine neue
  Warnung (Plural bei „%2$d Leisten“) danach durch einen Text ohne Zählwort behoben, Lint danach
  nicht erneut gelaufen, `LastFieldTest`/`DiagnoseScreenTest` erneut grün. `docs_sync --check` grün.
- Engine-nahe Änderung (Prüfer Pflicht): die Zeile in `LatinIME.java`.
- Nicht gelaufen: volle Suite, `tools/dev.py agent-tests`, Build, Gerätetest (echte Apps, App-Name
  über den `PackageManager` auf Android 11+, Wörterbuch-Zustand der laufenden Engine, Screenshot der
  Karte).

### Nachprüfung 55 (Prüfer-Befunde zu 4a10778 und 23edd0e, 2026-11-15)

- H1 (hoch, behoben): Die Karte gab der App die Schuld für HeliBoards eigenen Firefox-Workaround
  (`AppWorkarounds.adjustInputType`: Webfelder mit `IME_MULTI_LINE` + `AUTO_CORRECT` bekommen
  `NO_SUGGESTIONS` und `WEB_EDIT_TEXT`). Jetzt hält der Snapshot auch `rawInputType`
  (`EditorInfo.inputType`), die Karte zeigt beide Zahlen und „Workaround der Tastatur“, das Urteil
  heißt `WORKAROUND_NO_SUGGESTIONS` mit dem Ausweg („Immer Vorschläge anzeigen“ an, „Nicht immer
  Vorschläge für Web-Editierfelder anzeigen“ aus); „App erlaubt Vorschläge“ folgt den Flags der App.
  P232 ergänzt.
- M1 (behoben): Alle Aufrufe von `LastField` laufen unter einem Sperrobjekt (`lock`) statt
  `@Synchronized` auf Klasse und Instanz gemischt.
- M2 (behoben): `capture` setzt `ownField` für Felder der eigenen Einstellungen; `onStrip` und
  `onStripView` zählen dann nichts, auch keinen Befehl (P236).
- M3 (behoben): `SuggestionStripView.reportToLastField` meldet Wörter, fremde Ansicht, Symbolleiste
  und Emoji-Reihe; `LastField` unterscheidet Chips der Tastatur von Pillen (Zwischenablage,
  Screenshot, Update, gemaltes Symbol, Autofill) und zählt verdeckte Leisten. Neue Urteile `PILL`,
  `WORDS_UNDER_TOOLBAR`/`_EMOJIS`, `STRIP_TOOLBAR`/`_EMOJIS`, `STRIP_NOT_CAPTURED`; „Alles an“ nur
  bei Wörtern oder leerer Leiste ohne Hindernis; das Ergebnis nennt eine verdeckte Leiste. Nicht
  erfassbar ohne Engine-Eingriff: ob hinter Chips oder Pillen Wörter bereitlagen (Zeile „Nicht
  erfasst“, P232).
- N1–N4, N6, N10 (behoben): Urteil und Ergebnis zuerst; die drei immer „aus“-Zeilen weg; „Immer
  Vorschläge anzeigen“ samt Web-Ausnahme als Zeile und im Urteil (`APP_NO_SUGGESTIONS_WEB` für
  Webfelder mit Ausnahme); eine scheiternde Wörterbuch-Prüfung ist „unbekannt“ (`mainDictionary`
  gibt `null`), nie „fehlt“; „Kopieren“ setzte `IS_SENSITIVE` (vom Lead zurückgenommen, siehe unten); jede Zeile mit
  `semantics(mergeDescendants = true)`, lange Werte (auf schmalen Bildschirmen schon mittlere) unter
  der Beschriftung (Breite über `LocalWindowInfo`, nicht `LocalConfiguration`, Lint). N5 (behoben):
  nur `SettingsValues.mIsLocked` (liest `isDeviceLocked` beim Feldstart; ein nicht entsperrter Nutzer
  ist auch gesperrt). N7: ANLEITUNG sagt, dass die Karte in Inkognito- und Nicht-Lernen-Feldern
  keinen Grund nennen kann. N6 vom Lead zurückgenommen: markiert legte `ClipGuard` die Kopie mit
  Zwischenablageverlauf als Geheimnis in den Tresor; sie ist zum Weitergeben da und enthält keinen
  Feldtext (nur App, Feldtyp, Zahlen), darum ohne `IS_SENSITIVE` wie vor Etappe 55.
- Engine-nah: `SuggestionStripView.kt` (keine der drei Engine-Dateien, `runCatching`); `LatinIME`,
  `InputLogic`, `RichInputConnection`, `PointerTracker` in dieser Nachprüfung unverändert.
- Tests (2026-11-15, `--max-workers=1 -Xmx1536m`): `:agent-core:test` 586 grün (`FieldReportTest`
  16, +2: Leiste verdeckt, Firefox-Workaround und Web-Ausnahme); `LastFieldTest` 9 grün (+1 aus
  23edd0e, +2: eigene Einstellungen zählen nichts, Firefox; Leistentest auf `onStripView`
  umgestellt); `DiagnoseScreenTest` 15 grün (+3: Firefox mit beiden Zahlen, verdeckte Leiste ohne
  „Alles an“, scheiternde Wörterbuch-Prüfung; Kopier-Test prüft Reihenfolge, fehlende Zeilen,
  damals `IS_SENSITIVE`, seit 82f85aa dessen Fehlen; zwei Erwartungen an geänderte Texte angepasst: die Zahlenzeile ist jetzt zwei
  Zeilen, der Satz zu `APP_NO_SUGGESTIONS` nennt den Ausweg); `*InputLogicTest` 268, nur der geerbte
  Fehler `insertLetterIntoWordHangulFails`. Lint (`:app:lintDebugNoMinify`, `--max-workers=1`): 0
  Fehler; die Warnung `ConfigurationScreenWidthHeight` danach behoben und Lint erneut gelaufen.
  `docs_sync --check` grün.
- Nicht gelaufen: volle Suite, Build, Gerätetest (echte Leiste in Firefox, Symbolleiste, Pillen,
  TalkBack, schmaler Bildschirm).

### Zweite Nachprüfung 55 (Prüfung zu 43dbb59 und 82f85aa, Lead, 2026-11-15)

- M-a (mittel, behoben): `hideWindow` klappte eine ausgeklappte Symbolleiste zu und meldete die Leiste
  danach als „Wörter“, bevor die Diagnose offen war; „Alles an“ statt „Wörter unter der
  Symbolleiste“. Eine Meldung ohne neuen Inhalt deckt jetzt nur zu, nie auf (P232); Test in
  `LastFieldTest.theStripCountsChipsAndTheCommandOfTheField` erweitert.
- M-b, N-a (behoben): FEATURES, ARCHITECTURE und VALIDATION sagen nicht mehr, dass „Kopieren“
  vertraulich markiert (82f85aa).
- N-b (bekannte Grenze, in P232): Firefox-Webfeld ohne `AUTO_CORRECT`, dem nur `WEB_EDIT_TEXT` die
  Autokorrektur nimmt, gilt als „App verlangt sie nicht“. N-c (seltene Upstream-Eigenheit:
  Inkognito umgelegt bei sichtbarer Pille) und N-d (Stil) so gelassen.
- Tests: `LastFieldTest`, `DiagnoseScreenTest` grün (siehe Build-Log für die volle Suite).

## Etappe 56 (Neue Builds sofort melden)

- Auftrag: Owner-Entscheidung vom 2026-11-15 (`docs/ROADMAP.md` → 56): Schalter, anfangs an;
  Prüfung beim Öffnen der Tastatur höchstens alle 15 Minuten; kein Hintergrund-Job alle 15 Minuten,
  kein Push.
- Neu: `C/UpdateOnOpenPolicy.kt` (15 Minuten, Verdopplung bis 4 h, ETag-Form), `A/updates/UpdateOnOpen.kt`
  (Bedingungen auf dem Hauptthread, Anfrage im Executor, Refresh der leeren Leiste). Geändert:
  `GitHubUpdateClient.releaseList(etag)` (`If-None-Match`, 304), `Updates.check` (ETag senden,
  304 behält das Ergebnis), `UpdateSettings` (`on_open`, `open_attempt_at`, `open_failures`,
  `etag`), `LastField.capture` (ruft zuerst `UpdateOnOpen.onStartInputView`) und
  `LastField.stripNeutral`, Seite Updates (Schalter „Neue Builds sofort melden“, Text je Zustand,
  Beschreibung ohne „nie beim Tippen“), `AndroidManifest.xml` (`ACCESS_NETWORK_STATE`). Fallstricke
  P237–P239.
- Haken: keine neue Zeile in `LatinIME.java`; die Zeile von 55 (`LastField.capture` in
  `onStartInputViewInternal`) startet die Prüfung. Der Refresh ruft das öffentliche
  `LatinIME.setNeutralSuggestionStrip`. `InputLogic`, `RichInputConnection`, `PointerTracker`
  unverändert.
- Neue Tests: `CT/UpdateOnOpenPolicyTest.kt` (5), `AT/UpdateOnOpenTest.kt` (7: eine Anfrage nur im
  Executor, Versuchszeit und gefundener Build gespeichert; 15 Minuten auch nach einem Neustart, die
  zweite Anfrage mit `If-None-Match` bekommt 304 und behält das Ergebnis; keine zweite laufende
  Prüfung; 429 verdoppelt, Erfolg setzt zurück; Überspringen bei Schalter aus, gesperrt in
  `SettingsValues` und live, Inkognito (Einstellung und `IME_FLAG_NO_PERSONALIZED_LEARNING`),
  Passwortfeldern, Datensparmodus, ohne Netz, ohne Feld; Netz- und Datensparabfrage mit den
  Robolectric-Schatten, Standardnetz nicht validiert; Schalter auf der Seite anfangs an, Text mit
  „höchstens alle 15 Minuten“, aus geschaltet gespeichert),
  `UpdateCheckTest.theETagIsStoredAndSentAndA304KeepsTheResult` (ETag gespeichert und gesendet, 304
  behält Build, Notizen, Version und ETag; 403 ohne Restkontingent und 429 = Rate-Limit, 403 sonst =
  Dienst, alle behalten den Stand; 304 nach Fehlschlag stellt den Status wieder her; neue Liste
  ersetzt den ETag; andere installierte Version sendet keinen; ungültiger ETag nicht gespeichert; 304
  ohne `If-None-Match` = Fehler; Download fragt ohne ETag),
  `InputLogicTest.updateChipAppearsAtOnceWhenTheCheckOnOpenFindsANewerBuild` (echte Leiste: Chip
  ohne weiteres Zutun; mit Wortvorschlägen kein Refresh, der Chip kommt mit der nächsten neutralen
  Leiste; gesperrt bis zur Antwort kein Chip). In
  `InputLogicTest.updateChipShowsOnlyOnTheNeutralStripWhileANewerBuildIsKnown` nur ein Kommentar
  ergänzt (die Assertion `checkedAt == 0` bleibt und gilt, weil die Prüfung beim Öffnen ohne
  validiertes Netz überspringt). Keine Assertion geändert oder entfernt.
- Gelaufen (2026-11-15, `--max-workers=1 -Xmx1536m`): `:agent-core:test` grün (591 Tests);
  `:app:testDebugUnitTest --tests '*Update*' --tests '*LastFieldTest' --tests '*DiagnoseScreenTest'`
  59 Tests, 58 grün (`UpdateCheckTest` 13, `UpdateOnOpenTest` 7, `UpdateChipTest` 3, `LastFieldTest`
  9, `DiagnoseScreenTest` 15, dazu passend `ForkUpgradeTest`, `CharArtWindowTest`,
  `SettingsSystemAreaTest`); rot: `UpdatePromptsTest.whatsNewDialogComesOnceThenTheAvailableOne`
  (Zeile 176: kein „Alle Notizen anzeigen“). Der Test liest die eingebetteten Notizen aus
  `release-notes/next.md` und erwartet mehr als sechs Blöcke; seit bf97a3a hat die Datei nur drei
  (mit dem Abschnitt „Nächster Build“ fünf). Derselbe Fehler vor und nach der Änderung an
  `next.md`; der Code dieser Etappe berührt Dialog und Notizen nicht; auf bf97a3a selbst nicht
  nachgeprüft.
  `*InputLogicTest` 269 Tests, nur der geerbte Fehler `insertLetterIntoWordHangulFails`. Lint
  (`:app:lintDebugNoMinify`, `--max-workers=1`): 0 Fehler; neu sind drei Warnungen `UseKtx` für die
  neuen Setter in `UpdateSettings.kt` (wie die bestehenden der Datei). `docs_sync --check` grün.
- Engine-nahe Änderung (Prüfer Pflicht): der Aufruf in `LastField.capture` (läuft in jedem
  `onStartInputView`) und der Refresh über `setNeutralSuggestionStrip`.
- Nicht gelaufen: volle Suite, Build, Gerätetest, echtes GitHub (ETag, 304, ob 304 wirklich nicht
  gegen das Limit zählt), echter Datensparmodus, Netzwechsel, Verhalten bei langsamem Netz auf dem
  Gerät.

### Nachprüfung 56 (Prüfung zu 5dc4016 und bcc46ad, Lead, 2026-11-15)

- Behoben in 42248cd:
  - Befund 1, mittel: FEATURES „Normales Tippen offline“ nennt jetzt die Update-Prüfung als einzige Ausnahme ohne Freigabe.
  - Befund 2, mittel: Ein 304 zählt bei anonymen Anfragen vermutlich doch gegen das Limit (P239).
  - Befund 3: `Updates.check` läuft unter einem Lock.
  - Befund 4: Vor den CE-Einstellungen wird nur `isUserUnlocked` geprüft; die Keyguard-Fragen kommen nach Schalter und 15 Minuten (P237).
  - Befund 7: Die IP-Adresse wird in App-Text, FEATURES und ANLEITUNG genannt.
  - Befund 8: BUILD sagt, welche Bedingungen nur für die Prüfung beim Öffnen gelten.
- Behoben in bcc46ad, Befund 9: `UpdatePromptsTest.whatsNewDialogComesOnceThenTheAvailableOne` lief auf `main` (bf97a3a) rot. Ursache waren die gekürzten Notizen, und `release-notes/**` startete keinen GitHub-Lauf. Der Test nimmt jetzt eigene lange Notizen (`notesForTest`); die echten Notizen prüfen weiter zwei Tests. `release-notes/**` startet den Lauf.
- So gelassen:
  - Befund 5: Ein kurzer Chip vor den ersten Wörtern ist nur auf dem Gerät sichtbar.
  - Befund 6: Es gibt keinen Test für `refresh` bei verdeckter Tastatur oder in einem anderen Feld. Die Prüfung im Code ist da.
- Tests:
  - Volle Agent-Suite auf bcc46ad: 1131 App-Tests, 0 Fehler.
  - Danach auf 42248cd: `:agent-core:test` 591 grün; `*Update*`, `*LastFieldTest` und `*InputLogicTest.update*` 46 grün.
  - Kein Gerätetest und kein Test gegen das echte GitHub.

## Etappe 57 (Name SecondHand)

- Auftrag: Owner, 2026-11-16: „Bitte benenne die App in SecondHand um, ändere das Logo.“ Nur der sichtbare
  Name ändert sich (Liste in `docs/ARCHITECTURE.md` → Grundlagen).
- Geändert: `english_ime_name`, die Fork-Texte (Diagnose-Kopf, Zeichen-Kunst, Update-Benachrichtigung,
  Screenreader-Dienst, je Englisch und Deutsch), neue Schlüssel `agent_spell_checker_service_name`,
  `agent_ime_settings`, `agent_android_spell_checker_settings` (`values{,-de}/agent_name_strings.xml`)
  statt der Upstream-Texte mit „HeliBoard“ (Manifest, `spellchecker.xml`, `SettingsActivity.kt`), die
  Namen in `app/src/debug{,NoMinify}/res/values/strings.xml` (ohne „Lab“), die Workflow-Namen und
  Release-Titel, `UpdateReleases` (neuer Name zuerst, alter als Rückfall), `USER_AGENT`
  `SecondHand-Updater`, Gradle-Ausgabename.
- Tests: `UpdateReleasesTest` neu: beide Namen, nur der alte, nur der neue, Paare nie gemischt,
  Prüfsumme mit dem Namen der anderen Datei abgelehnt. `UpdateCheckTest` neu: Release mit beiden Namen
  lädt unter dem neuen, nur alter Name wird weiter installiert, Prüfsumme der anderen Datei wird
  abgelehnt (`INVALID_RESPONSE`, wie jede Prüfsumme, die die geladene Datei nicht nennt), `User-Agent`.
  `ForkIdentityTest` neu: System-Namen sagen „SecondHand“ und nie „HeliBoard“, „Agent Keyboard“ oder „Lab“.
  Geänderte Erwartungen (Name geändert, Absicht gleich): `DiagnoseScreenTest` (Kopierkopf
  „SecondHand – Diagnose“), `ForkIdentityTest` (App-Label beginnt mit „SecondHand“).
- Ergebnis: `:agent-core:test` 595 grün; App-Tests `*Update*`, `*DiagnoseScreenTest`,
  `*SettingsStartScreenTest`, `*ForkIdentityTest`, `*SettingsSystemAreaTest`, `*InputLogicTest.update*`:
  82 grün; Lint ohne neuen Fehler; YAML beider Workflows gelesen und geparst.
- Nachprüfung 57 (Prüfer ohne mittleren oder hohen Befund): Speichervorschläge „SecondHand-workflows.json“, „-skill-keys.json“, „-<Gruppe>-profile.json“, „-Lichtmuster-….json“ (Import prüft keinen Dateinamen, Formate gleich; `RgbPatternEditorTest` angepasst), Zwischenablage-Label der Farbvorlage aus `english_ime_name`, ungenutztes `agent_ime_settings` und die wiederholten Spell-Checker-Namen in den Debug-Quellen entfernt, Kommentar in `SettingsSystemAreaTest`.
- Nicht geprüft: der Workflow selbst (läuft nur auf GitHub), ein echtes Update von Build 27 über die neue
  oder die alte Datei, die Namen in Androids Listen auf einem Gerät.

## Etappe 58 (Logo SecondHand)

- Auftrag: Owner, 2026-11-16, gleicher Satz. Entwurf des Leads: `docs/referenzen/logo/`.
- Neu/geändert: Vektor-Drawables `ic_launcher_foreground`, `ic_launcher_monochrome` (neu),
  `ic_launcher_background` (Verlauf), adaptive Symbole mit `monochrome`, zehn PNGs (48 bis 192 px) aus
  `tools/render_logo.js` (Playwright/Chromium, mittlere 72 × 72 des 108er Feldes, Rundung 18 % bzw. Kreis,
  transparent außen). Über-Bildschirm und Toast lesen `@mipmap/ic_launcher_round` und zeigen es damit mit.
- Sicht geprüft: `mipmap-xxxhdpi/ic_launcher.png` und `ic_launcher_round.png` angesehen: dunkles „S“ auf
  der weißen Taste, roter Umriss dahinter, nichts abgeschnitten, Ecken bzw. Kreis transparent.
- Test: `ForkIdentityTest.launcherIconResourcesResolve` (alle fünf Symbol-Ressourcen lösen auf, unter
  Robolectric SDK 28). Lint wie oben.
- Nicht geprüft: Aussehen auf einem Gerät (Launcher, runde Maske, Themed Icons Android 13+), die
  Vektor-Drawables wurden nicht gerendert (nur die PNGs aus den SVGs).
## Etappe 61 (Korrektur in Apps erzwingen)

- Auftrag: Owner, 2026-11-16: „In Insta-Privat-Chats gibt's keine Autokorrektur.“ (davor: „Stellenweise
  gibt's gar keine Vorschläge, Groß-/Kleinschreibung, Autokorrektur.“). Ursache vermutet, nicht geprüft:
  Instagram meldet sein Nachrichtenfeld mit `NO_SUGGESTIONS` und ohne `CAP_*`, vermutlich auch mit
  `IME_FLAG_NO_PERSONALIZED_LEARNING`; ohne Gerät sind die echten Flags unbekannt.
- Neu: `C/ForcedCorrection.kt`, `A/ForcedApps.kt`, `K/settings/screens/AgentForcedAppsDialog.kt`. Geändert: `FieldReport`
  (`Snapshot.Locked` statt `Hidden`, Felder ohne Lernen bleiben, `forced`/`appForced`, `Verdict.forced`/`learning`),
  `LastField`, `Diagnose`, `AgentDiagnoseScreen` (Knopf), `AgentAreaTypingScreen` (Zeile), Texte (Englisch, Deutsch).
  Upstream (Prüfer Pflicht): `InputAttributes.getImeOptions()`, `SettingsValues` (`mCorrectionForced`, zwei
  Formeln, `capsInputType`), `InputLogic.getCurrentAutoCapsState` (eine Zeile). `RichInputConnection`,
  `PointerTracker`, `LatinIME` unverändert. Fallstricke P254–P258.
- Geprüft (Robolectric, echte `EditorInfo` und `SettingsValues`): ein einzeiliges Feld mit
  `NO_SUGGESTIONS` ohne `CAP_*` in einer gelisteten App bekommt Vorschläge, Autokorrektur und Satzanfangs-Großschreibung,
  dasselbe Feld in einer anderen App nicht; `mInputType` und `isSameInputType` unverändert; abgeschaltete eigene
  Schalter gewinnen; jede ausgeschlossene Variation, die Aktion „Suchen“ und Nicht-Textklassen werden nicht erzwungen;
  Passwortfeld in einer gelisteten App bleibt `Password`; Listenänderung gilt ab dem nächsten Feldstart, eine
  geleerte Liste bleibt leer; über die Engine (`InputLogicTest`): erstes Zeichen und Satzanfang groß, der Tippfehler
  wird beim Leerzeichen korrigiert, in einer anderen App nicht. Karte: Erzwungen wird gezeigt (Urteil, Ergebnis), der
  Knopf schaltet die Einstellung und meldet „Gilt ab dem nächsten Feld.“, ein Feld ohne Lernen zeigt Merkmale und
  Urteil, aber keine App und keinen Knopf, Passwort nur „Passwortfeld“, gesperrt nur „Gesperrt: nichts gemerkt“.
  Einstellungen: Zeile „Korrektur in Apps erzwingen“ mit Liste und Entfernen.
- Geänderte Erwartungen (Absicht): `LastFieldTest.aPasswordOrIncognitoFieldReplacesTheFieldBefore` (Feld ohne
  Lernen war `Hidden(locked = false)`, ist jetzt ein `Field` ohne Paket), `DiagnoseScreenTest.incognitoAndALockedDeviceRememberNothing`
  (geteilt in drei Tests), `FieldReportTest.incognitoAndLockedRememberNothing` (Inkognito-Urteil gibt es nicht mehr),
  `aSnapshotHoldsNoTextOfTheField` (Hidden-Zeile durch Locked und die neuen Felder ersetzt; die Zeichenketten bleiben
  `packageName` und `languageTag`). Keine Assertion abgeschwächt.
- Gelaufen (2026-11-16, `--max-workers=1 -Xmx1536m`): `:agent-core:test` 599 Tests grün (neu
  `ForcedCorrectionTest` 6, `FieldReportTest` +2); `*LastFieldTest` 16 und `*DiagnoseScreenTest` 19 grün;
  `*InputLogicTest` 271 Tests, nur der geerbte Fehler `insertLetterIntoWordHangulFails`; `*Settings*` und `*Update*`
  190 Tests grün (darunter `SettingsTypingAreaTest` mit der neuen Zeile); Lint `:app:lintDebugNoMinify` 0 neue
  Fehler (284 Warnungen, 68 Fehler durch die Upstream-Baseline gefiltert); `docs_sync --check` grün. Keine volle
  Suite, kein Build.
### Nachprüfung 61 (Prüfer-Befunde, 2026-11-16)

- F1 (mittel): Die Prüfung in `RichInputConnection.setComposingText` bleibt samt `return false`; das Log nennt nur die Länge
  (Audit S1), ein Aufruf `LastField.onComposingRefused()` zählt den Fehlschlag je Feld (`Live.composingRefused`); die Karte hat die Zeile
  „App nahm getippten Text nicht sofort an“ und einen Urteilssatz. Der Fehlschlag selbst ist in Robolectric nicht herstellbar: Test
  (`LastFieldTest.theRefusalOfComposingTextIsCountedPerFieldWithoutText`, `DiagnoseScreenTest.aRefusedComposingTextShowsAsRowAndVerdict`,
  `FieldReportTest.aRefusedComposingTextIsNamedInTheVerdict`) treibt den Zähler direkt.
- F2: GO, NEXT und `IME_FLAG_FORCE_ASCII` sind ausgeschlossen (`ForcedCorrectionTest.loginFieldsAndAsciiFieldsNeverQualify`).
- F3: P257 und ANLEITUNG korrigiert (kein Paket, kein Name, aber „erzwungen: ja“ sichtbar).
- F4: `Field.fieldKey` (Hash mit Salz je Prozess) statt Paketvergleich (`aLanguageSwitchInAFieldWithoutLearningStillKnowsTheSameField`).
- F5: Voller Liste (50) sagt der Knopf „Liste voll“, Zustand unverändert (`aFullListRefusesTheAppAndSaysSo`).
- F6: Entfernen-Knöpfe mit TalkBack-Beschriftung „<App> entfernen“, „nicht installiert“ bei fehlenden Paketen (`theForcedAppsRowListsTheAppsAndRemovesThem`).
- Gelaufen (2026-11-17, über die Gradle-Sperre): `:agent-core:test` grün; `*LastFieldTest` 18, `*DiagnoseScreenTest` 21,
  `*SettingsTypingAreaTest` 10 grün; `*InputLogicTest` 275 Tests, nur der geerbte Fehler `insertLetterIntoWordHangulFails`
  (ein erster Lauf nach dem Merge mit Stage 60 hatte zusätzlich `typedWorkflowChoiceIsDroppedWhenTheEditorChanges` rot; allein
  und im zweiten vollen Lauf grün, also unbeständig, Ursache nicht gesucht). Lint 0 neue Fehler (278 Warnungen). `docs_sync --check` grün.

- Nicht geprüft: die echten Flags des Instagram-Chatfelds, ob Instagram im Feld überhaupt Composing-Text und
  Korrekturen annimmt, der Auswahldialog für Apps mit echtem Paketmanager (der Weg „Hinzufügen“ ist nur über
  `ForcedApps.add` getestet), TalkBack, jeder Gerätetest.

### Nachprüfung 61, zweite Runde (Prüfer-Befund M2 und kleinere Punkte, 2026-11-17)

- M2 (mittel): Gemessen vor der Änderung (`InputLogicTest`, gefälschter Editor in `Shadows.kt` mit den Modi `NORMAL`,
  `UPPERCASE`, `IGNORE_COMPOSING`; erzwungenes Feld von Instagram mit `NO_SUGGESTIONS`, getippt „hal“, Leerzeichen, „welt“):
  A normal „hal welt“; B (ändert den Composing-Text, Prüfung scheitert jedes Mal) „AL ELT“ (das erste Zeichen jedes Worts ging
  verloren); C (ignoriert Composing-Text, nimmt nur Festgeschriebenes) „al “. Nach der Änderung (`finishComposingText()` in
  `RichInputConnection.setComposingText` vor `return false`): A „hal welt“ (unverändert, Vorschläge und Autokorrektur gehen),
  B „HAL WELT“ (alle Buchstaben), C „al “ (nicht schlechter, nicht besser). Dasselbe mit „Immer Vorschläge anzeigen“ in einer nicht
  gelisteten App: normal „hal welt“, B „HAL WELT“. Tests: `InputLogicTest` `M2 …` (4).
- Kleinere Punkte: GO und NEXT nur in einzeiligen Feldern ausgeschlossen (`ForcedCorrectionTest.goAndNextOnlyExcludeSingleLineFields`,
  `theReasonIsNamed`); die Karte nennt den Grund (`aListedAppsExcludedFieldNamesTheReason`); der Urteilssatz zur verweigerten Eingabe sagt
  „nicht unverändert“ und was bleibt; der Zähler bleibt bei einem Neustart desselben Felds (`theRefusalCountSurvivesARestartOfTheSameFieldOnly`);
  „nicht gefunden“ statt „nicht installiert“; „Liste voll“ nur bei voller Liste.
- Nicht geprüft: ob echte Editoren (Instagram) sich wie B oder C verhalten, jeder Gerätetest.

## Etappe 60 (Satzsprache)

- Auftrag: `docs/ROADMAP.md` → 60 (Owner, 2026-11-16: „Englisch wird ins Deutsche übersetzt, auch wenn
  der Satz komplett in Englisch ist.“).
- Zuerst rot gesehen: mit der Regel abgeschaltet schlugen `InputLogicTest` „stage 60 English words stay
  in an English sentence“ („Name“ statt „name“) und „stage 60 works with Spanish as second language“ sowie die
  beiden `SuggestTest`-Fälle fehl; die Fälle mit deutschem Satz, Satzanfang und neutralen Wörtern blieben grün.
- Neue Tests: `SentenceLanguageTest` (4, rein), `SuggestTest` „stage 60“ (2: „fur“ mit festen Punkten und
  Beweis aus drei Wörtern, neutral, unbekannt, Satzanfang, mehr als drei Wörter, Spanisch),
  `InputLogicTest` „stage 60“ (3: englische Sätze „what is your name“, „i went to the bank“, „my new job“,
  „the cat has soft hand“; deutsche Sätze, einzelnes Wort, neutrales Wort davor, gemischter Satz,
  neuer Satz nach Punkt; Spanisch als zweite Sprache) mit echter Engine und Wortlisten.
- Geändert wurde keine bestehende Erwartung. Im Test-Helfer wurde `updateSuggestions` um den Parameter
  `real` erweitert (Standard unverändert).
- Gelaufen (2026-11-16, `--max-workers=1 -Xmx1536m`): `:agent-core:test` 595 grün; `*SuggestTest` 48,
  `*FieldCorrection*` 10, `*TypoMemory*` 12 grün; `*InputLogicTest` 273 Tests, Fehler nur der geerbte
  `insertLetterIntoWordHangulFails` (einmal zusätzlich `typedWorkflowChoiceIsDroppedWhenTheEditorChanges`
  bei Last durch parallele Läufe; allein wiederholt grün); `lintDebugNoMinify` ohne neue Fehler.
- Nicht geprüft: mit echten Wörterbüchern und auf einem Gerät (die Wortlisten nehmen nur das Öffnen der
  Wörterbücher vor, echte Bewertungen von „fur“ → „für“ und die Bewertung mehrsprachiger Sätze stehen aus);
  der Fall „fur“ → „für“ in `InputLogicTest` (die Wortlisten werten das genaue Wort höher, P253); Engine-Review
  der Änderungen an `Suggest.kt` und `DictionaryFacilitatorImpl.kt`.
### Nachprüfung 60

- Befund 1: Das Tor der Regel hing am ersten Treffer des getippten Worts (`typedInfo`), der ein Eintrag aus Verlauf, Kontakten oder
  persönlichem Wörterbuch sein kann. Jetzt fragt `Suggest` den Facilitator (`mainLocalesKnowing(getippt)`): eine andere Sprache kennt
  es, die der Korrektur nicht. Neue/angepasste Tests: `SuggestTest` „stage 60 a typed word…“ (Verlaufseintrag ohne Locale als erster
  Treffer bleibt geschützt; ein Wort, das beide Hauptwörterbücher kennen, bleibt unberührt), `InputLogicTest` „stage 60 an English
  keyboard keeps German words in a German sentence“ (beide Richtungen, echter Facilitator mit Wortlisten). Nicht möglich: echtes
  Verlaufswörterbuch der englischen oder deutschen Gruppe (kein native Code in Robolectric), darum nur mit festen Ergebnissen.
- Befunde 2 bis 5: Ende von `guardAllows` aufgeräumt (kein Verhalten geändert), Docs ergänzt (Komma, ein deutsches Wort,
  nur zweite Sprachen, beide Richtungen, gelernte Tippfehler, ehrliche Prüfangabe zu „fur“).

### Nachprüfung 60, zweite Runde

- Befund 1 (dritte Sprache): `sentenceIsOfOtherLanguage` zählt ein voriges Wort nur als Beweis für die andere Sprache, wenn eine Sprache
  es kennt, die auch das getippte Wort kennt. Gewählt „mindestens eine“ statt „nur solche“: Ein Wort für Englisch und Spanisch spricht
  für Englisch und gegen Deutsch. Test `InputLogicTest` „with three languages…“ („what is your hand“ bleibt, „gracias por tu hand“ → „Hand“,
  „gracias por tu mesa“ bleibt, „what is your mesa“ → „Mesa“), `SuggestTest` „stage 60 the gate“. Geänderte Erwartung: keine.
- Befund 2 (Locale): Gruppe und Wörterbücher entstehen mit demselben `Locale`-Objekt (`DictionaryFactory.getDictionary(file, locale)`, auch bei
  einer allgemeineren Wörterbuchdatei), `equals` genügt; kein Code geändert. Test „subtypes with a region“ (`de-CH` mit `en-GB`, `en-GB` mit `de-CH`).
- Befund 3 (geschlossenes Wörterbuch): im Java-Pfad nichts, das wirft (`tryLock`, Zeiger 0, nativ `NOT_A_PROBABILITY`); kein `try/catch`. Nicht
  getestet: ein Wörterbuch, das während der Abfrage auf einem anderen Thread geschlossen wird.
- Befund 4 (Tests): `SuggestTest` „the gate“ (nur Sprache der Korrektur kennt das Wort, kein Wörterbuch kennt es, Korrektur ohne Locale),
  `InputLogicTest` „a typo in an English sentence…“ (Tippfehler wird korrigiert; deutscher Satz mit englischem Lehnwort, auch Großschreibung),
  „mainLocalesKnowing asks the main dictionaries“ (echter Facilitator: wie getippt, klein, Sperrliste, fehlendes Wörterbuch, leerer Facilitator).
- Befund 5 (Docs): P250, P251, ROADMAP, FEATURES berichtigt.

## Etappe 59: KI mit höheren Grenzen (Lead und Builder, 2026-11-16)

- Anlass: Owner-Meldung „KI hat ein Zeichenlimit.“; Owner nutzt OpenAI und Gemini, bei `@ki` verschwand
  der Chip nach 5–6 Zeilen (200-Zeichen-Grenze).
- Gebaut: `@ki`/`@translate` bis 2000 Zeichen und über mehrere Zeilen (`aiArguments`, `LONG_LOOKBACK`,
  `KeyboardCommands.readLength`/`longRun`, P244, P247); Auswahl 32.768, Ergebnis 65.536, Workflow-Texte
  131.072; `ModelBudget.outputTokens` und `CUT_OFF` (P245); Zeiten 120/150/310 s (P246); „Never translate“ (P248).
- Tests (neu): `ModelBudgetTest`, `CommandSyntaxTest` (2000 Zeichen, Zeilen, unveränderte Grenzen),
  `AiTextActionTest` (Sprachregel), `StyledTranslationTest` (mehrzeiliger Text, einzeiliger Stil),
  `LongTextBudgetTest` (Anfragekörper mit skalierten Tokens für OpenAI, Gemini, Anthropic, abgeschnittene
  Antworten aller drei, Gemini-Thoughts und -Sperren, Client- und Transport-Zeitlimits, Abbruch des echten
  Calls über `ApprovedActionRunner.cancel`), `LongCommandTest` (zwei Absätze behalten den Chip, ein
  Zeilenumbruch beendet jeden anderen Befehl, Enter, Zählung der Editor-Lesevorgänge beim Tippen: nie mehr
  als 520 Zeichen außer während eines aktiven KI-Arguments, Ende des Zustands bei Löschen, Schreibmarke,
  Auswahl, Feldwechsel).
- Absichtlich geänderte Erwartungen: Grenzzahlen in `EditorPolicyTest`, `InsertionAnchorTest`, `ToolTest`,
  `QuestionCaptureTest`, `WorkflowTest`, `AndroidEditorAdapterTest`, `DictationSessionTest` (8192/16384
  auf 32768/65536 skaliert, gleiche Assertionen); `OpenAiProviderTest` und `MoreProvidersTest`
  (Ergebnislänge 65537; abgeschnittene Antworten sind `CUT_OFF` statt `TOO_LARGE`);
  `TranslateCommandTest` (2000 statt 500; `@ki` 2000); `StyledTranslationTest` (ein Zeilenumbruch im
  Text ist erlaubt statt abgelehnt).
- Lauf: `:agent-core:test` 601 Tests grün (vorher 591). App-Tests des Bereichs (`*Provider*`, `*Cloud*`,
  `*Approved*`, `*Workflow*`, `*KeyboardCommands*`, `*CommandSystem*`, `*MoreCommands*`, `*Translate*`,
  `*AskCommand*`, `*SnipCommand*`, `*AndroidEditorAdapter*`, `*DictationSession*`, `*JournaledModelCall*`,
  `*InputLogicTest`, dazu die neuen) 497 Tests, nur der geerbte Fehler `insertLetterIntoWordHangulFails`.
  Hinweis: `LongTextBudgetTest` darf `CloudHttpClient.client` nicht anfassen (`InputLogicTest` prüft, dass
  der Client nie initialisiert wurde); der Test liest `CloudHttpClient.newBuilder()`.
- Nicht geprüft: echte Anfragen (OpenAI, Gemini, Anthropic), Gemini-Vertrag gegen die Referenz (Host aus
  der Umgebung nicht erreichbar), Gerät (lange Texte tippen, Zeit der Binder-Antwort für 32.768 Zeichen,
  Chip-Verhalten bei vielen Zeilen), ob die Sprachregel das Problem „Englisch kommt deutsch zurück“ löst.
- Engine-nahe Änderung (Prüfer Pflicht): in `LatinIME.tryShowCommandChips` das Argument der Leselänge.

### Nachprüfung 59 (Prüfung des Leads, 2026-11-16)

- F1 (mittel): ein angefangener Name (`@`, `@t`) oder ein anderer Befehl mitten in einer langen Frage
  beendet das lange Lesefenster nicht mehr; ein zweites `@ki` darin übernimmt nur, wenn das äußere nicht
  mehr steht (`trackLong`, `check`). Test: `aStartedNameOrAnotherCommandInsideALongQuestionDoesNotEndIt`.
- F2 (mittel bis niedrig): Auswahl und Schreibmarke vor dem Anfang machen den Zustand nur ruhend; `load`
  behält ihn im selben Feld (`FieldKey`), verwirft ihn in einem anderen. Geändert: der Test, der „kommt nicht
  von selbst zurück“ festhielt, prüft jetzt das Gegenteil (`aSelectionOrACursorInFrontOfTheCommandOnlyMakesItDormant`,
  `theSameFieldRestartedKeepsTheCommandAnotherFieldDropsIt`).
- F3 (mittel): Ausgabetoken mindestens 8192 für alle drei Anbieter, höchstens 16384; `@ki` und Panel-Frage haben
  eine eigene Abschneide-Meldung (`agent_cloud_cut_off_ask`, `agent_command_ai_cut_off_ask`).
  Geändert: `ModelBudgetTest` und `LongTextBudgetTest` (Untergrenze 8192 statt 4096; OpenAI 5 Zeichen = 8192).
- F4 (niedrig): `ExecutionPolicy.insertDenial` erlaubt bis `maxResultChars`; geändert in `InsertionAnchorTest`
  (65.536 erlaubt, 65.537 `TOO_LARGE` statt 32.769).
- F7: `KEEP_LANGUAGE` nur in CORRECT und REPHRASE, `KEEP_MAIN_LANGUAGE` in SUMMARIZE, REPLY, ANALYZE
  (`AiTextActionTest` angepasst).
- Zwei Leerzeilen beenden die Frage (`CommandSyntax.endsQuestion`, Tests in `CommandSyntaxTest` und
  `LongCommandTest`); Hinweis-Chip über 2000 Zeichen; P244 und ROADMAP korrigiert.

### Nachprüfung 59, zweite Runde (Prüfung des Leads, 2026-11-17)

- M1 (mittel): Enter in einer laufenden `@ki`/`@translate`-Frage führt die Editor-Aktion des Feldes nie aus
  (`KeyboardCommands.holdsEnterForQuestion`): Mehrzeilenfeld = Zeilenumbruch über `LatinIME.onTextInput`,
  sonst nichts plus Toast; ohne Aktion bleibt der Zeilenumbruch der Engine. Tests: `InputLogicTest`
  `enterInsideAKiQuestionNeverPerformsTheFieldsEditorAction` und `enterKeepsTodaysBehaviourWithoutAQuestion`
  (neu im Testgerüst: `ShadowInputMethodService.editorActions`, `currentActionLabel`; `performEditorAction`
  zeichnet auf statt `TODO` zu werfen).
- M3 (mittel): 64 Zeichen Luft beim Lesen (`START_SLACK`), Neuverankerung über den gefundenen Anfang.
  Test `textDeletedInFrontOfALongQuestionDoesNotLoseIt` (1, 3, 40, 64 gelöscht: Chip da; Einfügen davor;
  mehr als die Luft: Zustand endet, in P244 dokumentiert). Geändert: Erwartungen der Lesefenstergröße in
  `LongCommandTest` (+64).
- Klein: Hinweis „Zu lang“ nach dem Rückgängig-Chip; eigene Texte für `INVALID_REQUEST` (Anbieter hat die
  Anfrage abgelehnt, Modellname und Ausgabegröße prüfen) und für eine abgeschnittene `@translate`;
  `AiTextActionTest` pinnt beide Sätze wieder als Literale; Docs (Überschrift „KI mit höheren Grenzen“,
  Hinweis-Chip, Einfügegrenzen, P244 mit den zwei weiteren Fällen) korrigiert.

## Etappe 62 (ausgelieferte Variante ohne Debug-Modus)

- Auftrag: Prüfung des Leads vom 2026-11-16 und Bericht des Owners („stellenweise Performance-
  Probleme“). Nichts wurde auf einem Gerät gemessen.
- Befund: Die Variante `debugNoMinify` war `isDebuggable = true`; `BuildConfig.DEBUG` schaltete
  `Defaults.PREF_DEBUG_MODE` ein (Wörter im Logcat, fünf Ausnahmen bei Auffälligkeiten) und setzte
  `GET_SUGGESTED_WORDS_TIMEOUT` auf 500 ms. Alle Stellen mit `BuildConfig.DEBUG`: `Constants`,
  `Defaults`, `App`, `SettingsActivity` (Absturzberichte), `AgentAreaSystemScreen`, `AboutScreen`,
  `AdvancedScreen`, `DebugScreen`; Beschreibung in `docs/ARCHITECTURE.md` → P259. Keine musste
  geändert werden: jede Stelle liest `BuildConfig.DEBUG` oder die gespeicherten Schalter, und die Debug-
  Einstellungen bleiben über fünf Tipps erreichbar.
- Geändert: `isDebuggable = false` für `debugNoMinify` (Kommentar nennt, was bleibt), `A/DebugModeReset.kt`
  (einmaliger Rückschritt, Aufruf in `AppUpgrade`), zwei Diagnose-Zeilen und deren Texte.
- Tests: `ForkUpgradeTest` neu: gespeichertes „an“ wird beim Update einmal „aus“ und bleibt danach an,
  wenn der Owner es wieder einschaltet; „aus“ und nicht gesetzt bleiben; eine frische Installation
  zählt als erledigt. `DiagnoseScreenTest.theAppRowsProveWhetherTheAppIsDebuggableAndDebugModeIsOn`
  (beide Zustände, Seite und kopierter Text).
- Ergebnis: `:agent-core:test` 595 grün (vor Etappe 63); `*ForkUpgrade*` 7 grün (drei neu),
  `*DiagnoseScreenTest` 16 grün (einer neu), Lint (`python3 tools/dev.py lint`) grün. Lokaler Build
  (`python3 tools/dev.py build`, 11 Minuten) bestanden; `aapt2 dump badging` der APK: Paket
  `dev.personal.agentkeyboard.debug`, Versionscode 1 (lokal ohne `AGENT_VERSION_CODE`), Version 0.1.0,
  keine Zeile `application-debuggable`. Die lokale APK trägt den Debug-Schlüssel (nur zum Prüfen).
- Nebenwirkung gefunden und behoben: Eine nicht debuggable Variante lässt `assemble` die Aufgaben
  `lintVital…` laufen (eine Minute mehr, zweites Lint-Urteil bei jedem Build; sie fanden nichts).
  `lint { checkReleaseBuilds = false }` schaltet sie ab (`--dry-run` zeigt keine `lintVital`-Aufgabe mehr);
  das volle Lint läuft weiter über `lintDebugNoMinify`.
- Nicht geprüft: Geschwindigkeit auf einem Gerät, die Diagnose-Zeilen auf dem Gerät, ein echtes Update
  mit gespeichertem Debug-Modus.

### Kontrolle des Leads 62 (2026-11-16)

- Fund beim Vergleich der APKs: Die native Bibliothek `libjni_latinime.so` (arm64) ist in Build 27
  2.025.400 Bytes groß, im lokalen Build dieser Etappe 1.347.040; der Codeabschnitt `.text` 962.692
  gegen 647.508 Bytes (`llvm-readelf -S`). Ursache: AGP übersetzt den nativen Teil einer debuggable
  Variante mit `NDK_DEBUG=1` (ohne Optimierung). Nachgewiesen mit
  `:app:configureNdkBuildDebug[arm64-v8a]` (Variante `debug`, debuggable: `NDK_DEBUG=1`) und
  `:app:configureNdkBuildRelease[arm64-v8a]` (jetzt `debugNoMinify`: `NDK_DEBUG=0`), jeweils aus
  `android_gradle_build.json`. Bis Build 27 lief die Wörterbuchsuche also unoptimiert.
- Die lokale APK (`tools/dev.py build`) trägt die native Bibliothek nur für arm64 (so gewollt,
  `--abi`); der Workflow baut alle vier ABIs wie bisher.
- Nicht geprüft: wie viel schneller die Vorschläge auf dem Telefon dadurch werden.

## Etappe 63 (Release scheitert laut)

- Auftrag: Prüfung des Leads vom 2026-11-16.
- Geändert: `agent-apk.yml` (Prüfschritt, Tor für Tests, Pflicht-Token, Zurücklesen, erneuter Lauf,
  `-Xmx3g`), `agent-tests.yml` (Pfade, Job `build`, exakte Baseline, Mindestzahlen),
  `build-test-auto.yml` (nur von Hand), `app/build.gradle.kts` (Besitzer-Schlüssel ohne gültige
  `AGENT_VERSION_CODE` bricht ab).
- Test: `WorkflowContractTest` (agent-core) liest `agent-apk.yml` als Text: Tag und Namen gegen
  `UpdateReleases`, Repository, Zertifikat gegen `docs/BUILD.md`, kein `|| true` an `apksigner`, kein
  stiller Abbruch ohne Token.
- Ergebnis: `:agent-core:test` 601 grün (595 bisherige, sechs neue in `WorkflowContractTest`); Lint
  (`python3 tools/dev.py lint`) grün (277 Warnungen, 5 Hinweise, 68 durch die Baseline gefiltert).
- Geprüft (Stand des Builders, 518f9b0): YAML aller drei geänderten Workflows geparst, die
  Shell-Blöcke einzeln mit `bash -n` gelesen, die Pfadauswertung des Tests-Tors lokal mit `git log`
  ausgeführt. Das Tor und das Zurücklesen hat der Lead danach umgebaut (nächster Abschnitt).
- Nicht geprüft: jeder Workflow selbst (läuft nur auf GitHub), das Zurücklesen, ein erneuter Lauf mit
  `--clobber`.

### Kontrolle des Leads 63 (2026-11-16)

Der Lead hat `agent-apk.yml` Zeile für Zeile gelesen und die Schritte lokal mit den echten Werkzeugen
durchgespielt. Drei Fehler gefunden und behoben, bevor der Workflow je lief (die ersten drei Punkte;
die übrigen sind Prüfungen):

- Tag-Suche: `gh api …/git/ref/tags/<tag> --jq … || true` gibt für ein fehlendes Tag den Fehlertext
  auf der Standardausgabe aus (mit einem echten Aufruf nachgestellt). Jeder neue Build wäre mit „tag
  already exists“ gescheitert. Jetzt `git ls-remote --tags` (leer = kein Tag).
- Test-Tor: Es verlangte einen grünen Lauf genau für den letzten Commit, der die getesteten Pfade
  geändert hat. Ein Push startet die Tests aber nur für seinen neuesten Commit, und der ist oft ein
  Merge- oder Docs-Commit: das Tor hätte geprüfte Builds blockiert. Jetzt zählt jeder grüne Lauf, dessen
  Commit in den getesteten Pfaden gleich ist. Lokal mit einem Ersatz für `gh` nachgestellt, vier
  Fälle: nur ein älterer grüner Commit mit anderem Stand → scheitert; grüner Lauf für denselben Commit
  → besteht; Docs-Commit über einem grünen Commit → besteht; kein grüner Lauf → scheitert.
- Zurücklesen: Die anonyme Abfrage der Release-Liste kann auf den geteilten Adressen der Runner am
  Ratenlimit scheitern (403/429); dann fragt der Schritt mit dem Token des Laufs nach. Neu: beide
  APK-Dateien und ihre `.sha256` werden ohne Token geladen und verglichen. Lokal nachgestellt mit einem
  Ersatz für die Liste und den echten öffentlichen Dateien von Build 27: besteht; falsche Prüfsumme
  → scheitert; fehlendes Asset → scheitert nach sechs Versuchen.
- Prüfschritt mit `apksigner` und `aapt2` (Build-Tools 36.0.0) lokal ausgeführt: gegen die vom
  Owner-Schlüssel signierte APK von Build 27 stimmt das Zertifikat mit `OWNER_CERT_SHA256` überein,
  Paket und Versionscode werden richtig gelesen, und der Schritt stoppt wie gewollt bei „debuggable“
  (Build 27 war es noch); falscher Versionscode → stoppt; lokale APK aus Etappe 62 (Debug-Schlüssel,
  nicht debuggable) → stoppt am Zertifikat, mit ihrem eigenen Zertifikat als Sollwert läuft der
  Schritt durch und schreibt vier Dateien, jede Prüfsumme nennt ihre Datei.
- Mindestzahlen in `agent-tests.yml` auf Werte aus dem grünen Lauf 82 gesetzt (agent 1600 von 1788,
  upstream 1330 von 1477).
- Nicht geprüft: der Workflow selbst auf GitHub (erster echter Lauf ist der nächste Test-Build), die
  echte Abfrage der Release-Liste (aus dieser Umgebung nicht erreichbar), `gh run list`, ein erneuter
  Lauf mit `--clobber`, das Verhalten auf `main` (erst beim geprüften Build).

### Nachprüfung 62/63 (Prüfer-Befunde zu 911f8a0, 2026-11-17)

Der Prüfer hat nur gelesen: nichts Schweres, vier mittlere, zehn niedrige Befunde. GitHub-Lauf 83 auf
`911f8a0` war in allen vier Jobs grün (agent, upstream, lint, build): der neue Job `build`, die
Zusammenfassung und die Mindestzahlen funktionieren dort.

Vom Lead sofort behoben (Workflow), jeweils lokal nachgestellt:

- Pfadliste von `agent-tests.yml` um `docs/BUILD.md` (der Vertragstest liest dort das Zertifikat) und
  `gradlew*` ergänzt. Nachgestellt: ein Commit, der nur `BUILD.md` ändert, über einem grünen Commit
  gilt nicht mehr als getestet.
- Der Test-Nachweis scheitert laut, statt weniger zu prüfen: Pfadzeile mit Kommentar oder `!` und ein
  Pfad ohne Datei brechen ab. Nachgestellt mit einem Tippfehler (`upstream.lok`) und einem Kommentar
  hinter dem Pfad; die vier Fälle von vorher weiter richtig.
- Tag-Suche auch für annotierte Tags (zweites Muster `…^{}`). Geprüft gegen das echte Repository
  (`build-27` → `585bbb8`, fehlendes Tag → leer) und gegen ein lokales Repository mit leichtem und
  annotiertem Tag.
- Wiederholter Lauf veröffentlicht einen stehen gebliebenen Entwurf (`gh release edit --draft=false`,
  privat mit `--prerelease`). Nicht nachstellbar (kein Zugriff auf `gh` gegen GitHub von hier).
- Schlüsseldatei wird auch nach gescheitertem Build gelöscht (`trap`). Nachgestellt mit einem
  scheiternden Ersatz für `gradlew`: Datei weg, Ausstiegscode bleibt der des Builds.
- Zurücklesen mit den Grenzen der App: genau ein Asset je Name, plausible Größe, kein Entwurf.
  Nachgestellt: gültig → besteht; doppeltes Asset, 130 MB, leere Prüfsumme, Entwurf → scheitert.
- Der Prüfschritt gibt das Zertifikat im Log aus (die Doku sagte das schon); der Branchname kommt über
  `env` in den Release-Titel.

An den Builder zurückgegeben (Doku und Vertragstest, kein Verhalten): P259 nennt nicht alle Stellen,
die am Debug-Modus hängen (u. a. `SubtypeSettings` entfernt bei ausgeschaltetem Debug-Modus eine
defekte aktivierte Sprache, statt nur einen Hinweis zu zeigen; langes Drücken auf einen Vorschlag zeigt
nicht mehr die Wörterbuchquelle; Touch-Protokoll und Zeitmessung in `PointerTracker`/`InputLogic`
sind aus) und zählt vier statt fünf Ausnahmen; `WorkflowContractTest` prüft an drei Stellen weniger,
als sein Name sagt.

Bewusst nicht geändert: Ein öffentliches Release gleicher Nummer mit anderer Prüfsumme wird weiter
ersetzt (Warnung); davor schützt die Tag-Prüfung des privaten Repositorys, Laufnummern wiederholen
sich nicht. Das Fenster des Test-Nachweises bleibt bei den letzten 100 Läufen.

### Nachbesserung 62/63 durch den Builder (2026-11-17)

- P259 vervollständigt (Stellen aus dem Code gelesen, Zeilen dort): `SubtypeSettings.kt:262/:273`,
  `SuggestionStripView.kt:475`, `SuggestedWords.java:156`, `FoldableUtils.kt:142`,
  `PointerTracker.java:55`, `MainKeyboardView.java:852`, die Zeitmessung und der `revertCommit`-Aufruf an
  die App in `InputLogic.java`, die reinen Logs. Die Zahl der Ausnahmen ist fünf, nicht vier
  (`InputLogic.java:1149`, `:2220`, `:2225`, `WordComposer.java:233`, `LatinIME.java:1044` als
  `NullPointerException`); korrigiert in P259, `docs/BUILD.md`, `docs/ROADMAP.md`, dieser Datei und im
  Prüfbericht.
- `WorkflowContractTest`: neu geprüft werden die vier Dateien in beiden Veröffentlichungsschritten
  (`FILES`-Zeile zweimal, jeder `gh release create`/`upload` mit allen vier), das URL-Muster des
  Zurücklesens (Python und Shell) gegen `UpdateReleases.downloadUrl`, die Größengrenzen gegen
  `MAX_CHECKSUM_BYTES` und `MAX_APK_BYTES`, die Sicherungen des Tors (`git ls-remote --tags origin`, kein
  `git/ref/tags`, `agent-apk.yml` und `docs/BUILD.md` in den Pfaden von `agent-tests.yml`). Die zweite
  Zusicherung von `theWorkflowPublishesInTheRepositoryTheAppAsks` verglich zwei Texte aus denselben Teilen
  und ist ersetzt. `UpdateCheckTest` prüft, dass der Workflow dieselbe Liste (`per_page=10`) abfragt wie
  die App. `ForkUpgradeTest` prüft, dass der Rückschritt `DebugFlags.DEBUG_ENABLED` ausschaltet.
- P263: Mindestzahlen auf die Werte des Leads (1600/1330) angepasst, sonst keine Abweichung der Doku vom
  Workflow gefunden.

### Erster echter Lauf des Release-Workflows (Test-Build 28, 2026-11-17)

- Lauf 28 von `agent-apk.yml` auf dem Arbeitsbranch (`c64f0d7`), 7,5 Minuten, erfolgreich: Bau,
  Prüfschritt und privates Vorab-Release. Die Schritte für `main` (Test-Nachweis, öffentliches
  Release, Zurücklesen) liefen dabei nicht; ihr erster echter Lauf ist der geprüfte Build.
- Vom Lead an der geladenen Datei nachgeprüft (`SecondHand-build-28.apk`, 34,1 MB statt 42,2 MB bei
  Build 27): Prüfsumme stimmt, die `.sha256` des alten Namens nennt den alten Namen mit derselben
  Summe; Zertifikat ist das des Owners; Paket `dev.personal.agentkeyboard.debug`, Versionscode 28,
  Name „SecondHand“; keine Zeile `application-debuggable`; native Bibliothek für alle vier ABIs,
  arm64 1.347.040 Bytes (optimiert, wie lokal); die eingebetteten Notizen sind die des Commits.
- Davor: lokale Agent-Suite auf `affc62b` 1184 Tests, Kern 626, alles grün; GitHub-Lauf 84 auf
  `affc62b` in allen vier Jobs grün. `c64f0d7` ändert danach nur die Notizen.
- Nicht geprüft: Installation und Verhalten auf einem Gerät.

### Abschlussprüfung Runde 1 (Prüfer zu c6e5299, 2026-11-17)

Ein Prüfer hat die drei Änderungen nach der letzten Nachprüfung gelesen (nur gelesen, kein Lauf):
`RichInputConnection.setComposingText` mit `finishComposingText()` vor `return false` (4145e83), Enter
in einer KI-Frage und 64 Zeichen Luft beim Lesen (9438147), dritte Sprache in
`Suggest.sentenceIsOfOtherLanguage` (e05788b). Urteil: nichts Schweres, nichts Mittleres, vor dem
Build nichts zwingend zu beheben.

- `setComposingText`: Die Zwischenspeicher bleiben stimmig, der Schreibmarken-Vorbehalt des
  Upstream-TODO in `finishComposingText` trifft hier nicht zu (die Schreibmarke steht hinter dem
  Wort), kein Aufrufer verlässt sich nach `false` auf einen offenen Composing-Text, normale Felder
  sind nicht berührt. Offen: Ein Editor, der Composing-Text gar nicht annimmt, verliert weiter
  Zeichen (P255, Anleitung und Notizen sagen das jetzt).
- Enter: gehalten nur, solange die Frage erkannt wird; Leerzeichen vor dem Umbruch im Zustand
  PHANTOM; „@ki“ mit Text als normale Nachricht hält Enter fest (P247, Anleitung).
- `Suggest`: für zwei Sprachen unverändert, für drei entfällt der Fehlalarm durch die dritte Sprache.
- Niedrige Befunde in den Docs berichtigt (dieser Commit); der Code blieb, wie er geprüft wurde.
- Tests des Endstands: lokal `:agent-core:test` 630 und die Agent-Suite 1187 Tests ohne Fehler
  (Code-Stand `c6e5299`; das lokale Lint lief wegen des Zeitlimits des Laufs nicht mehr). GitHub-Lauf 90
  auf `ff741cd` (danach nur noch der Notiztext geändert) in allen vier Jobs grün: Agent, Upstream,
  Lint, Build. Kein Gerätetest, kein echter KI-Aufruf.
## Etappe 70 (Aussehen und Gefühl)

- Auftrag: `docs/PRUEFBERICHT-2026-11-16.md` Abschnitt 7 (A1 bis A6), S13 und Z6. Nichts davon auf einem Gerät
  geprüft; alles nur in Robolectric.
- A1: `RgbLightingRenderTest.noFramesWhileAnOverlayCoversTheKeysAndTheyRunAgainAfterwards` öffnet nacheinander
  Panel, Rad, Rechner, Zeichen-Kunst und Menü in einem echten `AgentKeyboardFrame`: Modus `PAUSED`, keine
  angeforderte Bildfolge (auch nach 200 ms nicht), nach dem Schließen `RUNNING` mit Bildanforderung; zwei
  Überlagerungen zugleich; ein abgehängter Frame setzt den Zustand zurück.
- S13: `aPainterThatThrowsSwitchesTheLightOffForTheSessionAndShowsOnlyTheClass` (eine `Key`-Attrappe wirft in
  `beginKey`): kein Durchschlagen, Klassenname gemerkt, Painter inaktiv, Licht aus, Painter am View entfernt,
  keine neue Painter-Instanz, Diagnose-Zeile mit Klasse und ohne Meldung.
- A4: `colourFiltersAreCachedByColourAndBounded` (gleiche Instanz je Farbe, höchstens 64, gezeichnetes Bild füllt den Zwischenspeicher).
- A3: `CharArtWindowTest.theLivePreviewIsMadeInTheBackgroundAndFollowsTheFinger` (mitten im Strich bleibt die Vorschau im
  Hauptthread leer, das Hintergrundergebnis erscheint, folgt dem Finger, das Loslassen liefert das endgültige Bild und
  kein spätes Hintergrundergebnis überschreibt es).
- A5: `FlatMenuTest.theTickerStopsAfterAFewRuns` (Wiederholungen 1 bis 5, tatsächlich 3).
- A6: `FlatPanelTest.theLoadingPulseStopsWhileThePanelIsClosedAndResumesWhenItIsShownAgain` über den Test-Zugriff
  `pulseScheduled` (der erste Entwurf, der die Warteschlange der Schleife las, war zu fragil: andere Aufgaben standen darin).
- A2 (nicht nachgestellt): Die drei Tests `AgentSpaceGestureTest.cancelledSideSwipeOnSpaceLeavesNoStateAndTheNextTapTypes`,
  `cancelledVerticalSwipeOnSpaceLeavesNoStateAndTheNextTapTypes` und `cancelledOneShotSwipeOnSpaceLeavesNoStateAndTheNextTapTypes`
  schicken Down, Move (seitlich, senkrecht, einmalige Aktion Rad), dann `ACTION_CANCEL` über den echten `PointerTracker`. Sie prüfen
  `mKeySwipeAllowed`, `sInKeySwipe`, `mInHorizontalSwipe`, `mInVerticalSwipe`, `mIsInDraggingFinger`, bei der seitlichen Wischgeste genau einmal
  `onEndSpaceSwipe`, und dass der nächste Tipp genau einen Leerschritt eingibt. Sie bestehen ohne Änderung an `PointerTracker` (die Nachprüfung unten fand den verwandten Fall nach einem Langdruck und änderte ihn)
  (`onCancelEvent` → `releaseAllPointers` → `onUpEventInternal` setzt die Flags zurück, P289). Der Befund gilt daher als
  „in Robolectric nicht nachgestellt“; ein echtes Gerät (mehrere Zeiger, Abbruch durch das System) könnte sich anders verhalten.
- Z6: kein eigener Test (die Bedingung in `LatinIME.onStartInputViewInternal` ist eine Zeile, der Pfad braucht beide Nicht-Standard-Schalter
  und Chips beim Feldstart); durch Lesen geprüft, auf keinem Gerät.

### Nachprüfung 70 (Prüfer zu 5bd63f9)

- M1 (Zeichen-Kunst, Vorschau blieb bei langsamer Rechnung stehen): behoben in `CharArtView` (`renderLive`, `startLive`,
  `finishLive`, `invalidateLive`): eine Rechnung zugleich, neuere Wünsche merken sich nur, nur `render()`, Zurücksetzen und
  Abhängen entwerten. Tests in `AT/CharArtWindowTest`: `aSlowComputationStillLetsThePreviewFollowTheStrokeWithADelay` (Rechnung 150 ms,
  die Vorschau ändert sich vor dem Loslassen), `aLateBackgroundResultIsNeverApplied` (nach `render()`, Zurücksetzen und Abhängen wird ein
  mit einem Riegel erzwungenes spätes Ergebnis nicht gezeigt), `aFailingBackgroundRenderClearsTheLivePreview`; der `Thread.sleep` im
  alten Test ist durch `awaitLiveWorker` ersetzt (N6).
- M2 (Langdruck auf der Leertaste, Sprachwahl, dann `ACTION_CANCEL`): Die Tests in `AT/AgentSpaceGestureTest`
  (`longPressThatOpensThePickerThenCancelLeavesNoSwipeState`, `...ThenUpLeavesNoSwipeState`,
  `longPressOnAKeyWithoutPanelPopupThenCancelLeavesNoSwipeState`; jeweils danach: Flags aus, Tipp auf einen Buchstaben tippt ihn, ein Druck auf
  einen Buchstaben ist wieder ein Gestenkandidat) scheiterten vor der Änderung in beiden Abbruch-Fällen an den Flags
  (`mKeySwipeAllowed` blieb wahr). Behoben in `PointerTracker.cancelKeyTracking` (siehe P289). Nur Robolectric, kein Gerät. Mit
  `ACTION_UP` statt des Abbruchs war schon vorher alles sauber. Der Zweig `hasNoPanelAutoPopupKey` ist für die Leertaste nur mit
  Popup-Tasten möglich; der Test benutzt dafür eine Attrappe.
- N1: Das Menü des flachen Looks pausiert nur die Tasten (`RgbLighting.setOverlayOpen(open, menu)`); leuchtet die Leiste, läuft
  das Licht weiter. Test `theFlatMenuKeepsTheLightRunningForALitStripAndPausesWithoutOne`.
- N2: Der Puls prüft auch das Fenster und wacht über `onVisibilityChanged` (auch Vorfahren) auf. Test
  `theLoadingPulseResumesWhenAnAncestorIsHiddenAndShownAgain`.
- N3: Der Hintergrundrechner fängt `Throwable` und leert die Vorschau (Test oben).
- N4: `RgbLightingRenderTest` prüft nach jedem Bild und im `@After`, dass kein Painter-Fehler vermerkt ist.
- N5: P290 und Notizen nennen die Folge für die Werkzeugleiste; Test `theStripReportsWhetherAnExternalViewIsShown`.
## Etappe 64a (Tipp-Leistung messen)

- Auftrag: Prüfbericht 2026-11-16, Abschnitt 1 („stellenweise Performance-Probleme“); die Etappe misst nur.
- Geändert: neu `TypingPerf.kt`; Messstellen in `KeyboardCommands`, `UpdatePrompts` (`UpdateChip`), `UpdateOnOpen`,
  `TouchModel`, `Memory`, `TypoMemory`, `FieldCorrections`; Engine-Dateien je eine Zeile: `RichInputConnection` (sechs Zähler
  `TypingPerf.app()`), `LatinIME` (`keyPress()` in `onEvent`); Karte `Diagnose.typing` und der Knopf in `AgentDiagnoseScreen`;
  Texte in `agent_diagnose_strings.xml` (de, en).
- Test: `TypingPerfTest` (Zähler und Zeiten mit falscher Uhr, Median, 95. Perzentil, Maximum, Ring auf 500 begrenzt, verschachtelte
  Läufe, zehn langsamste, Zähler aus fremden Threads, fremde Threads nicht gezeitet, Zurücksetzen, Ausnahme im Block, die
  Schnittstelle nimmt keinen Text, Fehlerliste ohne Meldung, Karte lesbar, Seite mit Knopf).
- Ergebnis: `TypingPerfTest` 13 grün, `DiagnoseScreenTest` 22 grün (`:app:testDebugUnitTest`, Robolectric, kein Gerät). Der Lauf kompiliert die Engine-Zeilen mit.
- Nicht geprüft: auf einem Gerät (keine Messung; die Zahlen der Karte sind noch nie gesehen), der Mehraufwand der Messung
  selbst (nach dem Entwurf zwei Zeitabfragen und ein paar Feldschreibungen je Stelle, nicht gemessen).

## Etappe 64b (weniger Anfragen je Leistenaktualisierung)

- Auftrag: Prüfbericht 2026-11-16, P1, P2, P7, P8, P10, P13.
- Geändert: neu `LockState.kt`; `Memory`, `FieldSuggestionChips`, `SmartPasteChips` (Hook `deviceLocked`), `UpdatePrompts`
  (`UpdateChip.locked`, Zeile gemerkt), `TouchModel.load`, `ClipVault`, `SmartPasteChips.actions`, `KeyboardCommands`
  (`rowFor`, `bindTaps`, Zähler im Host), `UpdateOnOpen`, `HapticChain`. Keine Engine-Datei.
- Test: `StripRequestsTest` (Sperrzustand: eine Frage für fünfzig, Verfall nach einer Sekunde, ein Schloss zwischen zwei Tasten
  spätestens nach der Zeit gesehen, sofort nach `ACTION_SCREEN_OFF`/`ON`/`USER_PRESENT`, gesperrt aus dem Speicher nur kurz,
  Fehler gilt als gesperrt, alle Aufrufer sperren sofort, Feldstart und Tipp fragen live; Text hinter der Schreibmarke einmal
  in neun Aktualisierungen, nach „zurück“ und bei Text dahinter wieder, neues Feld, Tipp fragt noch einmal; Clip einmal gelesen
  und eingeordnet für sechzig Fragen, geheime Clips nie; Smart Paste einmal erkannt; Zeile und Update-Chip einmal gebaut, Tipps
  an die neuen Chips; Haptik-Fähigkeiten einmal je Vibrator). Geänderte Erwartung: `UpdateOnOpenTest.skippedQuietly…`: Datensparmodus
  und Netz werden auf dem Worker gefragt, der Start gibt dafür `null` zurück und der Grund steht danach in
  `UpdateOnOpen.lastSkip` (weiterhin: nichts gesendet, kein Versuch gespeichert).
- Ergebnis: Erster Lauf 449 Tests (`StripRequestsTest`, `UpdateOnOpenTest`, `UpdateChipTest`, `FieldSuggestionChipsTest`, `SmartPasteChipsTest`, `ClipVaultTest`, `FormatGuardChipsTest`, `HapticChainTest`, `KeyboardCommandsTest`, `TouchZonesDynamicTest`, `TouchModelTest`, `MemoryScreenTest`, `ScreenshotChipTest`, `TypingPerfTest`, `UpdatePromptsTest`, ganze `InputLogicTest`): vier rot, davon der geerbte `insertLetterIntoWordHangulFails`; die anderen drei (zwei eigene Erwartungen, `ClipVaultTest` wegen der Clip-Wiederverwendung) behoben (`ClipVault.clipChanged` aus dem Zwischenablage-Hörer, Tests angepasst). Zweiter Lauf (`StripRequestsTest`, `ClipVaultTest`, `FieldSuggestionChipsTest`, `SmartPasteChipsTest`, `ScreenshotChipTest`, `UpdateOnOpenTest`) grün.
- Nicht geprüft: auf einem Gerät (kein Messwert vorher und nachher; die Zahlen der Karte „Tippen“ fehlen noch); die Pille der
  Zwischenablage liest ihren Clip in `ClipboardHistoryManager` weiter selbst; der Empfänger der Bildschirmereignisse
  nur mit Robolektrics Sendung.
## Etappe 69 (Einstellungen und Texte)

- Auftrag: Abschnitt 6 und S5 der Prüfung vom 2026-11-16 (E1 nur Text, E2, E3, E5, E6, E7, E9, E10, S5).
- Geändert: Suche (`AgentSearchEntries.kt`, `SettingsContainer.kt`), Dialogtext der Sicherung, `ANLEITUNG.md`
  (Pfade, doppelter Absatz), `MinTouch` 48 dp, abhängige Schalter auf „Tasten & Sprachen“, `FlowRow` in der
  Fußzeile, deutsche Texte, „Über“, Übergangsseite entfernt (`grep` nach `agent_area_pages` findet nichts mehr).
- Tests: neu `SettingsSearchTest` (5), `footerWrapsWithALargeFont` in `SettingsStartScreenTest`;
  geändert: die Tests „everyClickable…“ prüfen 48 statt 44 dp (strenger), `SettingsKeysScreenTest` prüft statt
  „Zeile fehlt“ jetzt „Zeile da, ausgegraut, mit Grund“ (Verhalten geändert, E7), drei Tests prüfen den Text der
  entfernten Übergangskarte als festen Text, `SettingsSystemAreaTest` den neuen Untertitel der Sicherung.
- Ergebnis: gezielter Lauf (Settings*, SymbolSettingsScreenTest, MyData, Memory, Diagnose, RgbSettings,
  SkillSettings) 165 Tests, 164 grün; ein Fehler in `SettingsSearchTest` (Stichwort „lighting“ fehlte), danach nur
  das Stichwort ergänzt, nicht erneut gelaufen. Lint nicht gelaufen.
- Nicht geprüft: Gerät, Lint, alle anderen Tests.

### Geprüfter Build 29 (2026-11-17)

- Lauf 29 von `agent-apk.yml` auf `main` (`d6d2ac9`), 9,5 Minuten, erfolgreich. Das war der erste
  echte Lauf der Schritte für `main`: Test-Nachweis (GitHub-Lauf 90 auf `ff741cd`, getestete Dateien
  gleich), öffentliches Release, Zurücklesen mit Download beider APK-Dateien.
- Vom Lead nachgeprüft, geladen aus dem öffentlichen Repository ohne Token:
  `SecondHand-build-29.apk` (34,1 MB) passt zu ihrer Prüfsumme, die Datei unter dem alten Namen ist
  ladbar und ihre `.sha256` nennt sie mit derselben Summe; Zertifikat des Owners; Paket
  `dev.personal.agentkeyboard.debug`, Versionscode 29, Name „SecondHand“; nicht debuggable; die
  eingebetteten Notizen sind die des Commits.
- Rückmeldung des Owners zu Test-Build 28 (2026-11-17): „Die Tastatur läuft aber DEUTLICH flüssiger
  und bisher habe ich gar keine Probleme“. Das ist die erste Beobachtung auf einem Gerät zu Etappe 62;
  gemessen ist weiter nichts, und die übrigen Etappen sind auf dem Gerät nicht gezielt geprüft.
## Etappe 65 (Härtung, Datenschutz und Robustheit)

Befunde S1 bis S4, S6 bis S8, S12 aus `docs/PRUEFBERICHT-2026-11-16.md` (Abschnitt 3), im Code
nachgelesen; Fallstricke P270 bis P274. Stand nach der Nachbesserung (siehe „Nachprüfung 65“).

- S1: war schon behoben. Die Zeile in `RichInputConnection.java` nennt nur die Länge des
  Kompositionstexts; kein Text. Keine Änderung.
- S2: `ClipVault.mayKeep` ist die eine Regel für Tresor, Verlauf (Text, Dateien, Bilder) und die
  Screenshots im Verlauf. Immer verboten: gesperrt, „Immer Inkognito“, vom System als vertraulich
  markierter Datei- oder Bildclip; nur bei aktiver Eingabeansicht in einem privaten Feld zusätzlich
  verboten. Tests: `HardeningClipHistoryTest` (10), `ScreenshotChipTest.theHistoryRuleOfStage65AppliesToScreenshotsToo`.
- S3, S4: `RestoreSafetyTest` (15 Tests, echte temporäre Ordner und Robolectric-Einstellungen), siehe
  „Nachprüfung 65“. Nicht getestet: der Ablauf der ganzen Zeile `restoreLauncher` mit Dateiauswahl
  (Compose, Dateiauswahldialog, echte ZIP).
- S6: `ExpandableBinaryDictionary` (vier Zeilen) und `Ver4DictEncoder` (zwei Zeilen) loggen kein Wort und
  keinen Kontext mehr. Ohne Test (Protokollzeilen).
- S7: `SettingsActivity` kopiert die von außen übergebene Datei einmal je Intent in einem eigenen Thread.
  Ohne Test (Aktivität mit Intent).
- S8: `ClipboardHistoryManager.onDestroy` leert Tresor, `currentClip`, `onChange` beider Objekte und die
  Chip-Ansichten; Test `destroyingTheServiceClearsTheVaultAndEveryReferenceItHolds`.
- S12: `ClipVault.fieldFinished` (ruft `FieldCorrectionWatcher.end()`) aus zwei Zeilen in `LatinIME`;
  `FieldEndHooksTest` (2) über die echten Wege `onFinishInputInternal` und `onFinishInputViewInternal`.
- Nicht geprüft: alles auf einem Gerät (Verlauf in Passwortfeld, Inkognito und gesperrt;
  Wiederherstellen mit beschädigter Datei; Wörterbuchdatei von außen öffnen; Speicher nach dem Beenden).

### Nachprüfung 65 (Prüfer-Befunde zu `d4417a7`, Nachbesserung des Builders)

Kein schwerer Befund; sieben mittlere und sechs kleine. Entscheidung des Leads zur Zwischenablage:
die „strenge Lesart“ ist durch die Regel „aktiv in einem privaten Feld“ ersetzt.

- M2, M7, M3, N3 (Zwischenablage-Regel): neue Regel in `ClipVault.mayKeep` (P270), Zustand
  `fieldStarted`/`fieldFinished` statt `isInputViewShown`; Dateien und Bilder prüfen die
  Vertraulich-Markierung; `ScreenshotChip.addToHistory` nutzt dieselbe Funktion (seine übrigen
  Bedingungen, Verlauf an, Schalter, Berechtigung, bleiben, weil sie eigene Funktionen schützen).
  Tests: im aktiven Feld ohne Lernen nicht behalten; Tastatur ausblenden, anderswo kopieren: behalten und
  der frühere Clip kommt nicht zurück; gesperrt und „Immer Inkognito“ in beiden Zuständen nicht;
  vertraulich markiertes Bild nicht, normales Bild ja (echter Provider im Test); Screenshot folgt der
  Regel. `ClipVaultTest.aClipCopiedInAPasswordFieldIsKeptNowhere` und die PIN-Tests prüfen dasselbe wie
  vorher; geändert ist nur ihre Vorbereitung: sie starten die Eingabeansicht über den echten Haken
  (`LastField.capture`) und beenden sie mit `fieldFinished`, weil die Passwortfeld-Marke jetzt nur bei
  aktivem Feld gilt. Keine Aussage geändert.
- N6 (Direct Boot): `mayKeep` prüft zusätzlich `isUserLocked`; billig (ein Systemaufruf), und der
  Tastaturschutz vor dem ersten Entsperren schließt sich nicht auf `isDeviceLocked` allein.
- M1, M6, N4, N5 (Wiederherstellen): jeder Schritt geprüft; Ablauf in `restoreWithRollback`;
  Rückweg als Funktion, die der Test aufruft; Rest `…2` einer unterbrochenen Wiederherstellung wird beim
  nächsten Versuch zuerst zurückgeholt, sonst Abbruch ohne die einzige Kopie anzufassen; alte
  `heliboard.db_restored` vor der Arbeit gelöscht; `commit` der Einstellungen geprüft; „Es wurde nichts
  geändert“ nur bei vollständigem Rückweg, sonst `restore_rollback_failed`. Restrisiko nach Prozesstod in
  P273 und ROADMAP. Meldungen in ANLEITUNG beschrieben.
- M4, M5 (Tests): erste Sektion gut, spätere beschädigt; Long- und Float-Werte; scheiternde Umbenennung
  und scheiterndes `putBack` über einspritzbare Schritte; der Test des Rückwegs ruft
  `restoreWithRollback`, fehlt der Rückweg im `catch`, scheitert er (`aRestoreThatThrowsPutsFoldersAndBothSettingsBack`).
  S12 über die echten `LatinIME`-Wege; S8 prüft jede geleerte Referenz einzeln, mit Tresorinhalt vor
  dem Beenden (ein Geheimnis und ein Code vorhanden).
- N1: `SettingsActivity`: Kopie nur bei `savedInstanceState == null`, Zustand im Companion, Dateiname je
  Kopie, `SecurityException` und fehlender Stream landen in `dictionary_load_error`. Die Kopie
  benutzt nicht `copyContentUriToNewFile` (meldet Ausnahmen außer `IOException` als Erfolg).
- N2: Protokollzeilen ohne Inhalt: gewähltes Emoji (`LatinIME.onEmojiSearchDone`,
  `EmojiSearchActivity.onStop`), Tastenbeschriftungen importierter Layouts (`LayoutUtilsCustom`,
  `TextKeyData`). `dumpAllWordsForDebug` bleibt (Debug-Aktion) und steht in P274.
- Nicht geprüft: alles auf einem Gerät; der ganze Wiederherstellungsablauf mit Dateiauswahl und echter
  ZIP; das Drehen während des Kopierens einer Wörterbuchdatei; ein Prozesstod mitten in der
  Wiederherstellung (Restrisiko).

## Etappe 71 (Datenpaket DE/EN: Slang schützen)

- Auftrag des Owners (2026-11-17): das Paket `SecondHand_DE_EN_Datensaetze_2026-11-17.zip` „sinnvoll aussortieren und die
  Autokorrektur erweitern/ergänzen“. Das Paket wurde in einen leeren Arbeitsordner entpackt und nur gelesen (136 MB); ins Repository
  kommen die Liste (14 KB), eine Testdatei, das Skript und der Bericht `docs/referenzen/datensaetze/AUSWAHL.md`.
- Prüfung des Pakets durch den Lead: Manifest, Schemas, Lizenzen und Quellen gelesen. `informal_lexicon.jsonl` (3.893 Einträge) ist
  eigene redaktionelle Arbeit unter CC0-1.0; 3.873 Einträge sind „redaktionell gesammelt, nicht an Gebrauch geprüft“, 20 „Begriff belegt“
  (Langenscheidt, Cambridge; nur einzelne Wortformen, keine Definitionen), `proactive_prediction` überall falsch. Die Slang-Eingaben der
  Redaktionsfälle (547 Fälle) stehen fast alle in der Liste des Pakets; die Auswahl unten lässt einen Teil davon bewusst weg. Eine Tabelle
  häufiger Fehlschreibungen aus den Vorschlagsfällen brächte der Engine fast nichts Neues (von 203 sauberen Einzelwort-Fällen (Rechtschreibung, doppelter oder fehlender Buchstabe, Dreher, Nachbartaste) liegen
  182 einen Schritt vom Ziel entfernt, die Engine findet sie selbst; die 21 weiter entfernten wie „Portmonai“ wären neu). Häufigkeits-, Kontext- und
  Morphologiedaten (CC BY-SA, MB-groß) und die Hunspell-Ableitungen (GPL) sind nicht eingebaut.
- Auswahl (`tools/build_informal_words.py`, nach der zweiten Nachprüfung 71): 1.695 Wörter bleiben. Weggelassen: 666 Phrasen, 69 Sonderzeichenformen,
  104 Formen bis zwei Zeichen, 1.128 Formen, die die Wörterbücher der App kennen (auch groß geschrieben, auch „möglicherweise anstößige“),
  20 Apostroph-Auslassungen („dont“) und 68 Formen nahe an einem Tippfehler eines sehr häufigen Wortes. Die Summe der Gründe (2.055) ist um 143
  kleiner als 3.893 − 1.695, weil Formen, die sich nur in Groß-/Kleinschreibung unterscheiden, zusammenfallen (143 Doppelte). Die erste Fassung
  hatte „bekannt“ an den Hunspell-Stämmen des Pakets gemessen (2.138 Wörter), die zweite (1.750) „sehr häufig“ nur an den Wahrscheinlichkeiten
  der Wörterbücher und „anstößige“ Wörter als unbekannt; beide Male fand der Prüfer das falsch (siehe unten).
- Gefunden und behoben beim Testen (Lead): Die erste Fassung der Regel für gedehnte Wörter schützte auch „addresss“ (Tippfehler, den die
  Redaktionsfälle als zu korrigieren führen); jetzt Vokal ab drei, Konsonant ab vier (P293).
- Tests: `:agent-core:test` `InformalWordsTest` 8 grün (Normalform, Sprachen, Schutz mit Anführungszeichen, gedehnte Wörter, die echte Datei:
  sortiert, ohne Doppelte, Normalform, tippbar, Größe, Beispiele inklusive „gefixt“/„zocken“ drin und „jungs“/„texte“/„bzw“ nicht; Fälle der
  Redaktion: 45 geschützte Slangwörter, 297 Fehlschreibungen und Standardwörter, die nie in der Liste stehen); `InformalWordsStoreTest` 4
  grün (echte Assets, Sprachen, kein Kontext); `SuggestTest` 50 grün, darunter „stage 71 an informal word stays as typed“ (Tippfehler wird
  weiter korrigiert, Listenwort, gedehntes Wort und Wort in Anführungszeichen bleiben, reine Großschreibung und ein Kürzel gehen an der Liste
  vorbei; ohne diese Ausnahmen ist der Test rot, geprüft).
- Nicht geprüft: das Verhalten mit den echten Wörterbüchern und auf einem Gerät (die Tests simulieren die Engine, das Test-Gerüst hält die
  Tastatursprache fest: Spanisch-Tippen ist nur in den reinen Tests geprüft).

### Nachprüfung 71 (Prüfer zu `af3dd35`, 2026-11-18)

Der Prüfer fand nichts Schweres, drei mittlere und fünf niedrige Punkte. Behoben:

- M1 (Großschreibung): Die Liste hielt „jungs“, „texte“ usw. (40 Formen, 30 gewöhnliche Hauptwörter) davon ab, groß zu werden. Jetzt zählt
  „groß geschrieben im Wörterbuch“ als bekannt (Liste), und `guardAllows` überspringt die Liste, wenn die Korrektur nur die Großschreibung ändert.
- M2 (Kürzel): Die Liste verhinderte das Auflösen von Kürzeln des Persönlichen Wörterbuchs („bzw“ → …). Jetzt kein Schutz gegen `KIND_SHORTCUT` und
  `KIND_WHITELIST`; Test mit Kontrolle.
- M3 („bekannt“ gegen die falschen Wörterbücher): 442 Einträge der Liste kennt die App schon, 59 weggelassene nicht („gefixt“, „gepusht“, „geblockt“,
  „zocken“, „googeln“, „innit“ …). Das Skript liest jetzt die App-Wörterbücher selbst (`read_app_dictionary`, Format-Version 202; Leser mit 205.846
  deutschen und je etwa 157.000 englischen Wörtern geprüft); der Prüfer hatte dasselbe unabhängig gelesen.
- N1 (Tippfehler-Nähe zu eng): jetzt für alle Längen, gegen sehr häufige Wörter der App (Wahrscheinlichkeit ab 150 von 255) und mit demselben
  Tippfehler-Modell, wenn die Form im Netz selten ist (Zipf unter 3,0). „hatet“, „haten“, „faken“, „dadrauf“ fallen so heraus; „nich“, „nen“, „ick“
  (häufig) bleiben.
- N3 (Ladefehler wurde gemerkt) und N4 (Anführungszeichen um das Wort): behoben; N4 hatte einen Test, den für N3 brachte erst die zweite Nachprüfung.
- Nicht geändert: N2 (Vokal ab drei: „seee“ bleibt stehen): „neee“ ist ein Fall der Redaktion, der bleiben soll; der Preis steht in P293. Ob
  „bekannt“ auch „gesperrte“ Wörter der Wörterbücher einschließt („fuck“): damals galten sie als unbekannt; die zweite Nachprüfung berichtigte das (unten).
- Zahlen in den Docs berichtigt („0 fehlen“ stimmte nicht; „1.100 Formen“ waren 1.125 im Paket und sind jetzt etwa 450 in der Liste; 143 Doppelte
  erklärt), die Ausnahmen (Großschreibung, Kürzel, gelernte Paare) stehen in P291, FEATURES und ANLEITUNG; das Gedächtnis ist dort als „aus, bis du
  es einschaltest“ benannt.

### Zweite Nachprüfung 71 (Prüfer zu `0d5d36b`, 2026-11-18)

Der Prüfer fand in `Suggest.guardAllows`, `InformalWords` und `InformalWordsStore` keinen Fehler (ganz gelesen: Reihenfolge der Schutzstufen,
Nullsicherheit, die drei Ausnahmen, kein Log, kein Netz). Er hat die Liste mit dem Skript reproduziert (gleiche Datei, gleiche Prüfsumme),
den Wörterbuchleser mit dem der Engine verglichen (gleiche Zähler: 205.846 deutsche, 159.369 und 156.121 englische Wörter), und die Liste
von Hand gegen Standardwörter und bekannte Tippfehler gelesen. Befunde und was daraus wurde:

- mittel, behoben: „sehr häufig“ war an der Wahrscheinlichkeit im Wörterbuch gemessen, die keine Häufigkeit ist („ich“ 139, „bist“ 105, „dir“
  108, „mir“ 125). Tippfehler wie „idr“ (dir), „bish“ (bist), „bih“ (bin), „toml“ (toll), „moggen“ (morgen), „gecacht“ (gedacht) standen deshalb
  in der Liste und wären nicht korrigiert worden. Jetzt zählt auch Zipf ab 5,0 der Häufigkeitsliste als „sehr häufig“ (`COMMON_ZIPF`); 37 Formen
  fallen so heraus. Es bleiben 43 Formen, die über ihre Eigenhäufigkeit (Zipf ab 3,0) trotz eines sehr häufigen Nachbarwortes stehen („nich“,
  „nen“, „würd“, „habs“, „goin“, „meh“, „ish“, „welp“ …): Absicht, in P292 benannt (eine Owner-Entscheidung, falls „meh“ und „ish“ lieber
  korrigiert werden sollen). Test: „idr“, „bish“, „bih“, „toml“, „moggen“, „gecacht“, „fsr“, „whd“ stehen nicht in der Liste; mit der alten
  Liste ist der Test rot, mit der neuen grün.
- niedrig, behoben: Das Bit 0x01 der Wörterbuchknoten heißt „möglicherweise anstößig“ (`isBlacklisted` ist in der Engine immer falsch); ein
  genau getipptes solches Wort gibt die Engine aus. Das Skript zählte es als unbekannt, 18 solche Wörter standen deshalb überflüssig in der Liste
  („fuck“, „scheiße“, „verdammt“, „geil“, „damn“ …). Jetzt zählen sie als bekannt (1.128 statt 1.109 Formen unter „schon bekannt“); P291 und
  P292 berichtigt. Test: diese Wörter stehen nicht in der Liste.
- niedrig, behoben: Für N3 (Ladefehler wird nicht gemerkt) fehlte der Test, obwohl die erste Nachprüfung „getestet“ sagte;
  `InformalWordsStoreTest` „a failed read is not remembered“ ergänzt. Der Whitelist-Zweig in `guardAllows` hat weiter keinen eigenen Test und
  heute keine Wirkung (kein Whitelist-Schlüssel der Wörterbücher steht auf der Liste); P291 sagt es.
- niedrig, behoben: Zahlen und Texte berichtigt: Die Summe der Weglassgründe ist um die 143 zusammengefallenen Doppelten kleiner als
  3.893 − Liste (nicht größer); von den Vorschlagsfällen der Redaktion sind 203 saubere Einzelwort-Fälle, 182 einen Schritt vom Ziel und 21
  weiter (nachgerechnet); der Check in `guardAllows` läuft bei einem unbekannten Wort oft schon nach vielen Tasten.
- niedrig, offen, in P291 festgehalten: Die Sprache je Wort aus dem Paket wird nicht benutzt, jedes Listenwort gilt für Deutsch und Englisch
  (ein englisches Wort nahe einem deutschen, „ish“, „meh“, schützt auch auf der deutschen Tastatur). Das Testfixture `informal_cases.tsv` wird
  aus der Liste erzeugt: sein „protect“-Teil prüft, was ohnehin dort steht, und fängt einen Verlust nur über die Mindestzahl 40. Das
  Gestentippen ruft `guardAllows` nicht auf, die Liste gilt dort nicht.
- Nicht geprüft: das Verhalten auf einem Gerät und mit den echten Wörterbüchern zur Laufzeit.

### Abschlussprüfung des Arbeitsstands von Runde 2 und Etappe 71 (zwei Prüfer zu `e1d0131`, 2026-11-18)

Zwei unabhängige Prüfer lasen den Branch gegen `main` (Build 29): der eine die geänderten Engine-Dateien (`PointerTracker`, `RichInputConnection`,
`LatinIME`, `Suggest.kt`, jeweils mit den Zielen der Fork-Aufrufe), der andere die beiden Korrekturcommits zu den mittleren Befunden der Härtung
(Zwischenspeicher mit Clip-Text, Start-Lesen, Sicherungsdialog). Beide fanden keinen hohen und keinen mittleren Befund. Die niedrigen und was daraus wurde:

- Engine-Zeilen: Der Kommentar in `PointerTracker.cancelKeyTracking` („nur der Finger, der es gesetzt hat“) stimmte nur halb: gelöscht wird, wenn dieser
  Finger selbst wischen darf (`mKeySwipeAllowed`); zwei Finger auf Leertaste und Entf entsprechen den Zweigen von Upstream (Dauerfeuer, Panel-Langdruck)
  und beenden den Wisch mit dem Langdruck; nichts bleibt hängen (Kommentar und P289 berichtigt, kein Verhalten geändert). „Nicht gezählt: `copyText`“
  war halb falsch (`copyText(true)` ruft das gezählte `getSelectedText`; sein `getExtractedText` bleibt ungezählt), „jeder `InputConnection`-Aufruf“ meinte
  nur lesende Aufrufe (`TypingPerf.app`, P264, `TypingPerf.kt` berichtigt); `LatinIME.onEvent` zählt jeden Tastenbefehl, auch Dauerfeuer und Touchpad-Pfeile.
  Die Zeile „Nicht geändert: `InputLogic`, `RichInputConnection`, `PointerTracker`“ gilt nur für Etappe 51 (so benannt). `LatinIME.getSelectedEmoji` hat
  nach der Logänderung keinen Aufrufer mehr (toter privater Upstream-Code, bleibt). Der Lead zählte nach: von 39 geänderten Dateien unter `app/src/main` fehlten
  `LayoutUtilsCustom.kt`, `values/strings.xml` und `values-de/strings-talkback-descriptions.xml` in `map.sources` und in „Geänderte Upstream-Dateien“
  (`docs_sync.py --check` erzwingt das nicht); nachgetragen. Testlücken, nicht behoben: nichts prüft, dass die sechs `TypingPerf.app()`-Zeilen genau die genannten
  Aufrufe zählen; kein Test für `cancelKeyTracking` bei einem zweiten Finger, der selbst wischen darf.
- Start-Lesen-Test: Die Prüfung „der Tresor hält es nicht“ konnte nicht rot werden. Der Prüfer vermutete einen Klartext-Clip als Grund; die Ursache war
  zusätzlich, dass die Uhr des Tresors nicht der Uhr von Robolectric folgte (der Tresor räumte jeden Eintrag sofort, auch in den anderen „Tresor ist
  leer“-Prüfungen des Tests). Jetzt folgt die Uhr wie in `ClipVaultTest`, eine Kontrollprüfung („der Tresor nimmt einen Code, solange der Dienst läuft“) und ein
  Tresor-Teil für das Start-Lesen sind ergänzt. Rot nachgewiesen mit einer Mutation (der Tresor bekommt beim Start-Lesen `allowed = true`): der Test scheitert an
  „origin unknown: the start-up read does not put the code into the vault“; die Mutation ist zurückgenommen.
- Sicherungsdialog: Kein Satz war falsch, aber die Datei enthält auch die Wortsperrlisten und gesammelte Gestendaten (beides lesbar), „Alles andere bleibt nur
  auf diesem Telefon“ las sich, als bliebe der Rest des Datenordners (gemeint: die nicht gesicherten Daten bleiben unverändert), und die deutsche Oberfläche
  sagt „Gesten-Tippen“. Berichtigt (Deutsch und Englisch, ANLEITUNG, FEATURES); „gelernte Wörter“ stehen nur in der Datei, solange „Persönliches Wörterbuch des
  Gerätes verwenden“ aus ist (steht in der ANLEITUNG). 41 andere Sprachen zeigen weiter den kurzen Upstream-Text.
- Frist der Zwischenspeicher: Der Wortlaut „kein Zwischenspeicher mit Clip-Text überlebt 2 s“ war zu weit; gemeint sind die Zwischenspeicher des Tresors und
  `SmartPasteChips.recognised`. Chip-Ansichten und `UrlCommand.cached` erfasst die Frist nicht, und liegt der Clip noch auf der System-Zwischenablage, lädt ihn
  die nächste Anfrage neu (ARCHITECTURE, Release-Notizen berichtigt). `armForget` setzt den Merker zurück, wenn der Handler die Frist nicht annimmt; `clear()` ist
  nicht atomar gegen Füllen (alles im Hauptthread, dokumentiert).
- RGB-Zeittest: `RgbOwnPatternTest.ownPatternsStayWithinTheBudget` scheiterte auf GitHub in Lauf 98 (erster Versuch) und Lauf 99; der unveränderte Wiederholungslauf von
  Lauf 98 war grün, Lauf 96 und 97 waren grün. Lokal liegt der Test allein bei dem 1,3- bis 1,5-Fachen der INK-Zeit gegen erlaubte 2. Vermutete Ursache (nicht belegt): die
  JIT hat auf einem ausgelasteten Rechner die Pfade der Muster noch nicht übersetzt. Gemessen wird jetzt nach 400 statt 60 Aufwärm-Bildern und als Bestes aus neun statt
  drei Läufen; die Grenzen (2 × INK, unter 4 ms) sind unverändert, keine Prüfung wurde entfernt oder gelockert.
- Nicht geprüft: Verhalten auf einem Gerät (Zwei-Finger-Wischen, TalkBack-Langklick, Sprachwahl), Laufzeitkosten; „rot ohne die Änderung“ der Zwischenspeicher-Tests ist nur
  durchgedacht.

## Gerätetest vor Meilensteinfreigabe

- Installation neben der bisherigen Tastatur und problemloser Rückwechsel.
- Tippen, Löschen, Umlaute, Emoji, Auswahl, Autokorrektur, Rotation, Appwechsel.
- Native Textfelder, Compose-Textfelder und WebView.
- Keine Ersetzung bei veraltetem Kontext, Feldwechsel oder zwischenzeitlicher Eingabe.
- Keine Verarbeitung in Passwort-, Inkognito- oder gesperrten Zuständen.
- Keine Netzwerkanfragen durch normales Tippen oder lokale Aktionen.
- Neues Profil anwenden und zum vorherigen funktionierenden Zustand zurückkehren.


## Etappe 90a: Diagnose-Karte „Korrektur & Sprache“

- `DiagnoseCorrectionTest` (4 Tests) und `DiagnoseScreenTest` grün (Robolectric): Stufe (eigene/Behutsam/Mutig/Aus), Schalter, Lernen, Zahlen, kein Wort aus gelernten Daten im kopierten Text, nicht lesbar = „unbekannt“, Karte auf der Seite. Nicht auf einem Gerät gesehen.

## Etappe 115a: Block-Look D1 (Steine, Farben, Schrift), 2026-12-22

- Grundlage: Artefakt „SecondHand: Block“ (Design-Sitzung, Stand mit den Flacker-Behebungen), Quelltext gelesen (Zellen,
  Halbsteine, CSS der Steine, Farben in OKLCH).
- `BlockStyleTest` 8/8 grün (OKLCH gegen Weiß, Schwarz und sRGB-Rot; Helligkeit jeder Palettenfarbe aller vier Looks auf
  ±0,006; Kontraste: Beschriftung auf Stein ≥ 7:1, Text auf Licht ≥ 7:1, Hinweis auf Stein ≥ 4,5:1; Zellen, Fugen 2,2
  Einheiten, Halbsteine, Ecken).
- `BlockStyleRenderTest` 2/2 grün (echte `MainKeyboardView`, 1200 × 793 px, native Grafik): Fuge zwischen q und w ist Grund,
  daneben Stein; Seitenrand Grund; Zahlenreihe, Umschalten dunkler Stein, Emoji heller Stein; Enter hell mit dunklem Icon;
  Halbstein von a; Plattenecke bei 1 rund, bei 2 nicht; Umschalten von Hand hell; gedrücktes e heller, gedrücktes Löschen
  hell und rund. Bilder angesehen (klein-, großgeschrieben, gedrückt).
- Unverändert grün: `FlatStyleTest` 10, `FlatStyleRenderTest` 6, `DesignTilesTest` 4.
- Nicht geprüft: auf einem Telefon; ob `Typeface.Builder` die Breitenachse auf dem Xiaomi 15 so setzt wie Chrome im Artefakt.

## Etappe 115b: Block-Look D2 (Tipp-Bewegungen) und Befunde zu 115a, 2026-12-22

- Prüfer zu 115a (read-only) fand: 🔴 dunkles Icon blieb nach dem Loslassen auf dem geteilten Drawable (behoben:
  Filter nur für einen Zeichenvorgang, `restoreIcon`; Test `releasedFunctionKeyGetsItsLightIconBack`), Block-Farben im
  Farbwähler auch für Material/Holo (behoben: nicht mehr in `getAvailableDefaultColors`, `forView` verlangt den Flat-Stil),
  Allokationen je Taste und Bild (behoben: `BlockGeometry` mit Ausgabe-Parametern), Ziffernblock als Zahlenreihe (behoben:
  mindestens 7 Ziffern; Test), Halbstein ohne Plattenecke (behoben), Zellen-Cache ohne Höhe (behoben), ANLEITUNG fehlte
  (ergänzt). Offen gelassen: Kontrast Stein zu Grund etwa 1,4:1 (Vorlage des Owners, siehe ARCHITECTURE).
- Prüfer zu 115b (read-only) fand: Steine auch auf der unteren Reihe von Emoji- und Zwischenablage-Fläche (behoben: nicht
  bei `bottom_row_keyboard`), Druck ging bei Tastaturwechsel unter gehaltenem Finger verloren (behoben: wandert auf die
  Taste an derselben Stelle; Test `aHeldLetterKeepsItsCapWhenTheKeyboardChanges`), Schriftgewicht der Kappe sprang
  (behoben: fünf Stufen 500 bis 600), Fingerpunkt beim Bewegen nur von Pointer 0 (behoben: je Pointer-ID). Geprüft und
  verworfen: `Drawable.getColorFilter` ist ab API 21 da (`api-versions.xml`, since="21"); `currentAnimationTimeMillis` ist
  während der Eingabe auf die Vsync-Zeit des Bildes gesperrt, Eingabe und erstes Bild sehen dieselbe Zeit.
- `BlockStyleTest` 12/12 grün (neu: Ziffernblock, Rundung mit Fortschritt, Feder überschießt 5 % und fällt zurück,
  Fortschritt). `BlockStyleRenderTest` 10/10 grün (neu: helles Icon nach dem Loslassen, Kappe über e mit dunklem Buchstaben
  und ohne Buchstaben auf der Taste, ohne Vorschau-Einstellung keine Kappe; Licht vom Finger links vor rechts und wachsend
  auf der Schattenuhr, zurück nach 100 ms teilweise, nach 500 ms weg und kein weiteres Bild; Kappe fällt 13 Bilder lang, in
  jedem trägt sie den Buchstaben oder die Taste zeigt ihn; Welle: Y fertig, P noch blass nach 260 ms; Seitenwechsel endet
  pixelgleich mit einer ohne Bewegung gezeichneten Zeichenseite; Druck bleibt beim Wechsel auf Großbuchstaben; ohne
  Systemanimationen alles sofort). Bilder angesehen (Kappe, Licht halb, Welle, Seitenwechsel Anfang, Kappe nach Wechsel).
- Unverändert grün: `FlatStyleTest` 10, `FlatStyleRenderTest` 6, `DesignTilesTest` 4, `UpdatePromptsTest` 8.
- Ganze Unit-Suite: 2397 Tests, 8 rot: die bekannten 7 (`InputLogicTest.insertLetterIntoWordHangulFails`,
  `StringUtilsTest.detectEmojisAtEndFails`, `XLinkTest` ×5 ohne Netz) und `UpdatePromptsTest`, weil `release-notes/next.md`
  während des Laufs geändert wurde; danach allein 8/8 grün.
- Nicht geprüft: auf einem Telefon oder im Emulator (Flackern, Bildrate, Mehrfinger, Popup des langen Drückens nur am Code
  und im Bild-Test nicht gezeichnet).

## Befunde N1 bis N3 zum Autokorrektur-Stand (Build 60), mit agy zusammengeführt, 2026-12-22

- Zusammenführung: `agy/autocorrect-ui-overhaul` (fc6e222f, Build 60 und vier CI-Korrekturen) in diesen Branch; Konflikte
  nur in `docs/ARCHITECTURE.md` (Reihenfolge der Leiste: beide Seiten behalten, Inventar neu erzeugt) und
  `release-notes/next.md` (beide Abschnitte behalten).
- N1: `Suggest.applyLearnedSlangTypo` machte aus „nein“ das eigene Wort „nen“. Nachgestellt, vor dem Fix rot (`SuggestTest`
  „learned slang typo rule leaves known words alone“: „word in the results expected null, but was: nen“), danach grün.
- N2: Der `@gmail.com`-Chip ließ nach „max@“ nur „gmail.com“ stehen. Nachgestellt, vor dem Fix rot (`InputLogicTest` „email
  domain chip completes the typed domain“: „expected max@gmail.com but was gmail.com“), danach grün, auch für „max@gm“ und
  für einen Chip von vor dem letzten Tastendruck (Text bleibt).
- N3: Der Rückgängig-Chip blieb nach einer Cursorbewegung und hätte dort eine Rücktaste gesendet. Vor dem Fix rot
  (`InputLogicTest` „correction undo chip ends with a cursor move …“: Chip nach der Bewegung noch da), danach grün; dazu
  „sentence edit undo chip takes it back only right after“ (Satzprüfung: Tipp direkt danach nimmt zurück, nach Cursor oder
  Leertasten-Wischen kein Chip und keine Rücktaste).
- Prüfer (read-only) fand: Gate übernahm die Nachsicht von `revertTargetIsBeforeCursor` bei unlesbarem oder zu kurzem Text
  (behoben: genauer Vergleich in `canTakeBackCorrection`), Cursorbewegung bei verborgener Tastatur erreichte `InputLogic`
  nicht (behoben: Chip endet in `LatinIME.onUpdateSelection`), Tests ohne Satzprüfung und Leertasten-Wischen (ergänzt).
  Offen gelassen, vorher schon so: `replaceCommandText` beendet ein getipptes Wort, bevor die Ersetzung abgelehnt werden
  kann (Text bleibt gleich); `mainLocalesKnowing` liest ohne Sperre wie bisher auf dem Vorschlags-Thread. Bewusst nicht
  geschützt: Wörter nur aus dem Tipp-Verlauf (wie `applySmartTypoRecovery`, der Verlauf enthält auch Tippfehler).
- Gezielt grün: `SuggestTest` und `AutocorrectReportTest` (94 mit den neuen InputLogic-Tests), `InputLogicTest` „stage 104 …“,
  „revert …“ und die drei neuen (17). Ganze Unit-Suite: 2406 Tests, 7 rot, nur die bekannten
  (`InputLogicTest.insertLetterIntoWordHangulFails`, `StringUtilsTest.detectEmojisAtEndFails`, `XLinkTest` ×5 ohne Netz).
- Nicht geprüft: auf einem Telefon.

## Etappe 115c Teil 1: Leiste im Block-Look, 2026-12-22

- Grundlage: Artefakt „SecondHand: Block“ (Leiste: Plätze, Steine 36 und gedrückt 46 Einheiten, Morph der linken Taste,
  Wort-Steine, Aufleuchten, Wechsel Werkzeuge/Wörter mit Zeiten und Kurven aus dem CSS).
- Prüfer (read-only) fand: 🔴 `transitionAlpha` erst ab API 29 öffentlich, `minSdk` 21 (behoben: nur ab Android 10,
  `canSwitch`; darunter Wechsel ohne Bewegung; Lint ohne `NewApi`), Wörter in Mona Sans, aber in der Systemschrift
  gemessen, langes Wort abgeschnitten (behoben: `setBlockTypefaces`, gemessen in der gezeichneten Schrift; Test mit
  Gegenprobe: ohne die Änderung 325 px auf 300 px Platz), Test des Chip-Aufleuchtens umging die Einmal-Regel (behoben:
  `InputLogicTest` „correction undo chip lights up once per correction“ über `createChipView`), Kreis-Prüfung hinter einem
  `if` (behoben: Sichtbarkeit fest geprüft), Bild eines gedrückten Platzes nahm den Stein mit (behoben: `atRest`),
  laufendes Aufleuchten bei wiederverwendetem Chip (behoben: endet zuerst; Test), `flashed` behielt das Angebot nach
  `clear` (behoben), Animationsschalter nur beim Bau gelesen (behoben: bei jedem Wechsel), Rahmen der Autokorrektur
  entfällt (so gewollt, ANLEITUNG), schwache Bildvergleiche (behoben: ganze Fläche des Zahnrads verglichen, Gegenprobe
  über 100 Pixel).
- `BlockStripTest` 11/11 grün (echte Leiste 1200 px, native Grafik, Choreographer angehalten, Bild für Bild): Stein links,
  Werkzeug ohne Stein, heller Kreis mit dunklem Mikrofon; gedrückter Platz 2,5 Einheiten über die Zelle hinaus, nicht
  weiter; Kreis gedrückt weiß; mittleres Wort auf dem Stein (Ränder, Höhe 34 Einheiten, Schrift auf dem Stein), Nachbarn
  ohne; offenes Raster: hell, Ecke 11 Einheiten, Kreuz; Morph vom Raster zum Kreuz nach 320 ms fertig; Wechsel: Bild der
  Werkzeuge steht zuerst pixelgleich (±6), Wörter nach 80 ms teils oben, das dritte später, nach 480 ms in Ruhe;
  Werkzeuge federn aus 0,55 zurück; Verstecken mitten im Wechsel lässt alles in Ruhe; langes Wort passt (Gegenprobe rot);
  angetipptes Wort leuchtet über dem nächsten Wort, nach 400 ms weg; Chip leuchtet, zweites Aufleuchten mittendrin endet
  in Ruhe (Farbe, Füllung, Größe); ohne Systemanimationen nichts bewegt, nichts leuchtet; Flat ohne Steine. Bilder
  angesehen (Werkzeuge, gedrückt, Wörter, offen, Morph, Wechsel Anfang und Ende, Aufleuchten).
- Gezielt grün nach den Befunden: `FixedBarTest` 37, `BarIconVisibilityTest` 13, `BlockStyleRenderTest` 10,
  `FlatStyleRenderTest` 6, `KeyboardCommandsTest` 5, `UpdatePromptsTest` 8, `InputLogicTest` (Rückgängig-Chip) 2. Vor den
  Befunden ganzes Paket `helium314.keyboard.agent.*` und `StripCalmLogTest`: 1669 Tests, 0 rot. Lint
  (`lintDebugNoMinify`): keine Fehler, in den neuen Dateien nur `UseKtx`-Hinweise.
- Vorbestehend, offen: Die Wortleiste ist versteckt, solange die Werkzeuge stehen; hatte sie noch nie Platz, wird die erste
  Wortliste nach dem Öffnen nicht eingepasst (Breite 0), erst die nächste (nach dem Code auch im Flat-Look, dort nicht
  getestet).
- Nicht geprüft: auf einem Telefon (Flackern, Bildrate), Rechts-nach-links, Android unter 10.

## Etappe 115c Teil 2: Werkzeuge, Zwischenablage und untere Emoji-Reihe im Block-Look, 2026-12-22

- Grundlage: Artefakt „SecondHand: Block“ (Raster der Werkzeuge: Ränder 5, Fuge 2,2, Reihen 56,95 Einheiten, „Anpassen“ als heller
  Knopf, Icons 24 Einheiten hell, Text 14,5 in Mona Sans; Zwischenablage: Kopf mit Steinen, Titel 21 Einheiten, Karten als
  Steine; Druck: Licht vom Finger, Ecken federn, Text dunkel).
- Prüfer (read-only) fand: 🔴 Bilder in Karten vor Android 13 nicht beschnitten, weil ein Pfad-Umriss dort nicht beschneidet
  (behoben: das Bild beschneidet sich selbst mit 22 Einheiten; Test unter Android 9), `@SuppressLint` von `simpleBreaks`
  abgerutscht, Lint wäre rot (behoben: Reihenfolge), Plattenecken veralten, wenn Einfügen oder Löschen Karten verschiebt, ohne
  sie neu zu binden (behoben: `cornerKeeper`; Test mit Gegenprobe, ohne ihn rot), Umriss eines Werkzeugs in der Leiste nur halb
  sichtbar (behoben: ganz im Stein; Test mit Gegenprobe), Leserichtung des Steins unter Android 6 immer links nach rechts
  (behoben: aus der Ansicht; nicht testbar, Robolectric hier nur mit Android 9 und 16), Ecken-Prüfung der Emoji-Reihe zu
  schwach (behoben: Steine aus der Geometrie, alle vier Außenecken, Innenecken, Seiten), Tests prüften verschobene Karten
  nur von Hand und „Licht geht“ auch ohne Bewegung (behoben), `setConvexPath` ohne Schutz (behoben: nur für konvexe Pfade),
  Lücke zwischen Icon und Text bei Rechts nach links auf der falschen Seite (im Block-Look behoben; im Flat-Look vorbestehend,
  offen).
- `BlockPanelTest` 10/10 und `BlockPanelBeforeAndroid13Test` 1/1 grün (1200 px, native Grafik, Schattenuhr): Spalten, Fugen,
  Höhen, Lage der ersten Reihe, breites letztes Werkzeug, Außen- und Innenecken, helle Icons in beiden Spalten, Text in Tinte
  und Größe, „Anpassen“ hell und mittig; Druck Bild für Bild (Licht am Finger, dann über dem Stein, runde Ecke, dunkler Text,
  zurück), kurzer Tipp leuchtet, ohne Systemanimationen sofort; Umriss ganz im Stein; Karten: Spalten, Fugen, Ecken der ersten
  Reihe, gedrückte Karte, Umzug durch Einfügen und Löschen; Beschnitt der Bilder ab Android 13 durch den Stein, davor durch das
  Bild; Kopf der Zwischenablage; untere Emoji-Reihe als Platte. Bilder angesehen (Raster, gedrückt, Karten, Kopf, Emoji-Reihe).
- Gezielt grün: `GridPillsTest*`, `FlatClipboardTest`, `BarEditModeTest`, `ClipVaultTest`, `SmartPasteChipsTest`,
  `EmojiMixPaletteTest`, `BlockStyleRenderTest`, `RgbLightingRenderTest`, `BlockStripTest`, `FixedBarTest`, `ShelfViewTest`,
  `BlockPanel*`: 210 Tests, 0 rot. Lint (`lintDebugNoMinify`): keine Fehler, in den geänderten Dateien nur vorbestehende
  Hinweise.
- Nicht geprüft: auf einem Telefon (Flackern, Bildrate, Beschnitt der Bilder), Android unter 9, Rechts-nach-links im Bild.

## Etappe 115c Teil 3: Öffnen der Tastatur und Diktat-Balken im Block-Look, 2026-12-22

- Grundlage: Artefakt „SecondHand: Block“ („riseKb“: geschlossene Platte, Reihen öffnen von unten, 210 ms Verzug, 34 ms je Reihe,
  220 ms; „m-listen“: heller Balken 36 Einheiten, wächst in 340 ms vom Ende, „Ich höre zu“, 18 Balken, Formel der Vorlage).
- Prüfer (read-only) fand: 🔴 Enter und aktives Umschalten zeigten im geschlossenen Bild keinen Pfeil, weil ihr dunkler Pfeil auf
  der dunklen Tastenfarbe stand (behoben: `BlockKeyPainter.rising`, hell bis zum Öffnen; Test prüft hellen Pfeil, keinen dunklen),
  Haken in `LatinIME.onWindowShown` ungetestet (behoben: `BlockOpenAndListenWiringTest` mit gezeigter Eingabeansicht), Weg der
  Lautstärke vom Erkenner über die Steuerung zum Panel ungetestet (behoben: zwei Tests, Erkenner über `ShadowSpeechRecognizer`,
  Steuerung über `dictationUi`), Beschriftung des Balkens je Bild neu gekürzt und gemessen (behoben: einmal je Breite), Test ohne
  Systemanimationen erkennt eine fehlende Abfrage nicht (angenommen, im Test vermerkt; der Haken-Test deckt den Aufruf).
- Gegenprobe: ohne Aufruf in `onWindowShown`, ohne `onLevel` im Erkenner, ohne Weitergabe in der Steuerung und ohne `rising`
  schlagen die vier zugehörigen Tests fehl; mit dem Code grün.
- Grün: `BlockStyleRenderTest` 12/12, `BlockOpenAndListenWiringTest` 3/3, `BlockListenBarTest` 4/4, `DictationSessionTest` 14/14,
  `DictationUiTest` 3/3, `DesignTilesTest` 4/4; ganzes Paket `helium314.keyboard.agent.*` vor den Prüfer-Korrekturen 1670 Tests,
  0 rot. Bilder angesehen (geschlossen, halb offen, offen; Balken leise und laut). Lint (`lintDebugNoMinify`): in den Dateien der
  Etappe keine Fehler, nur Hinweise (KTX).
- Nicht geprüft: auf einem Telefon (Flackern beim Hereinschieben, echte Lautstärkewerte des Erkenners), Android unter 9.

## Etappe 115c Teil 4: Startseite und „Tippen & Korrektur“ im Block-Look, 2026-12-22

- Grundlage: Artefakt „SecondHand: Block“ (Startseite: Titel mit Lupe, Look-Karte mit Steintastatur und „Ändern“, Chips,
  Kachelplatte, Fußpillen, Farbwechsel als Kreis 520 ms; „Tippen & Korrektur“: Kopf, Stufen, Regeln mit Schaltern;
  Druck mit Licht vom Finger, Schalter mit gestrecktem Knopf, Stufen mit Lichtübergabe). Icons der Vorlage mit
  Phosphor 2.1.1 abgeglichen (alle 17 gleich).
- Prüfer (read-only) fand: 🔴 „Ändern“ wandte die ganze Block-Vorlage an und setzte so Leiste, Zahlenreihe, Größen,
  Tastenlayout und die Nachtfarbe zurück (behoben: `DesignTiles.changeBlockLook` schreibt nur die Farbe der Seite, die den
  gezeigten Block-Look trägt; Test „Ändern changes only the colours“), „Ändern“ mit fester Breite bricht bei großer Schrift
  (behoben: Mindestbreite), Name auf der Look-Karte bei Block nur nachts falsch (behoben: Name aus dem gezeigten Look),
  Text breiter Kacheln konnte bei großer Schrift unter das Zeichen laufen (behoben: nebeneinander), TalkBack sagte den
  neuen Look nicht an (behoben: Live-Region), ein Bild je Zeichnen statt je Anfrage (behoben), Ausrichtungs-Icon in RTL
  nicht gespiegelt (behoben). Nicht übernommen: Spiegelung der kleinen Tastatur in RTL (die alte Vorschau spiegelt auch).
- Eigene Funde beim Bauen: das Bild der alten Seite aus einer aufgezeichneten Ebene trug schon die neuen Farben der
  Stein-Ebenen (behoben: beim nächsten Bild in Software in eine Bitmap gezeichnet); „Ändern“ nahm die ganze Breite der
  Karte ein (behoben).
- Gegenprobe: ohne Bild der alten Seite, mit Licht aus der Mitte statt vom Finger, mit umgekehrter Lichtübergabe der
  Stufen, ohne Rundung der gedrückten Kachel, ohne Block-Schalterzeile und mit der ganzen Vorlage statt nur der Farben
  schlägt jeweils die zugehörige Prüfung fehl; mit dem Code grün.
- Grün: `SettingsBlockLookTest` 10/10; `Settings*`, `Block*`, `DesignTiles*`, `Flat*`, `*KeyboardTheme*` 208 Tests, 0 rot
  (die Seiten anderer Looks mit `SettingsStartScreenTest`, `SettingsTypingAreaTest` unverändert); ganzes Paket
  `helium314.keyboard.agent.*` 1683 Tests, 0 rot. Bilder angesehen (Startseite, Druck, Kreis halb, Kachel gedrückt,
  „Tippen & Korrektur“ an und aus, Stufen im Wechsel). Lint (`lintDebugNoMinify`) nach den Prüfer-Korrekturen: keine Fehler, in den Dateien der
  Etappe nur drei ältere Hinweise in `AgentSettingsKit.kt` (Zeilen, die die Etappe nicht ändert).
- Nicht geprüft: auf einem Telefon (Kreis und Bild der alten Seite mit echter Hardware-Zeichnung, Ruckeln beim Bild,
  große Schrift, TalkBack, RTL), Android unter 9.
