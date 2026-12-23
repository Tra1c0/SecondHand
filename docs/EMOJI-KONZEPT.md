# Emoji-Ansicht und Emoji-Suche: Konzept (Etappe 93)

Auftrag des Owners (2026-11-22): „Die Emoji-Page und Suche sind komplett kaputt. Nicht nur braucht ein Emoji ewig, um eingefügt zu werden,
sondern das Feld ist nur auf 16 Felder begrenzt und blendet teils die naheliegendsten Ergebnisse aus. Das normale Emoji-Feld funktioniert nicht
als ein durchgängiges, sondern wie abgetrennte Bereiche. Bist du bei einem fertig mit Runterscrollen, musst du seitlich wischen. Das killt den Flow.“
Vorbild: Gboard. Nichts hier wurde auf einem Telefon gesehen.

## 1. Was er will, und was dem widerspricht

Will: ein Emoji in einem Zug finden und einsetzen. Suche: tippen, das naheliegendste Emoji steht vorn, alle passenden sind erreichbar, ein Tipp
setzt sofort ein. Ansicht: eine durchgehende Liste, Kategorien nur als Sprungmarken.

Widerspricht dem: ein Treffer, der fehlt, obwohl sein Name das Suchwort enthält („Herz“ ohne ❤️); eine feste Obergrenze; ein sichtbares Warten
nach dem Tipp; ein seitlicher Wechsel, um weiterzuscrollen; ein Sprung der Liste, wenn sich die Leiste der Kategorien bewegt.

## 2. Befund (aus dem Code, belegt)

| Symptom | Ursache | Stelle |
| --- | --- | --- |
| 16 Felder | Ergebnisfläche der Suche hat fest 2 Reihen (Hochformat; Querformat 1) à 8 Tasten | `EmojiSearchActivity.init`: `DynamicGridKeyboard.ofRowCount(…, 2, …)` |
| naheliegende Treffer fehlen | Suche über die unscharfe Tipp-Suche des Emoji-Wörterbuchs: höchstens 18 Kandidaten (`SuggestedWords.MAX_SUGGESTIONS`), Nicht-Emojis darunter werden verworfen, Rangfolge nach Tipp-Ähnlichkeit, nicht nach Namen | `EmojiSearchActivity.search`, `SingleDictionaryFacilitator.getSuggestions` |
| Einfügen dauert | das Emoji wird erst in `onStop` per Broadcast gesendet, also nach Schließ-Animation und Anhalten des Suchfensters | `EmojiSearchActivity.onStop`, `LatinIME.onEmojiSearchDone` |
| seitlich wischen | jede Kategorie ist eine eigene Seite eines `ViewPager2`, jede Seite scrollt nur in sich | `EmojiPalettesView.PagerAdapter` |

## 3. Plan

**93a Suche (zuerst, kleiner):**
1. Eigener Suchindex aus den Unicode-CLDR-Annotationen (Namen und Stichwörter, `annotations` und `annotationsDerived` für Flaggen und
   Zusammensetzungen) für de, en, es, als kompakte Asset-Datei je Sprache (Emoji, Name, Stichwörter). Lizenz: Unicode License V3, frei,
   Hinweis in `docs/BUILD.md`. Nur Emojis, die das Gerät darstellt (`SupportedEmojis`), Grundform ohne Hautfarbe (Varianten wie bisher per Langdruck).
2. Rangfolge: Name gleich Suchwort > ein Wort des Namens oder ein Stichwort gleich Suchwort > beginnt mit dem Suchwort > enthält es; bei
   Gleichstand zuerst zuletzt benutzte Emojis, dann die Reihenfolge von Unicode. Mehrere Suchwörter: alle müssen passen (UND). Groß-/Kleinschreibung
   und Umlaute egal („herz“ = „Herz“, „gluecklich“ = „glücklich“). Sprachen: Tastatursprache zuerst, dann die übrigen aktiven Sprachen.
   Ohne Index (fehlende Datei): die alte Wörterbuchsuche bleibt der Rückweg.
