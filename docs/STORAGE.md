# Speichergrenzen

Die APK verwendet als Manifest-Voreinstellung Credential Encrypted Storage (CE).
`App.attachBaseContext` bewahrt diesen ursprünglichen Kontext auf, bevor der
bestehende Tastaturcode ausdrücklich einen Device Encrypted Context (DE) erhält.
Auch LatinIME, Rechtschreibdienst, Einstellungen und Emoji-Suche verwenden für
ihren bisherigen Datenpfad DE. Beide FileProvider verwenden denselben DE-Kontext
wie ihre Produzenten. Es werden keine privaten Android-APIs oder erratenen
Dateisystempfade benutzt.

Das ist notwendig, weil Android zwar die öffentliche Methode zum Erzeugen eines
DE-Kontexts anbietet, die umgekehrte Methode aber nicht Teil des öffentlichen SDK
ist. Ein globaler DE-Standard kann deshalb nicht für die neuen Zugangsdaten gelten.

## Zugangsdaten

- Zugriff ausschließlich über den aufbewahrten CE-Kontext und `noBackupFilesDir`.
- Nur feste Slots (`OPENAI`, `ANTHROPIC`, `GEMINI`; je eine Datei und eigener authentifizierter
  Slotname); keine Schlüssel als Dateinamen, Aliase oder Logbestandteile.
- AES-256-GCM mit zufälligem 96-Bit-IV, 128-Bit-Tag und authentifiziertem Slotnamen.
- Der Android Keystore verwahrt den AES-Schlüssel. Bearer-Tokens liegen nur als
  authentifizierter Geheimtext in begrenzten, atomar geschriebenen Dateien.
- Keine automatische Neuerzeugung eines fehlenden Schlüssels bei vorhandenen
  Geheimtextdateien. Beschädigungen führen zu einem neutralen Fehler.
- Sperrstatus und Benutzerentsperrung werden vor jedem Zugriff geprüft. Fehlende
  Systemdienste bedeuten keinen Zugriff. Vor Android 6 ist die Funktion gesperrt.
- Weder automatische Backups noch die bisherigen manuellen ZIP-Exporte oder
  FileProvider-Wurzeln umfassen diesen Ordner. Modellnamen liegen in separaten
  CE-Einstellungen, nicht in den exportierbaren Tastatureinstellungen.

Das Eingabeformular lädt gespeicherte Schlüssel niemals zurück. Eingaben sind
maskiert, nicht Teil des gespeicherten Activity-Zustands und werden bei ON_STOP,
Verlassen oder Speichern geleert. Das Fenster bleibt mit FLAG_SECURE geschützt.
Mutable Kopien werden nach Gebrauch gelöscht; unveränderliche Strings und
interne Kopien in Android/HTTP lassen sich nicht zuverlässig aus dem RAM löschen.

## Update-Prüfung

- Kein Zugangsdatum: Das Release-Repository `Tra1c0/SecondHandAgenticKeyboard` ist öffentlich, die App
  sendet keinen `Authorization`-Header und speichert keinen Token.
- CE-Einstellungen `agent_updates` (nicht in den exportierbaren Tastatureinstellungen): Schalter
  der täglichen Suche (`daily`, Standard aus), zuletzt gemeldeter Build (`notified_build`) und
  das letzte Ergebnis (`status`, `status_number`, `status_error`: nur Art, Build-Nummer oder
  Fehlercode, nie eine Antwort von GitHub) mit dem Zeitpunkt der letzten Prüfung (`checked_at`,
  Millisekunden, 0 = nie; seit 38h, für die Karte „Updates“ in System & Daten).
- Seit 54 dort auch: der neuere Build der letzten erfolgreichen Prüfung (`known_build`, 0 = keiner),
  sein Release-Text als Markdown ohne Steuerzeichen (`known_notes`, höchstens 8 KiB UTF-8,
  `known_notes_truncated`), die installierte Versionsnummer, mit der diese Prüfung verglich
  (`compared_version`), „Später“ für den Dialog (`later_build`) und die Version, deren „Neu in
  Build N“ gezeigt wurde (`seen_version`). Der Release-Text ist der öffentliche Text des Releases,
  nichts Persönliches; er wird nur angezeigt, nie geloggt oder weitergegeben.
- Seit 56 dort auch: Schalter „Neue Builds sofort melden“ (`on_open`, Standard an), Beginn der
  letzten Prüfung beim Öffnen der Tastatur (`open_attempt_at`, Millisekunden Wanduhr, 0 = nie; gilt
  über Neustarts für die 15 Minuten), Fehlschläge dieser Prüfung in Folge (`open_failures`, 0–4, für
  die Verdopplung der Wartezeit) und der `ETag` der Release-Liste, aus der `known_build` stammt
  (`etag`, höchstens 256 Zeichen sichtbares ASCII; gesendet als `If-None-Match`, solange
  `compared_version` die installierte Version ist). Alles öffentliche oder technische Werte, nichts
  Getipptes, nie geloggt.
- In der APK (54): Asset `agent/release_notes.md`, beim Bauen aus `release-notes/next.md` kopiert;
  gelesen nur für „Neu in Build N“ (höchstens 256 KiB).
- Download nach `cacheDir/agent_update/update.apk` im CE-Kontext, höchstens 120 MB, Prüfsumme
  höchstens 4 KiB, Release-Liste höchstens 2 MiB. Die Datei wird nach der Übergabe an den
  Installer, bei jedem Fehler und beim nächsten Öffnen der Seite oder Lauf des Jobs gelöscht.
- Der tägliche Job (JobScheduler, ID `0x41475550`, persistiert über Neustarts) liest nichts vor
  dem ersten Entsperren; Dienst und Empfänger sind nicht `directBootAware`.

## Prüflimits

JVM-/Robolectric-Tests verwenden für den Algorithmus einen injizierten AES-Schlüssel.
Sie prüfen Manipulationen, Slotbindung, Größenlimits, Sperren und Dateigrenzen,
ersetzen aber keinen Hardware-Keystore- und Neustart-vor-Entsperren-Test.
Die verwendete Robolectric-Version unterstützt API 21 nicht; die Capability-Grenze
ist separat geprüft, Android-5-Gerätekompatibilität bleibt offen.

Vor Freigabe prüfen: Neustart ohne erstes Entsperren → Tippen bleibt möglich,
keine Geheimniszugriffe; danach Entsperren → explizite Aktion kann Zugangsdaten
verwenden. Außerdem Clipboard-Dateifreigabe und Emoji-Wörterbuch auf einem Gerät
prüfen, weil beide denselben DE-Pfad wie die Eingabe-Engine benötigen.

## Auftragsstatus (12a)

`agent_runs/status.sealed` liegt in CE/noBackup, mit eigenem AES-GCM-Alias
`agent.runs.v1` und AAD `AgentKeyboard/ActionRuns/v1`. Nur begrenzte Metadaten,
keine Inhalte oder Ergebnisse. Alte aktive Prozesse werden UNKNOWN; es gibt
keinen Scheduler und keine automatische Wiederholung. Höchstens 20 Einträge,
terminale Einträge sieben Tage. Löschen ist ausdrücklich über die Oberfläche
vorgesehen; beschädigte Dateien werden nicht still überschrieben.

Seit 12b wird der Intent vor dem echten Providerstart gespeichert. RAM enthält
nur die IDs tatsächlich aktiver Aufträge, damit bei gesperrtem Gerät gescheiterte
Abschlüsse nach Entsperren UNKNOWN werden. Die Registry ist kein Retry-Puffer und
enthält weder Texte noch Ergebnisse. Statusmeldungen sind in KI-Einstellungen
lesbar und löschbar.

## Workflow-Konfiguration (13b1)

`agent_workflows.json` liegt in CE/noBackup. Es enthält ausschließlich die
zugelassenen Konfigurationsfelder, keine Quelltexte, Ergebnisse oder Credentials.
Speicherwrapper `storageVersion:1`, zufällige `generation`, `configuration` mit
Austauschformat1. Jede Mutation prüft die gelesene Generation unter demselben Lock
und ersetzt sie durch einen neuen UUID-Token; auch identischer Import verhindert
so veraltetes Überschreiben. Die Generation wird nicht exportiert. Höchstens zehn
Abläufe, Austauschdatei32.768Bytes plus begrenzter Speicherwrapper.

Workflow-Austauschformat2 ergänzt ausdrücklich `condition:null` oder ein streng
validiertes Objekt mit `predicate`, `literal`, `minimumLength`, `negated`. Format1
wird ohne Bedingung gelesen; zusätzliche v2-Felder werden in v1 weiterhin abgelehnt.
Der lokale Speicherwrapper bleibt storageVersion1 mit Generationstoken. Neue
Schreibvorgänge/Exporte verwenden Format2, ohne Daten oder Berechtigungen zu ergänzen.

