# Nur lesender Offline-Bestandsabgleich

[English version](RECOVERY_AUDIT.md)

ChestFlow und Vanilla/Paper speichern ihre Daten in unterschiedlichen Dateien.
Nach einem Absturz können die Bestände in diesen Dateien zu verschiedenen
Zeitpunkten gespeichert worden sein. Die Quarantäne sperrt bekannte verknüpfte
Lager, stellt aber verlorene oder doppelt vorhandene Gegenstände **nicht**
automatisch wieder her. Dieses Werkzeug dient ausschließlich der Analyse.

## Vorbereitung

1. Den betroffenen Server vollständig stoppen. Das gesamte Plugin-Datenverzeichnis
   sowie alle zugehörigen Welt- und Spielerdaten unverändert sichern.
   `state.running` und `transfer-intent.pending` keinesfalls einfach löschen und die Originaldateien nicht
   verändern.
2. Ausschließlich Kopien der zu untersuchenden Dateien verwenden. Das Werkzeug
   kann weder prüfen, ob der Server gestoppt ist, noch ob alle Dateien zum
   gleichen Zeitpunkt entstanden sind. Es prüft, ob die ausgewählten Dateien
   während der Analyse unverändert bleiben.
3. Die genau betroffenen Lagergruppen- und Spieler-UUIDs aus vorhandenen
   Aufzeichnungen oder der lokalen Serverkonsole (`chestflow recovery list`)
   ermitteln. Keine fehlenden Spielerdateien oder Lagerbestände erraten.

Unterstützt werden das getestete Paper 26.3-278 mit Spieler-NBT
(`DataVersion: 5023`) und ChestFlow-Speicherformate 1 und 2 (Format 2 verlangt eine kanonische Speicher-Transaktions-UUID) einschließlich ihrer
aktuellen Bukkit-Item-Serialisierung. Unbekannte Formate und unvollständige,
beschädigte oder mehrdeutige ausgewählte Dateien werden abgelehnt. Das
Serverplugin selbst benötigt keine zusätzliche Bibliothek.

## Optionales Werkzeug einrichten

