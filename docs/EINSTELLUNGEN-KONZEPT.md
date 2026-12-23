# Einstellungen neu ordnen (Etappe 134)

Stand 22.12.2026: **Gebaut**, Variante Aufklappen (Owner: „Aufklappen bauen“). Der Entwurf davor ist bedienbar im Artefakt „SecondHand: Einstellungen“
(https://claude.ai/artifact/FJVPtyxQE1Tbm7kSUqHsdU, nur für den Owner sichtbar).

## 1. Auftrag

„Später kommt dann das komplette Settings restructering bis auf die fertige Main page im block style. Settings sind mir irgendwie zu unübersichtlich
und überladen […]. Vielleicht kannst du das selbst nochmal nachvollziehen statt dort zu raten. Zudem gibt es gerade 3 unterschiedliche Designs.“

## 2. Was vorher galt (gemessen, nicht geschätzt)

Alle Seiten wurden mit Beispieldaten bei 390 dp Breite gerendert und ausgezählt (Stand Etappe 132).

- **Drei Designs:** Block auf der Startseite und auf „Tippen & Korrektur“; bunte Karten auf sechs Bereichsseiten; altes Material auf rund 30 Seiten.
- **39 erreichbare Seiten.** Die beiden Farbseiten sind seit Etappe 127 nicht mehr erreichbar.
- **101 von 187 Einstellungsschlüsseln stehen auf mehr als einer Seite.** Grund: Die Bereichsseiten zeigen eine Auswahl, der Rest liegt über „Alle …-Einstellungen“
  auf der alten Seite, und die zeigt die Auswahl noch einmal.
- **Länge:** „Tippen & Korrektur“ 3630 dp mit 28 Schaltern, also 4,6 Bildschirme zu 790 dp; „Leiste & Befehle“ 2447 dp; „Tasten & Sprachen“ 2275 dp; „Gesten & Gefühl“ 2117 dp.
- **Verstreut:** Emoji-Version und Hardware-Tastatur liegen unter System, die Rückkehr zu den Buchstaben unter „Erweitert“, Symbole malen an vier Stellen.

## 3. Aufbau

1. Die Startseite bleibt unverändert, samt ihren vier Schnellschaltern.
2. Jeder der sieben Bereiche ist eine Seite aus vier bis sechs Gruppen. Zugeklappt passt jede auf einen Bildschirm (gebaut: 483 bis 705 dp von 790).
3. **Aufklappen**, vom Owner gewählt: Die Gruppe wächst auf der Seite, die Schalter federn heraus, es ist immer nur eine offen. Nicht gewählt: jede Gruppe
   als eigene Unterseite (ruhiger, aber ein Tipp mehr).
4. In jeder Gruppe steht oben, was man oft anfasst; der Rest liegt hinter „Selten gebraucht“. Es fällt keine Einstellung weg.
5. Jede Einstellung steht an genau einer Stelle. Ausnahme sind die vier Schnellschalter der Startseite.
6. Die Suche bleibt, findet auch die alten Namen und springt an die Stelle.
7. Werkzeuge bleiben eigene Seiten mit neuem Look und gleicher Funktion: RGB, Befehle, Diagnose, Wörterbücher, Sprachen, Belegungen, Workflows, Profile und andere. Gebaut sind es 34 erreichbare Seiten: Start, sieben Bereiche, Suche und 25 Werkzeuge.
8. Speicherorte, Schlüssel und Sicherungen ändern sich nicht. Alte Seiten entfallen erst, wenn alles umgezogen ist; ihre Routen leiten um.

## 4. Fragen an den Owner und Antworten

- Aufklappen oder Unterseiten? **Aufklappen** (22.12.2026).
- „Selten gebraucht“ zuklappen? Kein Einwand, so gebaut.
- Welche Einstellungen gehören nach oben, weil er sie oft sucht? Offen; umstellen heißt eine Zeile im Plan ändern (`seldom`).
- Sind die neuen, kürzeren Namen recht, oder sollen die heutigen bleiben? Kein Einwand, so gebaut; die Suche findet auch die alten.

## 5. Zuordnung aller Einstellungen, wie gebaut

Aus dem Plan im Code gedruckt (`SettingsPlan`), nicht von Hand geschrieben. `SettingsPlanTest` vergleicht ihn mit allen registrierten Einstellungen: jede genau
einmal, keine ohne Platz. Stil, Symbolstil, Tag und Nacht, eigene Farben, Tastenränder, Tastenabstand und Hintergrundbild gibt es seit Block (Etappe 127) nicht mehr. Zeilen ohne „früher“ hießen schon so oder öffnen ein Werkzeug.

### Aussehen

Über den Gruppen: Farbe.

| Gruppe | Oben | Selten gebraucht |
|---|---|---|
| RGB-Licht | RGB-Licht (früher: RGB-Licht an oder aus) · Muster · Tempo · Farben · Beim Tippen · Bilder pro Sekunde · Muster und Farben genau einstellen (früher: RGB-Beleuchtung) | – |
| Größe und Ränder | Tastaturhöhe (früher: Tastaturgröße) · Untere Reihe (früher: Untere Zeilengröße) · Rand unten (früher: Randabstand unten) · Rand an den Seiten (früher: Seitenabstand) · Geteilte Tastatur (früher: Geteilte Tastatur aktivieren) · Navigationsleiste einfärben | Breite der Lücke (früher: Teilungsabstand) |
| Schrift und Symbole | Schriftgröße (früher: Tastatur-Schriftgrad) · Größe der Hinweise (früher: Schriftgrad der Tasten-Hinweise) · Eigene Schrift (früher: Benutzerdefinierte Schriftart aus Datei festlegen) · Text auf der Leertaste (früher: Benutzerdefinierter Text auf der Leertaste) | Symbole austauschen (früher: Symbole anpassen) |
| Emojis | Hautton (früher: Standard-Emoji-Hautton) · Größe (früher: Emoji-Ansicht-Schriftgrad) | Eigene Emoji-Schrift (früher: Benutzerdefinierte Emoji-Schriftart aus Datei festlegen) · Emoji-Taste wächst mit (früher: Skaliere den Emoji-Knopf mit der Schriftgröße) · Emoji-Version (früher: Emoji-Version überschreiben) |

### Tippen & Korrektur

Über den Gruppen: Autokorrektur.

| Gruppe | Oben | Selten gebraucht |
|---|---|---|
| Was korrigiert wird | Satz mitlesen (früher: Satzbezogene Autokorrektur) · Satzzeichen ergänzen · Vertauschte Buchstaben (früher: Buchstabendreher) · Umlaut-Wörter behalten · Abkürzungen erweitern (früher: Abkürzungen automatisch korrigieren) · Formatwächter · In Apps erzwingen (früher: Korrektur in Apps erzwingen) | Nachkorrektur im Satz · Richtige Wörter nie ändern · Vertrauen (früher: Vertrauen in die Autokorrektur) · Korrektur mit Folgewörtern (früher: Erweiterte Korrektur & Vorhersage) · Slang und Denglisch lernen (früher: Slang & Denglisch lernen) · Großgeschriebene Vorschläge einsetzen (früher: Vorgeschlagene Großschreibung automatisch korrigieren) · Auch in Feldern, die es nicht verlangen (früher: Mehr Autokorrektur) · Anstößige Wörter sperren |
| Zurücknehmen | Rücktaste nimmt zurück (früher: Rücktaste macht Autokorrektur rückgängig) · Rückgängig-Chip (früher: Rückgängig-Chip nach Korrektur) · Zurückgenommenes merken (früher: Rückgängig gemachte Korrekturen merken) · Meine Tippfehler lernen | – |
| Vorschläge | Wortvorschläge (früher: Änderungsvorschläge) · Nächstes Wort (früher: Vorschläge für nächstes Wort) · Korrektur hervorheben (früher: Aktive Korrektur hervorheben) · Emojis (früher: Emojis vorschlagen) · E-Mail-Domains (früher: E-Mail-Domains vorschlagen) · Namen (früher: Kontakte nachschlagen; App-Namen nachschlagen; Kontakte und App-Namen) · Persönliche Vorschläge (früher: Personalisierte Vorschläge) | Emoji-Suche mit „:“ (früher: Inline-Emoji-Suche) · Schlaues Emoji-Ranking · Satzzeichen vorschlagen (früher: Satzzeichen-Vorschläge) · Satzzeichen auswählen (früher: Satzzeichen-Vorschläge festlegen) · Vorschläge der Rechtschreibprüfung (früher: Vorschläge der Rechtschreibprüfung anzeigen) · Worttrennung vorhersagen (früher: Schlaue Vorhersagen & Worttrennung) · Immer anzeigen (früher: Immer Vorschläge anzeigen; Nicht immer Vorschläge für Web-Editierfelder anzeigen) · Leertaste nimmt das mittlere Wort (früher: Immer mittleren Vorschlag verwenden) · Sofort neu beim Löschen (früher: Sofort-Wortstand beim Löschen) |
| Leerzeichen und Satzanfang | Satzanfang groß (früher: Autom. Groß-/Kleinschreibung) · Doppeltipp macht einen Punkt (früher: Punkt plus Leerzeichen) · Leerzeichen nach Vorschlag (früher: Automatische Leerzeichen nach Auswählen eines Vorschlags) · Leerzeichen nach Punkt (früher: Automatisches Leerzeichen nach Punkt) | Shift verhindert das Leerzeichen (früher: Kein automatisches Leerzeichen beim Drücken von Shift) · Adressen als ein Wort (früher: URL-Erkennung) |
| Wörter und Gedächtnis | Persönliches Wörterbuch · Gelernte Wörter · Was ich mir gemerkt habe · Neue Wörter aufnehmen (früher: Wörter zum persönlichen Wörterbuch hinzufügen) · Lernen pausieren · Wörterbücher | – |

### Tasten & Sprachen

| Gruppe | Oben | Selten gebraucht |
|---|---|---|
| Sprachen | Deine Sprachen (früher: Sprachen) · Sprache hinzufügen · Sprache pro App merken · Sprachwechseltaste | Sie wechselt (früher: Verhalten der Sprachwechseltaste) |
| Reihen und Zusatztasten | Zahlenzeile · Auch bei den Symbolen (früher: Zahlenzeile in Symbol-Ansicht anzeigen) · Emoji-Taste · Steuerkreuz-Taste (früher: Steuerkreuztaste) | Hinweise auf der Zahlenzeile (früher: Hinweise auf der Zahlenzeile zeigen) · Ziffern der Sprache (früher: Zahlenzeile lokalisieren) |
| Halten und Popups | Langdruck-Dauer (früher: Dauer für langen Tastendruck) · Tasten-Hinweise (früher: Tasten-Hinweise anzeigen) · Popup beim Tippen (früher: Popup bei Tastendruck) · Reihenfolge der Popups (früher: Popup-Tastenreihenfolge wählen) · Mehr Akzente (früher: Mehr Buchstaben mit diakritischen Zeichen im Popup anzeigen) | Quelle der Hinweise (früher: Hinweis-Quelle wählen) · Hinweise auf Funktionstasten (früher: Funktionale Hinweise anzeigen) · Doppelte Popups weglassen (früher: Redundante Popups entfernen) · .de und .com am Punkt (früher: Zeige TLD-Popup-Tasten) · Emoji-Namen beim Halten (früher: Zeige Emoji-Beschreibung bei langem gedrückt halten) |
| Symbole und Ziffern | Währungen (früher: Währungen anpassen) · Leerzeichen bringt dich zurück zu den Buchstaben (früher: Zur Haupttastatur zurückkehren nach …) · ?123 halten öffnet den Ziffernblock (früher: Symbole-Taste für Ziffernblock gedrückt halten) | Belegungen ändern (früher: Symbole; Zahlen; Ziffernblock und zehn weitere Layouts) · Zurück auch im Ziffernblock (früher: ebenso) · Zurück nach einem Emoji (früher: ebenso) · Zurück nach dem Einfügen (früher: ebenso) · Zeitstempel-Format (früher: Format der Zeitstempel-Taste) |
| Externe Tastatur | Unterstützen (früher: Unterstützung für Hardware-Tastaturen; Hardware-Tastatur) · Nur die Leiste zeigen (früher: Bei physischer Tastatur nur die Leiste anzeigen) | Alt öffnet die Emojis (früher: Emoji für physische Tastatur) |

### Gesten & Gefühl

| Gruppe | Oben | Selten gebraucht |
|---|---|---|
| Leertaste und Löschtaste | Schiene beim Wischen (früher: Cursor als Trackpad) · Fächer beim Halten (früher: Nach links wischen; Nach rechts wischen; Nach oben wischen; Nach unten wischen; Halten; Leertaste) · Doppeltipp (früher: Doppeltippen) · Löschen durch Wischen · Halt an Wortgrenzen (früher: Magnetismus an Wortgrenzen) | Wörter auf der Schiene · Tempo des Touchpads (früher: Touchpad-Empfindlichkeit) · Am Rand des Touchpads weiterlaufen (früher: Scrollen am Touchpad-Rand) · Weg bis zum Sprachwechsel (früher: Wischabstand zum Wechseln der Sprache) |
| Über die Buchstaben wischen | Was Wischen tut (früher: Symbole malen (statt Gestenschreiben); Gesten-Tippen aktivieren; Über die Buchstaben wischen; Gestenschreiben) · Eigene Symbole (früher: Symbole malen) · Kalibrieren · Aus Korrekturen lernen · Spur zeigen (früher: Gestenspur anzeigen) | Wort am Finger zeigen (früher: Schwebende Vorschau) · Wort wandert mit dem Finger (früher: Schwebender Echtzeit-Vorschlag) · Leertaste trennt Wörter (früher: Phrasengeste) · Leerzeichen vor gewischten Wörtern (früher: Leerzeichen vor Wörtern bei Gesten-Tippen) · Leerzeichen nach gewischten Wörtern (früher: Leerzeichen nach Wörtern bei Gesten-Tippen) · Wie lange die Spur bleibt (früher: Anzeigedauer der Gestenspur) · Pause nach schnellem Tippen (früher: Abkühlzeit für schnelles Tippen) |
| Vibration und Ton | Vibration (früher: Vibration bei Tastendruck) · Stärke (früher: Vibrationsdauer bei Tastendruck) · Ton (früher: Ton bei Tastendruck) · Lautstärke (früher: Tonlautstärke bei Tastendruck) | Auch bei „Nicht stören“ (früher: Vibrieren im Bitte nicht stören Modus) |
| Trefferzonen | Anpassen (früher: Trefferzonen anpassen) · Kalibrieren (früher: Trefferzonen kalibrieren) | An Szenen anpassen (früher: Dynamisch anpassen (Szenen)) · Zurücksetzen (früher: Trefferzonen zurücksetzen) |

### Leiste & Befehle

| Gruppe | Oben | Selten gebraucht |
|---|---|---|
| Leiste | Zeigen (früher: Leisten-Modus; Leiste) · Werkzeuge (früher: Werkzeuge in der Leiste; Tasten der Leiste wählen; Angeheftete Tasten der Leiste auswählen; Knöpfe wählen und sortieren) · Feste Leiste (früher: Feste Leiste wie Gboard) · Werkzeuge ausklappen, wenn sie leer ist (früher: Leiste automatisch anzeigen) · Beim Tippen einklappen (früher: Leiste automatisch ausblenden) · Nach unten wischen blendet sie aus (früher: Tastatur durch Wischen ausblenden; Wischen blendet aus) | Lang drücken heftet an (früher: Leisten-Taste bei langem Drücken anheften) · Alle Leisten ausblenden (früher: Auch Zwischenablage- und Emoji-Leisten verstecken) · Richtung folgt der Sprache (früher: Variable Leisten-Richtung) · Tastencodes (früher: Keycodes der Leiste anpassen) |
| Befehle | Befehle (früher: Getippte Befehle erkennen) · Zeichen (früher: Präfix) · Welche Befehle (früher: Alle Befehls-Einstellungen) · Snippets und Orte · Kontakte | – |
| Zwischenablage | Verlauf merken (früher: Zwischenablage-Verlauf aktivieren) · Aufbewahren (früher: Speicherdauer des Zwischenablage-Verlaufs; Aufbewahrung) · Auch Bilder und Dateien (früher: Bilder und andere Dateien zum Zwischenablage-Verlauf hinzufügen) · Screenshots anbieten · Kopiertes vorschlagen (früher: Zwischenablagen-Inhalt vorschlagen) · Beim Einfügen fragen (früher: Smart Paste) · Nach dem Markieren anbieten | Höchstgröße für Dateien (früher: Größenlimit der Zwischenablage) · Angeheftete zuerst (früher: Angeheftete Elemente zuerst anzeigen) · Eigene Leiste (früher: Werkzeugzeile in der Zwischenablage) · Werkzeuge im Verlauf (früher: Tasten der Zwischenablage-Leiste auswählen) |
| Eigenes | Meine Daten (früher: Meine Daten & Vorschläge) · In passenden Feldern anbieten (früher: Feld- und Kontext-Vorschläge) · Ablage (früher: Prompts) · Emoji-Mix vorschlagen (früher: Emoji-Mix in der Leiste anbieten) | – |

### KI & Automationen

| Gruppe | Oben | Selten gebraucht |
|---|---|---|
| Anbieter und Schlüssel | Anbieter · Schlüssel (früher: API-Schlüssel) · Modell (früher: Modell-ID) | – |
| Skill-Tasten | Taste 1 · Taste 2 · Taste 3 · In der Leiste zeigen (früher: Skill-Tasten anheften) · Übersetzen nach (früher: Zielsprache für Übersetzungen) · Tonfall (früher: Tonfall beim Umformulieren) | Belegung als Datei |
| Workflows | Meine Workflows · Neuer Workflow | Import und Export (früher: Import & Export) |
| Diktat | Auf dem Gerät (früher: Diktat auf dem Gerät) · Mikrofon · Sprachpakete (seit 135, ab Android 13: eine Zeile je Sprache der Layouts) | – |
| Auftragsstatus | Letzte Läufe | – |

### System & Daten

| Gruppe | Oben | Selten gebraucht |
|---|---|---|
| Updates | Jetzt prüfen (früher: Updates) · Was ist neu | – |
| Sicherung und Profile | Sichern (früher: Sichern und Wiederherstellen) · Profile | Profil als Datei (früher: Profile exportieren) |
| Privat | Inkognito (früher: Inkognito-Modus erzwingen) | – |
| Diagnose | Diagnose · Protokoll speichern | – |
| Für Bastler | Gesten-Bibliothek laden (früher: Gesten-Tippen-Bibliothek laden) · App-Symbol anzeigen · Debug (früher: Debug settings) · Gesten-Daten sammeln | – |
| Über | SecondHand (früher: Version) · Versteckte Funktionen (früher: Beschreibung der versteckten Features) · SecondHand auf GitHub · Basiert auf HeliBoard · Open-Source-Lizenz | – |

## 6. Was beim Bauen anders wurde

- **Zwei Zeilen mehr:** „Richtige Wörter nie ändern“ und „An Szenen anpassen“ fehlten im Vorschlag; beide stehen unter „Selten gebraucht“.
- **Kürzere oder klarere Namen** als im Vorschlag, wo der Satz sonst zweimal dasselbe sagte (Bereich Leiste: „Zeigen“, „Werkzeuge“, „Eigene Leiste“ …). Wo ein Name
  allein nicht reicht, steht eine kurze Erklärung darunter.
- **Fehlende Berechtigungen** (Fotos, Kontakte, Mikrofon) stehen als eigene Zeile direkt bei der Einstellung, die sie braucht.
- **Befehle:** „Snippets und Orte“ hat eine eigene Seite, „Letzte Läufe“ auch. Profile stehen nur noch auf der Seite „Profile“; dort sagt die Karte,
  ob sie zu den aktuellen Einstellungen passt.
- **Geteilte Tastatur** hat eine vierte Wahl „Nur hochkant“, weil die alten Schalter auch das konnten.
- **Zeigen** (Leiste) hat vier Plätze, auch „Nur Werkzeuge“: HeliBoards vierter Modus war sonst nicht mehr wählbar.
- **Aufbewahren** und **Höchstgröße für Dateien** öffnen ihren Regler in einem Fenster mit „OK“, statt ihn in der Zeile zu zeigen: Ein kleinerer Wert löscht
  Einträge, das darf kein Streifen mit dem Finger auslösen.
- **Vorlage oder Profil anwenden** fragt vorher, wie es die alte Seite „System & Daten“ tat (die Profilseite fragte nicht).
- **Wiederherstellen** fragt vorher; **Sichern** öffnet gleich die Dateiauswahl.
- **Länge, an den Bildern gemessen (390 dp breit):** Die längste Seite ist „Tippen & Korrektur“ mit offener erster Gruppe samt „Selten gebraucht“: 1813 dp, 2,3
  Bildschirme (vorher 3630 dp, 4,6). Die übrigen bleiben unter 2.

## 7. Prüfung

Nachweise und Grenzen: `docs/VALIDATION.md`, Etappe 134. Aufbau im Code: `docs/ARCHITECTURE.md` → „Einstellungen (Aufbau seit 134 …)“.