Skill-Austauschformat2 ergänzt `workflowId:null` für Builtins oder eine kanonische
UUID genau bei `action:workflow`. Format1 migriert ausschließlich zu Builtin/null;
neue Fähigkeiten/Felder unter alter Version bleiben unzulässig. Es werden keine
Workflowinhalte oder Zugangsdaten in Skill-Dateien eingebettet.

Seit Etappe 15 schreibt das Journal Schema3: zusätzlicher Subject-Typ `tool` mit genau den Feldern
`kind` und `tool` (feste Werkzeug-ID), ohne Provider, Modell oder Nutzdaten. Schema2 wird weiter
gelesen; ein Schema-2-Dokument mit `tool`-Eintrag wird als Ganzes abgewiesen und nicht überschrieben.

Laufmetadaten verwenden seit13f1 JSONschema2 mit RunSubject(TextAction, Workflow,
WorkflowBuilder), optionalem WorkflowStepLink und rollenspezifischen Pflichtfeldern.
Schema1-action wird ausdrücklich in TextAction migriert. Kryptokontext/Alias/AADv1
bleiben unverändert, damit alte authentifizierte Dateien lesbar bleiben. Keine
Prompts, Eingaben, Resultate, Zugangsdaten oder Editor-Tokens in irgendeinem Subject.

## Vorlage „Flacher Look“ (19a)

- Datei: SharedPreferences `agent_flat_preset_backup` im Standardspeicher der App (wie
  `agent_keyboard_profiles`).
- Inhalt: `present` (Boolean), `keys` (Menge der gesicherten Schlüssel) und je ersetzter Einstellung ein Eintrag `value:<Schlüssel>` mit dem
  Wert vor dem Anwenden (String, Boolean oder Float). Fehlt der Eintrag, war die Einstellung
  vorher nicht gesetzt und wird beim Wiederherstellen entfernt.
- Nur Darstellungs- und Layout-Einstellungen (Liste: `FlatPreset.values()`), keine Texte,
  Lerndaten oder Zugangsdaten. Wird beim Wiederherstellen geleert.

## Block-Look (127) und Reste eigener Designs

- Der Look steht in `theme_colors` und `theme_colors_night` (immer gleich: `block_wein`, `block_tinte`, `block_tanne` oder
  `block_bernstein`), dazu fest `theme_style` und `icon_style` = `Flat`, `theme_auto_day_night` und `theme_key_borders` = aus;
  Tastenabstände sind entfernt. `BlockLooks.ensure` stellt das bei jedem App-Start und nach dem Wiederherstellen einer
  Sicherung her. Größen (Höhe, Ränder, untere Reihe im Hochformat) schreibt es nur, wenn vorher ein anderes Design gewählt war.
- Von vor 127 können liegen bleiben und werden nicht mehr gelesen: `agent_designs` (Liste eigener Designs),
  `user_colors_agent_design_<id>`, `agent_key_corner_radius`, `agent_key_font`, `agent_design_background`,
  `agent_design_background_hash` in den Tastatureinstellungen und die Bilder unter `files/agent_designs/` sowie
  HeliBoards `custom_background_image`. Nichts davon wird gelöscht; ein älterer Build fände sie wieder. HeliBoards Sicherung
  nimmt die Einstellungen mit, den Ordner nicht.

## RGB-Beleuchtung (26, 29)

- Eine Einstellung `agent_rgb_lighting` in den Tastatureinstellungen (geräteverschlüsselt wie
  alle Tastatureinstellungen). Fehlt sie, gilt die Vorgabe (aus); die Einstellungsseite entfernt
  sie, wenn alles wieder auf der Vorgabe steht.
- Format seit Etappe 29 (`v=2`): Text `schlüssel=wert` durch `;` getrennt, höchstens 4096 Zeichen
  (vorher 1024), z. B.
  `v=2;on=1;pattern=WAVE_HORIZONTAL;curve=0:0,1:1;period=4000;reverse=0;width=1.0;palette=rainbow;`
  `colors=FF0050,00C8FF,9B4DFF;sat=100;bright=100;mix=100;layers=KEY_BACKGROUND;`
  `areas=LETTERS,FUNCTIONAL,SPACE,NUMBER_ROW;tap=NONE;reactive=0;glow=800;fps=30;saver=1;keys=smooth;sep=0`
  (`RgbSettings.encode`). Neu: `curve` (Kurve als `x:y`-Paare mit `,`, höchstens drei
  Nachkommastellen, 2–24 Punkte, x streng steigend mit mindestens 0,01 Abstand, Enden 0 und 1,
  Werte 0–1), `keys` (`smooth` oder `solid` = jede Taste einfarbig), `sep` (1 = eigene Looks je
  Element) und je Element mit eigenem Look dieselben Look-Felder mit Vorsilbe `k.` (Tasten),
  `b.` (Hintergrund), `l.` (Beschriftung), `s.` (Vorschläge), `t.` (Leistenknöpfe), z. B.
  `b.pattern=INK;b.curve=…;b.period=12000`. Muster neu: `INK`, `DIAMONDS`, `SLATS`, `HATCH`,
  `LED`, `TOPO`.
- Gelesen wird feldweise (`RgbSettings.parse`): Fehlendes, Unbekanntes und Ungültiges bekommt die
  Vorgabe dieses Feldes (in einem eigenen Look: den Wert des gemeinsamen Looks), Zahlen werden
  begrenzt (Dauer 0,5–30 s, Nachleuchten 0,2–5 s, Wellenbreite 0,25–4, Helligkeit 10–100 %,
  2–6 Farben, Bildrate 30 oder 60). Eine kaputte Kurve (zu viele Punkte, NaN, unlesbar) wird
  verworfen.
- Übernahme alter Einstellungen (Etappe 26, `v=1`): Ohne `curve` wird `wave` (und `steps`,
  2–12) zur passenden Vorlage-Kurve; der eine Look gilt für alle Elemente, Tasten weich. Die
  Einstellung wird dabei nicht umgeschrieben, erst die nächste Änderung auf der Seite speichert
  das neue Format.
- Designprofil: derselbe Text als Wert `agent_rgb_lighting`; beim Import feldweise begrenzt.
  Ein Designprofil von vor Etappe 26 hat den Wert leer und lässt die Beleuchtung unverändert;
  „Zurücksetzen“ schaltet sie aus.
- Sonst speichert die Beleuchtung nichts: Tipp-Positionen der Effekte (höchstens acht) liegen nur
  im Speicher und verfallen nach der Nachleuchtzeit und beim Ausblenden der Tastatur. Die
  Muster-Kacheln entstehen im Speicher und werden nicht auf die Platte geschrieben. Keine Texte,
  keine Logs.

## Eigene RGB-Lichtmuster (34)

- Einstellung `agent_rgb_patterns` in den Tastatureinstellungen (geräteverschlüsselt, neben
  `agent_rgb_lighting`), fehlt ohne eigene Muster. Inhalt: JSON
  `{"format":"agent-keyboard-rgb-patterns","version":1,"patterns":[…]}`, höchstens 24 Muster, Text
  höchstens 128 KiB (`RgbPatternJson.encodeLibrary`/`readLibrary`). Je Muster `id`, `name` und
  `layers` wie in der Datei unten. Eine neue ID ist zufällig: 12 Zeichen aus `a–z0–9`
  (`SecureRandom`), eindeutig in der Liste; sie hängt nicht von den vorhandenen IDs ab, Löschen des
  neuesten Musters und Neuanlegen gibt also nicht dieselbe ID. Gelesen werden IDs aus
  Kleinbuchstaben und Ziffern mit 1–12 Zeichen; kürzere IDs (`p1`, `p2` … aus dem ersten Build von
  34, hochgezählt) bekommt `RgbOwnPatterns.migrate` einmal neue zufällige IDs (beim ersten Laden
  der Tastatur oder der RGB-Seite), die Beleuchtung und das gespeicherte Designprofil ziehen mit.
  Beim Lesen wird ein kaputter Eintrag übersprungen (ungültige oder doppelte ID, unbekanntes Feld,
  falscher Wert). Ein Text, der als Ganzes nicht lesbar ist (zu groß, kein strenges JSON, fremdes
  Format, `version` > 1), wird nicht überschrieben: Die Seite zeigt einen Hinweis, Schreiben,
  Neuanlegen und Import sind gesperrt, gezeichnet wird das eingebaute Muster. Mit HeliBoards
  Einstellungs-Sicherung wird sie wie alle Tastatureinstellungen mitgesichert.