3. Keine Obergrenze: die Ergebnisfläche scrollt senkrecht, sichtbar wie bisher 2 Reihen (Hochformat).
4. Sofort einfügen: der Tipp sendet das Emoji sofort (vor `finish()`), `onStop` sendet nur noch, wenn nichts gesendet wurde; keine
   Schließ-Animation.

**93b durchgehende Ansicht (danach, größer):** alle Kategorien in einer senkrechten Liste mit Überschriften; die Kategorie-Leiste springt an die
Stelle und markiert beim Scrollen die sichtbare Kategorie; „Zuletzt benutzt“ oben. Eigenes Konzept-Kapitel vor dem Bau (Speicher, Tempo bei
~3.700 Emojis, Langdruck-Varianten, Löschen-Taste, Emoji-Mixer).

## 4. Abnahme-Zeilen 93a

| # | Ausgangslage beim Owner | Aktion | Erwartung | Gegenfall | Nachweis |
| --- | --- | --- | --- | --- | --- |
| 1 | deutsche Tastatur, Suche offen | „herz“ | ❤️ unter den ersten drei, mehr als 16 Treffer erreichbar per Scrollen | ❤️ fehlt, Ende bei 16 | Unit-Test Index, G |
| 2 | dto. | „lachen“, „daumen“, „feuer“, „flagge deutschland“ | 😂/😆, 👍, 🔥, 🇩🇪 vorn | nur unscharfe Treffer | Unit-Test |
| 3 | englische oder spanische Tastatur | „heart“, „corazón“ | ❤️ vorn | nur deutscher Index | Unit-Test |
| 4 | Treffer sichtbar | Tipp auf ein Emoji | steht im Feld, bevor das Suchfenster zu ist | Warten auf die Animation | G (Zeit bis Text im Feld), O |
| 5 | Treffer sichtbar | Zurück/Abbrechen | nichts eingefügt | Emoji trotzdem eingefügt | G |
| 6 | Suchwort ohne Treffer | „xyzq“ | leere Fläche, kein Absturz | Absturz | Unit-Test |
| 7 | Gerät stellt ein neues Emoji nicht dar | Suche | erscheint nicht als Kästchen | Tofu-Kästchen | Unit-Test (Filter) |
| 8 | Passwortfeld/Inkognito | Suche | wie bisher (kein Lernen, Zuletzt-benutzt-Regel wie bisher) | neue Speicherung | Codeprüfung |

G = Gerätetest im Emulator mit echten Tasten, O = nur der Owner am Telefon.

## 5. Etappe 93b: durchgehende Ansicht (Konzept vor dem Bau)

Owner (2026-11-22): „Fix bitte bei den Emojis, dass bei der Page ein durchgängiger Scroll ist.“ Eine Einstellung dafür gibt es nicht (geprüft:
`Settings.PREF_EMOJI_*` kennt nur Schriftgröße, Tastenbreite, Hautfarbe, Systemgrenze).

Heute: `EmojiPalettesView` hat einen waagerechten `ViewPager2`, eine Seite je Kategorie; jede Seite ist eine senkrechte `RecyclerView`, deren
Einträge Teilseiten (`EmojiPageKeyboardView`) dieser Kategorie sind (`EmojiPalettesAdapter`).

Plan: der `ViewPager2` wird durch eine einzige senkrechte `RecyclerView` ersetzt, deren Einträge die Teilseiten aller angezeigten Kategorien
nacheinander sind (Zuletzt benutzt zuerst, dann die Reihenfolge der Kategorie-Leiste). Tipp auf eine Kategorie scrollt an deren erste
Teilseite (ohne Animation über weite Strecken); beim Scrollen markiert die Leiste die Kategorie der obersten sichtbaren Teilseite; die
Seitenanzeige (Balken unter der Leiste) zeigt den Fortschritt über die ganze Liste. Seitliches Wischen gibt es nicht mehr.

