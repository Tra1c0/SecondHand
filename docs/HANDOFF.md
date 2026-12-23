# Handoff

Das kurze Gedächtnis des Projekts für den Lead (Begriffe: `CLAUDE.md` → Begriffe). Lies es zu
Beginn jeder Sitzung nach `CLAUDE.md`. Der Lead aktualisiert es am Ende jeder Runde: aktueller
Stand, offene Punkte, neue Sackgassen und wiederholte Fehler, eine Zeile pro Build im Build-Log.
Lösche, was nicht mehr stimmt; die Historie bleibt in git. Code-Fakten und Code-Fallstricke
gehören nach `docs/ARCHITECTURE.md`, nicht hierher.

## Aktueller Stand

### Stand 2026-12-22, Neuanfang des Owners auf Build 63: Zweig `claude/admiring-carson-zs66kv`

Der Zweig ist Build 63 (`3e3952c6`, Spitze von `claude/pensive-goldberg-ak19pl`) plus je ein Commit für 127 (nur noch Block), 128
(gewähltes Wort links), 129 (Stein nur bei einer Korrektur) = Build 64, 130 (Hauptwort nach dem Artikel) = Build 66 (Nummer 65 abgebrochen), 131 (Bewegung) = Build 67, 132 (Emoji-Seite) = Build 68, 133 (Schiene beim Wischen) = Build 69, 134 (Einstellungen zum Aufklappen) = Build 70, 135 (Mikrofon) = Build 71 und 136 („Passt zum Text“ versteht den Satz) = Build 72.
**Nächster Schritt:** je Build eine Etappe mit kurzer Prüfliste; die Reihe 130–134 ist gebaut. 135 und 136 sind seine Befunde aus Build 70. Danach: die offenen Punkte in `docs/ROADMAP.md`. Jede Einstellung steht seit 134 genau einmal im Plan (`SettingsPlan`), neue bekommen dort eine Zeile. Der Owner prüft in seinem Tempo; ein Fehler, den er meldet, geht vor. Nicht auf `main`. Die andere Sitzung ist nach eigener Angabe fertig.

- Vor jedem Build `git fetch` und prüfen, welcher Commit den höchsten Build trägt (`gh api repos/Tra1c0/SecondHand/releases`): 127 war zuerst auf
  Build 62 gebaut, während Build 63 schon beim Owner lag.
- Offen aus der Vollprüfung (Meldung der anderen Sitzung): Der Kontrolllauf der Gerätetests 51081589109 (`control=true`, Code `045590b3`)
  hat **kein Ergebnis**: Offen war Googles Tastatur, nicht SecondHand. `restart_keyboard()` in `tools/devicetest/devicetest.py` ruft „ime
  set“ mit `check=False` und prüft `default_input_method` nicht. Erst prüfen und wiederholen lassen, dann den Lauf neu starten; er zählt nur, wenn
  alle elf Szenarien am Vergleich scheitern.

### Stand 2026-12-22: Vollprüfung der ganzen Tastatur (Etappen 113–126), Zweig `claude/pensive-goldberg-ak19pl`

Auftrag des Owners: alles prüfen, jeden belegten Fehler beheben. Protokoll je Funktion, Offenes und nicht Angesehenes:
**`docs/PRUEFUNG-2026-12-22.md`** (dort weitermachen), Nachweise: `docs/VALIDATION.md`, oberster Abschnitt. Basis `d3107b89` = Build 60 (beim Owner)
plus `claude/admiring-carson-zs66kv`. Test-Build: siehe Build-Log. Nicht auf `main`: Der Owner hat den Test-Build bestellt, nicht das Einmischen;
nach seinem Ja reicht ein Fast-Forward (`main` steht auf 049408b9, als Rückweg notiert).

- **Parallele Sitzung:** `claude/admiring-carson-zs66kv` hat während der Prüfung Build 61 veröffentlicht (Block-Look 115a/b, Befunde N1–N3,
  `2edd94e1`) und Build 62 (115c, Block-Look in Leiste, Werkzeugen, Zwischenablage und Einstellungen, `b0000a8d`). Beide sind hier eingemischt, dort
  wurde nichts verändert. Seit Build 64 baut sie auf diesem Zweig auf. Die Etappen 113 bis 115 gibt es doppelt (Design dort, Korrektur und Emojis hier).
- Der Owner tippte mit Build 60, als er die Beispiele meldete; seine Screenshots gehören dazu.
- Fragen an den Owner (nichts davon still geändert): Rückgängig-Chip verdeckt Folgewort-Vorschläge; „200+19%“; Zeiträume in `@termin`;
  Bestätigung nach einer Sicherung; Tipp-Verlauf nach Verbesserungen aufräumen (löscht Gelerntes); Gedächtnis an für gelernte Umgangssprache.
- „ser“ kann beim Owner als gemerktes spanisches Wort gelten (Seite „Was ich mir gemerkt habe“). Vor einem passenden deutschen Hauptwort wird es
  seit 126 trotzdem zu „der“, sonst bleibt es. Nimmt er eine solche Korrektur zurück, gilt das Wort als gelehrt (`ForeignWords.isKept`) und bleibt.
- Emulator: Artefakte (Bilder, logcat) sind aus einer Cloud-Sitzung nicht ladbar (Host gesperrt); was gebraucht wird, muss das Szenario als `INFO`
  ins Log schreiben. `owner_settings()` in `devicetest.py` stellt die Schalter des Owners ein.

### Stand 2026-12-16 (Fortsetzung der Arbeit einer anderen Sitzung)

Zweig `claude/admiring-carson-zs66kv` = `claude/fix-runde-konsolidierung` (Etappen 112, 113 einer anderen Sitzung, ohne
eigenen Prüfer) + 64c (fertiggestellt und nachgeprüft) + 64d (P6, P11; P5 bewusst nicht, ARCHITECTURE P511). Nichts davon ist auf
`main` oder auf einem Gerät geprüft. Offen nach Plan: Owner-Entscheidung zu P5, dann 66, 67, 68, danach 114 (Sicherung um die
Daten des Forks) und das Design-Konzept „Minimal-Smooth-Edge“. Hinweis: Der Owner hat „Meine Tippfehler lernen“ und „Rückgängig
gemachte Korrekturen merken“ an (siehe unten), für ihn läuft der Wächter aus P5 also bei jedem Wort.

### Einrichtung des Owners und Plan vom 2026-11-21 (Build 44; der Plan ist überholt, die Einrichtung gilt)

Die Entwicklung ist nicht pausiert, nur unterbrochen (Kontingent des Owners). Sparsam arbeiten: wenige Agenten
gleichzeitig, volle Tests nur auf GitHub. `main` = Arbeitsbranch = Build 44 (Code f898e9f). Alles Folgende liegt
auf eigenen Zweigen und ist NICHT eingemischt.

**Einrichtung des Owners (aus seiner Diagnose-Kopie von Build 44, 2026-11-21) – damit prüfen, nicht mit Standardwerten:**
- Korrekturstufe Behutsam, „Richtige Wörter nie ändern“ an, Umlaut-Wörter behalten an, Buchstabendreher an,
  satzbezogene Autokorrektur an.
- Drei aktive Layouts: `de` (qwertz), `en-US` (qwertz), `es` (qwerty+). **Keines hat eine zweite Sprache.** Er tippt
  Englisch nach eigener Aussage meist auf dem deutschen Layout: dort ist dann kein englisches Wörterbuch aktiv.
- Personalisierte Vorschläge an, **„Automatisch zum persönlichen Wörterbuch hinzufügen“ an**, „Meine Tippfehler
  lernen“ an (viele gelernte Paare), „Rückgängig gemachte Korrekturen merken“ an, Gedächtnis aus, Trefferzonen an,
  Folgewort-Vorschläge an. Großer Tipp-Verlauf auf Deutsch.
- Leertaste: ← und → Cursor bewegen, ↑ Rückgängig, ↓ Wiederholen, Halten = Alles auswählen; Trackpad-Schalter an,
  Löschen durch Wischen an. Android 16, Xiaomi 15, Leiste 1200 px breit.
- Design: Block (seit Build 62 gewählt, 2026-12-22; vorher „Mein Design 2“); seit 127 gibt es nur noch die Block-Looks. In der Leiste: Einstellungen,
  Zwischenablage, Rückgängig, Mikrofon-Kreis; rund 25 Werkzeuge im Raster.

**Was die Diagnose für die offenen Befunde heißt:**
- „Englisch wird zu Deutsch“, „i bleibt klein“, „I'm fehlt“: erwartbar, weil auf `de` kein Englisch aktiv ist.
  Schritt 0 ohne Code (dem Owner gesagt, von ihm noch nicht bestätigt): beim deutschen Layout Englisch als zweite
  Sprache eintragen (Sprachen & Layouts → Deutsch → „Mehrsprachiges Tippen“) oder für Englisch auf sein
  `en-US`-Layout wechseln. Erst danach messen, was übrig bleibt.
- „nichtmal → nicbmal“, „war's → war'a“: zwei mögliche Quellen bei ihm, beide an: Tipp-Verlauf UND das automatische
  Kopieren behaltener Tippfehler ins persönliche Wörterbuch (dazu gelernte Tippfehler-Paare). Eine Regel nur für den
  Verlauf reicht also nicht; siehe Kritik im Auftrag zu Etappe 90.
- Trackpad: seit dem Start der Tastatur null Wische auf der Leertaste gezählt – er hat es in Build 44 noch nicht
  ausprobiert; keine Aussage über 87c vom Telefon.
- Autofill: 18 leere Antworten, 0 angenommen – der alte offene Punkt besteht weiter (nicht untersucht).
- Die Karte „Leiste“ (Etappe 89) ist in Build 44 nicht enthalten; das Flackern beim Löschen ist auf dem Telefon
  weiter ungeklärt.

**Reihenfolge (jeweils: Konzept mit Abnahme-Zeilen → Kritiker → Bau → Prüfer → GitHub-Läufe → Bilder ansehen):**
1. **Etappe 89 ruhige Leiste** (`claude/etappe-89-leiste-ruhe`, Konzept `docs/LEISTE-RUHE-KONZEPT.md`): letzter
   Commit ist ein WIP, der nicht kompiliert (fehlende Klammer in `Diagnose.kt` bei `Part.BAR_CALM`). Zuerst reparieren,
   dann die Prüferbefunde F1–F5 fertig (F1: Frist bei jeder Zeichen- und Rücktaste neu starten, sonst blitzt die
   Mitte an jeder Wortgrenze leer auf; F2: „Feld leer“ nur bei erwarteter Cursorposition 0; F3: Testfall mit
   Wiederaufnahme nach 300–400 ms und Ablese-Anleitung; F4/F5 Zähler und Abnahme-Zeile 7), Lead-Stand einmischen,
   dann Stufe 2 (linke Taste und Mikrofon-Kreis stehen fest, nur die Mitte wechselt). Nie Stufe 1 ohne Stufe 2
   ausliefern. Danach Build an den Owner mit der Bitte: zehn Rücktasten in der App, in der es flackert, Karte
   „Leiste“ kopieren.