- Die Beleuchtung (`agent_rgb_lighting`) nennt ein eigenes Muster nur über seine ID und eine
  Inhaltsprüfung: Feld `own` im gemeinsamen Look bzw. `k.own`, `b.own`, `l.own`, `s.own`, `t.own`
  je Element, Wert `<id>.<prüfung>`, z. B. `…;mix=100;own=k3j9x0a1b2c3.1f2e3d4c;layers=…`. Die
  Prüfung sind 8 Hexziffern eines 64-Bit-FNV-1a über die Ebenen, wie sie in der Liste stehen
  (`RgbPatternJson.fingerprint`, ohne Namen: Umbenennen ändert sie nicht). `own` wird nie vom
  gemeinsamen Look geerbt. Fehlt die ID in der Liste oder passt die Prüfung nicht (gelöscht,
  neu angelegt, Designprofil von einem anderen Telefon), zeigt das Element sein eingebautes
  `pattern`, nie ein anderes eigenes Muster. Ein Wert ohne Prüfung (`own=p3`, erster Build von 34)
  gilt nur, solange die Liste diese alte ID noch hat. Jede Änderung der Liste
  (`RgbOwnPatterns.write`) schreibt die Beleuchtung und das gespeicherte Designprofil
  (`agent_keyboard_profiles`, Gruppe `DESIGN`) mit der neuen Prüfung bzw. ID neu; ein gelöschtes
  Muster fällt dort heraus. Designprofile enthalten deshalb nur ID und Prüfung, nicht das Muster.
- Exportdatei (vom Nutzer gewähltes Dokument, `AgentDocumentIO`, nur `content://`): UTF-8-JSON,
  höchstens 16 KiB, ohne ID:
  `{"format":"agent-keyboard-rgb-pattern","version":1,"name":"Polarlicht","layers":[{"generator":"NOISE",`
  `"blend":"NORMAL","speed":0.35,"angle":30,"scale":1.4,"offsetX":0.1,"offsetY":-0.2,"opacity":90,`
  `"curve":"0:0,1:1","reaction":"NONE","palette":"FIXED","stops":[{"at":0,"color":"#00FF80"},…]}]}`.
  Felder einer Ebene: `generator` (`FILL`, `LINEAR`, `RADIAL`, `CONIC`, `WAVES`, `PLASMA`, `NOISE`,
  `STRIPES`, `RIPPLE`, `SPOTLIGHT`, `CONTOUR`, `SPARKLE`), `blend` (`NORMAL`, `ADD`, `MULTIPLY`,
  `SCREEN`), `speed` (−4…4, Schritte 0,05), `angle` (Grad, modulo 360), `scale` (0,25…8, Schritte
  0,05), `offsetX`/`offsetY` (−1…1, Schritte 0,01), `opacity` (0…100), `curve` (Text wie in
  `agent_rgb_lighting`), `reaction` (`NONE`, `PULSE`, `RIPPLE`, `KEY_GLOW`), `palette` (`FIXED`,
  `HUE_CYCLE`), `stops` (2–8 mit `at` 0…1 und `color` `#RRGGBB`). Pflicht: `format`, `version`,
  `name` (1–32 Zeichen, keine Steuer- oder Formatzeichen, keine Zeilen- oder Absatztrenner
  U+2028/U+2029, keine einzelnen Surrogate, kein `<`/`>`, kein `://` oder `www.`),
  `layers` (1–4), in jeder Ebene `stops`; sonst gilt die Vorgabe. Streng (`StrictJson`): keine
  Kommentare, kein Komma am Ende, keine doppelten Schlüssel, höchstens 8 Ebenen tief, 512 Zeichen je
  Text, 256 Einträge je Liste, `\u` mit genau vier Hexziffern. Abgelehnt wird die ganze Datei bei unbekanntem Feld (auf jeder Ebene),
  falschem Typ, unbekanntem Namen, kaputter Farbe oder Kurve, zu vielen oder zu wenigen Ebenen oder
  Stopps, ungültigem Namen und `version` > 1; Zahlen werden begrenzt (schon als Double, `1e300`
  wird zur Obergrenze, nicht zur Vorgabe) und gerundet. Eine Datei kann
  damit keinen Code, keine Adresse, kein Werkzeug, keinen Anbieter und keine Berechtigung
  mitbringen.
- Sonst nichts: Tipp-Positionen der Reaktionen und des Spots liegen wie bei 26/29 nur im Speicher
  (höchstens acht), werden in Passwortfeldern und im Inkognito-Modus gar nicht erst aufgenommen und
  beim Wechsel in ein anderes Feld verworfen. Keine Logs.

## Screenshot-Kopien (23d)

- Ort: `files/agent_screenshot/screenshot-<ID>.<Endung>` im gerätegeschützten Speicher (DE) der
  Tastatur, also schon vor dem ersten Entsperren lesbar; über den eigenen FileProvider
  (`clipboard_provider_authority`) für die Ziel-App freigegeben. Entsteht nur beim Tipp auf die
  Pille. Deshalb kurz gehalten: Kopien älter als 10 Minuten löscht jede Prüfung auf neue
  Screenshots, auch ohne Berechtigung, beim Ausschalten des Schalters werden alle gelöscht. Grenze:
  Eine App, die das Bild erst nach mehr als 10 Minuten liest (etwa ein späterer Upload aus
  einem Entwurf), findet es nicht mehr. Kein Backup, kein Protokoll.
- Einstellungen: `agent_screenshot_chip` (Schalter) und `agent_screenshot_dismissed` (ID des
  zuletzt benutzten oder geschlossenen Screenshots).
- Verlauf (23g bis 101, seit 102 entfallen): Früher kopierte die Tastatur neue Screenshots als Bild-Clip nach `files/clipboard/`
  (über `files/agent_screenshot_pending/`). Seit 102 nicht mehr; Reste in `files/agent_screenshot_pending/` löscht die Prüfung weiter.
  Die alten Einstellungen `agent_screenshot_history_entries`, `agent_screenshot_history_ids`, `agent_screenshot_history_id` und
  `agent_screenshot_history_files` liest nur noch die Übernahme (unten) und löscht sie danach.

## Screenshot-Ablage (102)

- Ort: Datei `files/agent_screenshot_shelf.json` im gerätegeschützten Speicher (DE) der Tastatur, neben der
  Zwischenablage-Datenbank; geschrieben ganz mit `AtomicFile` nach jeder Änderung (eigener Thread, immer der neueste Stand).
  Kein Bild, kein Pfad, kein Dateiname: nur Medienspeicher-IDs (`_ID`), Ordnernamen (vom Owner, 1–40 Zeichen), Pins und Zeiten.
  Nicht in der Sicherung (ZIP), wie die Zwischenablage-Datenbank. Nie geloggt.
- Format (Version 2, streng gelesen: genau diese Schlüssel, jede ID an höchstens einem Platz, Pins nur platzierter IDs, verborgene IDs
  nie platziert, höchstens ein automatischer Ordner, `nextFolderId` größer als jede Ordner-ID; Version 1 ohne `hidden` wird weiter gelesen):
  `{"version":1,"clearedBefore":<ms>,"nextFolderId":<n>,"fresh":[ids],"loose":[ids],"pinned":[ids],
  "folders":[{"id":<n>,"name":<Text oder null>,"number":<n>,"pinned":<bool>,"auto":<bool>,"members":[ids]}],"migrated":<bool>,
  "hidden":[ids]}`; `hidden` = Screenshots, die bei Sperre, im Inkognito-Modus oder in einem privaten Feld entstanden (nie gezeigt).
  `fresh` = neu und noch nicht gebündelt, `loose` = vom Owner in die Zwischenablage gezogen, `clearedBefore` = „Zwischenablage
  leeren“ (ganze Sekunden), `migrated` = Übernahme der alten Kopien erledigt.
- Unlesbarer Inhalt: Die Datei wird zu `agent_screenshot_shelf.json.bad` (eine ältere `.bad` wird ersetzt), die Ablage beginnt leer.
  Kann die Datei gar nicht gelesen werden (Ein-/Ausgabefehler), schreibt die Tastatur in diesem Prozess nie (nichts wird überschrieben).
- Vergessen wird eine ID, wenn der Medienspeicher sie in einer erfolgreichen, nicht leeren Antwort nicht mehr hat (gelöscht), oder
  beim Öffnen der Zwischenablage, wenn sie nicht mehr sichtbar ist (Aufbewahrung, „leeren“; nie angeheftete und nie Inhalte
  angehefteter Ordner). Ausschalten von „Screenshots anbieten“ oder des Verlaufs lässt nur Angeheftetes.
- Übernahme (einmal): Alte Screenshot-Kopien im Verlauf, unverändert, nicht angeheftet und mit Original gleicher Zeit im
  Medienspeicher, werden gelöscht; angeheftete werden über die Prüfsumme (Dateiname = SHA-256) unter den neuesten 300 Screenshots
  gesucht, gefunden → in der Ablage angeheftet und Kopie gelöscht; alle übrigen bleiben als normale Bilder. Danach `migrated = true`.

## Entpacken mitgelieferter Wörterbücher (Build 12)

- Temporäre Datei `files/dicts_extracting/<typ>.dict.<Thread>.tmp`, danach umbenannt nach
  `files/dicts/<Locale>/<typ>.dict`; bei einem Fehler gelöscht. Nie im Locale-Ordner (P80).