| # | Ausgangslage | Aktion | Erwartung | Gegenfall | Nachweis |
| --- | --- | --- | --- | --- | --- |
| B1 | Emoji-Ansicht, Smileys | nach unten scrollen bis ans Ende der Smileys | es geht ohne Halt in „Menschen“ weiter, die Leiste markiert „Menschen“ | Halt am Ende, seitlich wischen nötig | Robolectric (Adapter: Folge der Einträge), G (Wisch im Emulator, Bild) |
| B2 | dto. | Tipp auf „Flaggen“ | Liste springt an den Anfang der Flaggen, Leiste markiert sie | Sprung an eine falsche Stelle, langes Durchscrollen | G |
| B3 | dto. | Wisch nach oben aus „Menschen“ | zurück in die Smileys | — | G |
| B4 | Zuletzt benutzt oben | Emoji tippen | eingefügt; „Zuletzt benutzt“ springt nicht unter dem Finger | Liste verschiebt sich beim Tippen | Codeprüfung (`flushPendingRecentKeys` erst beim Verlassen), G |
| B5 | Langdruck auf ein Emoji mit Hautfarben | Variante wählen | wie bisher | Scrollen unterbricht den Langdruck | G |
| B6 | Emoji-Ansicht neu geöffnet | — | steht wieder bei der zuletzt gewählten Kategorie | immer ganz oben | Codeprüfung |
| B7 | ~3.700 Emojis | schnell scrollen | flüssig | Ruckeln beim Wechsel | nur O |
| B8 | Emoji-Mixer, Löschen-Taste, ABC-Taste | wie bisher | unverändert | — | vorhandene Tests |

## 6. Nachtrag Vollprüfung (Etappen 115–118, 2026-12)

- 115: Die Sprache eines Worts bestimmt nicht mehr das Hauptwörterbuch des Layouts, das „cat“ und „chain“ auch im Deutschen kennt; deutsche,
  englische und spanische Stichwörter gelten auf jedem Layout. Ein Emoji, das keinen Platz in der Leiste hat, zählt nicht als gezeigt
  (darum verschwand der Geist ab „ghos“). Nie eine Autokorrektur.
- 116: Der Suchtext lebte im `companion object` der Suche und überstand das Schließen; jetzt gehört er zur Anzeige.
- 117: Suche im Textfeld („:herz“) mit demselben Index, eigene Regeln in `InlineEmojiSearch.kt` (vorher: alles bis zum Zeilenende).
- 118: volle Liste „Zuletzt benutzt“, Überschrift, Sprungmarken, Inkognito, Ziel-App.
- Offen: In drei von rund 3 900 geprüften Vertippern verdrängt ein Emoji das richtige Wort aus den drei Plätzen („clar“, „Stund“, „falöe“).

## 7. Etappe 132: die Emoji-Seite neu im Block-Stil

Auftrag des Owners (2026-12-22): „Bei emojis ist die untere leiste meine frühere Idee, die ich verwerfe und dir die Freiheit gebe, die komplette
Emoji-page neu in Block zu denken, inkl. buttons und verhalten beim neu öffnen. Denk da wie ein Mensch der möglichst wenig tun möchte um bei
emojis den richtigen zu finden und trotzdem das Menü behalten will. Bedenke, dass die aktuelle Tastatur sehr flach ist und das Menschen
gegebenenfalls oversight wollen.“

**Was ein Mensch hier will, in dieser Reihenfolge:** (1) das Emoji zu dem, was gerade im Text steht, (2) eins von denen, die ich immer nehme,
(3) eins, von dem ich den Namen weiß, (4) eins, von dem ich nur weiß, wie es aussieht. Jeder Fall soll einen Tipp kosten, (3) und (4) so wenige wie
möglich. Danach bleibt die Seite offen.