2. **88c-Rest** (klein): `PillColors.inBar` gegen die fertige Normalfläche rechnen. Der unfertige Stand liegt als
   WIP auf dem entfernten Zweig `wt-leiste-88` (nicht auf `claude/etappe-88-leiste`); im Zweifel von `main` neu.
3. **Etappe 90 Autokorrektur** (`claude/etappe-90-autokorrektur`, Konzept `docs/AUTOKORREKTUR-KONZEPT.md`):
   Behebungen 1–3 sind NICHT gebaut und das Konzept ist nach der Kritik noch nicht überarbeitet. Erst: Antwort des
   Owners zu Schritt 0; Emulator-Szenario `reported_finding_multilingual_de_en` (Deutsch mit und ohne Englisch als
   zweite Sprache, Behutsam; Eingaben stehen im Build-Log-Eintrag „Pausiert“ bzw. im Verlauf der Etappe) bauen und
   messen; dann das Konzept überarbeiten: „i“ nur mit englischem Satzbeleg groß (sonst wird Dialekt „i hob“
   beschädigt); gelernte Nicht-Wörter nur noch vorschlagen, aber Slang-Liste als bekanntes Ziel zählen und den Weg
   über das persönliche Wörterbuch und die gelernten Paare mitbehandeln; deutsche Kurzformen automatisch mit
   Apostroph (Wahl des Owners) nur aus fester Liste, nur nach deutschem Vorwort, nie bei @ oder Punkt, Formen
   fremder Wörterbücher („wars“, „hats“) nur als Vorschlag. `InputLogic`/`RichInputConnection` bleiben unberührt.
4. Offene Fragen an den Owner: Zwischenablage-Pille beim Schreiben nur einmal je Kopie? „cant/ill/id“ auf
   Behutsam ändern? Welches Menü meint W8 (`docs/ROADMAP.md`)? Ältere offene Punkte stehen weiter unten.

**Arbeitsweise, die sich in dieser Sitzung bewährt hat:** Skill `product-initiative` (Abnahme-Zeilen, Kritiker vor
dem Bau, Tabelle „Aussage → Nachweis“). Zweimal hat der Kritiker einen Plan gekippt, bevor Code entstand; zweimal
fand erst der Prüfer nach dem Bau, was ein Durchspielen des echten Ablaufs gezeigt hätte (Scrollen vor dem Ziehen,
Raster im Design des Owners). Sichtbares immer in seinen gemessenen Farben rendern und ansehen.

<!-- Der Session-Start-Hook gibt diesen Abschnitt aus (bis ca. 10 Zeilen): kurz und aktuell halten. -->
- Stand 2026-11-19, Arbeitsbranch `claude/build-12-completion-3unh51` (2205ba7 plus Doku): **73 Emulator-Testlabor** fertig (22 Szenarien
  inkl. Autofill 73c; Lauf 40 dreimal 22/22, Kontrolllauf 43 dreimal alle rot), **74 Ablage**, **75 Buchstabendreher**, **76 Einträge
  in der Sicherung**, Korrekturen an Pille (Wiederkehr, Sternchen im Passwortfeld P308), Update-Chip, Tastenpositionen, Sperrzustand der
  Befehle (P309), Logging im Screenshot-Chip. „SecondHand Tests“ Lauf 140 grün. Nachweise: `docs/VALIDATION.md` (oberste Abschnitte).
- Stand 2026-11-20: **77 Ordner in der Ablage** (bis Build 36 „Prompt-Ablage“; seit 77b „Ablage“, Entscheidung des Owners) fertig, geprüft (Prüfer, Tests Lauf 145, Gerätetests 48–50) und auf `main`; Test-Build 36 beim Owner.
- 77b Umbenennung in „Ablage“ (nur Texte) ist in Test-Build 37 und auf `main`. 78a AICore-Diagnose ist geparkt (`docs/geparkt/`, Owner-Entscheidung).
- **79 Autofill-Vorschläge robust** (Breite nach Leiste, Reihenfolge, keine Chips veralteter Antworten): Prüfer ohne Befund ab mittlerer Schwere; Gerätetest fand eine Regression (dritter Chip fehlte in 1 von 3 Durchgängen), behoben in b26cecb; danach Lauf mit fünf Emulatoren grün (je 23/23), Kontrolllauf mit drei Emulatoren grün (alle rot), „SecondHand Tests“ grün für b26cecb; auf `main`, in keinem Build. Die Korrektur b26cecb hat kein Prüfer gelesen.
- **80 Begleit-App (GenieX-Spike, `companion/`, eigenes Gradle-Projekt, nie veröffentlicht): geparkt (Owner, 2026-11-20)**, ebenso W6 (spezialisierte Sprachengine). Stand und Gründe: `docs/ROADMAP.md` → W4, W6; Messberichte des Owners: `docs/VALIDATION.md` → 80 bis 80f. Die APKs gingen nur als Datei an den Owner (Debug-Schlüssel dieses Containers; in einer neuen Sitzung ist er weg, dann Neuinstallation). Der Owner nennt als Nächstes ein anderes Thema.
- **Runde 3 (Owner, 2026-11-20, Vergleich mit Gboard)**: Etappen 81–87 in `docs/ROADMAP.md` → Beschlossen, Bestandsaufnahme `docs/RUNDE3-BESTANDSAUFNAHME.md`. **81 Symbolseiten wie Gboard** fertig: Prüfer ohne Befund ab mittlerer Schwere, Nacharbeiten erledigt, „SecondHand Tests“ und Gerätetests (drei Emulatoren, je 23/23) grün für f30d90f, auf `main`, in keinem Build; kein neuer Kontrolllauf (Szenarien unverändert). 82 (Aktionen bei markiertem Text) und 83 (gezeichnete Symbole logisch) sind gebaut und in Nacharbeit nach dem Prüfer (Arbeitskopie `wt-select-82`). W7 Leertasten-Animation: nur Entscheidungsvorlage (`docs/LEERTASTE-ANIMATION.md`), nicht beauftragt.
- **Runde 3 abgeschlossen (2026-11-20):** 84 Symbole ohne Verzögerung, 85/86 feste Leiste mit Raster und Anpassen per Ziehen, 87 Cursor als Trackpad (drei Prüfungen auf höchster Stufe; erste fand stilles Löschen mit zwei Fingern, zweite Auto-Repeat eines abgewiesenen Fingers und Pfeiltasten am Feldrand; dritte ohne Befund ab mittlerer Schwere), 79b Autofill ohne leeren Kasten mit Zählern. Stand 97daca8: „SecondHand Tests“ grün, fünf Emulatoren je 25/25, Kontrolllauf mit drei Emulatoren grün (alle rot), auf `main`. Offen je Etappe: `docs/VALIDATION.md` (oberste Abschnitte). Nichts davon auf einem Telefon geprüft; alle Trackpad-Werte sind erste Schätzungen. Autofill kann beim ersten Feld nach einem Start des Tastatur-Prozesses ausbleiben (vermutlich Plattform, unbestätigt).
- **Arbeitsweise (Owner, 2026-11-20):** volle Testläufe auf GitHub statt im Container. Je Etappe ein eigener Zweig `claude/etappe-<nr>-<name>` (kein Force-Push), dort laufen „SecondHand Tests“ und „SecondHand Device Tests“; lokal nur die betroffenen Testklassen. Eingemischt wird weiter erst nach Prüfer und grünen Läufen.
- **Regel des Owners (2026-11-19):** Was nach den Prüfmöglichkeiten des Leads lückenlos belegt ist, darf ohne Rückfrage auf `main`,
  aber leicht rückholbar: vorher den alten Stand von `main` hier notieren. Vor dieser Runde: `main` = 74ed58c; vor Etappe 77: 90723e1; vor 77b (Umbenennung in „Ablage“): 2301f2d; vor 79 (Autofill) und dem Quelltext der Begleit-App: 3d123b8; vor 81 (Symbolseiten): c414ab0; vor 82/83: 268d71e; vor 84: 3455b72; vor 85–87 und 79b: c6e13ff; vor 87c (Trackpad: Startrichtung entscheidet): c038698; vor 87b (Trackpad-Diagnose) und 88 (Leiste v2): e3d7711; vor 88c (Rasterfarben) und 90a (Diagnose-Karte Korrektur): 55ba1c7; vor 89 Stufe 1 und 89b (Build 47, alle Läufe grün für bba86a5): 256c7ff; vor 91, 92 und 93a (Build 49, alle Läufe grün für b2292fd): 6c96d76; vor 94, 95 und 93b (Build 51, alle Läufe grün für 70086a9): 062226d8; vor Runde 4 (96–99, 101, 106–108; Build 54, alle Läufe grün für 8d7e731c): 97f6154a; vor 100, 102 und 110 (Build 56, alle Läufe grün für f48e3c6f): 9228c5a0; vor 104/105 (alle Läufe grün für fae7ca54): 72e3cfe2.
- **Nach Build 41 (Owner-Rückmeldung, 2026-11-20):** Trackpad startete beim Owner nie (seine ↑/↓ sind anders belegt) → **87c** (jede auf „Cursor bewegen“ gelegte Richtung startet den freien Cursor, die Startrichtung entscheidet; vier Prüfrunden, zuletzt ohne Befund; „SecondHand Tests“ 44818030695 und Gerätetests 44818030717 grün für e429bad), auf `main`, in keinem Build. **87b** Diagnose-Karte Trackpad und **88** Leiste v2 (Konzept `docs/LEISTE-KONZEPT.md`) sind geprüft, auf `main` und in Build 43 beim Owner; seine Rückmeldung vom Telefon steht aus.
- **Gerätetests, ungeklärt:** `clipboard_pill` (einmal zusätzlich `prompt_folders`) scheiterte in zwei Erstversuchen (Läufe 44802691345, 44813914900), die Wiederholung war grün; in sechs weiteren Versuchen nicht reproduziert. Die Einstellungsseite, die dabei vorne lag, öffnet das Szenario selbst (`_open_settings_and_switch_on`); vermutet wird ein Rennen zwischen Home und dem Start der Test-App, belegt ist es nicht. `devicetest.py` schreibt seither `INFO foreground …` und `INFO recent activity starts …` (ohne Feldinhalte): beim nächsten Fehlschlag diese Zeilen lesen, erst dann den Testaufbau ändern; die Zeile „after Home“ wieder entfernen, sobald die Ursache feststeht.
- Offen: Autofill-Schwächen der Tastatur (nur gemeldet), rückwirkende Bestandsprüfung (nur Block Datenschutz erledigt; Bedienung und
  Funktionen fehlen), kleine Datenschutz-Befunde und die Wünsche W1–W3 (`docs/ROADMAP.md` → Unsortiert; für W2 fehlt das Telefonmodell
  des Owners), `autocorrect_typo_in_sentence` einmal von zwölf Durchgängen rot (ungeklärt). Kein Gerätetest auf einem Telefon.