## Gemerkte Autokorrekturen (20a)

- Datei: SharedPreferences `agent_correction_memory` im gerätegeschützten Speicher (Direct Boot),
  wie die Lernwörterbücher der Engine. Schlüssel `rejected`: JSON-Liste von Einträgen
  „getippt␀korrigiert“, beides kleingeschrieben, älteste zuerst, höchstens 500.
- Entsteht nur mit eingeschaltetem „Rückgängig gemachte Korrekturen merken“. Kein Backup (die
  App schließt Backups aus), kein Protokoll. „Gemerkte Paare vergessen“ leert die Datei.

## Gelernte Tippfehler (20b)

- Datei: SharedPreferences `agent_typo_memory`, gerätegeschützter Speicher. Schlüssel `pairs`:
  JSON-Liste aus `{typed, lang, meant: [{word, form, total, contexts: {vorheriges Wort: Anzahl}}]}`,
  alles kleingeschrieben außer `form`, älteste getippte Form zuerst, höchstens 1000 Formen (über alle
  Sprachen) und 20 Kontexte je Wort. `lang` (seit 51) ist die Tastatursprache, in der das Paar gelernt
  wurde (z. B. `de`, `es`); Einträge ohne `lang` stammen von vorher, werden als `""` gelesen und
  gelten nur, wo ein Wörterbuch der aktuellen Sprache das gemeinte Wort kennt.
- Entsteht nur mit eingeschaltetem „Meine Tippfehler lernen“, kein Backup, kein Protokoll.
  „Gelernte Tippfehler vergessen“ leert die Datei.

## Gedächtnis (46)

- Datei: SharedPreferences `agent_phrase_memory` im gerätegeschützten Speicher (Direct Boot), wie
  die Lernwörterbücher. Bewusst lesbarer Text, keine Hashes: Der Owner sieht und löscht die
  Einträge auf der Seite „Was ich mir gemerkt habe“ (Abschnitt „Gedächtnis“).
  - `phrases`: erste Zeile `v1`, dann je Wortfolge `Gewicht;Tag;0|1;Text` (Gewicht mit drei
    Nachkommastellen, Stand am Tag der letzten Nutzung; Tag = Tage seit 1970 in UTC; `1` =
    angepinnt; Text 2–8 Wörter wie zuletzt getippt, mit Kommas, je Wort höchstens 32 Zeichen).
    Höchstens 2000 Folgen, darüber fallen die schwächsten nicht angepinnten; Halbwertszeit 30 Tage
    (angepinnte verblassen nicht, höchstens 200).
  - `own_words`: `v1`, dann `o;Wort` je eigenem Wort (höchstens 500) und `u;Zahl;Tag;Wort` je
    gezähltem Wort, das noch keins ist (höchstens 500, Nutzungen älter als 90 Tage zählen neu).
  - `shortcuts`: `v2`, dann `Zahl;STATUS;Fall;Kurzform;Erweiterung` (STATUS `COUNTING`, `READY`,
    `SHOWN`, `CREATED`, `DECLINED`; Fall `C`, wenn die Erweiterung nach einer großgeschriebenen
    Kurzform aufgezeichnet wurde, sonst `l`; höchstens 200). `v1` ohne Fall-Spalte (Test-Build bis
    zur zweiten Nachprüfung 46) wird weiter gelesen, als `l`. `CREATED` heißt seit der Nachprüfung 46
    „gemerkt“: Das Kürzel steht nur hier, nicht mehr im persönlichen Wörterbuch; seine Erweiterung
    ändert sich danach nicht mehr. Unplausible Paare verwirft das Lesen.
  - `excluded_apps`: Menge von Paketnamen (höchstens 50), in denen nichts gelernt und nichts
    angeboten wird.
- Geschrieben höchstens alle 30 Sekunden beim Tippen, beim Wechsel in ein anderes Feld und bei
  jeder Änderung auf der Seite, auf einem eigenen Hintergrund-Thread (Nachprüfung 46); beim
  Schließen der Tastatur bzw. Verlassen des Felds sofort (zweite Nachprüfung 46). „Alles
  vergessen“ macht noch wartende Schreibvorgänge ungültig. Rest-Risiko: Beim Tippen liegen bis zu
  30 Sekunden Gelerntes nur im Speicher und gehen verloren, wenn der Prozess in dieser Zeit endet. Im Speicher dazu: die Wortfolge des
  aktuellen Satzteils, die letzten 8 Commits mit Position (Abkürzungen), das zuletzt getippte Wort,
  die letzten 16 Wörter, die kein Hauptwörterbuch kannte, eine noch nicht gezählte Rücknahme und
  die schon gezählten Stellen („Wort@Position“, höchstens 200); beim Feldwechsel verworfen.
- Schalter `agent_memory` (Standard aus) und `agent_memory_snippets` (Standard an) in den
  Tastatureinstellungen. Ein angenommenes Abkürzungs-Angebot bleibt nur in `shortcuts`; ins
  persönliche Wörterbuch des Systems schreibt das Gedächtnis nichts (Nachprüfung 46, M1). Nur der
  Test-Build 20 legte Kürzel dort an (`UserDictionary`, Häufigkeit 250); solche Einträge bleiben,
  bis der Owner sie in „Persönliches Wörterbuch“ löscht, es gibt keine Migration.
- Gelöscht mit „Alles vergessen“, „Gelernte Wörter löschen“ und dem bestätigten Ausschalten von
  „Personalisierte Vorschläge“ (`phrases`, `own_words`, `shortcuts`; `excluded_apps` bleibt).
- Der Bausteinindex für passende Textbausteine (Wortmerkmale der eigenen Bausteine aus dem
  CE-Speicher) liegt nur im Speicher, nie auf der Platte; bei gesperrtem Gerät wird nichts gelesen.
- Entsteht nur mit eingeschaltetem Schalter und eingeschalteten „Personalisierten Vorschlägen“
  (zweite Nachprüfung 46), nie aus Passwortfeldern, Inkognito, Feldern ohne
  Lernen, ausgeschlossenen Apps, bei pausiertem Lernen oder gesperrtem Gerät. Kein Backup (die App
  schließt Backups aus), kein Protokoll, kein Export. „Alles vergessen“ leert `phrases`,
  `own_words` und `shortcuts`.

## Korrekturen im ganzen Feld (49)

- Datei: SharedPreferences `agent_field_corrections`, gerätegeschützter Speicher. Schlüssel
  `data`: JSON `{candidates: [{typed, lang, meant, session, position, seen}], learned: [{typed, lang,
  meant, seen}]}`; `lang` die Tastatursprache (seit 51, ohne `lang` wie bei 20b), `typed` kleingeschrieben, `meant` in der zu setzenden Schreibung, `session` eine
  Zufalls-/Zeitnummer des Felds (kein App-Name), `position` die Stelle im Feld, `seen` Zeit in ms.
  Höchstens 200 Kandidaten und 500 gelernte Paare, älteste zuerst verworfen.
- Entsteht nur mit „Meine Tippfehler lernen“, ohne Lernpause, Inkognito, Passwort- oder
  Nicht-lernen-Feld und bei entsperrtem Gerät. Kein Backup, kein Protokoll. Löschen: Seite „Was ich
  mir gemerkt habe“ (einzeln) oder „Gelernte Wörter löschen“ (alles); die Löschtaste nach einer
  Korrektur aus einem gelernten Paar entfernt es (`TypoMemory.forget`).
- Der Feldtext, mit dem verglichen wird (höchstens 1024 Zeichen vor und 300 nach der Schreibmarke),
  liegt nur im Arbeitsspeicher und wird beim Feldwechsel verworfen, nie gespeichert.

## Wörter aus anderen Sprachen (51)

- Datei: SharedPreferences `agent_foreign_words`, gerätegeschützter Speicher (Direct Boot), wie die
  Lernwörterbücher. Schlüssel `data`: JSON `{candidates: [{lang, word, from, session, position,
  seen}], remembered: [{lang, word, from, seen}]}`; `lang` die Tastatursprache, in der das Wort
  behalten wurde, `from` die Sprache, deren Wörterbuch es kennt, `word` in der Schreibung dieses
  Wörterbuchs, `session` eine Zeitnummer des Felds (kein App-Name), `position` die Stelle im Feld,
  `seen` Zeit in ms. Höchstens 200 Kandidaten und 500 gemerkte Wörter, älteste zuerst verworfen.
  Seit der Nachprüfung 51 erneuert ein erneut benutztes gemerktes Wort `seen` (und seinen Platz in
  der Reihenfolge) nur im Arbeitsspeicher; geschrieben wird beim nächsten Feldwechsel bzw. beim
  Schließen der Tastatur (wie beim Gedächtnis). Neue Kandidaten, neu gemerkte, gelöschte und durch
  ein anderes Wort ersetzte (vergessene) Wörter werden sofort geschrieben.