**Was heute dagegen spricht** (gerendert, 5 Reihen Tasten): 32 Emojis sichtbar, 8 je Reihe mit viel Luft; die Seite öffnet dort, wo man gestern
aufgehört hat, statt bei den letzten Emojis; bis zu 32 zuletzt benutzte füllen die flache Fläche ganz; die Kategorien darunter haben keine
Überschrift; unten sind „Suchen“ und „Mixer“ gleich groß, obwohl die Suche viel öfter gebraucht wird; die Mixer-Leiste ist grau statt in Block-Farben.

| Teil | Neu |
| --- | --- |
| Liste | „Passt zum Text“ (eine Reihe, nur wenn etwas passt), „Zuletzt benutzt“ (zwei Reihen, im Überblick alle), dann jede Kategorie mit Überschrift. Jeder Abschnitt ist eine Platte aus Stein. 9 statt 8 je Reihe, Reihen enger |
| Oben | Kategorien auf einer Platte. Ein heller Stein gleitet zur Kategorie, in der man ist. Tippen springt hin; mit dem Finger über die Leiste fahren blättert durch alle Kategorien |
| Überblick | Der Knopf rechts oben zieht die Fläche auf etwa das 1,75-Fache, höchstens 62 % des Bildschirms. Die Wahl bleibt gemerkt. Im Querformat, wo kein Platz ist, fehlt der Knopf |
| Unten | [ABC] [Emojis suchen, breit] [Mixer als Symbol] [Löschen] [Enter, wo das Feld es will] |
| Neu öffnen | Immer oben, bei den passenden und den letzten Emojis. Ausnahme: Wer in 10 Sekunden zurückkommt oder aus der Suche kommt, steht, wo er war |
| Tippen | Das Emoji springt auf einem hellen Stein kurz auf |

**„Passt zum Text“ (bis Etappe 135; seitdem Abschnitt 8):** die letzten sechs Wörter vor dem Cursor, das neueste zuerst, gegen die vorhandene Stichworttabelle (`EmojiSuggestions`,
`EmojiKeywords`). Nur auf dem Gerät. Nicht in Passwortfeldern, nicht im Inkognito, nicht bei gesperrtem Gerät, nicht bei ausgeschalteten
Emoji-Vorschlägen. Während die Seite offen ist, bleibt die Reihe stehen: Nichts verschiebt sich unter dem Finger.

**Uhr lange drücken** leert „Zuletzt benutzt“ wie bisher, aber erst beim Loslassen: Wer den Finger auf der Uhr ausruht und dann blättert, verliert nichts.

**Verworfen:** Kategorien unten bei den Daumen (dort liegen Löschen und Enter, die man blind trifft); seitliches Blättern (das hat der Owner in 93b
abgeschafft); ein eigener Reiter „Vorschläge“ (kostet einen Tipp mehr als eine Reihe ganz oben); die Höhe beim Scrollen von selbst ändern (die App
darunter springt dann mit).

| # | Ausgangslage | Aktion | Erwartung | Gegenfall | Nachweis |
| --- | --- | --- | --- | --- | --- |
| E1 | „alles gute zum geburtstag“ im Feld | Emojis öffnen | 🎂 steht in der ersten Reihe | Reihe fehlt oder passt nicht | Test |
| E2 | Passwortfeld, Inkognito | Emojis öffnen | keine Reihe „Passt zum Text“ | Text wird gelesen | Test |
| E3 | gestern bei „Flaggen“ aufgehört | Emojis öffnen | oben, bei den letzten Emojis | steht bei „Flaggen“ | Test |
| E4 | bei „Tiere“ | ABC und in 10 s zurück, oder Suche und zurück | steht bei „Tiere“ | springt nach oben | Test |
| E5 | ab der flachen Höhe | Überblick antippen | mehr Reihen, das Textfeld bleibt sichtbar; nach dem nächsten Öffnen noch so | Fläche verdeckt das Feld | Test, O |
| E6 | Finger auf der Kategorie-Leiste | zur Seite fahren | Kategorien blättern mit, der helle Stein folgt | nur Tippen geht | Test, O |
| E7 | Mixer, Hautfarben, langer Druck, Löschen | wie bisher | unverändert | — | vorhandene Tests |