- Davor, Stand 2026-11-18: Build 33 ist als signiertes Update veröffentlicht. Er ergänzt Build 32 um
  satzbezogene Autokorrektur für regelmäßige deutsche Verben (72) mit Rücknahme im aktuellen
  Feld und Schalter unter „Tippen & Korrektur → Regeln“. Der vollständige GitHub-Lauf 103 ist grün.
  Offen sind der Gerätetest mit dem echten Wörterbuch und echte KI-Aufrufe.
- Beim Owner: Build 29, die Test-Builds 30 und 31 (frühere Fassungen der Slang-Liste) und Build 32. Erbeten: Slang tippen („gecovert“, „lowkey“,
  „neee“ bleiben; „idr“ wird entgegen der früheren Angabe NICHT zu „dir“, Befund aus 73b), Tempo (Diagnose → Karte „Tippen“, ein Screenshot), `@ki` über 6 Zeilen mit Gemini, Instagram-Privatchat.
- Runde 2 ist angehalten (Owner, 2026-11-17: „alles, was nicht zwangsläufig gefixt werden muss, erstmal außen vor lassen“), `docs/ROADMAP.md` →
  „Runde 2 nach dem Scan“, Befunde in `docs/PRUEFBERICHT-2026-11-16.md`. Nicht gebaut: 64c, 64d, 66, 67, 68; die angefangene Arbeit liegt nur als
  lokale Commits in `.claude/worktrees/…` (Offene Punkte).
- Owner-Fragen offen: Zusatzwortschatz (Spiele/Technik/Musik, etwa 450 Formen) als Vorschläge; „meh“/„ish“ lieber korrigieren (Sprache je Wort);
  Code-Verkleinerung R8 als eigener Test-Build; Satz in `CLAUDE.md` zur Update-Prüfung; Logo-Alternative.

## Offene Punkte

### Runde 2 (angehalten am 2026-11-17)

- Die mittleren Prüferbefunde zu 64/65/69/70 sind am 2026-11-18 behoben (`docs/VALIDATION.md` →
  „Nachprüfung 64, 65 und 70: Befunde behoben“): Zwischenspeicher mit Clip-Text, `PointerTracker`
  (zweiter Finger), Start-Lesen der Zwischenablage, Text des Sicherungsdialogs, Nacharbeiten nach
  gescheitertem Rückweg. Offen davon:
  - mittel, bewusst verschoben: Wiederherstellen: scheitert nach einem Erfolg das Aufräumen
    (`discardCopies`) und dann noch ein zweiter Schritt, bleibt eine halbe Kopie `…2`, die der nächste
    Versuch über die frischen Daten zurückholt. Beheben: Markerdatei in der Kopie, nur Kopien mit
    Marker zurückholen. Sehr unwahrscheinlich (zwei Fehler hintereinander).
  - niedrig: `TypingPerf` rechnet Feldstart-Arbeit dem letzten Tastendruck zu und zählt nicht alle
    Anfragen an die App (`getExtractedText`, `getCursorCapsMode`, `requestCursorUpdates`): die Karte
    „Tippen“ bis dahin nicht als Messung lesen. `LockState`: theoretisches Rennen nach `drop()` auf
    einem zweiten Thread (Generationszähler). `UpdateOnOpen`: Sperre vor dem Senden auf dem Worker
    nicht noch einmal geprüft. `CharArtView.startLive`: `liveRunning` ohne Fangnetz.
  - niedrig: `docs/ANLEITUNG.md` hat nach dem Zusammenführen zwei Absätze „Sichern“ hintereinander
    (der zweite ist der alte) und einen doppelten Satz unter „Über“; „Schriftgröße“ liegt unter
    „Schrift & Emoji“, nicht „Größe & Form“. Screenshot-Kandidaten werden bei `mayKeep = false` bis zu
    drei Minuten nachgereicht. Fehlende Tests für `discardCopies`-Fehlschlag und die Meldungswahl.
- Etappe 71 (Slang-Liste aus dem Datenpaket des Owners, `docs/referenzen/datensaetze/AUSWAHL.md`) ist in Build 32, mit Tests und zwei
  Nachprüfungen, ohne Gerätetest. Offen (niedrig): Die Sprache je Wort bleibt ungenutzt (ein englisches Wort schützt auch auf der deutschen
  Tastatur), das Testfixture fängt Verluste nur über die Mindestzahl 40, die Liste gilt nicht beim Gestentippen.
- Engine-Zeilen: Ein Prüfer hat am 2026-11-18 alle geänderten Engine-Dateien gegen `main` gelesen (`PointerTracker`, `RichInputConnection`,
  `LatinIME`, `Suggest.kt`): keine hohen oder mittleren Befunde. Testlücken: nichts prüft, dass die sechs `TypingPerf.app()`-Zeilen die richtigen
  Aufrufe zählen; kein Test für `cancelKeyTracking` bei zwei Fingern, die beide wischen dürfen; `LatinIME.getSelectedEmoji` hat keinen Aufrufer
  mehr (toter Upstream-Code). Der Sicherungsdialog zeigt in 41 anderen Sprachen weiter den kurzen Upstream-Text.
- Angefangene, nicht zusammengeführte Arbeit liegt nur als lokale Commits in den Arbeitskopien
  dieser Sitzung (`.claude/worktrees/agent-…`, Commit „WIP (stopped by the lead …)“): 64c
  (`a2a77041…`), 66 (`a0ca7bbb…`), 67 (`a7569c81…`), 68 (`a50d6dc5…`), Korrekturen zu den Befunden
  oben (`a94b3c46…`). Ungetestet und unvollständig; ist der Container neu, sind sie weg, dann die
  Etappen aus `docs/ROADMAP.md` und dem Prüfbericht neu beauftragen. Die Aufträge standen im
  Arbeitsordner der Sitzung, nicht im Repository.
- Für Etappe 67 beschlossen und in der ROADMAP notiert: Ausgabegrenze je Modell merken, wenn ein
  Anbieter die Anfrage wegen zu vieler Ausgabe-Token ablehnt (kein automatisches zweites Senden).
- Aus der Abschlussprüfung von Runde 1 offen (niedrig): Enter in einer `@ki`-Frage setzt im Zustand
  PHANTOM ein Leerzeichen vor den Umbruch; ein Editor, der Composing-Text gar nicht annimmt,
  verliert in einem erzwungenen Feld Zeichen (Idee: Erzwingen je Feld aufgeben, wenn die App den
  Text mehrfach nicht annimmt).

0. **Nächste Runde.** Zuerst Rückmeldung zu Build 22/23. Fallstricke belegt bis P239, frei ab
   P240. Offen niedrig: 40 Telefonnummern in ES/US nur mit +/00, PrivateRanges höchstens 3 Werte,
   `RgbOwnPatternTest.ownPatternsStayWithinTheBudget` misst Zeit und fällt unter paralleler Last
   (allein grün, Verhältnis ≈ 1,7 von erlaubten 2). Davor offen: Rückmeldung zu Build 20/21 und die Owner-Fragen: Großschreibung in
   Feldern mit „jedes Wort groß“ (48), Kürzel-Chip als einzige Ersetzung (46), Passwortfeld-Kopien
   nirgends gespeichert (44), Annahmen 41/42/45/46/49/50 in der ROADMAP. Offen niedrig: Kürzel-Chip
   prüft private Werte nicht (46 #5), Restrisiken P185, Gerätetests (Zwischenablage leeren auf
   Android 16, Direct Boot, VACUUM). Fallstricke belegt bis P190, frei ab P191. Arbeitsweise dieser
   Runde: höchstens drei Agenten mit Gradle gleichzeitig (`--max-workers=1 -Xmx1536m`); Agenten auf
   alter Basis zusammenführen ist der teuerste Teil, Merge-Helfer des Leads ist im Scratchpad.
   Davor offen von Build 18/19: Einstellungen am Gerät (alle sieben
   Bereiche, Schalter wirken, Design- und Profilkarten, FLAG_SECURE auf KI-Seiten, Direct Boot),
   Formatwächter (Chips in echten E-Mail-, Telefon-, IBAN-Feldern), Textbausteine 2.0 (Feldabfrage
   in Messengern, Schreibmarke nach `{cursor}`, P147). Annahmen des Leads aus 41/42 bestätigen
   (ROADMAP). Offene niedrige Befunde: VALIDATION 38b–42. Fallstricke belegt bis P149, frei ab
   P150. Bewährt: Agenten mit `--max-workers=1 -Xmx1536m`; mehr als zwei parallele Gradle-Läufe
   brachten den Container zum Neustart (Arbeitskopien überlebten, Agenten per SendMessage
   fortgesetzt). Weiter offen von Build 16: RGB-Leistung am Xiaomi (Diagnose → „RGB-
   Beleuchtung“; größter Posten laut JVM ist das Zeichnen des Lichts durch die Tastenmasken, 2,5–18
   ms je Bild in Robolectric-Software, am Gerät unbekannt; nächster Kandidat: Licht nicht je Taste
   durch Masken, sondern eine Ebene), Symbol-Erkennung (Tipp-Grenze 8 dp, Bereich 3 Tastenbreiten:
   Abwägung zwischen verlorenen Buchstaben neben der Zeichnung und abreißenden Symbolen; „glitcht“
   ungeklärt), Rastpunkte der Leertaste (Abstände, Gefühl), Regler-Ticks. Danach ROADMAP 34
   (Annahme: eigene RGB-Designs), ROADMAP 37 (Bildwiederholrate als Karten, Skizze unter
   `docs/referenzen/`) und die offenen niedrigen Befunde in VALIDATION (Etappen 28–36).
   Arbeitsweise dieser Runde: Agenten je Etappe in Arbeitskopien mit eigenen Sicherungsordnern
   (`scratchpad/bak-<etappe>/`), Fallstrick-Nummern vorab verteilen (belegt bis P118, frei ab
   P119), nie `agent-core` neu bauen, während ein eigener App-Testlauf läuft
   (ZipException), Merge-Konflikte in Docs: beide Seiten, generierte Blöcke per `--write`.
   Parallel-Sitzung auf eigenem Branch hat sich bewährt (35); Merge durch die Haupt-Sitzung.
   Danach offen: 25b animierte Emojis, 25c Sticker-Ersteller, U6 `@generate`.
   Secret `RELEASES_TOKEN` angelegt (Owner, 2026-11-14, für `Tra1c0/SecondHandAgenticKeyboard`; wirkt ab dem nächsten Build aus `main`, noch nicht beobachtet). Entschieden (Owner, 2026-11-14, Etappe 44):
   vertrauliche Clips und Geheimnisse kommen nicht mehr in den normalen Verlauf, sondern verdeckt
   und nur im Speicher in den Tresor.