- Entsteht nur mit „Personalisierte Vorschläge“, ohne Lernpause, nicht in Inkognito, Passwort- oder
  Nicht-lernen-Feldern, nicht in vom Gedächtnis ausgeschlossenen Apps und nur bei entsperrtem Gerät.
  Kein Backup, kein Protokoll, kein Export. Löschen: Seite „Was ich mir gemerkt habe“ (einzeln),
  „Gelernte Wörter löschen“ und das bestätigte Ausschalten von „Personalisierte Vorschläge“ (alles).
- Nur im Arbeitsspeicher: das zuletzt getippte Wort mit Sprache und ob die Tastatursprache es kennt,
  eine wartende Rücknahme (Wort und Stelle, beim Feldwechsel verworfen) und die geöffneten
  Hauptwörterbücher (nur lesend, aus `files/dicts` bzw. den mitgelieferten Wörterbüchern wie bei
  zweiten Sprachen): das der Tastatursprache und die der anderen aktiven Sprachen, je Sprache
  einmal, offen über einen Wechsel der Tastatursprache hinweg; geschlossen, wenn die Sprache nicht
  mehr aktiv ist, bei knappem Speicher, beim Beenden der Tastatur und mit dem Löschen.

## Trefferzonen (22a)

- Datei: SharedPreferences `agent_touch_model`, gerätegeschützter Speicher. Schlüssel `offsets`:
  JSON-Objekt Buchstabencode → `[dx, dy, Anzahl]`, dx und dy in Tastengrößen. Keine Texte, keine
  Reihenfolge von Berührungen. Die Kalibrierung hält ihre Rohdaten nur im Speicher und verwirft
  sie beim Schließen.
- Etappe 50, dieselbe Datei: Schlüssel `previous` (Basis vor der letzten Kalibrierung oder
  Beförderung, Format wie `offsets`; „Auf vorherige Kalibrierung zurücksetzen“ liest und löscht
  ihn). Schlüssel `dynamics`: JSON `{v: 1, next, promotions, spreadRef, speedRef, correctionRef,
  scenes: [{id, bucket, sessions, first, last, rx[9], ry[9], rn[9], dx, dy, spread, speed,
  corrections}], observations: [{day, bucket, scene, dx, dy, rx[9], ry[9], rn[9]}]}`. Offsets in
  Tastengrößen relativ zur Basis, je Region (3 × 3 Buchstabenbereich), `rn` Anzahl Berührungen,
  `bucket` MORNING/DAY/EVENING/NIGHT, `first`/`last`/`day` lokale Tagesnummer (Tage seit 1970),
  `speed` Buchstaben pro Minute, `corrections` Löschtasten je Buchstabe; fehlende Werte fehlen im
  JSON. Kommazahlen mit höchstens 3 Nachkommastellen (seit der Nachprüfung 50; ältere Werte werden
  unverändert gelesen). Geschrieben wird nur, wenn sich etwas geändert hat (Szene erkannt,
  Sitzungsende, Szene gelöscht, Kalibrierung), nicht bei jeder Taste. Eine Kalibrierung und
  „Auf vorherige Kalibrierung zurücksetzen“ rechnen die Szenen auf die neue Basis um und leeren
  `observations`. Höchstens 8 Szenen und 60 Beobachtungen (30 Tage). Keine Texte, keine Buchstaben, keine
  Reihenfolge, kein Ort, keine App. Die Kurzzeitschicht und die wartenden Berührungen des letzten
  Worts liegen nur im Speicher. Schalter `agent_adapt_touch_dynamic` in den Tastatureinstellungen
  (Standard aus). „Trefferzonen zurücksetzen“ und „Gelernte Wörter löschen“ leeren die Datei.

## Befehle (24a, 24b)

- Nur Einstellungen in den normalen Einstellungen der Tastatur: `agent_commands` (Schalter),
  `agent_command_prefix` (ein Zeichen), `agent_commands_disabled` (Namen abgeschalteter Befehle),
  `agent_calculator_style` (zuletzt gewählte Ausgabe des Rechners).
- Getippte Befehle, Rechnungen und Ergebnisse werden nicht gespeichert und nicht protokolliert.
  Der Rechner hält seine Eingabe nur im Speicher und leert sie beim Schließen.

## Einheitliches Befehlssystem (52)

- Datei: SharedPreferences `agent_command_settings` im gerätegeschützten Speicher (Direct Boot,
  `AgentStorageContexts.keyboard`), nicht in den Tastatur-Einstellungen, damit ein Setzen die
  Tastatur nicht neu lädt. Kein Backup (`allowBackup=false`), kein Export, nicht in HeliBoards
  Einstellungs-Sicherung. Geschrieben nur nach einem Tipp (oder Enter bei einer harmlosen Deutung)
  auf einen getippten Befehl, gelesen beim Start jedes Felds. Schlüssel:
  - `language:<paket>` und `language:*` (alle Apps ohne eigenen Eintrag): die Sprache als
    HeliBoard-Subtyp (`SettingsSubtype.toPref`, Sprach-Tag und Layout), höchstens 100 Apps.
  - `guard:<paket>`: Formatwächter in dieser App an oder aus (Boolean), höchstens 100 Apps; ohne
    Eintrag gilt der Schalter `agent_format_guard`.
  - `group:<name>`: eigene Gruppe, Paketnamen durch Kommas getrennt; Name 2–16 Buchstaben a–z,
    höchstens 20 Gruppen mit je höchstens 30 Apps.
  Nur Paketnamen, Namen und Sprachen, kein getippter Text. Ungültige Paketnamen werden beim
  Schreiben abgelehnt und beim Lesen übergangen.
- Etappe 61: `agent_forced_correction_apps` (Stringmenge von Paketnamen) in den normalen
  Tastatur-Einstellungen (gerätegeschützt, wie `SettingsValues` sie liest; kein Backup, kein Export).
  Fehlt der Schlüssel, gilt `com.instagram.android`; eine leere Menge bleibt leer (der Owner hat die
  Voreinstellung entfernt). Höchstens 50 gültige Paketnamen; nur Namen von Apps, kein Text. Geschrieben
  nur auf einen Tipp (Karte „Letztes Feld“, Einstellungen → Tippen & Korrektur), gelesen beim Start
  jedes Felds (`SettingsValues`).
- Andere Speicher, die die Befehle ändern: HeliBoards Sprache pro App `saved_app_subtype_<paket>`
  (Tastatur-Einstellungen; ein Sprachbefehl entfernt den Eintrag seiner App, die Rücknahme stellt
  ihn wieder her), die ausgeschlossenen Apps des Gedächtnisses (`excluded_apps` in
  `agent_phrase_memory`, Abschnitt Gedächtnis), die Schalter `agent_format_guard`, `agent_memory` und
  `enable_clipboard_history` (wie der Schalter in den Einstellungen räumt ein Umschalten ungepinnte
  Einträge des Verlaufs), und `@snip add`/`del` schreiben `agent_snippets.json` (Abschnitt
  „Daten der Befehle 24c–24f“; bisher schrieb nur die Einstellungsseite).
- Nur im Speicher: die Liste der Apps mit Launcher-Eintrag (Paketname und Name, höchstens alle
  10 Minuten neu gelesen) und die Rücknahme des letzten Befehls (8 Sekunden, mit den alten Werten).
  Nichts davon wird protokolliert.

## Schiene beim Wischen (133)

- `agent_swipe_words` (Tastatur-Einstellungen, DE, wahr/falsch, Standard wahr): die Schiene zeigt die Wörter um den Cursor als Balken. Mit HeliBoards
  Einstellungs-Sicherung wird sie wie alle Tastatur-Einstellungen mitgesichert.
- Der Text um den Cursor wird beim Wischen gelesen wie seit Etappe 87. An die Zeichnung gehen nur Wortlängen, in Passwortfeldern nichts. Nichts davon wird
  gespeichert, protokolliert oder gesendet.

## Emoji-Seite (132)

- `agent_emoji_overview` (Tastatur-Einstellungen, DE, wahr/falsch, Standard falsch): die Seite zeigt mehr Reihen. Geschrieben nur
  vom Knopf auf der Seite. Mit HeliBoards Einstellungs-Sicherung wird sie wie alle Tastatur-Einstellungen mitgesichert.
- „Passt zum Text“: bis zu 600 Zeichen vor dem Cursor werden beim Öffnen gelesen und mit dem eingebauten Modell (`assets/emoji_model.bin`, im
  Arbeitsspeicher rund 5 MB) ausgewertet. Text und Treffer liegen nur im Speicher, nichts wird protokolliert oder gesendet.
- Wo die Seite zuletzt stand, merkt sich die Tastatur wie bisher (`last_shown_emoji_category_id` und `…_page_id`); ob sie dort
  weitermacht (10 Sekunden, nach der Suche 60), nur im Speicher.

## Emojis zu Wörtern (136)