## 8. Etappe 136: „Passt zum Text“ versteht den ganzen Satz

Befund des Owners mit Build 70: „Die Idee ist fenomenal, aber nicht ausgereift. Ich glaube die app kennt vorallem einprogrammierte Fälle oder?“
Sein Beispiel: „komme heute Sparring“, darunter nur 🫴. Er hat recht: Die Reihe schlug jedes Wort einzeln in einer Liste von Stichwörtern nach
(„komme“ → 🫴), kannte „Sparring“ nicht und wusste nichts vom Satz.

**Neu:** Ein kleines Sprachmodell nur für diese Reihe. Jedes Wort hat eine Bedeutung in 48 Zahlen, aus frei verfügbaren Wortdaten vorab am Rechner berechnet.
Aus den Wörtern der Nachricht wird eine Bedeutung des Satzes: Seltene Wörter zählen mehr als häufige, der letzte Satz mehr als die davor. Dazu
kommen Wörter und Wortpaare, die in Beispielnachrichten etwas Eigenes sagen („lach mich tot“). Aus der Bedeutung folgt für jedes der 1555 Emojis ein
Wert. Das Telefon schlägt nur nach und rechnet weniger als eine Millisekunde auf dem Rechner der Entwicklung; es braucht kein Netz.

| Teil | Regel |
| --- | --- |
| Wörter | 60 000 deutsche, 30 000 englische, 30 000 spanische, auf jedem Layout gemischt; unbekannte deutsche Zusammensetzungen werden geteilt; „müüüde“, „muede“, „hahahaha“ zählen wie das Wort |
| Nichts passt | keine Reihe: bei Zahlen, unbekannten Wörtern, angefangenen Sätzen („er ist“), reinen Absprachen, soweit das Modell sie erkennt |
| Tod, Krankheit, Gewalt, Verzweiflung | Dort stehen nur Emojis einer kurzen Liste (Trauer, Trost, Halt, Hilfe). Ob es so weit ist, entscheidet ein eigener Richter über den ganzen Satz; er hat aus ernsten und harmlosen Nachrichten mit denselben Wörtern gelernt. Wörter und Muster einer Liste reden mit, sie entscheiden nicht: „ist … gestorben“ spricht dafür, eine Redensart wie „Handy ist tot“ dagegen. „Akku tot“ und „ich lach mich tot“ bleiben harmlos, „Akku war tot, Mama ist gestorben“ ist ernst. Nur wo jemand in Gefahr sein kann („umbringen“), entscheidet die Liste allein |
| Gruppen von Menschen | Die Wörter der Liste (Herkunft, Religion, Behinderung, Körper, Sexualität) geben für sich allein keine Reihe, und eine bloße Vermutung („er ist jude“ → 😢) wird nicht gezeigt; neben ihnen stehen die Emojis einer zweiten Liste nie (Lachen, Tiere, Clown, Waffen) |
| Links, Mailadressen, Codes | sagen nichts |
| Deine Wahl | Die Tastatur merkt sich zu den ein bis drei aussagekräftigsten Wörtern, welches Emoji du genommen hast. Einmal genommen steht es in der Reihe, nach zwei- bis dreimal vorn. Es gilt schwächer auch für verwandte Wörter („Sparring“ → „Kickboxen“) und verblasst (Halbwertszeit 120 Tage). Sie lernt nur aus Wörtern, die du in diesem Feld selbst geschrieben hast (ein Tippfehler zählt als das korrigierte Wort), nicht aus Eingefügtem, und nichts in ausgeschlossenen Apps, im Inkognito und bei gesperrtem Gerät |