1. **Gerätetest teilweise erledigt (G1).** Im Emulator geprüft und in Ordnung: Installation,
   Tippen, Löschen, Rad, Panel, Ersetzen, Schutz bei geänderter Auswahl, Passwortfeld,
   Testwerkzeug, Start der Kalenderübergabe, KI-Einstellungen mit Screenshot-Schutz, Schlüssel
   speichern und löschen mit dem echten Keystore. Protokoll und die Liste des Ungeprüften:
   `docs/VALIDATION.md` → G1. Offen bleibt alles unter „Nicht geprüft“ dort, außerdem ein echtes
   Telefon und eine funktionierende Kalender-App als Ziel.
2. **Keine echte Modell-API-Anfrage.** Alle Provider-Tests nutzen Loopback- oder Testprovider. Ein
   Schlüssel ist nicht vorhanden und wird nur vom Owner in der App eingegeben.
3. **Git-Basis.** Der Code wurde aus dem Übergabe-Archiv vom 2026-11-11 importiert. Die frühere
   Historie (Etappen-Commits bis `71a4c959`) ist nicht enthalten. `main` gibt es seit dem
   2026-11-12 (Stand nach 24b und dem Update-Workflow); neue Sitzungen starten davon, sobald der
   Owner ihn in GitHub als Standard-Branch eingestellt hat. Jede Sitzung arbeitet auf ihrem
   eigenen Branch und bringt geprüfte Runden nach `main`.
4. **Geerbte Testfehler (Baseline, genau fünf):** `InputLogicTest.insertLetterIntoWordHangulFails`
   (Hangul), `StringUtilsTest.detectEmojisAtEndFails` (Emoji), `XLinkTest.layoutsLinks` und
   `XLinkTest.readmeLinks` (externe Erreichbarkeit, zuletzt HTTP 503, früher 404),
   `XLinkTest.knownDictionaries` (geändertes externes Datenformat). Die Baseline wird nicht
   erweitert; zeitweise externe 504-Fehler gelten nicht als neue Baseline.
   In der Cloud-Umgebung „SecondHand“ scheitern zusätzlich `XLinkTest.layoutsLinksInternal` und
   `XLinkTest.otherLinks` mit HTTP 403 vom Netzwerkfilter (Hosts nicht freigegeben); auch das
   ist Umgebung, keine neue Baseline.
5. **Upstream-CI `build-test-auto.yml`** ruft `testRunTestsUnitTest` auf, den es mit dem
   festgeschriebenen Plugin nicht gibt. Läuft nur bei Pull Requests und würde dort fehlschlagen.
   Bewusst unverändert gelassen.
6. **Android 5 (API 21/22)** ist nicht geprüft, weil Robolectric API 21 nicht unterstützt. Rein
   lokale Workflows sind dort ohne Journal verfügbar, Cloud ist ohne sicheren Speicher gesperrt.
7. **Alte `GlobalScope`-View-Callbacks** aus Upstream sind für eine eigene Härtung vorgemerkt.
8. **Ausgabegrenze bei OpenAI.** `max_output_tokens` steht bei 2048 (Builder 4096) und schließt
   bei Reasoning-Modellen die Denk-Token ein. Ob das für das eingestellte Modell reicht, lässt
   sich nur mit einer echten Anfrage klären. Anthropic und Gemini stehen bei 8192.
9. **Lerndaten mit der nativen Engine ungeprüft:** Pause (kein Wort landet in der Historie),
   Zählen, Export und Löschen echter Lerndaten brauchen ein Gerät (G2).
10. **Lint:** Die geerbte Baseline `app/lint-baseline-upstream.xml` und die Warnungen bleiben
    bestehen.
11. **Gemini-Vertrag nicht neu prüfbar.** Die Doku-Hosts `ai.google.dev` und
    `aistudio.google.com` sind in der Cloud-Umgebung „SecondHand“ nicht freigegeben. Der
    Anthropic-Vertrag in `docs/PROVIDERS.md` wurde am 2026-11-11 gegen die offizielle Doku
    bestätigt (Bearer-Schlüssel, `anthropic-version: 2026-10-21`, kein `temperature`,
    `stop_reason` u. a. `end_turn`, `max_tokens`, `refusal`).
12. **Externe Dienste (Gmail, Google Calendar, Notion)** brauchen vom Owner registrierte
    OAuth-Clients. Ohne sie ist dieser Teil von Etappe 16 nicht baubar.
13. **Diktat nur mit nachgebautem Erkenner getestet.** Vom Telefon des Owners bekannt (Build 70): Ein Erkenner auf dem Gerät ist da, das Mikrofon ist erlaubt, die Sprache „de“ wurde abgelehnt
    (Meldung 12 oder 13). Offen: ob Build 71 mit „de-DE“ zuhört, ob das Sprachpaket fehlt und sich laden lässt, Qualität. Die Seite nennt Meldung, Sprachen und Dienst: ein Bild davon genügt. Tritt 13 trotz
    „Bereit“ auf, zuerst die Liste der Sprachen auf der Seite mit der gefragten vergleichen.
14. **Offen aus dem dritten Review** (`docs/VALIDATION.md` → Lesender Review von 18a): das
    Zeitfenster beim Einfügen ist nur verkleinert (Idee: ab API 31 `getSurroundingText`); zwei
    schwache `InputLogicTest`-Fälle.

15. **Flacher Look (19a–19e) ohne Gerät.** Maße stammen aus Screenshots mit 1200 px Breite;
    die Dichte 3,25 ist erschlossen, die Systemschrift des Telefons unbekannt. Im Test gerendert
    wird mit Roboto. Offen am Gerät: Gesamtbild, Abstand zur Navigationsleiste, Wechsel zwischen
    Werkzeugen und Wortvorschlägen, Menü-Aktionen, Zwischenablage mit echten Bildern, Balken im
    Panel, TalkBack. Liste je Etappe: `docs/VALIDATION.md` → Etappe19….

16. **Emoji-Mix (25a): Lizenzdatei im Repo des Autors nachprüfen.** `xsalazar/emoji-kitchen-backend`
    hat keine Lizenzdatei; Erlaubnis laut Owner mündlich am 2026-11-13, schriftlich ausstehend
    (`docs/BUILD.md` → Emoji-Mix-Tabelle). Außerdem ungeprüft: echte Bilder von www.gstatic.com
    (in der Cloud-Umgebung gesperrt), Einfügen in WhatsApp/Telegram, der Mixer in der
    Emoji-Ansicht am Gerät (Leistenhöhe, Animation, Tastenbeschriftung „Emojis suchen“ /
    „Emoji-Mixer“ in schmalen Tasten), ob die Leiste nach Emojis aus der Emoji-Ansicht den Chip
    zeigt.

## Arbeitsweise

### Sitzungsstart

Der SessionStart-Hook (`.claude/hooks/session-start.sh`, registriert in `.claude/settings.json`)
gibt den Block „Aktueller Stand“ aus, die Startzeile jedes Abschnitts von ARCHITECTURE.md (als
Leseoffset nutzen) und die Zusammenfassung des Docs-Checks. Er blockiert nie eine Sitzung.

### Ein schreibender Lead, lesende Prüfer

- Der Lead arbeitet Etappe für Etappe auf einem Branch: implementieren, `tools/dev.py`-Prüfungen
  ausführen, Befunde beheben, committen, erst dann die nächste abhängige Etappe.
- Prüfer bekommen die betroffenen Dateien, die Etappe und die Prüfer-Regeln aus `CLAUDE.md`.
  Bewährte Review-Arten: Architektur und Datenschutz, Nebenläufigkeit, Tastatur-Engine
  (`InputLogic`, `RichInputConnection`, Touch).
- Denkaufwand nach Art der Arbeit: kleine Änderung im bekannten Muster niedrig bis mittel;
  normale Etappe mit Tests hoch; Nebenläufigkeit und komplexe Zustände sehr hoch; Architektur-
  und Datenschutzreview hoch; schwer reproduzierbarer Fehler sehr hoch bis maximal.

### Prüfungen

- Befehle und Baseline: `docs/ARCHITECTURE.md` → Build, Tests, CI, Docs-System.
- Was als bestanden gilt: Ein Befehl ist bestanden, wenn er ohne neue Fehler endet;
  `upstream-tests` endet wegen der fünf Baselinefehler immer mit Fehlerstatus, neue Fehler dort
  getrennt prüfen. Jede Etappe bekommt ihren Nachweis in `docs/VALIDATION.md`.

### Docs-Check (`scripts/docs_sync.py`, Konfiguration `scripts/docs_sync.json`)

- `python3 -I scripts/docs_sync.py --check`: zeigt Fehler und Warnungen, Exit 1 bei Fehlern.
- `python3 -I scripts/docs_sync.py --write`: erzeugt die generierten Blöcke und `AGENTS.md` neu,
  dann Check.
- `python3 -I scripts/docs_sync.py --toc docs/ARCHITECTURE.md`: Abschnitte mit Zeilenbereichen.
- Fehler: ein generierter Block ist veraltet (→ `--write`); eine kartierte Datei fehlt in
  ARCHITECTURE.md (→ in ihrem Bereich nennen); eine Zahl in `docs/FEATURES.md` passt nicht zur
  Quelle (KI-Textaktionen, lokale Textwerkzeuge, Zielsprachen); `AGENTS.md` weicht von
  `CLAUDE.md` ab (→ `--write`).
- Warnungen (nie ein Fehlschlag): Code geändert, aber `release-notes/next.md` ist leer; ein Name in
  der Landkarte zeigt auf nichts; HANDOFF.md ist sehr lang.
- Wo er läuft: Sitzungsstart (Zusammenfassung), CI (`.github/workflows/docs-check.yml`),
  optional Pre-Commit-Hook (`bash scripts/install-hooks.sh`; blockiert nur auf `main`).

### Release (nur Lead)