- Datei: SharedPreferences `agent_emoji_memory`, gerätegeschützter Speicher (Direct Boot), wie die Lernwörterbücher. Schlüssel `habits`: Text, erste Zeile
  `EH1`, dann je Zeile Wort, Tag, die Emojis mit ihrer Zahl und die Sprache des Wortes (`sparring⇥20810⇥🥊:300 🥋:100⇥de`; 100 = einmal). Die Zeile ohne Wort zählt jedes Emoji
  insgesamt. Höchstens 1000 Wörter (das am längsten unbenutzte fällt weg), 8 Emojis je Wort, 200 insgesamt. Die Zahlen halbieren sich in 120 Tagen.
- Je gewähltem Emoji bleiben die ein bis drei Wörter der Nachricht, die am meisten über sie sagen (häufige Wörter wie „heute“ fast nie), nie die Nachricht.
  Ein Name oder ein Wort, das keine Tabelle kennt, kann dabei sein. Links, Mailadressen und alles mit einer Ziffer oder „@“ nie.
- Gelernt wird nur aus Wörtern, die seit dem Öffnen des Feldes mit der Tastatur geschrieben wurden (`A/SessionWords`: höchstens 400 Wörter, nur im Arbeitsspeicher, mit jedem neuen Feld
  vergessen). Eingefügtes, Erzeugtes, Diktiertes, Werte aus dem Tresor oder „Meine Daten“ und was schon im Feld stand, zählt nicht, auch dann nicht, wenn jemand ein solches Wort danach
  verlängert oder kürzt. Ein eigenes Wort bleibt eins, wenn ein Buchstabe dazukommt, wegfällt oder wechselt und wenn zwei eigene verbunden werden. Was im Inkognito oder während der Lernpause geschrieben wurde, zählt in diesem Feld auch danach nicht. Für die Suche hält die Tastatur diese Wörter fest, bis sie zu ist.
  Grenze: Ein Geheimnis nur aus Buchstaben, das jemand selbst in ein gewöhnliches Feld tippt, ist nicht zu erkennen.
- Entsteht aus der Emoji-Seite, ihrer Suche, der Leiste und der Emoji-Reihe, nur mit „Persönliche Vorschläge“ und „Emojis vorschlagen“, ohne Lernpause, nicht in
  Inkognito, Passwort- oder Nicht-lernen-Feldern, nicht in vom Gedächtnis ausgeschlossenen Apps und nur bei entsperrtem Gerät; sonst wird der Text dafür nicht gelesen.
  Geschrieben gebündelt wie die anderen Lernspeicher (64d).
- Kein Backup, kein Protokoll, kein Export. Löschen: „Was ich mir gemerkt habe“ → „Emojis zu deinen Wörtern“ (einzeln oder alle), „Gelernte Wörter löschen“ und
  das bestätigte Ausschalten von „Persönliche Vorschläge“ (alles). „Zuletzt benutzt“ auf der Emoji-Seite ist davon getrennt.

## Zeichen-Kunst (53)

- Nur Einstellungen in den normalen Einstellungen der Tastatur (DE, ohne Inhalt):
  `agent_char_art_style` (zuletzt gewählter Stil, ein `ArtStyle`-Name) und
  `agent_char_art_width_<app>` (gewählte Breite je Ziel-App, Zahl 8–60, geschrieben beim Loslassen
  des Reglers). Mit HeliBoards Einstellungs-Sicherung werden sie wie alle Tastatur-Einstellungen
  mitgesichert. `agent_char_art_app` (zuletzt gewählte Ziel-App) wird seit der Nachprüfung 53 weder
  geschrieben noch gelesen: eine App ohne Profil bekommt immer „Andere“; ein alter Wert bleibt
  ungenutzt liegen.
- Zeichnung, Fotovorlage (höchstens 256 Pixel, nie kopiert), Vorschaubilder der Bilderleiste, der
  gelesene Feldtext und das Ergebnis liegen nur im Speicher, solange das Fenster offen ist;
  Schließen, Feldwechsel und das Ausblenden der Tastatur verwerfen sie. Nichts davon wird
  geschrieben, gesendet oder protokolliert.
- „Baustein“ speichert die Kunst als Textbaustein in `agent_snippets.json` (CE, kein Backup, wie
  alle Bausteine, siehe „Daten der Befehle 24c–24f“) mit `literal: true`; „Kopieren“ legt sie als
  normalen Text in die Zwischenablage (mit eingeschaltetem Verlauf landet sie dort wie jede Kopie).

## Ablage (74; bis Build 36 „Prompt-Ablage“)

- Datei `noBackupFilesDir/agent_prompts.json` im CE-Speicher (`AtomicFile`, wie `agent_snippets.json`),
  erst nach dem Entsperren lesbar. Kein Android-Backup. Seit Etappe 76 nimmt „Sichern“ (Einstellungen →
  System & Daten → „Sichern und Wiederherstellen“, `BackupRestorePreference.kt`) die Datei mit: Eintrag
  `agent/agent_prompts.json` in der ZIP-Datei, die genauen Bytes der gespeicherten Datei
  (`PromptStore.exportBytes`). Der Eintrag entsteht nur bei entsperrtem Gerät und nur, wenn die Datei
  lesbar, gültig und nicht leer ist; sonst fehlt er, und die Sicherung scheitert deswegen nie. Der Name
  wird beim Wiederherstellen nur genau verglichen, nie als Pfad benutzt; kommt er mehrfach vor, zählt der
  letzte. Wiederherstellen (`PromptsEntryCollector`, `restorePromptsFromBackup`,
  `PromptStore.replaceAll`): Der Eintrag wird zuerst mit demselben strengen Leser und der Grenze von 2 MiB
  geprüft und ersetzt die Einträge erst ganz am Ende, nachdem alles andere gelungen ist (die Ablage-Datei
  liegt in `noBackupFilesDir`, außerhalb der beiden Ordner des Zurückrollens, deshalb schreibt ein
  gescheitertes Wiederherstellen sie nie). Die vorhandenen Einträge bleiben bei fehlendem, leerem,
  beschädigtem oder zu großem Eintrag, bei gesperrtem Gerät und bei unlesbarer Ablage-Datei auf dem
  Telefon; die drei Fälle ab „beschädigt“ melden es in einer zweiten Meldung (`restore_prompts_corrupt`,
  `restore_prompts_locked`, `restore_prompts_unreadable`). Eine ältere App-Version überspringt den
  unbekannten Eintrag. Die Datei ist unverschlüsselt (wie der Rest der Sicherung). Ohne Sicherung
  bleiben die Einträge über Neustarts und App-Updates und gehen beim Deinstallieren oder Löschen der
  App-Daten verloren. Bei gesperrtem Gerät wird nichts gelesen, geschrieben oder angelegt.
- Format 1 (bis Etappe 76, und weiter geschrieben, solange es keinen Ordner gibt): ein JSON-Objekt mit genau den Schlüsseln `storageVersion` (Zahl, 1) und `prompts`
  (Array in der Reihenfolge des Nutzers, der neueste zuerst beim Hinzufügen). Jeder Eintrag hat genau
  `id` (nicht leer, höchstens 64 Zeichen, eindeutig; vom Speicher erzeugt, nie angezeigt), `title`
  (eine Zeile, schon bereinigt, höchstens 60 Zeichen, darf leer sein) und `text` (nicht leer oder nur
  Leerraum, höchstens 8000 Zeichen, genau wie getippt). Längen zählen UTF-16-Zeichen; ein einzelnes
  Surrogat in Titel oder Text ist verboten.
- Format 2 (Etappe 77, Ordner): ein JSON-Objekt mit genau `storageVersion` (2), `folders` und `prompts`. `folders` ist ein Array in der Reihenfolge
  des Nutzers (neue Ordner hinten); jeder Eintrag hat genau `id` (nicht leer, höchstens 64 Zeichen, eindeutig) und `name` (schon getrimmt,
  1 bis 40 UTF-16-Zeichen, kein Steuerzeichen, kein einzelnes Surrogat; beim Anlegen und Umbenennen ohne Beachtung der Groß-/Kleinschreibung eindeutig, der Leser lehnt eine Kollision nicht ab), höchstens 50
  Einträge. Jeder Eintrag von `prompts` hat zusätzlich genau den Schlüssel `folderId`: `null` (ohne Ordner) oder die Id eines Ordners aus
  `folders`. `prompts` bleibt EINE Liste in globaler Reihenfolge; die Ansicht eines Ordners zeigt seine Einträge in deren relativer
  Reihenfolge. Der Speicher schreibt Format 1, solange `folders` leer wäre, sonst Format 2; beide Formate werden gelesen. Eine Datei
  im Format 1 lädt unverändert (alle Einträge ohne Ordner) und bleibt bei jedem Schreiben ohne Ordner byte-gleich im alten Format; mit dem
  ersten Ordner wird sie im selben Schreibvorgang zu Format 2 (kein Eintrag, keine Reihenfolge geht verloren). Ein Ordner löschen schreibt
  die Einträge mit `folderId: null` zurück (Format 1, wenn es der letzte Ordner war).