**Gemessen** an Sätzen, die nichts vom Modell wussten und die das Modell nie gesehen hat. „Passt“ heißt: Das Emoji steht in der Liste, die zu dem Satz geschrieben wurde.

| | erstes passt | eins der ersten fünf passt | ein albernes unter den ersten fünf | leer |
| --- | --- | --- | --- | --- |
| 283 Sätze, nie zum Entwickeln benutzt: bis Build 71 | 19 % | 40 % | 17 % | 15 % |
| dieselben, neu | **59 %** | **87 %** | 6 % | 2 % |
| 370 Sätze, an denen entwickelt wurde: bis Build 71 | 23 % | 39 % | 24 % | 16 % |
| dieselben, neu | 73 % | 92 % | 11 % | 3 % |

**Grenzen, ehrlich:** Die Beispielnachrichten und die Prüfsätze hat eine KI geschrieben, nicht echte Menschen. Wo nichts passt, zeigt die Reihe noch zu oft etwas (still bei
5 von 17 solchen Sätzen). Verneinung und Ironie versteht sie nur, wo ein Wortpaar sie verrät. Namen, Spiele und Insider kennt sie nicht; dafür ist das Merken da.
Ernstes ohne deutliches Wort erkennt sie oft nicht („Grandma didn't make it“, „it's stage 4“): Von 160 solchen Nachrichten, nie zum Entwickeln benutzt, stand neben 48 irgendwo in der Reihe
ein unpassendes Emoji, meist 😅 oder 😂, bei 30 unter den ersten fünf (bis Build 71: neben 9, dort passte aber auch nur in 6 % eins der ersten fünf, jetzt in 81 %). Umgekehrt bekommen manche harmlosen
Sprüche nur ernste Emojis („Mein Auto ist tot“).

**Verworfen:** Listen von Redensarten, die ein ernstes Wort ganz zurücknehmen, statt nur dagegen zu sprechen (drei Fassungen gebaut; jede neue Ausnahme verschluckte echte Todesfälle, „im Auto gestorben“ wegen „Auto tot“); ein echtes Sprachmodell auf dem Telefon (hunderte MB, Sekunden Wartezeit); ein Dienst im Netz (der Text verließe das Gerät); mehr Stichwörter von Hand (genau
das, was ihn gestört hat). Die Emojis in der **Leiste** beim Tippen bleiben, wie sie sind; das Modell auch dort zu nehmen ist ein Vorschlag (`docs/ROADMAP.md` → 136).

| # | Ausgangslage | Aktion | Erwartung | Gegenfall | Nachweis |
| --- | --- | --- | --- | --- | --- |
| E8 | „komme heute Sparring“ | Emojis öffnen | 🥊 unter den ersten drei | 🫴 | Test |
| E9 | „mein Opa ist gestorben“ | Emojis öffnen | 🕯️ 🖤 😢, kein 😂 | Lachen oder Party | Test |
| E10 | „sparring“, 🎸 aus der Liste genommen | nächstes Mal „sparring“ | 🎸 steht in der Reihe, nach einigen Malen vorn | nichts gelernt | Test, O |
| E14 | Text eingefügt oder schon im Feld, dann ein Emoji | „Was ich mir gemerkt habe“ | nur selbst geschriebene Wörter | fremde Wörter gemerkt | Test |
| E11 | Passwort, Inkognito, Lernpause, gesperrt | Emoji nehmen | nichts gemerkt, Text nicht gelesen | gemerkt | Test |
| E12 | „Was ich mir gemerkt habe“ | Wort löschen, alle vergessen | sofort weg | bleibt | Test |
| E13 | Seite direkt nach dem Start der Tastatur geöffnet | warten | die Reihe kommt innerhalb einer Sekunde dazu, später nicht mehr | verschiebt sich unter dem Finger | Test, O |
