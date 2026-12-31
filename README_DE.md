<div align="center">
<img src="docs/brand/exadious.png" width="136" alt="Exadious">
<h1>EXA-ChestFlow</h1>
<hr>
<p>Persistente Lagerung und Automatisierung für Minecraft-Paper-Server.</p>

![Alpha 1](https://img.shields.io/badge/Release-1.0.0--alpha.1-E8212B?style=for-the-badge&labelColor=1B191A)
![Paper 26.3](https://img.shields.io/badge/Paper-26.3-1B191A?style=for-the-badge&labelColor=B81721)
![Java 25](https://img.shields.io/badge/Java-25-E8212B?style=for-the-badge&labelColor=1B191A)

[Downloads](https://github.com/Exadious/EXA-ChestFlow/releases) · [Test report](TEST_REPORT.md) · [Issue analysis](ISSUE_ANALYSIS.md)

[English](README.md) · [Deutsch](README_DE.md)
</div>

**Alpha-Testversion. Nicht auf produktiven Welten installieren.** Vollständige Funktionsgleichheit und Tests bei abrupten Serverabbrüchen sind noch offen.

## Über das Projekt

EXA-ChestFlow verbindet mehrere Truhen und Tonnen zu einem logischen Lager, etwa an verschiedenen Eingängen einer Farm. Spieler können gemeinsame Inhalte vor Ort oder aus der Ferne öffnen; nur freigegebene Hopper dürfen standardmäßig Items automatisch übertragen.

## Funktionen

<p align="left"><img src="docs/features/de/storage.svg" width="367" alt="Verknüpfte Lager: Ein Inventar über mehrere Truhen.">&nbsp;&nbsp; <img src="docs/features/de/crafting.svg" width="367" alt="Automatisches Crafting: Geisterrezepte und sichere Transfers."></p>

<p align="left"><img src="docs/features/de/filters.svg" width="367" alt="Hopper-Verteilung: Native Verteilung und freigegebene Ports.">&nbsp;&nbsp; <img src="docs/features/de/sharing.svg" width="367" alt="Rechte und Gruppen: Besitzer, Mitglieder und Einladungen."></p>

<p align="left"><img src="docs/features/de/controls.svg" width="367" alt="Flexible Bedienung: Suche, Sortierung, Limits und Anzeigen.">&nbsp;&nbsp; <img src="docs/features/de/migration.svg" width="367" alt="Datenmigration: Trockenlauf und geprüfte Datensicherung."></p>

## Voraussetzungen
Paper 26.3 (Build 278), Java 25 LTS. Keine NMS-Abhängigkeit, keine kostenpflichtigen Bibliotheken. Andere Versionen sind noch nicht verifiziert.

## Inbetriebnahme
1. Testwelt und Plugin-Daten sichern, Server stoppen.
2. Die Release-JAR (nicht die QA-JAR) in `plugins/` kopieren. Ursprüngliches ChestsPlusPlus auf derselben Welt deaktivieren.
3. Server starten und die Konsole prüfen.

## Verwendung
- Leere Einzeltruhe/Tonne ansehen: `/cl add "Eisen Lager"`, an weiterer Truhe wiederholen. Rechtsklick oder `/cl open "Eisen Lager"` öffnet 54 gemeinsame Plätze.
- `/cl menu [Suche]` zeigt zugängliche Gruppen; `/cl members add <Gruppe> <Spieler>`, `/cl public <Gruppe> true` erlauben Zugriff. `/cl unlink` entfernt nur den Knoten, `/cl remove <Gruppe>` ist nur bei leerem Inventar möglich.
- **Kupfergolems:** Leere einzelne Kupfertruhe mit `/cl add "Iron Ore"` verknüpfen (auch gewachste/oxidierte Varianten). Eine Holztruhe im selben Netzwerk dient dem Spielerzugriff. Kupfertruhe ansehen und `/cl golem "Iron Ore"` ausführen; dadurch dürfen **alle nahen Golems** dort entnehmen. Für eine andere verknüpfte Holztruhe den Befehl mit ihrem Netzwerknamen ausführen, um das Einsortieren zu erlauben. Das Ziel muss leer sein oder einen passenden Gegenstand und Platz für den gesamten Stapel enthalten. Der Golem gibt seinen entnommenen Stapel nicht in dasselbe Netzwerk zurück. Erneut ausführen widerruft die Freigabe. Die physische Truhe bleibt leer. Über `features.copper-golems: false` abschaltbar. Unverknüpfte Truhen funktionieren weiterhin nach Vanilla-Regeln.
- **Lorenstationen (Vanilla/Paper):** Lege eine flache Schiene direkt neben einen verknüpften, leeren Einzeltruhen- oder Tonnenknoten auf gleicher Höhe. Knoten ansehen und `/cl cart load "Iron Ore"` für Beladung oder `/cl cart unload "Iron Ore"` für Entladung ausführen. `/cl cart off "Iron Ore"` hebt die Freigabe auf. Die Freigabe gilt für **alle passenden stehenden Truhen- und Hopperloren** auf angrenzenden Schienen. Standardmäßig wird ein Gegenstand pro Lore alle 8 Ticks übertragen, ohne physische Zwischenlagerung. Volle Ziele, mehrdeutige Stationen, bewegte Loren, Steigungen, deaktivierte Hopperloren und ungeöffnete Loot-Loren werden abgelehnt. Andere Plugins können Transfers über das Inventartransfer-Ereignis verhindern; die Freigabe wird danach erneut geprüft. `features.minecart-stations: false` schaltet Stationen ab. Die CraftBook-Sammel-/Ausgabemechanik für ganze Loren ist nicht gleichbedeutend und noch nicht qualifiziert.
- **AutoCraft-Chargen:** `/ac batch 64 "Iron Blocks"` wartet, bis Zutaten **und** Ausgabekapazität für mindestens 64 Ergebnisgegenstände reichen. Die vollständige Charge wird auf Kopien der Inventare geplant und erst dann angewendet. Bei einem Rezept mit vier Ergebnissen und Mindestmenge fünf werden acht hergestellt. Werte 1–64, mit 1 wieder Einzelrezeptbetrieb. Bei fehlenden Zutaten, blockierter/voller Ausgabe oder nachträglich entzogenen Freigaben wird nichts verbraucht. Das globale `craft-batch-work-budget` begrenzt die reservierten Versuche pro Tick (standardmäßig 64).
- **Gruppennamen mit Leerzeichen:** `/cl open Building Mats 1`, `/cl public Building Mats 1 true`, `/cl sort Building Mats 1 name` und `/cl members add Building Mats 1 Spieler`. Umbenennen eindeutig mit `/cl rename "Building Mats 1" "New Group"` oder `/cl rename Building Mats 1 -> New Group`. Mehrdeutige unquotierte Präfixe werden abgelehnt; Löschen weiterhin nur bei leerem Inhalt und Besitzerberechtigung.
- **Benannte Trichterfilter:** `/chestflow filter create Iron Items`, anschließend `/chestflow filter add Iron Items minecraft:iron_ingot` und weitere Materialtypen hinzufügen. Mit `/chestflow filter apply allow Iron Items` (oder `deny`) einen erlaubten Hopper binnen 30 Sekunden rechtsklicken. Eine Gruppe ist an mehreren Hoppern wiederverwendbar, Änderungen gelten sofort. Je Hopper eine benannte Gruppe zusätzlich zu Geisteritem-/Rahmenregeln; Materialtyp unabhängig von Metadaten, Erlaubnisse werden kombiniert, Ablehnung hat Vorrang. `show/list/remove/delete/clear` verwalten Gruppen und Zuordnungen; bei `clear` rechtsklicken. Leere/gelöschte/ungültige Referenzen blockieren Items bis zur Entfernung oder Neuzuordnung. Nur eigene Gruppen/zulässige Ports, maximal 64 Gruppen je Besitzer und 128 Materialien je Gruppe.
- **Größere Truhennetzwerke:** `/cl resize 4 Iron Ore` erweitert ein eigenes Netzwerk auf vier echte Inventarseiten mit je 54 Slots (216). Bis acht Seiten/432 Slots möglich. Alte Inhalte bleiben erhalten, bestehende Netzwerke beginnen mit einer Seite. `/cl pages Iron Ore` öffnet die Seitenauswahl, `/cl page 3 Iron Ore` eine bestimmte Seite; an der verknüpften Truhe lokal schleichen und mit leerer Hand rechtsklicken. Hopper wählen passende Seiten, auch Loren, Golems, Öfen, Überlauf und AutoCraft greifen auf zusätzliche Seiten zu. AutoCraft verteilt vollständige Chargen über mehrere Ausgabeseiten; Sortierung umfasst alle Seiten. Verkleinern nur wenn zu entfernende Seiten leer und geschlossen sind. `chestflow.chestlink.resize`, `limits.storage-pages` (1–8); bestehende größere Netzwerke werden durch reduzierte Limits nicht zwangsweise verkleinert. Vor Update sichern; mit mehreren Seiten nicht auf alte Version zurückwechseln. Die Hopper-Geschwindigkeit lässt sich separat einstellen.
- **Hopper-Transferrate:** `/cl hopper-rate 8 Iron Ore` überträgt bis zu acht Items je ausdrücklich freigegebenem physischem Hopper pro Automatisierungsintervall. Werte 1–64; 1 stellt die normale Paper-Mechanik wieder her. Schnellere Raten werden exklusiv direkt zwischen Hopper und passenden Inventarseiten verarbeitet, ohne doppelte native Transfers. Redstone, Platz, Filter, Freigaben, Transferereignisse und nachträgliche Änderungen werden geprüft. `limits.hopper-rate` begrenzt die effektive Menge, `features.boosted-hoppers: false` stoppt beschleunigte Transfers; auf 1 setzen, um native Transfers wiederherzustellen. Berechtigung `chestflow.chestlink.hopperrate`. Kein globales Beschleunigen aller Vanilla-Hopper.
- **Filterfamilien:** `/chestflow filter families` zeigt alle tatsächlich unterstützten Paper-Tags. `/chestflow filter family logs` listet die auf dem laufenden Server enthaltenen Item-Materialien, beispielsweise Holzstämme. Benannte Filtergruppen bleiben für eigene Zusammenstellungen vorhanden.
- **Direkte Ofenverknüpfungen:** Verknüpfte Truhe/Tonne oberhalb eines Ofens, Schmelzofens oder Räucherofens für Zutaten, seitlich für Brennstoff und unterhalb für Ergebnisse platzieren. `/cl furnace input Ore Feed`, `/cl furnace fuel Fuel Feed` und `/cl furnace output Smelted Output` jeweils ausführen und binnen 30 Sekunden auf den erlaubten Ofen rechtsklicken. Alle Netzwerke müssen demselben Besitzer gehören, die Ausgabe ist separat. Pro Automatisierungsintervall wird ein passender Gegenstand direkt übertragen; Paper kocht/schmilzt mit echtem Brennstoff und Rezeptzeit. Ergebnisse und leere Brennstoffeimer werden bei freiem Platz ausgegeben; volle Ziele, abgelehnte/ungültige Gegenstände und entzogene Freigaben blockieren Transfers. Achtung: Wer den realen Ofen öffnen darf, kann dessen physische Inhalte entnehmen. Nur vertrauenswürdige/geschützte Öfen freigeben. `/cl furnace off <Name>` entfernt die zu diesem Netzwerk gehörenden Freigaben, `/cl furnace clear` alle eigenen Ofenfreigaben, jeweils per Rechtsklick. Mit `features.furnace-links: false` deaktivierbar. XP-Auszahlung und Schutzplugin-Integration sind noch nicht vollständig qualifiziert.
- **Überlauftruhen:** `/cl overflow Source Ore -> Overflow Ore` verknüpft zwei eigene Truhennetzwerke einseitig. Erst wenn jeder Platz im Quellinventar vollständig gefüllt ist, wird je Automatisierungsintervall höchstens ein Stapel (bis 64, abhängig vom Zielplatz) direkt übertragen. Beide Netzwerke benötigen geladene gültige Knoten; keine Chunk-Ladung oder physische Hopper-Zwischenlagerung. Selbstverknüpfungen, Zyklen, fremde Besitzer werden abgelehnt. `/cl overflow off Source Ore` entfernt die Verbindung. Beachte die Zugriffsrechte des Ziels, da Berechtigte dort die Gegenstände entnehmen können. Über `features.overflow: false` abschaltbar.
- **Gezielte Party-Freigaben:** Bestehende und neu erstellte Gruppen erlauben standardmäßig wie bisher alle Netzwerke des Besitzers. `/chestflow party scope Farm Workers selected` schaltet auf gezielte Freigaben um; `/chestflow party grant Farm Workers -> chest Iron Farm` erlaubt angenommenen Mitgliedern nur dieses Netzwerk. Für Werkbänke `craft`, für Entzug `revoke`. `show Farm Workers` zeigt den Umfang; `scope Farm Workers all` stellt die bisherige besitzerweite Freigabe wieder her. Umbenennen behält die Netzwerk-ID, Löschen entfernt die Freigabe. Andere unabhängig gültige Freigaben (öffentlich, Mitglied, Vertrauen oder andere Party) bleiben bestehen.
- **Befehlskonflikte:** `disabled-legacy-aliases: [ac]` in config.yml und Serverneustart gibt den Alias `/ac` frei, z. B. für Proxy-Staffchat. Auch `cl` und `cpp` sind einzeln abschaltbar. Die Hauptbefehle bleiben verfügbar; fremde Befehle werden nicht entfernt oder überschrieben.
- **Distanz und Rezepte:** `limits.chestlink-distance: -1` lässt Verknüpfungen unbegrenzt zu. Ein nichtnegativer Wert begrenzt die Distanz neuer Knoten zu jedem bestehenden Knoten in derselben Welt; bestehende Verknüpfungen bleiben erhalten. Die Liste `autocraft-result-blacklist` sperrt Ergebnis-Materialien (z. B. `minecraft:tnt`), ohne Zutaten zu verbrauchen.
- **Sicherheit:** Hopper oder benachbartes Automatisierungsinventar ansehen und `/cl port <Gruppe>` bzw. `/ac port <Gruppe>` ausführen. Erneut ausführen hebt die Freigabe auf. Nicht autorisierte Hopper dürfen private Netzwerke standardmäßig nicht leeren.
- Werkbank: `/ac add <Gruppe>`, Rezept per Geisteritems konfigurieren, speichern; freigegebene Eingänge über/neben der Werkbank, freigegebener Hopper darunter. Für andere Ausgabecontainer Redstone-Signal. Standardmäßig müssen Rezept-Items exakt passen. Mit `/ac ingredients choices <Gruppe>` kann der Besitzer nach dem Speichern eines gültigen Rezeptes registrierte Zutatenalternativen freigeben. Rezept-ID und exaktes Ergebnis (Item, Menge und Metadaten) werden fest gebunden. Geformte, auch verschobene/gespiegelte, und formlose Rezepte mit Material-/Itemtyp- oder exakten Metadatenoptionen werden unterstützt. Bei fehlendem/geändertem Rezept oder einer von Paper abgelehnten Kombination werden keine Zutaten verbraucht. Keine automatische Suche über alle Varianten und keine beliebigen dynamischen Prädikatrezepturen. `/ac ingredients exact <Gruppe>` stellt den Standard wieder her.
- Hopper: schleichen und mit leerer Hand rechtsklicken; Filter wählen. Exakte/familienbezogene Regeln annehmen/ablehnen; Ablehnung hat Vorrang. Itemframes funktionieren ebenfalls.
- `/chestflow party` für Gruppen und Einladungen, `/chestflow trust` für gemeinsame Zugriffsrechte, `/chestflow reload` für Konfiguration. Gruppennamen mit Leerzeichen in Verwaltungsbefehlen in Anführungszeichen setzen. Freigegebene fremde Netzwerke explizit mit `Besitzer:Gruppenname` (z. B. `/cl page 2 Darwin:Iron Ore`) öffnen.

Vollständige Befehle, Berechtigungen und Konfigurationshinweise in [README.md](README.md).

## WorldGuard-Kompatibilität

Wenn WorldGuard installiert ist, benötigt die Änderung physischer Verknüpfungen, Ports, Golem-/Lorenstationen, Ofenfreigaben und Hopper-Filter dort zusätzlich die WorldGuard-Bauberechtigung. Ein bloßes Truhen-Öffnungsrecht reicht nicht zur Übernahme. WorldGuards eigene Bypass-Berechtigung wird beachtet; ein ChestFlow-Adminrecht allein übergeht WorldGuard nicht. Bei fehlerhafter oder deaktivierter WorldGuard-Integration werden physische Konfigurationsänderungen vorsichtshalber blockiert. Ohne WorldGuard funktioniert ChestFlow unverändert. Freigegebener Fernzugriff richtet sich weiterhin nach ChestFlow-Rechten; spätere Regionsänderungen entziehen vorhandene Automatisierungsfreigaben nicht automatisch. Bei Besitzerwechsel bestehende Verknüpfungen prüfen. Andere Schutzplugins werden weiterhin über Ereignisabbrüche berücksichtigt und sind nicht vollständig geprüft.

## Migration
Die alte Datei `plugins/ChestsPlusPlus/data/storage.yml` bleibt unverändert. `/chestflow migrate` prüft zunächst unterstützte v2-Felder, Besitzer, Inventarinhalte, Gruppen, Rezepte und Partys. Nur bei leerem, nie importiertem Zielbestand und vollständig geladenen, leeren, nicht verschlossenen physischen Knoten ist ein Import möglich. `/chestflow migrate confirm` muss vom selben Absender innerhalb von zehn Minuten erfolgen. Quelle (SHA-256) und der aufgelöste Datenstand müssen gegenüber der Vorschau unverändert sein; sonst ist eine neue Vorschau erforderlich. Bestehende Namen, Freigaben, Sortierung und benannte Besitzer-Partys bleiben erhalten. Unbekannte oder widersprüchliche Felder, Mengen, Formate, Rezepte oder Welten führen zum sicheren Abbruch. Die unveränderte Quelle wird zusätzlich als bytegleiche Datei mit ihrer Prüfsumme gesichert. Eine synthetische Testdatei mit alten und komplexen aktuellen Item-Metadaten wurde auf tatsächlichem Paper erfolgreich importiert und nach Neustart geprüft; nicht alle historischen Formate und keine Produktionswelt sind damit qualifiziert. Alte Konfigurationswerte und Anzeigeobjekte sorgfältig prüfen; keine automatische Entfernung.

Ein vollständiges Server-Backup bleibt Pflicht. Bei unerwartetem Prozessabbruch besteht noch ein nicht vollständig getestetes Risiko zwischen der atomaren Plugin-Speicherung und Minecrafts eigener Inventar-/Chunk-Speicherung.

## Wiederanlauf nach einem unerwarteten Abbruch

ChestFlow sperrt sein Datenverzeichnis exklusiv (`state.lock`) und erstellt vor dem Aktivieren der Inventarfunktionen die Datei `state.running`. Strukturelle Änderungen (z. B. Verknüpfungen, Netzwerke und Mitgliedschaften) werden erst nach dem synchron bestätigten atomaren Schreiben des Datenstandes als erfolgreich gemeldet; periodische Item-Snapshots bleiben asynchron. Bei beobachtetem Schreibfehler werden verknüpfte Inventare, Automatisierung und Editoren gesperrt, die Markierung bleibt bestehen und unsichere Schreibvorgänge werden nicht einfach wiederholt. Erst nach erfolgreichem finalem Speichern und beendetem Schreibprozess bei regulärer Plugin-Deaktivierung wird sie entfernt. Sollte der Schreibprozess nicht beendet werden können, bleibt das Datenverzeichnis exklusiv gesperrt. Ist die Datei beim nächsten Start noch vorhanden, wird der letzte vollständige Zustand im Quarantänemodus geladen: bekannte verknüpfte Inventare und Hopper-Transfers sind gesperrt, die Automatisierung ist aus, der Datenstand und die Markierung bleiben unverändert.

**Die Datei `state.running` nicht einfach löschen.** Server stoppen, Plugin-, Welt- und Spielerdaten vollständig sichern und die Inventare offline abgleichen. Nur wenn ein konsistenter Datenstand wiederhergestellt wurde, die Markierung entfernen und neu starten. Besteht Unsicherheit, Server ausgeschaltet lassen. Die Lock-Datei niemals entfernen, solange eine andere Instanz laufen könnte.

Das ist eine konservative Schutzmaßnahme, keine gemeinsame Transaktion über Plugin-, Chunk- und Spielerdaten. Bestätigte Verknüpfungen werden nun sofort gespeichert, nicht bestätigte oder nicht im letzten Datenstand vorhandene Verknüpfungen können der Quarantäne weiterhin unbekannt sein; ein Abbruch nach regulärer Plugin-Deaktivierung, aber vor Abschluss der Vanilla-Speicherung wird nicht erkannt. Eine vollständige Garantie gegen Duplizierung oder Verlust besteht noch nicht.

## Entwicklung
`./gradlew clean build` mit JDK 25 baut und testet. `./gradlew qaJar` erstellt eine zusätzliche, nicht produktiv installierbare QA-JAR. `RUN_PAPER_QA_EULA=true scripts/migration-qa.sh` wiederholt den synthetischen Migrationstest auf einer isolierten Testwelt. `RUN_PAPER_QA_EULA=true scripts/persistence-qa.sh` prüft simulierte Schreibfehler, Quarantäne und unveränderte letzte Sicherung. Dokumentation der tatsächlich durchgeführten Tests: [TEST_REPORT.md](TEST_REPORT.md). Bekannte Lücken: [docs/PARITY.md](docs/PARITY.md).

## Mitwirkende

Exadious

<div align="center">

EXADIOUS

BUILDING TOOLS. CREATING EXPERIENCES.

Made with passion by Exadious.

</div>