0. Test-Build (Wunsch des Owners vom 2026-11-13, gilt immer): Sind alle Funktionen der Runde auf
   dem Arbeitsbranch, kompiliert und die Agent-Tests grün, den Workflow „SecondHand APK“
   (`agent-apk.yml`) auf dem Arbeitsbranch starten und die APK als Datei an den Owner schicken
   (`https://github.com/Tra1c0/SecondHand/releases/download/build-<N>/SecondHand-build-<N>.apk`
   lässt sich über den Proxy laden; Prüfsumme, Zertifikat und Versionscode danach lokal ansehen).
   Dem Owner sagen, was noch ungeprüft ist, und bekannte Schwächen in die Notizen schreiben. Dann
   Prüfer, volle Tests und Korrekturen; danach die Schritte unten und ein zweiter Build.
1. Runde auf dem Arbeitsbranch fertig prüfen; `release-notes/next.md` durch die Notizen dieses
   Builds ersetzen; Docs laut `CLAUDE.md` → „Docs aktuell halten“; `python3 -I
   scripts/docs_sync.py --check` grün.
2. Pushen und den GitHub-Lauf „SecondHand Tests“ grün abwarten (vier Jobs). Danach nur noch Dateien
   außerhalb der Pfadliste von `agent-tests.yml` ändern (reine Docs, nicht `docs/BUILD.md`): Der
   Release-Workflow verlangt auf `main` einen grünen Lauf für genau diesen Stand der getesteten
   Dateien.
3. `main` vorspulen (`git push origin HEAD:main`, nur als Fast-Forward) und den Workflow
   „SecondHand APK“ auf `main` starten. Er prüft die APK, legt das private Vorab-Release an,
   verlangt den Test-Nachweis und `RELEASES_TOKEN`, veröffentlicht im öffentlichen Repository und
   liest von dort zurück (`docs/BUILD.md` → Prüfungen des Workflows, mit „Was tun, wenn …“).
4. Die APK laden, prüfen und dem Owner schicken; Zeile im Build-Log.

## Sackgassen (Prozess und Umgebung; Code-Sackgassen stehen in ARCHITECTURE.md)

- **Gradle-Tests nie mit Platzhalter am Anfang (`--tests "*Foo"`):** Jede Klasse startet einen eigenen Prozess (`forkEvery = 1`), der Filter
  lädt trotzdem alle. Volle Klassennamen und `-PtestForks=4` sind zehnmal schneller. `:agent-core:test` bemerkt geänderte Lexikon-Dateien
  nicht: `--rerun`. Eine Messliste unter gleichem Dateinamen kommt aus dem Zwischenspeicher.
- **Messliste aus denselben Quellen wie das Lexikon:** Sie zeigte null Fehler, wo ein Prüfer mit eigenen Wörtern Dutzende fand. Zum Messen immer
  auch Wörter aus fremden Quellen nehmen.

- **Emulator in einer Cloud-Umgebung ohne `/dev/kvm`:** nur Software-Emulation. Die Toolchain
  liegt in `/home/user/.toolchains` (flüchtig, pro Container neu aufzubauen: JDK 17 per `apt`,
  cmdline-tools 16111833, Paketnamen mit `/` statt `;`, z. B. `platforms/android-37.0`).
  - Abbild `aosp_atd` (API 35): bootet in ca. 9 Minuten, rendert aber kein Bild
    (Screenshots schwarz) und startet keine normalen Apps. Für UI-Tests unbrauchbar.
  - Abbild `default` (API 35): rendert, bootet in ca. 10 Minuten. Mit vier Gast-Kernen und
    einem Emulations-Thread lag die Gast-Last bei 15–20, überall ANRs. Schon gesetzte Abhilfen:
    Bluetooth deaktiviert (Absturzschleife), Animationen aus, App mit
    `cmd package compile -m speed -f` vorkompiliert.
  - Bewährt (G1): vier Gast-Kerne ohne `thread=multi`, kein Gradle parallel, nach dem Boot
    warten, bis die Gast-Last (`cat /proc/loadavg`) unter etwa 6 fällt, dann
    `settings put global hide_error_dialogs 1`. Ein Tastendruck braucht 1–2 Sekunden.
  - Schlechter: `-qemu -accel tcg,thread=multi` mit zwei Gast-Kernen. Android bootete nach über
    20 Minuten nicht, weil der Systemdienst wegen Zeitüberschreitung immer wieder neu startete.
  - Seit 73a gibt es den Emulator auf GitHub (`device-tests.yml`, KVM, `docs/BUILD.md` → Gerätetests im Emulator); lokal
    weiter nicht. Was dabei schiefging und wie das Skript die Tasten findet: `docs/ARCHITECTURE.md` → P294.
  - `uiautomator dump --windows` liefert auch das Tastaturfenster (Texte, IDs) und funktioniert
    auch dort, wo Screenshots wegen `FLAG_SECURE` schwarz sind.
  - 2026-11-12: Dasselbe Abbild mit denselben Optionen kam nicht mehr in einen stabilen
    Zustand. Der Systemdienst wurde alle 3–4 Minuten vom Watchdog beendet („Blocked in handler
    on main thread“), auch ohne Gradle und ohne Abfragen von außen. Statt des Emulators hat die
    Runde 19 die echten Views in Robolectric mit nativer Grafik gerendert und mit den
    Screenshots verglichen (`FlatStyleRenderTest` u. a.). Das ersetzt keinen Gerätetest.
  - Die Kalender-App des Abbilds `default` (API 35) ist defekt; Übergaben dorthin enden im
    Absturz der Ziel-App.
- **Gradle-Testbericht scheitert mit „Failed to create MD5 hash“ / „Could not generate test
  report“:** Die Shell hatte keine UTF-8-Locale, Testnamen mit Akzenten („né“) ließen sich nicht
  als Datei schreiben. Vor Gradle `export LC_ALL=C.UTF-8 LANG=C.UTF-8` setzen.
- **Maven Central leitet große Dateien auf `gcp.mirrors.maven.org` um, das in der Umgebung
  gesperrt ist (403):** lokal ein Gradle-Init-Skript `~/.gradle/init.d/mirror.gradle` mit
  `https://maven-central.storage-download.googleapis.com/maven2/` als zusätzlichem Repository
  anlegen (nicht ins Repo); die Robolectric-Laufzeiten (`android-all-instrumented`
  `16-robolectric-13921718-i7` und `9-robolectric-4913185-2-i7`) von dort nach `~/.m2` legen.
- **Gradle-Init-Skript mit Spiegel (2026-11-13):** Der Spiegel muss VOR Maven Central stehen
  (`repositories.addFirst` in `beforeSettings`/`allprojects`), sonst drosselt Maven Central schon
  beim Konfigurieren (429). Robolectric-Laufzeiten `16-…-i7` und `9-…-2-i7` per `curl` vom Spiegel
  nach `~/.m2` legen, bevor Tests laufen. Toolchain: `apt-get install openjdk-17-jdk-headless`,
  cmdline-tools 16111833, `sdkmanager --sdk_root=… 'platforms;android-37.0' …` ging mit `;`.
- **Maven Central drosselt (HTTP 429)** bei vielen parallelen Downloads; Build wiederholen.
  Robolectric konnte die Android-16-Laufzeit nicht selbst laden: die Datei
  `android-all-instrumented-16-robolectric-13921718-i7.jar` samt `.pom` und `.sha512` per `curl`
  nach `~/.m2/repository/org/robolectric/android-all-instrumented/<Version>/` legen.
- **`dl.google.com`** ist nur in der Cloud-Umgebung „SecondHand“ freigegeben, nicht in „Default“.
- **`sdkmanager`/`avdmanager`:** Der aktuelle `sdkmanager` ist ein Android-CLI-Shim. Die alte
  Java-Version von `avdmanager` erkannte einen getrennten SDK-Root erst über Symlinks im
  ursprünglichen SDK. Keine Paket-XMLs manipulieren.
- **`testRunTestsUnitTest`** aus der Upstream-CI existiert nicht; lokal `testDebugUnitTest` bzw.
  `tools/dev.py` nutzen.
- **Externe Link-Tests (`XLinkTest`)** hängen von fremden Servern ab und schwanken zwischen 404,
  503 und 504. Nicht als App-Fehler werten, Baseline aber nicht erweitern.
- **`RgbOwnPatternTest.ownPatternsStayWithinTheBudget` (Zeitmessung)** schlug am 2026-11-18 in zwei von vier GitHub-Läufen fehl (Lauf 98 erster
  Versuch, Lauf 99), allein lokal liegt er beim 1,3- bis 1,5-fachen der INK-Zeit gegen erlaubte 2. Er verdeckt die App-Agent-Tests desselben Jobs
  (`core-tests && agent-tests`; die Zusammenfassung sagt dann „TOO FEW TESTS: 638“ und nennt ihn als „NEW“). Erst „Re-run failed jobs“
  (`rerun_failed_jobs`), nie die Grenze lockern. Die Messung wärmt jetzt 400 Bilder auf und nimmt das Beste aus neun Läufen (Lauf 100 grün);
  scheitert er weiter, die Ursache (vermutet: JIT auf einem ausgelasteten Rechner) neu untersuchen, nicht die Grenze. Den Fehlschlag zeigt das
  Ende des Job-Logs (`get_job_logs` mit `tail_lines` um 80; der Blob-Download des Logs ist hinter dem Proxy gesperrt, 403).
- **Lokaler Gradle-Lauf scheitert mit „Could not resolve org.ow2.asm“ oder „Could not generate test report“:** `tools/dev.py` setzt
  `GRADLE_USER_HOME` auf `.toolchains/gradle-user`, wo das Mirror-Skript fehlt. Gezielte Läufe mit `./gradlew`, `JAVA_HOME=…/.toolchains/jdk-17`,
  `ANDROID_HOME`, `LC_ALL=C.UTF-8` und ohne `GRADLE_USER_HOME` (Standard `~/.gradle`). Ein Test, der eine Datei außerhalb des Moduls liest (z. B.
  `InformalWordsTest` die Asset-Liste), ist für Gradle „UP-TO-DATE“, wenn sich nur diese Datei ändert: davor `:agent-core:cleanTest`, sonst
  ist ein „rot ohne die Änderung“-Nachweis leer.

## Wiederholte Fehler (Prozess; Code-Fallstricke: ARCHITECTURE.md → Fallstricke)

- Docs liefen dem Code hinterher: `docs/WORKFLOWS.md` nannte nach Etappe 14 noch 13e als
  aktuellen Stand, die README nannte nur zwei der sechs KI-Aktionen (beides korrigiert). Regel: Docs im selben Push wie den
  Code aktualisieren (`CLAUDE.md` → Docs aktuell halten).