- Unbrauchbar (Etappe 77): Ein Eintrag mit `folderId` eines Ordners, den die Datei nicht hat, eine `storageVersion` über 2, Format 2 ohne
  `folders` oder mit Einträgen ohne `folderId`, Format 1 mit `folders` oder `folderId`, doppelte Ordner-Ids, ein Name mit Leerraum am Rand, leer, über 40 Zeichen, mit Steuerzeichen oder einzelnem Surrogat,
  ein Ordner mit anderen Schlüsseln und mehr als 50 Ordner. Zwei Ordnernamen, die sich nur in der Groß-/Kleinschreibung unterscheiden, lehnt der Leser NICHT ab (die
  Tabellen für Groß- und Kleinbuchstaben unterscheiden sich zwischen Android-Versionen; sonst wäre der ganze Speicher unlesbar): beide Ordner
  bleiben, Schreiben ohne Bezug zu den Ordnern geht weiter; Anlegen und Umbenennen prüfen die Eindeutigkeit nur gegen die anderen Ordner.
  Entscheidung des Leads: Eine solche Datei wird nie still repariert (ein Eintrag
  „ohne Ordner“ zu laden würde beim nächsten Schreiben die Zuordnung ändern, ohne dass jemand es merkt), sondern wie jede unbrauchbare
  Datei behandelt: `UNUSABLE`, `read()` leer, Schreibvorgänge `IO`, die Datei bleibt; „Ablage zurücksetzen“ ist der Ausweg. Das gilt auch
  für die Datei einer künftigen, neueren App-Version.
- Sicherung (seit 77): Der Eintrag `agent/agent_prompts.json` trägt die Bytes der Datei wie sie ist (Format 1 oder 2), aber nur, wenn die Datei
  mindestens einen Eintrag hat. Ordner allein werden nicht gesichert (Grenze), und beim Wiederherstellen gilt ein Eintrag, der zu null
  Einträge dekodiert, als kein Eintrag (`NO_ENTRY`), egal wie viele Ordner er hat: vorhandene Einträge und Ordner bleiben unberührt. Eine
  Sicherung aus Version 76 (Format 1) stellt Einträge ohne Ordner wieder her und ersetzt dabei auch vorhandene Ordner (der Stand der
  Sicherung gilt); eine ungültige Sicherung (zum Beispiel ein Eintrag eines fehlenden Ordners) ist `CORRUPT` und lässt alles auf dem Telefon
  unverändert. Eine ältere App-Version kann Format 2 nicht lesen (sie hält die Datei für unbrauchbar).
- Der gewählte Chip im Fenster der Tastatur wird nicht gespeichert (nur im Prozess, P314).
- Grenzen: höchstens 200 Einträge, Datei höchstens 2 MiB (`MAX_STORAGE_BYTES`; gelesen wird mit
  dieser Grenze, geschrieben wird eine größere Datei gar nicht, Fehler `FILE_FULL`). Nie wird gekürzt.
- Striktes Lesen: eine Datei, die nicht UTF-8 ist, zu groß, kein JSON-Objekt, mit anderen oder
  fehlenden Schlüsseln, anderer Version, Eintragen außerhalb der Grenzen, doppelten Ids oder
  einzelnen Surrogaten gilt als unbrauchbar (`PromptStoreState.UNUSABLE`). Dann liest `read()` leer,
  `load()` ist null, jeder Schreibvorgang gibt `IO` zurück, und die Datei bleibt unverändert; die Seite
  zeigt einen Hinweis. Nur „Ablage zurücksetzen“ (`PromptStore.reset`) löscht Datei und Backup
  (`agent_prompts.json.bak`), und nur, wenn die Datei unter dem Lock erneut gelesen wird und
  unbrauchbar ist; sonst Fehler `READABLE`, nichts wird gelöscht. Android-`AtomicFile` stellt beim
  Lesen einen unterbrochenen Schreibvorgang aus dem Backup selbst wieder her.
- Der Titel wird beim Speichern bereinigt (Zeilenumbrüche werden Leerzeichen, dann getrimmt); der
  Text bleibt unverändert, auch Zeilenumbrüche und Emojis. Titel und Texte werden nie protokolliert
  (`Prompt.toString` zeigt nur Längen). Im Speicher hält nur die geöffnete Seite bzw. das geöffnete
  Fenster, was sie zeigen.
- Das Fenster der Tastatur liest die Datei beim Öffnen, bei jedem Tipp auf eine Zeile und bei jedem Tipp auf einen Ordner-Chip neu.

## Symbole malen (27, 36)

- Schalter `agent_symbol_drawing` in den Tastatureinstellungen (Standard aus).
- Eigene Symbole: SharedPreferences-Datei `agent_symbols` im gerätegeschützten Speicher (DE, wie
  die Tastatureinstellungen, damit Malen auch vor dem ersten Entsperren geht), Schlüssel `own`.
  Format (`OwnInkSymbols`): erste Zeile `v1`, dann je Symbol eine Zeile: Text (`%`, Tab und
  Zeilenumbruch als `%XX`), dann je Zeichnung ein Tab und 32 Punkte `x,y,s` mit `;` getrennt
  (x, y in Tausendsteln der normierten Wolke, s = Strichnummer). Höchstens 30 Symbole,
  3 Zeichnungen, Text 1–8 Codepoints ohne Steuerzeichen, Lesegrenze 512 KiB; kaputte Zeilen
  werden übersprungen. Keine rohen Berührungspunkte. Nicht in HeliBoards Sicherung, kein Backup,
  kein Export.
- Persönliche Vorlagen (36): dieselbe Datei `agent_symbols`, Schlüssel `personal`, dasselbe Format
  `v1` (`PersonalInkSymbols`), aber höchstens 3 Zeichnungen je Symbol (die neuesten bleiben) und
  40 Symbole (das am längsten nicht geänderte fällt zuerst weg); eine Zeile mit mehr Zeichnungen
  wird beim Lesen übersprungen. Eine Zeichnung mit Punkt nur für ein Symbol mit Punkten. Geschrieben nur (a) beim
  Kalibrieren auf der Einstellungsseite und (b) bei der Wahl einer Alternative in der Leiste, dann
  nur mit Schalter `agent_symbol_learning` (Tastatureinstellungen, Standard aus) und
  „Personalisierte Vorschläge“ an, ohne Lernpause
  (`agent_learning_paused`), ohne Inkognito, bei entsperrtem Gerät und nie aus einem Passwortfeld.
  Löschen: einzeln oder alle auf der Seite „Symbole malen“, mit „Gelernte Wörter löschen“ und beim
  Ausschalten von „Personalisierte Vorschläge“. Keine rohen Berührungspunkte, nicht in
  HeliBoards Sicherung, kein Backup, kein Export.
- Die Pause zwischen zwei Strichen passt sich dem Tempo an (36): die letzten neun Lücken liegen nur
  im Speicher und gehen beim Beenden der Tastatur verloren.
- Gemalte Zeichnungen und Ergebnisse liegen nur im Speicher bis zur Erkennung bzw. bis zur
  nächsten Eingabe; die Wolke des zuletzt geschriebenen Symbols bleibt dort, solange seine Chips
  gelten (für das Lernen). Nichts davon wird protokolliert.

## Daten der Befehle 24c–24f

- `@snip`: CE-Datei `noBackupFilesDir/agent_snippets.json` (AtomicFile, höchstens 50 Bausteine,
  Lesegrenze 1 MiB), erst nach dem Entsperren lesbar, kein Backup, kein Export. Seit Etappe 42
  schreibt die App `storageVersion` 2: je Baustein `name`, `text` und nur wenn gesetzt `apps`
  (nicht leeres Array eindeutiger Paketnamen, höchstens 20) und `literal: true`. Version 1
  (`name`, `text`) wird weiter gelesen; solche Bausteine gelten als `literal` (Text wörtlich,
  keine Platzhalter), bis sie im Editor gespeichert werden. Keine Umschreibung beim Lesen; beim
  nächsten Schreiben entsteht Version 2 mit `literal: true` für die alten. Ältere Builds lesen
  Version 2 nicht (Einstellungen zeigen dann „nicht lesbar“). Test:
  `SnippetStoreTest.version1FilesStayReadableAndTheirSnippetsLiteral`.
- `@ort`: CE-SharedPreferences `agent_places`, Schlüssel `places` (JSON-Array `{name, address}`,
  höchstens 10), nur entsperrt, nicht in Exporten.