Python 3.12 verwenden und die mit SHA-256-Prüfsummen festgelegten offiziellen
[PyYAML-6.0.5-Wheels](https://pypi.org/project/PyYAML/6.0.5/) in einer
separaten Umgebung installieren.

Windows (PowerShell):

```powershell
python -m venv .recovery-venv
.\.recovery-venv\Scripts\python.exe -m pip install --require-hashes --only-binary=:all: -r scripts/requirements-recovery-audit.txt
```

Linux/macOS:

```bash
python3 -m venv .recovery-venv
.recovery-venv/bin/python -m pip install --require-hashes --only-binary=:all: -r scripts/requirements-recovery-audit.txt
```

## Kopien mit bekanntem Ausgangsbestand vergleichen

Beispiel für einen bekannten Ausgangsbestand von 16 Diamanten in einer
bestimmten Lagergruppe und einem bestimmten Spielerhauptinventar
(PowerShell). Pfade, UUIDs und Anzahl sind Platzhalter:

```powershell
.\.recovery-venv\Scripts\python.exe scripts/recovery-audit.py --stopped-copy --state "C:\Kopien\state.yml" --group 00000000-0000-0000-0000-000000000001 --player "C:\Kopien\00000000-0000-0000-0000-000000000002.dat" --material minecraft:diamond --expected-total 16
```

Ist eine frühere bekannte Kopie vorhanden, statt `--expected-total` die
Optionen `--baseline-state` und `--baseline-player` verwenden. Beide
Dateigruppen müssen exakt dieselben Lagergruppen-UUIDs und Spieler-UUIDs
enthalten. Eine Umbenennung der Lagergruppe ist unkritisch; wechselnde
Besitzer werden abgelehnt. Bei mehreren betroffenen Teilnehmern die passenden
Optionen `--group` und `--player` (bzw. `--baseline-player`) wiederholen.
Der Dateiname der Spielerdatei muss die UUID enthalten; unter Paper
26.3 befanden sich die Dateien im Test unter `world/players/data/`.

Ohne bekannten Ausgangswert liefert das Werkzeug nur die gezählten Bestände
und keine Differenz.

Falls eine Datei `transfer-intent.pending` existiert, diese unverändert sichern.
Optional `--intent /kopien/absturz/transfer-intent.pending` hinzufügen. Alpha.31
prüft die Struktur und Prüfsumme des Journals sowie die ausgewählten
Spieler-/Gruppen-UUIDs und die Seite. Die Ausgabe enthält Transaktions-ID,
Richtung, vorherige Marker und SHA-256-Prüfsummen der eingebetteten
undekodierten Inventardaten. Sie prüft nicht die tatsächlichen Items oder
den Zustand der Teilnehmer, führt kein Replay aus und verweigert beschädigte
oder nicht zugeordnete Daten.

## Ergebnis verstehen

- `virtual_count` zählt den Materialtyp in den ausgewählten virtuellen
  Lagerseiten, `player_main_inventory_count` ausschließlich in den
  ausgewählten Spielerhauptinventaren (NBT-`Inventory`, Slots 0–35).
- `comparison.delta` ist der gezählte Bestand minus bekanntem
  Ausgangsbestand. `shortfall` bedeutet Fehlmenge, `excess` Übermenge.
  `equal_selected_total` bedeutet lediglich, dass die gezählte
  Materialstückzahl übereinstimmt.
- Eine gespeicherte Transaktionskennung belegt nur den Speicherstand, nicht den passenden Spieler-Speichervorgang. Die Dateiprüfsummen (SHA-256) und betroffenen Slots gehören zu den
  tatsächlich ausgewählten Dateien. Varianten desselben Materials werden
  zusammengezählt, auch wenn sie unterschiedliche Komponenten oder Daten
  besitzen. Es wird keine vollständige Item-Identität verglichen und keine
  Verbindung zur Live-Materialregistrierung hergestellt.
- Verschachtelte Inhalte (z. B. Shulkerkisten/Bundle), Cursor, Ausrüstung,
  Nebenhand, Endertruhen, nicht ausgewählte Spieler und Lager sowie
  Weltblöcke/Entitäten sind **nicht enthalten**. Identische Teilbestände
  beweisen keine Konsistenz der gesamten Sicherung; eine Differenz beweist
  weder den Ort noch die Ursache des Problems.
- Exitcode 0 bedeutet erfolgreiche Analyse, auch bei einer Differenz.
  Exitcode 2 bedeutet, dass die Eingaben beschädigt, nicht unterstützt oder
  während der Analyse verändert wurden. Es wird kein unvollständiges
  Ergebnis als gültiges JSON ausgegeben.

Auf Grundlage dieses Berichts niemals automatisch Gegenstände entfernen,
Bestände erhöhen, einzelne Originaldateien überschreiben oder die Quarantäne
aufheben. Nur einen nachweislich konsistenten Datenstand vollständig
wiederherstellen oder mit weiteren Belegen offline abgleichen. Wenn sich
die Daten nicht sicher abgleichen lassen, den betroffenen Server offline
belassen. Das Werkzeug startet keinen Minecraft-Server und schreibt keine
Dateien.

Die Informationen zu den gezielten, ausschließlich isolierten Crash-Tests
stehen in der [englischen Anleitung](RECOVERY_AUDIT.md#verification) und im
[Testbericht](../TEST_REPORT.md).

## Optionaler Abschlussnachweis (Alpha.32)

Die Datei `transfer-completion.last` als Nachweis unverändert sichern. Optional `--receipt /kopien/transfer-completion.last` zu den ausdrücklich ausgewählten Kopien übergeben. Das Werkzeug überprüft Struktur und Prüfsumme der begrenzten Datei sowie Übereinstimmungen der aufgezeichneten Journal-, Katalog- und Spielerdatei-Hashes. Es meldet auch, ob der Katalogmarker und ein gegebenenfalls angegebenes Journal passen. Der Abschlussnachweis beschreibt nur den Zeitpunkt des Abschlusses, nicht spätere gewöhnliche Speicherungen. Ein Vergleich ist keine automatische Wiederherstellung oder Garantie für die Konsistenz der gesamten Welt.

Alpha.33: Journalformat 2 enthält zusätzlich den tatsächlich geprüften relativen Spielerdatenpfad, die SHA-256-Prüfsummen beider bestätigten Vorher-Dateien und den vorherigen Abschlussnachweis bzw. dessen Abwesenheit. Der Offline-Abgleich zeigt diese Angaben unter `bound_before_files`. Format 1 bleibt diagnostisch lesbar, ohne Pfadbindung. Keine Wiederherstellung.

Alpha.35: Der optionale Abschlussnachweis im Format 2 wird als eigener `resolution_receipt` mit Ausrichtung before/after, Auflösungs-ID und SHA-256 des Ausführungsjournals ausgegeben. Ein solcher Nachweis ist kein gewöhnlicher Transferabschluss (Format 1). Auch passende ausgewählte Prüfsummen erlauben weder Replay noch Entsperrung.