- Zwei Gradle-Läufe im selben Checkout (volle Suite und ein gezielter Lauf) überschreiben einander
  die Testergebnisse; die volle Suite meldete FAILED ohne lesbaren Grund, allein wiederholt grün
  (2026-11-15). Gezielte Läufe nur in einer eigenen Arbeitskopie oder nach der Suite. Lokal grün
  heißt nicht GitHub grün: Lint und ein Zeitbudget-Test fielen erst dort auf (Lauf 65); vor `main`
  immer den GitHub-Lauf abwarten.
- `release-notes/next.md` wird in die APK eingebettet und von `UpdatePromptsTest` gelesen, startete
  aber keinen GitHub-Lauf: Die gekürzten Notizen für Build 25 ließen
  `whatsNewDialogComesOnceThenTheAvailableOne` (brauchte mehr als 6 Blöcke) auf `main` rot werden,
  unbemerkt bis Etappe 56. Behoben: Der Test nimmt eigene lange Notizen (`notesForTest`), und
  `release-notes/**` startet den Lauf.

- Drei Agenten mit je einem Gradle-Lauf gleichzeitig haben den Container (16 GB) zum Neustart
  gebracht (2026-11-16); alle laufenden Agenten waren weg, ihre Arbeitskopien blieben. Seitdem läuft
  jeder Gradle-Aufruf, auch der des Leads, hinter einer gemeinsamen Sperre (`flock <Datei>
  ./gradlew …`), und jeder Auftrag an einen Agenten nennt sie. Die Läufe warten dann aufeinander:
  volle Suiten des Leads zuerst einplanen.
- Das Nutzungslimit der Agenten (5 Stunden) hält alle laufenden Agenten mitten in der Arbeit an
  (2026-11-17). Nichts geht verloren, was committet ist: im Auftrag verlangen, vor dem Bericht zu
  committen, und nach dem Zurücksetzen jeden Agenten mit einer Nachricht fortsetzen statt neu zu
  starten.
- Agenten geben ab, sobald sie nur noch auf ihren eigenen Gradle-Lauf warten, mit uncommitteter
  Arbeit. Im Auftrag ausdrücklich sagen: erst committen, dann berichten; während des Wartens an den
  Docs arbeiten.
- Eine Datei, die ein laufender Test liest (`release-notes/next.md`), während des Laufs im selben
  Checkout zu ändern, verfälscht den Lauf. Solche Änderungen als Patch beiseitelegen.
- Jeder Push mit Änderungen an getesteten Pfaden bricht den laufenden GitHub-Lauf des Branches ab.
  Vor einem Release den letzten Lauf abwarten und danach nur noch reine Docs pushen.

- Gerätetests (73a, 2026-11-19): elf GitHub-Läufe bis zum ersten Grün, alle wegen ungeprüfter Annahmen des Leads über `adb` und
  die Emulator-Action (eine Version aus einer unsortierten Tag-Liste, eine erfundene `am`-Option, `am force-stop` auf die App mit
  dem Hilfsdienst). Vor einem Lauf jede `adb`-Option und jede Action-Version nachschlagen, `git ls-remote --tags … | sort -V`.
  Logs nie groß in den Kontext holen: ein Hilfs-Agent (haiku) holt `get_job_logs` und gibt nur die `INFO`/`RESULT`/`SUMMARY`-Zeilen
  zurück. Ein Bericht eines Agenten „alle Tests grün“ stimmte einmal nicht mit den Ergebnisdateien überein (sie zeigten den letzten
  Rot-Beweis): im Auftrag verlangen, dass der letzte Lauf auf dem Endstand läuft, und die XML-Dateien selbst lesen.
- Der Container startete am 2026-11-19 zweimal neu, während nur ein einzelner Gradle-Lauf eines Agenten lief (Ursache unbekannt,
  Speicher war frei). Uncommittete Arbeit überlebte auf der Platte, Hintergrundaufgaben nicht: Agenten nach jedem Schritt committen
  lassen und nach einem Neustart mit einer Nachricht fortsetzen.
- Lokales Gradle-Skript für den Spiegel (`~/.gradle/init.d/mirror.gradle`): in `projectsLoaded { rootProject.allprojects { repositories { maven { … } } } }`
  eintragen (so steht er vor den Repositories der Build-Skripte), nicht am Projektnamen festmachen (eine Arbeitskopie heißt wie ihr
  Ordner) und für `tools/devicetest` auslassen (`rootProject.name != 'secondhand-devicetest'`, dessen Einstellungen verbieten
  Projekt-Repositories). Einem Agenten wurde das Anlegen verweigert; der Owner hat es dem Lead am 2026-11-19 erlaubt.

## Build-Log (eine Zeile pro Build, neueste zuerst)
- Build 72 (Test, `claude/admiring-carson-zs66kv` 4c9fa4ca, nicht auf `main`): 136. Grün: „SecondHand Tests“ 51368464622 (Versuch 2; im ersten lieferte Maven Central dem Job „engine“ 429, bevor ein Test lief), Gerätetests 51368464578 (59 von 59, erster Versuch; keines prüft die Reihe „Passt zum Text“), APK-Lauf 51378524729; Zertifikat des Owners. Nicht auf einem Telefon.
- Build 71 (Test, `claude/admiring-carson-zs66kv` 2c0a44d5, nicht auf `main`): 135. Grün: „SecondHand Tests“ 51328185960 (Versuch 3), Gerätetests 51328186027 (59 von 59, erster Versuch; keines startet das Diktat). Versuch 1: Maven Central lieferte zwei Jobs 429. Versuch 2: 1 von 2932 Tests rot, `RgbOwnPatternTest.ownPatternsStayWithinTheBudget`, eine Zeitmessung, die auf vollen Rechnern schwankt; nichts aus dieser Etappe. APK-Lauf 51349639459; Zertifikat des Owners. Nicht auf einem Telefon.
- Build 70 (Test, `claude/admiring-carson-zs66kv` 559c4f27, nicht auf `main`): 134. Grün, alles im ersten Versuch: „SecondHand Tests“ 51202904598, Gerätetests 51202904608 (59 von 59, die Szenarien mit Einstellungen gehen die neuen Wege), APK-Lauf 51211176638; Zertifikat des Owners. Nicht auf einem Telefon.
- Build 69 (Test, `claude/admiring-carson-zs66kv` 49ef2772, nicht auf `main`): 133. Grün: „SecondHand Tests“ 51188779255. Gerätetests 51188779151: 58 von 59, alle drei neuen Wisch-Szenarien grün; rot `symbol_draw_latency` (∞ nach 791 ms, Grenze 750). Dasselbe Szenario auf fünf frischen Emulatoren (51198209627): vier grün, im fünften kam die Geste 178 ms zu spät, also länger als die Pause der Tastatur; diese Messung wiederholt, grün. Seit 134 malt das Szenario in so einem Fall selbst neu. APK-Lauf 51201306000; Zertifikat des Owners. Nicht auf einem Telefon.
  Offen: ∞ ist im Emulator immer das langsamste sofortige Symbol (378 bis 1076 ms, auch vor 133). Auf dem Telefon in der Diagnose → „Symbole“ nachsehen, bevor daran gebaut wird.