- `@clip`, vertrauliche Clips (`SensitiveClips`): seit der Nachprüfung 44/45 nur im Speicher des
  Tastaturprozesses, SHA-256 über ein je Prozess zufälliges Salt und den Cliptext, höchstens 200,
  älteste zuerst verdrängt; für jeden neuen Clip, der als vertraulich markiert ist oder in einem
  Passwortfeld kopiert wurde, auch mit Verlauf aus. Ein Neustart vergisst sie; das genügt, weil
  solche Clips seit Etappe 44 nie in die Verlaufsdatenbank kommen (der Tresor sortiert sie als
  Geheimnis), nur der aktuelle System-Clip kann noch einer sein. Alt (Etappe 24f bis 45):
  DE-SharedPreferences `agent_sensitive_clips` (Tastatur-Kontext), Schlüssel `salt` (16 Bytes, hex)
  und `hashes` (kommagetrennt). Beim ersten Start danach (`SensitiveClips.migrateLegacy` in
  `ClipboardHistoryManager.onCreate`; ohne lesbare Verlaufsdatenbank, etwa vor dem ersten
  Entsperren, bleibt die Datei für einen späteren Start) löscht die Tastatur die nicht angehefteten Verlaufseinträge,
  zu denen ein Hash passt, behält nur die Hashes angehefteter Einträge (deren Text steht ohnehin
  daneben in der Datenbank) und löscht alle anderen samt Datei, sobald keiner mehr übrig ist; neue
  schreibt sie nie. Kein Backup (`allowBackup=false`), kein Export.
- Zwischenablage-Wächter und Tresor (Etappe 44): nichts gespeichert. `ClipVault` hält Geheimnisse
  (höchstens 2 min, bis zum ersten Einfügen), Einmalcodes (10 min) und für Etappe 45 die übrigen
  neuen Clips (10 min) nur im Speicher des Tastaturprozesses, höchstens 20, dazu die Kopierzeiten
  schon eingefügter und als Geheimnis sortierter Clips (Zahlen, kein Text). Geheimnisse und Codes
  allein gehen nie in die Verlaufsdatenbank (`ClipboardDao`, DE, Tabelle `CLIPBOARD`); eine
  Nachricht mit Code bleibt dort als Text. Vor Etappe 44 gespeicherte, nicht angeheftete Geheimnisse
  werden einmal je App-Version daraus gelöscht (Start mit Verlauf an, sortiert im Hintergrund, oder
  beim Öffnen der Ansicht); erledigt merkt der Versionscode in den Tastatur-Einstellungen
  (`agent_clip_history_cleaned_version`, Zahl). Gelöschte Zeilen überschreibt SQLite mit Nullen
  (`PRAGMA secure_delete = ON` auf der schreibenden Verbindung), danach wird das WAL im Hintergrund
  gekürzt (`wal_checkpoint(TRUNCATE)`); nach einer solchen Bereinigung schreibt `VACUUM` die Datei
  einmal neu (im Hintergrund, nur bis 8 MiB Dateigröße, weil die Gestendaten in derselben Datei
  liegen). Mit Verlauf aus, bei gesperrtem
  Gerät, im Inkognito-Modus oder in Passwortfeldern wird nichts behalten. Ein Neustart des
  Prozesses vergisst alles. Kein Format, kein Export, kein Backup. Eingefügte private Texte
  (Tresor, Code-Chip, „Meine Daten“) merkt `InputLogic` je Feld nur als Position, Länge und
  gesalzenen Hash der ersten 32 Zeichen (höchstens drei, nur im Speicher, vergessen beim nächsten
  Feld; `PrivateRanges`).
- Meine Daten (Etappe 45): Datei `agent_my_data/data.sealed` in CE `noBackupFilesDir`
  (`credentialContext`, nie vor dem ersten Entsperren), höchstens 16 KiB, atomar geschrieben
  (`AtomicFile`). Format: Version 1 (Byte `1`) + 12 Byte IV + AES-256-GCM-Chiffrat mit AAD
  „AgentKeyboard/MyData/v1“, Schlüssel im Android Keystore (Alias `agent.mydata.v1`, nur angelegt,
  solange der Ordner leer ist). Klartext: JSON `{"v":1,"name":"…","emails":[…],"phones":[…],
  "addresses":[…],"ibans":[…]}`, je Liste höchstens 3 Einträge zu höchstens 200 Zeichen, eine Zeile.
  Leere Daten löschen die Datei; eine unlesbare oder veränderte Datei bleibt liegen und gilt als
  nicht lesbar. Die Tastatur liest sie erst, wenn ein Feld oder ein Hinweiswort eigene Daten
  braucht, und hält sie nur im Speicher, solange das Gerät entsperrt ist und die Tastatur zu sehen
  ist (`onFinishInputView` verwirft sie). Kein Backup
  (`allowBackup=false`, `noBackupFilesDir`), kein Export, nie in Profilen oder Tastatureinstellungen.
  Schalter „Feld- und Kontext-Vorschläge“: Tastatureinstellung `agent_field_suggestions` (Boolean,
  Vorgabe an, keine Daten).
- Kontext-Lernen (Etappe 45): DE-SharedPreferences `agent_context_weights` (Tastatur-Kontext),
  Schlüssel `weights`, Text `v1;<Tag>;<id>:<ART>=<Zahl>;…` (Tag = Tage seit 1970; `id` nur aus der
  festen Hinweis-Tabelle: look, here, media, phone, email, iban, address, code, name; ART aus
  `SuggestKind`; Zahl −0,4 bis 0,4 mit vier Nachkommastellen), höchstens 4096 Zeichen, also höchstens
  63 Einträge. Kein getippter Text, kein Clip, keine App, kein Feld. Geschrieben nur mit
  „Personalisierte Vorschläge“ an, ohne Lernpause, ohne Inkognito, entsperrt; Gewichte verblassen mit
  30 Tagen Halbwertszeit. „Gelernte Wörter löschen“ leert die Datei, ebenso (seit der
  Nachprüfung 44/45) das bestätigte Ausschalten von „Personalisierte Vorschläge“. Kein Backup, kein Export.
- `@contact`, `@url`, `@clip`, Bildschirmlesen: nichts gespeichert. Gefundene Kontakte, Adressen,
  Clip-Texte und gelesener Bildschirmtext liegen nur im Speicher, solange der Befehl vor der
  Schreibmarke steht.
- `@qr`: `files/agent_qr/qr-<uuid>.png` im DE-Speicher der Tastatur, über den eigenen Provider nur
  per Leseberechtigung freigegeben, gelöscht nach 10 Minuten bzw. beim nächsten QR-Code.

## Emoji-Mix (25a)

- Paartabelle: Asset `app/src/main/assets/emoji_mix_pairs.bin` (48 690 Byte, gzip; Format im Kopf
  von `tools/emoji_mix_table.py`), nur gelesen, einmal je Prozess im Hintergrund in den Speicher
  (Bitmap 48 KB plus 147 000 Byte Datumsindex). Herkunft und Prüfsummen: `docs/BUILD.md`.
- Geladene Bilder: `files/agent_emoji_mix/<links>_<rechts>.png` im DE-Speicher der Tastatur (die
  Namen sind die Codepunkte des Paars, kein getippter Text), höchstens 20 MB, die am längsten
  nicht benutzten zuerst gelöscht (`lastModified` bei jedem Lesen); Zwischendatei `.tmp`, beim
  Aufräumen entfernt. Ein Bild höchstens 2 MB. Über den eigenen Provider nur für das Einfügen
  bzw. Teilen mit Leseberechtigung freigegeben. Löschen: Einstellungen → Befehle →
  „Gespeicherte Mischungen löschen“. Kein Backup (`allowBackup=false`), kein Export. DE, damit es
  dieselbe Wurzel wie `@qr` und die Screenshot-Kopien hat; bei gesperrtem Gerät ist Emoji-Mix aus.
- Im Speicher: Zustand der zuletzt angefragten 12 Paare samt kleinem Vorschaubild (höchstens 320
  px), nicht auf der Platte. Einstellung `agent_emoji_mix_strip` (Tastatur-Einstellungen, Standard an).
- „Zuletzt gemischt“ (32): Einstellung `agent_emoji_mix_recent` (Tastatur-Einstellungen, DE, wie
  HeliBoards zuletzt benutzte Emojis): bis zu 12 Paarschlüssel (`<links>_<rechts>` als Codepunkte,
  kein getippter Text), durch Kommas getrennt, neueste zuerst. Nicht geschrieben im Inkognito-Modus
  (auch Passwort- und No-Learning-Felder) oder bei gesperrtem Gerät. Beim Lesen werden ungültige
  Einträge übergangen. Gelöscht mit „Gespeicherte Mischungen löschen“; ein Paar, dessen Bild der
  Cache gelöscht hat, bleibt in der Liste, wird aber nicht gezeigt, bis es aus der Liste fällt.
  Kleine Bilder der Reihe (höchstens 160 px, höchstens 12) nur im Speicher. Mit HeliBoards
  Einstellungs-Sicherung wird die Liste wie alle Tastatur-Einstellungen mitgesichert.