- Build 68 (Test, `claude/admiring-carson-zs66kv` db1a4a26, nicht auf `main`): 132. Grün: „SecondHand Tests“ 51150072886 (Versuch 2; im ersten lieferte Maven Central dem Lint-Job 429), Gerätetests 51150072792 erst im Versuch 3 (56 von 56): Versuch 1 `strip_keeps_typed_word` 319 ms statt höchstens 300 ms, Versuch 2 `autofill_inline` (Android-Befund aus Etappe 79b). Fällt eines der beiden noch einmal, die Ursache suchen statt neu zu starten. APK-Lauf 51176608115; Zertifikat des Owners. Nicht auf einem Telefon.
- Build 67 (Test, `claude/admiring-carson-zs66kv` 17eff201, nicht auf `main`): 131. Grün: „SecondHand Tests“ 51137995292 (Versuch 2; im ersten lieferte Maven Central dem Lint-Job 429 „Too Many Requests“), Gerätetests 51137995998, APK-Lauf 51148012903; Zertifikat des Owners. Nicht auf einem Telefon.
- Build 66 (Test, `claude/admiring-carson-zs66kv` 4f0f59cf, nicht auf `main`): 130. Grün: „SecondHand Tests“ 51112285808, APK-Lauf 51136112352; Zertifikat des Owners. Gerätetests 51112286033: in beiden Versuchen 55 von 56, jedes Mal scheiterte ein anderes Szenario mit Zeitgrenze (`symbol_draw_latency`, dann `web_field`); jedes Szenario war mindestens einmal grün. Wiederholung dieser beiden (51132238131) grün, dabei ein Emulator im ersten Anlauf ohne Ergebnis. Nummer 65 abgebrochen. Nicht auf einem Telefon.
- Build 64 (Test, `claude/admiring-carson-zs66kv` 142d5d7f, nicht auf `main`): Neuanfang auf Build 63 plus 127, 128, 129. Für 142d5d7f grün: „SecondHand Tests“ 51098581654 (fünf Jobs), Gerätetests 51098581691 (56/56), APK-Lauf 51106517931; Zertifikat des Owners. Nicht auf einem Telefon.
- Build 63 (Test, `claude/pensive-goldberg-ak19pl` 3e3952c6, nicht auf `main`): Vollprüfung 113–126 der anderen Sitzung, `docs/PRUEFUNG-2026-12-22.md`; Build 61 und 62 sind darin enthalten.
- 104/105 auf `main` (Branch `claude/etappe-104-105-nachkorrektur` 7b7a3672 + main 72e3cfe2): Nachkorrektur im Satz (R1–R6: Kongruenz inkl. „Er habe“, seit→seid, das→dass nach Teilsatzende, Artikel/Großschreibung nach Präposition mit Genus aus dem Lexikon, Zusammenschreibung „Polen Zeit“→„Polizei“) und Satzzeichen (Nebensatzkomma, Punkt/Fragezeichen bei Enter in mehrzeiligen Feldern), synchron im Batch-Edit der Taste, Rücktaste/Undo nimmt zurück. Lexikon UniMorph/Wiktionary (CC BY-SA). Für fae7ca54 grün: „SecondHand Tests“ 45876825739 (vier Jobs), Gerätetests 45876825753 (45/45), Kontrolllauf 45881454366. Leertaste Median +0,66 ms, p95 +1,3 ms (Emulator). Opus-Prüfer für InputLogic, Lead hat den InputLogic-Diff gelesen. Offen: „einen Gefallen“, „keinen Sinn“, „seit gestern“ (nicht eindeutig ohne Wortpaar-Daten), Prüferbefunde N2/N3 dokumentiert. Nicht auf einem Telefon.
- Build 56 (Test, `claude/build-runde5` f48e3c6f, auf `main`): 100 gemalte Symbole ohne Wartezeit, wenn nichts mehr folgen kann (Emulator: 627–1124 ms → 106–412 ms ab Loslassen), 102 Screenshots direkt aus dem MediaStore, ab drei im Ordner, Drag & Drop, Anheften, Aufbewahrung, ausgeblendet bei Sperre/Inkognito/privatem Feld, 110 Bereinigung gelernter Regelwörter nach Update. Gebaut von Opus-Agenten mit eigenen Prüfern; Lead hat 110 selbst gebaut und die Branches zusammengeführt (Konflikte nur Docs und Gerätetest-Skript). Für f48e3c6f grün: „SecondHand Tests“ 45848508447 (vier Jobs, upstream nach 503 eines Linktests neu gestartet), Gerätetests 45857949756. Build 55 war nur 110. Offen: 104/105 auf `claude/etappe-104-105-nachkorrektur` (verdoppelter Buchstabe nach kürzender Korrektur, Sende-Test, drei Beispiele), Owner-Fragen zu 102 (eigene Kopie angehefteter Screenshots, Wischen zum Ausblenden). Nicht auf einem Telefon.
- Build 54 (Test, `claude/etappe-99-leiste` und `main` 8d7e731c): Runde 4 bis auf 100/102–105/109: 101 (Schutz für Verbformen, Wörter anderer aktivierter Sprachen, Großbuchstaben-/Akzent-Ziele; „i“→„I“ im englischen Satz; Nachbartaste icj→ich), 107/107b (seltene Wörter nach Gewichten, Rücknahme/Bestätigung je Paar 3:1 mit 30 Tagen Halbwertszeit, späte Änderung im Feld zählt als Ablehnung), 108 (Kurzformen gibts→gibt's), 96-Korrekturen (Langdruck ohne Wortliste, Original auch außerhalb der Komposition), dazu 96–99 und 106 aus Build 52/53. Gebaut von Opus-Agenten, Lead hat die Diffs gelesen (zwei eigene Korrekturen), Prüfer für den InputLogic-Nachtrag. Für 8d7e731c grün: „SecondHand Tests“ 45736956624 (vier Jobs), Gerätetests 45736956767. Nicht auf einem Telefon; die Gewichte hängen an Verlaufswerten, deren echte Höhe ungemessen ist. Offen aus den Fehlfällen des Owners: gah→gab, mocb, löschr, Inhalt seines persönlichen Wörterbuchs.
- Build 53 (Test, `claude/etappe-99-leiste` 41358cef, nicht auf `main`): 99 (Mikrofon-Kreis fest neben den Wörtern, Mitte Wörter oder leer, Werkzeuge nach 4 s ohne Taste oder Wort-Tipp), 106 (Werkzeugzeile der Zwischenablage standardmäßig aus, „Leeren“ im Raster), dazu 96–98 mit der Korrektur „Langdruck auch neben anstehender Autokorrektur“. Gebaut von Opus-Agenten (Owner: „Lass es Opus bauen und du prüfst“), Lead hat die Diffs gelesen und in 99 einen Fehler behoben (Pause lief nur ab der letzten Taste). Für 41358cef grün: agent, lint, build, Gerätetests 45727637626, APK-Lauf 45727645764; upstream rot nur durch den neuen Test „deleting shows the word …“ (Testaufbau verwirft die Leistenaktualisierung; Test danach umgestellt). Zertifikat des Owners. Nicht auf einem Telefon.
- Build 52 (Test, `claude/etappe-96-runde4` e8b9841): 96 (Wort links beim Zurückgehen/Löschen, Langdruck holt das Original), 97 (Zuletzt benutzte Emojis mit Überschrift und Trennlinie), 98 (Feststelltaste: Zahlenreihe bleibt Zahlen). Opus gebaut, Lead gelesen. agent, lint, build, Gerätetests grün; upstream wie bei 53. APK-Lauf 45715122659.
- Build 51 (Test, `claude/etappe-93b-emoji-durchgehend` und `main` 70086a9): 93b durchgehende Emoji-Liste (ConcatAdapter, Tabs springen, Scrollen markiert; Prüfer M1/M2 behoben), dazu 94/95 aus Build 50. Für 70086a9 grün: „SecondHand Tests“ 45085506889 (vier Jobs), Gerätetests 45085506927, APK-Lauf 45088287908; Zertifikat des Owners. Das Wischen durch die Emoji-Liste hat kein Emulator-Szenario; nicht auf einem Telefon.
- Build 50 (Test, `claude/etappe-94-wort-beim-loeschen` 37deabb, nicht auf `main`): 94 aktuelles Wort beim Löschen/Wiederaufnehmen in der Mitte, getippte Form links, nie leere Leiste (Regel des Owners); 95 feste Leiste folgt der Einstellung, nicht dem Sperrzustand beim Bau der Ansicht (altes Layout kam zurück). Für 37deabb grün: agent, lint, build, Gerätetests 45080307408; upstream rot nur durch eine alte Testerwartung, in eb9296c umgestellt (Lauf 45083139341 beim Versand offen). APK-Lauf 50 grün, Zertifikat des Owners. Prüfer 94 ohne Befund ab mittel; 95 nur Codelesen. Nicht auf einem Telefon.
- Build 49 (Test, `claude/etappe-93-emoji-suche` und `main` b2292fd): 93a Emoji-Suche nach CLDR-Namen (de/en/es), scrollende Treffer ohne Grenze 16, sofortiges Einfügen (Ergebnis wartet in `LatinIME` bis zum App-Feld); dazu 91/92 aus Build 48. Kritiker vor dem Bau (3 Punkte eingearbeitet), Prüfer (M1 behoben). Für b2292fd grün: „SecondHand Tests“ 45024215409 (vier Jobs), Gerätetests 45024215454, APK-Lauf 49; Zertifikat des Owners. Nicht auf einem Telefon. Offen: 93b durchgehende Emoji-Ansicht; Zeit bis zum Einfügen nur am Telefon messbar.
- Build 48 (Test, Zweig `claude/etappe-91-korrektur-schutz` fded677, nicht auf `main`): 91 Abkürzungen 2–5 Großbuchstaben und Feststelltaste nie still ersetzt, Vorsilben-Tausch nur Vorschlag (AdaptKey D-404/D-354/G-05); 92 Ziel nur aus Tipp-Verlauf/persönlichem Wörterbuch nur Vorschlag („nichtmal → nicbmal“, Codex P1), Textprüfung vor der Rücknahme in jedem Build (Codex P0, Prüfer ohne Befund ab mittel). Für fded677 grün: agent, lint, build, Gerätetests; upstream rot nur durch zwei `SuggestTest`-Erwartungen der alten Großbuchstaben-Korrektur, in 2b93a06 umgestellt (Lauf 45015714216 beim Versand noch offen). APK-Lauf 48 grün, Zertifikat des Owners. Nicht auf einem Telefon. Offen aus der Codex-Analyse: Lernbuchung nur nach sicherem Commit (P1 Lernkonsistenz), Feldschutz zentral (P0), stabile Plätze (P2).
- Build 47 (Test, Zweig `claude/etappe-89b-leiste-wort` bba86a5, nicht auf `main`; Build 46 = 379fbf7 wurde gebaut, aber nicht verschickt, ein Testlauf war rot): Etappe 89 Stufe 1 plus 89b (Rücktaste nimmt das Wort auch bei „langsamer“ App wieder auf; nie eine leere Mitte: alte Wörter bleiben bis 800 ms nach der letzten Taste, dann Werkzeuge; Gerätetest `revert_correction_shows_word`). Grün für 15fcb10/bba86a5: agent, lint, build, Gerätetests 44979055244; upstream für 15fcb10 nur mit den drei alten Protokollen rot, Lauf 44981366592 für bba86a5 beim Versand noch nicht fertig. APK: Zertifikat des Owners. Prüfer: zwei Runden, kein Befund ab mittlerer Schwere. Nicht auf einem Telefon geprüft. Offen: Stufe 2 (Mikrofon fest), „Leiste sieht je App anders aus“ (Screenshots erbeten), Ideen aus AdaptKey (S-03/S-04 stabile Plätze).
- Build 45 (Test, Zweig `ccr-b9ebbb1a-35zoj9` 5bc0944, nicht auf `main`): Etappe 89 Stufe 1 (ruhige Leiste, Karte „Leiste“) OHNE Stufe 2, vom Owner so gewählt (2026-11-21: Mikrofon beim Schreiben vorerst zwei Tipps entfernt). „SecondHand Tests“ 44958289891: build, lint, agent grün, upstream beim Versand noch nicht abgelesen; APK-Lauf 44958399505 grün; APK: SHA-256 641def65…4f02015e, Zertifikat des Owners; Versionscode nicht nachgeprüft. Nacharbeit F1–F5 von keinem Prüfer gegengelesen, keine Gerätetests für diesen Stand. Neu gemeldet (Owner): „die angepasste Leiste sieht je App anders aus“ – ungeklärt, zwei Screenshots erbeten. Offen: Stufe 2, Prüfer für F1–F5.
- Build 44 (Test, Arbeitsbranch und `main` f898e9f): 88c Raster im Design des Owners lesbar (Kontrast gegen die tatsächlich sichtbare Fläche, Typ `Seen`; schwebende Kopie, Hinweistext, linke Taste flach, RgbStrip mitbehoben; deutsche Namen nie abgeschnitten; Knopf „Anpassen“ normal), 90a Diagnose-Karte „Korrektur & Sprache“. Owner-Palette in den Tests jetzt gemessen (Grund #090001, Symbole weiß, Akzent #DA3658, Tastenfarbe ~Weiß 50 %). 88c: drei Prüfrunden, offen nur LOW (In-Leiste-Fläche kann bei ausgefallenen Farben der normalen gleichen). Für f898e9f: „SecondHand Tests“ 44900511227 (vier Jobs), Gerätetests 44900511243, APK-Lauf 44900517123, alle im ersten Versuch grün. APK nachgeprüft (SHA-256 25fd4a29…dd15328b, Zertifikat des Owners, Versionscode 44), dem Owner geschickt. Auf keinem Telefon geprüft.
- **Pausiert am 2026-11-21 (Kontingent des Owners), fortsetzen auf sein „weiter“:** (1) Etappe 89 ruhige Leiste, Zweig `claude/etappe-89-leiste-ruhe`: Stufe 1 gebaut und einmal geprüft; Prüferbefunde F1–F5 in Arbeit (letzter Commit ist ein WIP, kompiliert nicht: fehlende Klammer in Diagnose.kt bei `Part.BAR_CALM`); danach Stufe 2 (linke Taste und Mikrofon-Kreis stehen fest, Konzept `docs/LEISTE-RUHE-KONZEPT.md` Abschnitt 9). Nicht ohne Stufe 2 ausliefern (Diktat wäre sonst einen Tipp weiter weg). (2) Etappe 90 Autokorrektur, Zweig `claude/etappe-90-autokorrektur` (Karte ist eingemischt): Behebungen 1–3 NICHT bauen, bevor die Karte des Owners seine Einrichtung zeigt und das Emulator-Szenario `reported_finding_multilingual_de_en` (Deutsch mit/ohne Englisch als zweite Sprache, BEHUTSAM) gemessen ist; Konzept `docs/AUTOKORREKTUR-KONZEPT.md` nach der Kritik überarbeiten (Punkte stehen im Auftrag des Leads: Satzbeleg für „i“, Slang-Liste als bekanntes Ziel, Kurzformen nur nach deutschem Vorwort, @ und . ausschließen). Antworten des Owners: Stufe BEHUTSAM; Englisch „glaube ich“ auf der deutschen Tastatur mit mehreren Sprachen im Layout; Kurzformen ohne Apostroph automatisch ergänzen. Schritt 0 ohne Code: Englisch als zweite Sprache des deutschen Layouts eintragen. (3) 88c-Rest: `PillColors.inBar` gegen die fertige Normalfläche rechnen; unfertiger Stand liegt als WIP auf dem entfernten Zweig `wt-leiste-88` (nicht auf `claude/etappe-88-leiste`).
- Build 43 (Test, Arbeitsbranch und `main` 42173ce): Build 42 plus die Nacharbeit an 88 (Antippen des rollenden Rasters nimmt nichts mehr auf; Wiederholen-Angebot endet bei jeder Texteingabe, Hooks in `LatinIME`; an/aus-Farbregel in drei Schritten mit harter Untergrenze und Gittertest). 88: fünf Prüfrunden, zuletzt ohne Befund; 87b und 87c ohne Befund. Für 42173ce: „SecondHand Tests“ 44856684453 (vier Jobs) und Gerätetests 44856684636 (ein Emulator) im ersten Versuch grün, APK-Lauf 44856687570. APK nachgeprüft (SHA-256 cba36ec4…5dd92b47, Zertifikat des Owners, Versionscode 43), dem Owner geschickt. Auf keinem Telefon geprüft; das Anhalten des rollenden Rasters ist nur in Robolectric belegt. Offen beim Owner: sollen die Werkzeuge nach einem Tipp auf ein Leistenwerkzeug sichtbar bleiben, bis wieder getippt wird (sonst verdecken Wörter nach Rückgängig den Wiederholen-Pfeil)?
- Build 42 (Test, Arbeitsbranch 95d7659; `main` steht auf e3d7711 mit 87c): 87c Trackpad mit jeder Cursor-Richtung (vier Prüfrunden, ohne Befund), 87b Diagnose-Karte Trackpad (drei Prüfrunden, ohne Befund), 88 Leiste v2 (sichtbare Symbole, eigenes Ziehen, Rückgängig bietet Wiederholen; erste Prüfung fand „nach Scrollen kein Ziehen“, behoben; Nachprüfung fand offen: Tipp während eines Flings nimmt ein Werkzeug scheinbar auf (MEDIUM), an/aus-Kontrast kann sich umkehren, Wiederholen-Angebot endet nicht auf jedem Weg – Behebung auf `claude/etappe-88-leiste` in Arbeit, danach Build 43). Für 95d7659: APK-Lauf 44841933168, Gerätetests 44841914113 (ein Emulator) grün, „SecondHand Tests“ 44841914149: build, lint, agent grün, upstream im ersten Versuch rot nur durch `XLinkTest.layoutsLinksInternal` und `otherLinks` (Netz), Wiederholung gestartet. APK nachgeprüft (SHA-256 60b8287e…c4ee68b8, Zertifikat des Owners, Versionscode 42), dem Owner geschickt. Nichts davon auf einem Telefon geprüft.
- Build 41 (Test, Arbeitsbranch und `main` 97daca8): Runde 3 vollständig (84, 85/86, 87, 79b; dazu 81–83 aus Build 38). Tests, fünf Emulatoren und Kontrolllauf grün; APK nachgeprüft (Zertifikat des Owners, Versionscode 41), dem Owner geschickt. Build 39 (c4c701e: 84, 85/86) ging vorher an den Owner; Nummer 40 wurde gebaut, aber nicht verschickt (eine Zeile Absturzschutz fehlte). Kein öffentliches Update, kein Test auf einem Telefon.
- Build 38 (Test, Arbeitsbranch und `main` b26826b): 79 Autofill robust, 81 Symbolseiten wie Gboard, 82 Aktionen bei markiertem Text, 83 gezeichnete Symbole logisch (dazu 77b „Ablage“ aus Build 37). Je Etappe ein Prüfer, bei 82/83 zwei; kein Befund ab mittlerer Schwere offen. GitHub „SecondHand Tests“ grün für b26826b, Gerätetests ein Emulator 23/23 (für f30d90f drei Emulatoren); 82 und 83 haben kein Emulator-Szenario. APK nachgeprüft (Zertifikat des Owners, Versionscode 38), dem Owner geschickt. Kein öffentliches Update, kein Test auf einem Telefon.
- Build 36 (Test, Arbeitsbranch 0add48d): 77 Ordner in der Prompt-Ablage mit den Prüferkorrekturen. GitHub „SecondHand Tests“ Lauf 142 grün; APK nachgeprüft (SHA-256 e458917e…00b410cb, Zertifikat des Owners, Versionscode 36), dem Owner geschickt. Danach auf a689d7f: Gerätetests Lauf 48 (23/23), Lauf 49 (dreimal grün), Kontrolllauf 50 (dreimal alle rot), Tests Lauf 145 grün; `main` auf diesen Stand vorgespult (vorher 90723e1). Kein öffentliches Update, kein Test auf einem Telefon.
- Build 35 (Arbeitsbranch und `main` edfe3d0, Release-Lauf 35 vom Arbeitsbranch): 73 Emulator-Testlabor mit 22 Szenarien inkl. Autofill, 74, 75, 76, Korrekturen an Pille (P307, P308), Update-Chip, Tastenpositionen, Sperrzustand der Befehle (P309), Logging im Screenshot-Chip (P310). GitHub „SecondHand Tests“ Lauf 140 und auf `main` Lauf 141 grün; Gerätetests Lauf 40 (dreimal 22/22), Kontrolllauf 43 (dreimal alle rot), auf `main` Lauf 44 grün. APK nachgeprüft: SHA-256 d49894d7…689dafe3, Zertifikat des Owners d56e8f00…63602a, Versionscode 35. Dem Owner geschickt. Der Release-Workflow auf `main` (öffentliches Update) wurde nicht gestartet; kein Test auf einem Telefon.
- Build 34 (Test, Arbeitsbranch c6526bf): 74 Prompt-Ablage (Symbol im Komma-Menü, Fenster, Einstellungsseite) und 73a Emulator-Testlabor
  (ändert die App nicht). GitHub-Lauf 115 grün (Agent, Upstream, Lint, Build), Gerätetests Lauf 14 grün; APK nachgeprüft (Prüfsumme,
  Zertifikat, Versionscode 34, nicht debuggable); dem Owner als Datei geschickt; kein Gerätetest. Nicht auf `main`.
- Build 33 (geprüft, von `main` d051fe8) ergänzt die satzbezogene Autokorrektur (72). GitHub-Lauf 103 grün (Agent, Upstream, Lint, Build). Release-Lauf 33 grün (Signatur, Versionscode und öffentlicher Download geprüft). Die Geräteprüfung steht aus.
- Build 32 (geprüft, von `main` 7ada405): Runde 2 teilweise (64a, 64b, 65, 69, 70) mit allen Prüferkorrekturen und Etappe 71 (Slang-Liste,
  1.695 Wörter, zwei Nachprüfungen); am Ende zwei Prüfer über den ganzen Branch (Engine-Zeilen; Zwischenablage und Sicherung), nur niedrige Befunde,
  behoben; lokal 686 Tests der berührten Klassen und der Kern-Suite grün; GitHub-Lauf 100 grün (Agent, Upstream, Lint, Build); Release-Lauf 32 auf `main` grün (Signatur und Zertifikat des Owners, Versionscode 32, Test-Nachweis, öffentliches Release, Zurücklesen); APK nachgeprüft (Prüfsumme, Zertifikat, nicht debuggable, Slang-Liste 1.695 Zeilen); kein Gerätetest.
- Build 31 (Test, Arbeitsbranch 0d5d36b): 71 mit 1.750 Wörtern (nach der ersten Nachprüfung, vor der zweiten).
- Build 30 (Test, Arbeitsbranch 575f66a): Arbeitsstand von Runde 2 und 71 mit 2.138 Wörtern (vor den Nachprüfungen der Liste).
- Build 29 (geprüft, von `main`): Runde 1 (57 bis 63) mit allen Prüferkorrekturen; lokal 630 Kern-
  und 1187 App-Tests grün (Code-Stand c6e5299; das lokale Lint lief wegen des Zeitlimits nicht mehr),
  GitHub-Lauf 90 grün (Agent, Upstream, Lint, Build); erster Lauf der `main`-Schritte des neuen Release-Workflows (Test-Nachweis,
  öffentliches Release, Zurücklesen); kein Gerätetest.
- Build 28 (Test, Arbeitsbranch c64f0d7): Runde 1 vor der zweiten Korrekturrunde (Enter in `@ki`
  konnte senden; abgelehnter Composing-Text konnte Buchstaben kosten); erster echter Lauf des neuen
  Release-Workflows.
- Build 27 (geprüft, von `main`): 56 „Neue Builds sofort melden“ mit Prüfer und Korrekturen; volle
  Agent-Suite lokal grün (1131 App auf bcc46ad, danach gezielt 591 Kern und 46 App auf 42248cd),
  GitHub-Lauf 75 grün (Agent, Upstream, Lint); kein Gerätetest.
- Build 26 (Test, Arbeitsbranch cdb676c): 56 mit allen Prüferkorrekturen.
- Build 25 (geprüft, von `main`): 55 Diagnose „Letztes Feld“ mit Prüfer und Nachprüfung; Agent-Suite
  lokal grün (586 Kern, 1123 App), GitHub-Lauf 72 grün (Agent, Upstream, Lint); kein Gerätetest.
