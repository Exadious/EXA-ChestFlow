<div align="center">
<img src="docs/brand/exadious.png" width="136" alt="Exadious">
<h1>EXA-ChestFlow</h1>
<hr>
<p>Persistente Lagerung und Automatisierung für Minecraft-Paper-Server.</p>

![Latest pre-release](https://img.shields.io/github/v/release/Exadious/EXA-ChestFlow?include_prereleases&style=for-the-badge&color=E8212B&labelColor=1B191A)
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

- **Rezept- und Filtereditor:** Mit normalem Links-/Rechtsklick ein echtes Beispielitem aus dem eigenen Inventar aufnehmen und per Linksklick als nicht entnehmbares Ghost-Item in die Vorlage kopieren. Das echte Item kann ins Inventar zurückgelegt werden. Shift-Transfer, Doppelklick zum Einsammeln, Hotbar-Tausch und Ziehen sind im Ghost-Editor gesperrt; im Filter löscht ein Shift-Klick ausschließlich die Vorlage. Nach zwischenzeitlichen Änderungen den Editor erneut öffnen, da veraltete Bearbeitungen keine neu gespeicherten Regeln oder Rezepte überschreiben.

- **Schilder und Namensschilder:** Wandschild mit `[ChestLink]` beziehungsweise `[AutoCraft]` in Zeile 1 und Gruppenname in Zeile 2 bearbeiten. Der tatsächliche Schildtext, die geladene Befestigung, Baurechte an beiden Blöcken und die Reichweite werden nach dem Editieren erneut geprüft. Bei abgebrochenen oder nachträglich veränderten Schildern wird nichts verknüpft. Ein benanntes Namensschild beim Schleichen verwenden; im Überlebensmodus wird bei erfolgreicher Verknüpfung genau eines verbraucht, sofern `consume-name-tags: true` gesetzt ist. Im Kreativmodus sowie bei Fehlern bleibt es erhalten.
- Leere Einzeltruhe/Tonne ansehen: `/cl add "Eisen Lager"`, an weiterer Truhe wiederholen. Rechtsklick oder `/cl open "Eisen Lager"` öffnet 54 gemeinsame Plätze.
- `/cl menu [Suche]` zeigt zugängliche Gruppen; `/cl members add <Gruppe> <Spieler>`, `/cl public <Gruppe> true` erlauben Zugriff. `/cl unlink` entfernt nur den Knoten, `/cl remove <Gruppe>` ist nur bei leerem Inventar möglich.
- **Kupfergolems:** Leere einzelne Kupfertruhe mit `/cl add "Iron Ore"` verknüpfen (auch gewachste/oxidierte Varianten). Eine Holztruhe im selben Netzwerk dient dem Spielerzugriff. Kupfertruhe ansehen und `/cl golem "Iron Ore"` ausführen; dadurch dürfen **alle nahen Golems** dort entnehmen. Für eine andere verknüpfte Holztruhe den Befehl mit ihrem Netzwerknamen ausführen, um das Einsortieren zu erlauben. Das Ziel muss leer sein oder einen passenden Gegenstand und Platz für den gesamten Stapel enthalten. Der Golem gibt seinen entnommenen Stapel nicht in dasselbe Netzwerk zurück. Erneut ausführen widerruft die Freigabe. Die physische Truhe bleibt leer. Über `features.copper-golems: false` abschaltbar. Unverknüpfte Truhen funktionieren weiterhin nach Vanilla-Regeln.
- **Experimentelle Doppeltruhen:** Mit `features.double-chests: true` und einem Reload aktivieren. Vor dem Verknüpfen eine gewöhnliche oder Redstone-Doppeltruhe bauen. Beide Hälften müssen geladen, leer, unverschlossen, ohne Beutetabelle und noch unverknüpft sein. Baurechte und Distanzlimit gelten für beide Hälften. Die Verknüpfung bindet beide an dasselbe virtuelle Lager. Beide Hälften unterstützen Spieler und explizit freigegebene Trichter. `/cl unlink` trennt beide, ohne den Gruppeninhalt zu löschen; beim berechtigten Abbau einer Hälfte bleibt die einzelne Truhe verknüpft. Das nachträgliche Zusammenführen neben einer bereits verknüpften Truhe bleibt gesperrt. Keine Golem-, Loren-, Loren-Depot- oder Ofenstationen an Doppeltruhen. Bei Deaktivierung bleibt die autorisierte Fernöffnung sowie das sichere Trennen möglich. Zustand sichern und sämtliche Doppeltruhen vor einem Downgrade trennen. Der experimentelle Altimport akzeptiert ausschließlich beide in derselben Altgruppe ausdrücklich gelisteten, tatsächlichen Gegenhälften; fehlende Hälften werden nicht ergänzt.
- **Physische Verknüpfungen und Behutsamkeit:** Nur berechtigte Eigentümer können einen mit Behutsamkeit abgebauten, markierten Lagerblock erneut an dasselbe virtuelle Netzwerk binden; Baurecht und Entfernungsgrenze werden erneut geprüft. Gewöhnliche Truhen dürfen neben verknüpften Tonnen oder Werkbänken stehen. Mögliche Doppeltruhen an verknüpften Truhen bleiben gesperrt; angrenzende verknüpfte Chunks müssen geladen sein. Native Spiel-Explosionen und Kolbenbewegungen lassen bekannte verknüpfte Knoten in den geprüften Abläufen unberührt.
- **Laufende Einstellungen und Anzeigen:** `/chestflow reload` wendet unterstützte Konfigurationsänderungen an, ohne gespeicherte Netzwerke zu ersetzen. Offene Ghost-Editoren und wartende Konfigurationsklicks werden verworfen; gesperrte virtuelle Ansichten schließen sich. Bereits wartende Automatisierung prüft Konfiguration und Quarantäne erneut. Unerwartet gefüllte oder gesperrte Rohbehälter verweigern native Trichtertransfers. Eigene Item-Anzeigen sind flüchtig und am exakten Knoten markiert; fremde Anzeigen bleiben unberührt. Ältere Alphas mit sauberem Serverneustart aktualisieren, weil alte unmarkierte Anzeigen nicht sicher von fremden unterschieden werden können.
- **Kupfergolem-Item-Erhaltung:** Bei Aufnahme aus einem virtuellen Lager wird die native Ausrüstungserhaltung beim Tod aktiviert. Ältere markierte Träger werden beim Laden repariert. Keine zusätzlichen künstlichen Todesdrops. Bei Alpha 15 und älter konnte ein Golem-Tod ohne Spielerkill getragene virtuelle Items verlieren; vor Nutzung der Golemautomatisierung aktualisieren. Gedroppte Items unterliegen weiterhin normalen Weltgefahren und Fremdplugins; keine atomare Weltspeicherungsgarantie.
- **Lorenstationen (Vanilla/Paper):** Lege eine flache Schiene direkt neben einen verknüpften, leeren Einzeltruhen- oder Tonnenknoten auf gleicher Höhe. Knoten ansehen und `/cl cart load "Iron Ore"` für Beladung oder `/cl cart unload "Iron Ore"` für Entladung ausführen. `/cl cart off "Iron Ore"` hebt die Freigabe auf. Die Freigabe gilt für **alle passenden stehenden Truhen- und Hopperloren** auf angrenzenden Schienen. Standardmäßig wird ein Gegenstand pro Lore alle 8 Ticks übertragen, ohne physische Zwischenlagerung. Volle Ziele, mehrdeutige Stationen, bewegte Loren, Steigungen, deaktivierte Hopperloren und ungeöffnete Loot-Loren werden abgelehnt. Andere Plugins können Transfers über das Inventartransfer-Ereignis verhindern; die Freigabe wird danach erneut geprüft. `features.minecart-stations: false` schaltet Stationen ab. Für ganze Loren gibt es ein separates natives Depot.
- **Rezeptreste:** Standardmäßig gelangen leere Eimer und andere Reste zunächst zurück in die Eingabe, bei Platzmangel in die erlaubte Ausgabe. Mit `/ac remainders output <Name>` alle Rezeptreste gezielt ausgeben (z. B. ein Kuchen und drei leere Eimer); `/ac remainders input <Name>` stellt den Standard wieder her. Nur wenn das gesamte Ergebnis einschließlich aller Ausgabereste in den Platz und durch den Filter passt, werden Zutaten verbraucht. Die Wahl wird pro Werkbanknetzwerk gespeichert. Alte Versionen ignorieren die neue Einstellung; vor einem Downgrade sichern. Komplett volle Ausgabeseiten überspringen unnötige Rezeptplanung bis wieder Platz frei ist.
- **AutoCraft-Chargen:** `/ac batch 64 "Iron Blocks"` wartet, bis Zutaten **und** Ausgabekapazität für mindestens 64 Ergebnisgegenstände reichen. Die vollständige Charge wird auf Kopien der Inventare geplant und erst dann angewendet. Bei einem Rezept mit vier Ergebnissen und Mindestmenge fünf werden acht hergestellt. Werte 1–64, mit 1 wieder Einzelrezeptbetrieb. Bei fehlenden Zutaten, blockierter/voller Ausgabe oder nachträglich entzogenen Freigaben wird nichts verbraucht. Das globale `craft-batch-work-budget` begrenzt die reservierten Versuche pro Tick (standardmäßig 64).
- **Gruppennamen mit Leerzeichen:** `/cl open Building Mats 1`, `/cl public Building Mats 1 true`, `/cl sort Building Mats 1 name` und `/cl members add Building Mats 1 Spieler`. Umbenennen eindeutig mit `/cl rename "Building Mats 1" "New Group"` oder `/cl rename Building Mats 1 -> New Group`. Mehrdeutige unquotierte Präfixe werden abgelehnt; Löschen weiterhin nur bei leerem Inhalt und Besitzerberechtigung.
- **Benannte Trichterfilter:** `/chestflow filter create Iron Items`, anschließend `/chestflow filter add Iron Items minecraft:iron_ingot` und weitere Materialtypen hinzufügen. Mit `/chestflow filter apply allow Iron Items` (oder `deny`) einen erlaubten Hopper binnen 30 Sekunden rechtsklicken. Eine Gruppe ist an mehreren Hoppern wiederverwendbar, Änderungen gelten sofort. Je Hopper eine benannte Gruppe zusätzlich zu Geisteritem-/Rahmenregeln; Materialtyp unabhängig von Metadaten, Erlaubnisse werden kombiniert, Ablehnung hat Vorrang. `show/list/remove/delete/clear` verwalten Gruppen und Zuordnungen; bei `clear` rechtsklicken. Leere/gelöschte/ungültige Referenzen blockieren Items bis zur Entfernung oder Neuzuordnung. Nur eigene Gruppen/zulässige Ports, maximal 64 Gruppen je Besitzer und 128 Materialien je Gruppe.
- **Loren-Depot (natives Paper):** Eine gerade, ebene Schiene auf gleicher Höhe direkt neben einer leeren verknüpften Einzeltruhe/Tonne platzieren. Als Eigentümer `/cl depot collect "Iron Ore"` ausführen und innerhalb von 30 Sekunden den Knoten rechtsklicken; Baurecht an Knoten und Schiene erforderlich. Vorbeifahrende gewöhnliche leere Personenloren werden als Loren-Item eingelagert. Ein weiteres Depot mit `/cl depot dispense "Iron Ore"` gibt je erkannter steigender Redstone-Flanke eine gewöhnliche Lore auf freier Schiene aus. High und Low jeweils mindestens eine vollständige Automatisierungsrunde halten (standardmäßig 8 Ticks, bei hoher Last länger). Dauersignal oder bereits beim Start anliegender Strom erzeugt keine zusätzliche Lore. Belegte, benannte, markierte oder mit Anzeigeblock versehene Loren, blockierte bzw. mehrdeutige Schienen, volles Lager und abgebrochene Ereignisse werden abgelehnt; benannte oder sonstige individuelle Items werden nicht ausgegeben. `/cl depot off "Iron Ore"` hebt die Freigabe auf, `features.minecart-depots: false` schaltet Depots ab. Die Freigabe bleibt als Blockdaten erhalten, es wird nichts physisch zwischengelagert. Keine gemeinsame Schiene mit Inhaltsstation oder CraftBook-Dispenser-Schild. Native Alternative, keine direkte CraftBook-Kompatibilität. Welt- und Pluginspeicherung sind nicht atomar miteinander gekoppelt.
- **Getrennter Menü- und Fernzugriff:** `chestflow.chestlink.menu` bzw. `chestflow.autocraft.menu` erlauben die Übersicht. Das jeweilige Recht `remote` erlaubt das tatsächliche Öffnen per Befehl oder Menüklick. Ohne Fernrecht bleiben autorisierte physische Zugriffe möglich, die Übersicht kennzeichnet lokale Einträge entsprechend. Bereits aus der Ferne geöffnete Lager, Verwaltungs-, Seiten- und Rezeptansichten schließen sich bei Entzug des Fernrechts; Item-Bewegungen werden sofort blockiert. Die Liste sortiert Namen stabil alphabetisch und zeigt fremde Eigentümer an. Individuelle Netzwerkgrenzen z. B. über `chestflow.limit.chestlink.3` bzw. `chestflow.limit.autocraft.2`; die höchste ausdrücklich gewährte nichtnegative Zahl überschreibt das konfigurierte Limit, verweigerte Rechte zählen nicht. Weitere Knoten in einem bestehenden Netzwerk zählen nicht als neue Gruppe.
- **Eigentümerverwaltung:** An einem eigenen verknüpften Knoten mit leerer Hand schleichen und rechtsklicken oder `/cl manage <Name>` bzw. `/ac manage <Name>` nutzen (Fernzugriff, Öffnen und Mitgliederberechtigung erforderlich). Direkte Mitglieder, öffentlicher/privater Zugriff und Speicherseiten bzw. Rezept sind direkt auswählbar. Die Mitgliederliste zeigt anwesende Spieler und bestehende Offline-Freigaben, jeweils 45 pro Seite. Ein normaler Linksklick gewährt oder entzieht die angezeigte direkte Mitgliedschaft. Unbekannte Offline-Spieler lassen sich über die GUI nicht neu hinzufügen. Veraltete Auswahl wird aktualisiert statt eine neuere Änderung umzukehren. Unabhängige Freigaben (öffentlich, Vertrauen, Party) bleiben erhalten. Berechtigte Nicht-Eigentümer erreichen weiterhin direkt die bisherige Seitenauswahl.
- **Größere Truhennetzwerke:** `/cl resize 4 Iron Ore` erweitert ein eigenes Netzwerk auf vier echte Inventarseiten mit je 54 Slots (216). Bis acht Seiten/432 Slots möglich. Alte Inhalte bleiben erhalten, bestehende Netzwerke beginnen mit einer Seite. `/cl pages Iron Ore` öffnet die Seitenauswahl, `/cl page 3 Iron Ore` eine bestimmte Seite; an der verknüpften Truhe lokal schleichen, mit leerer Hand rechtsklicken und als Eigentümer Speicherseiten auswählen; berechtigte Nicht-Eigentümer gelangen direkt zur Seitenauswahl. Hopper wählen passende Seiten, auch Loren, Golems, Öfen, Überlauf und AutoCraft greifen auf zusätzliche Seiten zu. AutoCraft verteilt vollständige Chargen über mehrere Ausgabeseiten; Sortierung umfasst alle Seiten. Verkleinern nur wenn zu entfernende Seiten leer und geschlossen sind. `chestflow.chestlink.resize`, `limits.storage-pages` (1–8); bestehende größere Netzwerke werden durch reduzierte Limits nicht zwangsweise verkleinert. Vor Update sichern; mit mehreren Seiten nicht auf alte Version zurückwechseln. Die Hopper-Geschwindigkeit lässt sich separat einstellen.
- **Hopper-Transferrate:** `/cl hopper-rate 8 Iron Ore` überträgt bis zu acht Items je ausdrücklich freigegebenem physischem Hopper pro Automatisierungsintervall. Werte 1–64; 1 stellt die normale Paper-Mechanik wieder her. Schnellere Raten werden exklusiv direkt zwischen Hopper und passenden Inventarseiten verarbeitet, ohne doppelte native Transfers. Redstone, Platz, Filter, Freigaben, Transferereignisse und nachträgliche Änderungen werden geprüft. `limits.hopper-rate` begrenzt die effektive Menge, `features.boosted-hoppers: false` stoppt beschleunigte Transfers; auf 1 setzen, um native Transfers wiederherzustellen. Berechtigung `chestflow.chestlink.hopperrate`. Kein globales Beschleunigen aller Vanilla-Hopper.
- **Filterfamilien:** `/chestflow filter families` zeigt alle tatsächlich unterstützten Paper-Tags. `/chestflow filter family logs` listet die auf dem laufenden Server enthaltenen Item-Materialien, beispielsweise Holzstämme. Benannte Filtergruppen bleiben für eigene Zusammenstellungen vorhanden.
- **Direkte Ofenverknüpfungen:** Verknüpfte Truhe/Tonne oberhalb eines Ofens, Schmelzofens oder Räucherofens für Zutaten, seitlich für Brennstoff und unterhalb für Ergebnisse platzieren. `/cl furnace input Ore Feed`, `/cl furnace fuel Fuel Feed` und `/cl furnace output Smelted Output` jeweils ausführen und binnen 30 Sekunden auf den erlaubten Ofen rechtsklicken. Alle Netzwerke müssen demselben Besitzer gehören, die Ausgabe ist separat. Pro Automatisierungsintervall wird ein passender Gegenstand direkt übertragen; Paper kocht/schmilzt mit echtem Brennstoff und Rezeptzeit. Ergebnisse und leere Brennstoffeimer werden bei freiem Platz ausgegeben; volle Ziele, abgelehnte/ungültige Gegenstände und entzogene Freigaben blockieren Transfers. Achtung: Wer den realen Ofen öffnen darf, kann dessen physische Inhalte entnehmen. Nur vertrauenswürdige/geschützte Öfen freigeben. `/cl furnace off <Name>` entfernt die zu diesem Netzwerk gehörenden Freigaben, `/cl furnace clear` alle eigenen Ofenfreigaben, jeweils per Rechtsklick. Alternativ nach Erstellung des passenden benachbarten eigenen Netzwerks ein direkt am Ofen angebrachtes Wandschild bearbeiten: Zeile 1 `[FurnaceLink]`, Zeile 2 `INPUT`, `FUEL` oder `OUTPUT`, Zeile 3 der exakte eigene Gruppenname, Zeile 4 leer. Endgültigen Schildtext, Befestigung, Spielerentfernung, Gruppenidentität sowie Baurecht an Schild und Ofen prüft ChestFlow erneut vor der persistenten Freigabe. Ein abgebrochenes, umgeschriebenes, entferntes oder zu weit entferntes Schild erzeugt keine Freigabe. Das Entfernen des Konfigurationsschilds widerruft keine bereits gespeicherte Freigabe; dafür die oben genannten Befehle nutzen. Mit `features.furnace-links: false` deaktivierbar. ChestFlow zahlt bei automatischer Ausgabe keine XP aus. Im nativen Paper-26.3-Test blieben die Rezeptzähler für drei automatisch ausgegebene Goldbarren erhalten. Nach Entzug der Ausgabefreigabe wurden beim manuellen Entnehmen des vierten Barrens genau vier angesammelte XP ausgezahlt, einmalig. WorldGuard erlaubte beim Nur-Nutzungsrecht das normale Öffnen, verweigerte aber die Ofenkonfiguration; ein fremder Spieler konnte die Besitzerfreigaben nicht löschen. Ein weiterer nativer Test konfigurierte alle drei Rollen per Schild, schmolz zwei Goldbarren automatisch und entzog die Ausgabefreigabe. Nach einem sauberen Neustart wurden beim dritten Barren alle drei angesammelten XP genau einmal ausgezahlt. Andere XP-Rezepte, die Wiederherstellung nach Absturz und weitere Schutzplugins sind noch nicht qualifiziert.
- **Überlauftruhen:** `/cl overflow Source Ore -> Overflow Ore` verknüpft zwei eigene Truhennetzwerke einseitig. Erst wenn jeder Platz im Quellinventar vollständig gefüllt ist, wird je Automatisierungsintervall höchstens ein Stapel (bis 64, abhängig vom Zielplatz) direkt übertragen. Beide Netzwerke benötigen geladene gültige Knoten; keine Chunk-Ladung oder physische Hopper-Zwischenlagerung. Selbstverknüpfungen, Zyklen, fremde Besitzer werden abgelehnt. `/cl overflow off Source Ore` entfernt die Verbindung. Beachte die Zugriffsrechte des Ziels, da Berechtigte dort die Gegenstände entnehmen können. Ein reguläres abbrechbares `InventoryMoveItemEvent` zwischen den ausgewählten virtuellen Seiten kündigt den geplanten Stapel an. Ein Veto, veränderter Gegenstand, geänderte Route/Einstellungen, ungültiger geladener Knoten oder eine veränderte Bestandsplanung verhindert den veralteten Transfer; keine physische Zwischenlagerung. Einzelne Schutzplugins und nachträgliche Regionsänderungen sind nicht vollständig qualifiziert. Über `features.overflow: false` abschaltbar.
- **Grafische Party-Verwaltung:** Eine Gruppe mit `/chestflow party create Farm Workers` erstellen. Mit `/chestflow party menu`, `/cl party` oder `/ac party` die Liste öffnen (45 Einträge pro Seite). Ein normaler Linksklick nimmt eine Einladung an oder öffnet die Gruppenansicht. Eigentümer können anwesende Spieler einladen, Einladungen zurückziehen, auch bestehende Offline-Mitglieder entfernen und zwischen allen bzw. ausgewählten Netzwerken wechseln. In der Auswahl lassen sich eigene Truhen- und Werkbanknetzwerke gezielt freigeben oder entziehen. Mitglieder können die Gruppe verlassen, aber nicht verwalten. Veraltete Symbole werden aktualisiert, aktuelle Rechte und offene Ansicht vor Änderungen erneut geprüft. Andere unabhängig gültige Freigaben bleiben erhalten. Benannte Gruppen werden weiterhin per Befehl erstellt bzw. gelöscht.
- **Gezielte Party-Freigaben:** Bestehende und neu erstellte Gruppen erlauben standardmäßig wie bisher alle Netzwerke des Besitzers. `/chestflow party scope Farm Workers selected` schaltet auf gezielte Freigaben um; `/chestflow party grant Farm Workers -> chest Iron Farm` erlaubt angenommenen Mitgliedern nur dieses Netzwerk. Für Werkbänke `craft`, für Entzug `revoke`. `show Farm Workers` zeigt den Umfang; `scope Farm Workers all` stellt die bisherige besitzerweite Freigabe wieder her. Umbenennen behält die Netzwerk-ID, Löschen entfernt die Freigabe. Andere unabhängig gültige Freigaben (öffentlich, Mitglied, Vertrauen oder andere Party) bleiben bestehen.
- **Befehlskonflikte:** `disabled-legacy-aliases: [ac]` in config.yml und Serverneustart gibt den Alias `/ac` frei, z. B. für Proxy-Staffchat. Auch `cl` und `cpp` sind einzeln abschaltbar. Die Hauptbefehle bleiben verfügbar; fremde Befehle werden nicht entfernt oder überschrieben.
- **Distanz und Rezepte:** `limits.chestlink-distance: -1` lässt Verknüpfungen unbegrenzt zu. Ein nichtnegativer Wert begrenzt die Distanz neuer Knoten zu jedem bestehenden Knoten in derselben Welt; bestehende Verknüpfungen bleiben erhalten. Die Liste `autocraft-result-blacklist` sperrt Ergebnis-Materialien (z. B. `minecraft:tnt`), ohne Zutaten zu verbrauchen.
- **Sicherheit:** Hopper oder benachbartes Automatisierungsinventar ansehen und `/cl port <Gruppe>` bzw. `/ac port <Gruppe>` ausführen. Erneut ausführen hebt die Freigabe auf. Nicht autorisierte Hopper dürfen private Netzwerke standardmäßig nicht leeren.
- Werkbank: `/ac add <Gruppe>`, Rezept per Geisteritems konfigurieren, speichern; freigegebene Eingänge über/neben der Werkbank, freigegebener Hopper darunter. Für andere Ausgabecontainer Redstone-Signal. Standardmäßig müssen Rezept-Items exakt passen. Mit `/ac ingredients choices <Gruppe>` kann der Besitzer nach dem Speichern eines gültigen Rezeptes registrierte Zutatenalternativen freigeben. Rezept-ID und exaktes Ergebnis (Item, Menge und Metadaten) werden fest gebunden. Geformte, auch verschobene/gespiegelte, und formlose Rezepte mit Material-/Itemtyp- oder exakten Metadatenoptionen werden unterstützt. Bei fehlendem/geändertem Rezept oder einer von Paper abgelehnten Kombination werden keine Zutaten verbraucht. Keine automatische Suche über alle Varianten und keine beliebigen dynamischen Prädikatrezepturen. `/ac ingredients exact <Gruppe>` stellt den Standard wieder her.
- Hopper: schleichen und mit leerer Hand rechtsklicken; Filter wählen. Exakte/familienbezogene Regeln annehmen/ablehnen; Ablehnung hat Vorrang. Itemframes funktionieren ebenfalls.
- `/chestflow party` für Gruppen und Einladungen, `/chestflow trust` für gemeinsame Zugriffsrechte, `/chestflow reload` für Konfiguration. Gruppennamen mit Leerzeichen in Verwaltungsbefehlen in Anführungszeichen setzen. Freigegebene fremde Netzwerke explizit mit `Besitzer:Gruppenname` (z. B. `/cl page 2 Darwin:Iron Ore`) öffnen.

**Mehrere Mitglieder gleichzeitig:** `/cl members add-many Building Materials -> Alice Bob` sowie `remove-many` verwalten 1–32 direkte Mitgliedschaften nach vollständiger gemeinsamer Prüfung. Auch für `/ac` und für besitzerweites Vertrauen mit `/chestflow trust add-many|remove-many Alice Bob`. Unbekannte, doppelte, eigene, bereits enthaltene oder bei Entzug fehlende Spieler lehnen den gesamten Vorgang ab. `/cl members add-to-all Alice` bzw. `remove-from-all` betrifft ausschließlich bestehende eigene Truhengruppen; `/ac` nur eigene Werkbankgruppen. Später erstellte Gruppen, fremde Gruppen, unabhängige öffentliche, Party- oder Vertrauensfreigaben bleiben unverändert. Kein dateiübergreifender Absturzschutz.

`compatibility.legacy-permission-denials: true` berücksichtigt optional explizit verweigerte alte Berechtigungen für dokumentierte Truhen-, Werkbank- und Party-Aktionen einschließlich Menüeinladung und Annahme. Alte Erlaubnisse überschreiben keine neuen Verweigerungen; `chestlink.openall` gewährt keinen neuen Admin-Bypass. Standardmäßig aus; alte Berechtigungen vor Migration einzeln prüfen.

Vollständige Befehle, Berechtigungen und Konfigurationshinweise in [README.md](README.md).

## WorldGuard-Kompatibilität

Wenn WorldGuard installiert ist, benötigt die Änderung physischer Verknüpfungen, Ports, Golem-/Lorenstationen, Depots einschließlich Schienen, Ofenfreigaben und Hopper-Filter dort zusätzlich die WorldGuard-Bauberechtigung. Ein bloßes Truhen-Öffnungsrecht reicht nicht zur Übernahme. WorldGuards eigene Bypass-Berechtigung wird beachtet; ein ChestFlow-Adminrecht allein übergeht WorldGuard nicht. Bei fehlerhafter oder deaktivierter WorldGuard-Integration werden physische Konfigurationsänderungen vorsichtshalber blockiert. Ohne WorldGuard funktioniert ChestFlow unverändert. Freigegebener Fernzugriff richtet sich weiterhin nach ChestFlow-Rechten; spätere Regionsänderungen entziehen vorhandene Automatisierungsfreigaben nicht automatisch. Bei Besitzerwechsel bestehende Verknüpfungen prüfen. Andere Schutzplugins werden weiterhin über Ereignisabbrüche berücksichtigt und sind nicht vollständig geprüft.

## Migration
Die alte Datei `plugins/ChestsPlusPlus/data/storage.yml` bleibt unverändert. `/chestflow migrate` prüft zunächst unterstützte v2-Felder, Besitzer, Inventarinhalte, Gruppen, Rezepte und Partys. Nur bei leerem, nie importiertem Zielbestand und vollständig geladenen, leeren, nicht verschlossenen physischen Knoten ist ein Import möglich. `/chestflow migrate confirm` muss vom selben Absender innerhalb von zehn Minuten erfolgen. Quelle (SHA-256), aufgelöster Datenstand und exakte physische Blockdaten sämtlicher gelisteter Knoten müssen gegenüber der Vorschau unverändert sein; sonst ist eine neue Vorschau erforderlich. Gesperrte Welten, ungeladene Chunks, Rohinhalte, Schlösser und Beutetabellen verhindern einen Import, ohne Chunks zu laden oder Beute zu erzeugen. Bei aktiviertem experimentellen Doppeltruhen-Feature sind gewöhnliche und Redstone-Doppeltruhen importierbar, wenn beide tatsächlichen Gegenhälften ausdrücklich derselben Altgruppe zugeordnet sind. Von Spielern gestartete Importe prüfen bei installiertem WorldGuard zusätzlich die Baurechte an sämtlichen Knoten; der bewusste Import von der Serverkonsole bleibt eine administrative Aktion. Bestehende Namen, Freigaben, Sortierung und benannte Besitzer-Partys bleiben erhalten. Unbekannte oder widersprüchliche Felder, Mengen, Formate, Rezepte oder Welten führen zum sicheren Abbruch. Die unveränderte Quelle wird zusätzlich als bytegleiche Datei mit ihrer Prüfsumme gesichert. Eine synthetische Testdatei mit alten und komplexen aktuellen Item-Metadaten wurde auf tatsächlichem Paper erfolgreich importiert und nach Neustart geprüft; nicht alle historischen Formate und keine Produktionswelt sind damit qualifiziert. Alte Konfigurationswerte und Anzeigeobjekte sorgfältig prüfen; keine automatische Entfernung.

Ein vollständiges Server-Backup bleibt Pflicht. Bei unerwartetem Prozessabbruch besteht noch ein nicht vollständig getestetes Risiko zwischen der atomaren Plugin-Speicherung und Minecrafts eigener Inventar-/Chunk-Speicherung.

## Wiederanlauf nach einem unerwarteten Abbruch

**Optionale serverweite Wiederherstellungs-Wartung:** `recovery.lockdown-player-logins: true` in der config.yml setzen und auf dem gesunden Server neu laden (standardmäßig false). Gerät ein lesbarer Katalog in Quarantäne, werden verbundene Spieler über den normalen Servermechanismus getrennt. Neue Anmeldungen einschließlich OP werden abgewiesen; die lokale Konsolendiagnose bleibt verfügbar. Das begrenzt weitere Spielerbewegungen, **repariert aber keine inkonsistenten Sicherungen**. Verbindungsabbrüche können Spielerdaten speichern, andere Plugins können Login-/Kick-Ereignisse beeinflussen, und die Welt-Simulation wird nicht angehalten. Bei nicht lesbarem Katalog greift diese Option nicht. Für die Offline-Abstimmung den Server stoppen.

In Quarantäne: ausschließlich an der **lokalen Serverkonsole** `chestflow recovery list [Seite]` und `chestflow recovery inspect <Netzwerk-UUID> [Seite]`. Je Seite maximal 20 bekannte Gruppen oder Knoten, stabile IDs, belegte virtuelle Slots und Itemanzahl; bei geladenen physischen Knoten erkennt die Diagnose Rohinhalte, Sperren, geänderte Blöcke, Loot-Tabellen, unauflösbare Doppeltruhen sowie fehlende Welten oder ungeladene Chunks. Sie lädt keine Chunks, öffnet keine Live-Inventare, löst keine Loot-Tabellen aus und ändert weder Daten noch Quarantäne. Spieler einschließlich OP und RCON erhalten keinen Zugriff. Bei einem Schreibfehler kann der eingefrorene Speicherstand vom letzten dauerhaft gespeicherten Zustand abweichen; die Quelle wird ausdrücklich angezeigt. Ist die Katalogdatei nicht lesbar, bleibt die Offline-Prüfung einer Sicherung erforderlich. Keine automatische Wiederherstellung oder Garantie für die Item-Erhaltung.

ChestFlow sperrt sein Datenverzeichnis exklusiv (`state.lock`) und erstellt vor dem Aktivieren der Inventarfunktionen die Datei `state.running`. Strukturelle Änderungen (z. B. Verknüpfungen, Netzwerke und Mitgliedschaften) werden erst nach dem synchron bestätigten atomaren Schreiben des Datenstandes als erfolgreich gemeldet; periodische Item-Snapshots bleiben asynchron. Bei beobachtetem Schreibfehler werden verknüpfte Inventare, Automatisierung und Editoren gesperrt, die Markierung bleibt bestehen und unsichere Schreibvorgänge werden nicht einfach wiederholt. Erst nach erfolgreichem finalem Speichern und beendetem Schreibprozess bei regulärer Plugin-Deaktivierung wird sie entfernt. Sollte der Schreibprozess nicht beendet werden können, bleibt das Datenverzeichnis exklusiv gesperrt. Ist die Datei beim nächsten Start noch vorhanden, wird der letzte vollständige Zustand im Quarantänemodus geladen: bekannte verknüpfte Inventare und Hopper-Transfers sind gesperrt, die Automatisierung ist aus, der Datenstand und die Markierung bleiben unverändert.

**Optionaler Offline-Bestandsabgleich (nur lesend):** [Anleitung](docs/RECOVERY_AUDIT_DE.md). Vergleicht auf ausdrücklich ausgewählten Kopien eines gestoppten Servers die Stückzahl eines Materials in exakt bezeichneten Lagergruppen und den Hauptinventaren konkreter Spieler mit einem bekannten Vergleichsstand. Prüfsummen und Slot-Zahlen werden ausgegeben, keine Dateien verändert. Verschachtelte Inhalte, Ausrüstung, andere Gruppen/Spieler und Weltdaten sind nicht enthalten; übereinstimmende Teilbestände beweisen keine Konsistenz. Keine automatische Wiederherstellung.

**Experimentelle kontrollierte Transfers (Alpha.32; standardmäßig aus):**
Ein ausdrücklicher Befehl verschiebt **einen vollständigen Item-Stack**
zwischen dem Hauptinventar eines einzelnen Survival-Spielers und einer
eigenen, unsortierten virtuellen Lagergruppe mit genau einer Seite. Keine
Zusammenführung, keine belegten Zielslots, keine Ausrüstung, offenen
Inventare, Cursor-Items, weiteren Spieler, Überlaufpfade oder wartenden
Arbeiten. Erfordert den Besitzer, dessen gewöhnliche Öffnungs- und
Fernzugriffsrechte sowie `chestflow.experimental.transfer` (standardmäßig OP).
Nur die festgelegte Paper-Version **26.3-278**, lokales Linux ext4/POSIX
und ein ausdrücklich eingetragenes Spielerdatenverzeichnis relativ zum
Serververzeichnis sind zugelassen. Ausschließlich auf einer isolierten
Testkopie aktivieren:

```yaml
recovery:
  experimental-controlled-transfer: true
  experimental-player-data-directory: "world/players/data"
```

Der Beispielpfad gilt für das getestete Paper-Layout. Eine eindeutige
Speicherkennung prüft, ob die konfigurierte Datei tatsächlich die
Spielerspeicherung empfängt. Befehl:
`/chestflow transfer <deposit|withdraw> <eigene Netzwerk-UUID> 1 <Spielerslot 0–35> <Lagerslot 0–53>`.
Die Slotnummern beginnen bei 0, die Seite muss 1 sein; UUIDs stehen in
der Tab-Vervollständigung zur Verfügung. Erst nach exakter Prüfung von
Inventaren, Item-Daten, Markern, beiden Speicherdateien und dem begrenzten
Abschlussnachweis wird Erfolg gemeldet. Während der synchronen Speicherung
ist ChestFlow vorübergehend gesperrt; Fehler führen in die Quarantäne.
**Nicht für den Produktiveinsatz empfohlen.**

Eine vorhandene oder nicht lesbare Datei `transfer-intent.pending` sowie
ein fehlender, beschädigter oder nicht zum Speichermarker passender
Abschlussnachweis `transfer-completion.last` erzwingen die Quarantäne auch
nach einem scheinbar regulären Stopp. Der Abschlussnachweis dokumentiert
Prüfsummen zum Abschlusszeitpunkt, nicht die Konsistenz späterer
gewöhnlicher Speicherungen. Speicherformat 2 bindet die Transaktions-UUID
an die virtuellen Bestände. Nach Nutzung des experimentellen Protokolls
kein Downgrade durchführen. Normale GUI-, Hopper- und Welt-Transfers
werden nicht damit abgesichert. **Alpha.33, exakte Nur-Lese-Diagnose:** Neue Journale (Format 2) enthalten
zusätzlich den tatsächlich geprüften relativen Spielerdatenpfad, die
SHA-256-Werte beider bestätigten Vorher-Dateien sowie den vorherigen
Abschlussnachweis bzw. dessen nachgewiesene Abwesenheit. In einem
quarantänebedingt gestarteten Server ohne Spieler kann die **lokale
Konsole** `chestflow recovery classify` ausführen. Für ältere Journale
(Format 1) muss mit `chestflow recovery classify <relative Spieler-UUID.dat>`
ausdrücklich eine Datei ausgewählt werden; sie sind nicht pfadgebunden
und nur diagnostisch nutzbar. Die vollständigen typisierten Item-Slots,
Marker und gebundenen Dateiprüfsummen werden ausgewertet und die Dateien
erneut gelesen. Ergebnis BEFORE, AFTER oder UNKNOWN. Keine Änderungen,
keine Freigabe und keine automatische Wiederherstellung. [Protokoll und Grenzen](docs/RECOVERY_PROTOCOL.md).

**Alpha.34, Nur-Lese-Wiederherstellungsvorschau:** Bei einem echten Neustart
in Quarantäne mit `recovery.lockdown-player-logins: true`, ohne erfolgreichen
Spielerbeitritt oder angemeldeten Spieler, mit gehaltenem exklusivem Lock
und unter Linux ext4/Paper 26.3-278 kann die lokale Konsole
`chestflow recovery preview` ausführen. Nur exakt gebundene Journale im
Format 2 sind zulässig; nach einem Reload oder bei geänderten/fehlenden
Nachweisen, einem vorhandenen Wiederherstellungsjournal oder unerwarteter
Speicherreihenfolge bleibt das Ergebnis UNKNOWN_RETAIN. Die Vorschau
rekonstruiert den vollständigen ursprünglichen Katalog und schlägt eine
davon abgeleitete virtuelle Lagerseite passend zur dauerhaft gespeicherten
Spielerdatei vor (BEFORE oder AFTER). Sind beide Beteiligte bereits AFTER,
wäre kein Umschreiben des Katalogs erforderlich. Ein vollständiger Serverstopp mit anschließendem Start ist erforderlich; ein erzwungenes Deaktivieren/Aktivieren des Plugins im laufenden Server ist nicht unterstützt und führte im isolierten Versuch zu einem Kataloglade-Fehler. Es werden weder ein Plan
geschrieben noch Items oder Spielerdateien verändert, noch Quarantäne
aufgehoben. Vorhandenes oder nicht lesbares `transfer-resolution.pending`
erzwingt auch ohne ursprüngliches Transferjournal oder Dirty-Marker die
Quarantäne und blockiert kontrollierte Transfers.

**Alpha.35, explizite experimentelle Wiederherstellung (standardmäßig aus):**
Vorab den Server stoppen und alle betroffenen Plugin-, Welt- und
Spielerdaten vollständig sichern. Bestätige, dass der ausgewählte Spieler
seit dem Absturz nicht eingeloggt war, nicht gespeichert und nicht extern
verändert wurde. Das Plugin kann weder das vollständige Backup noch den
bisherigen Verlauf der Weltdaten verifizieren. Im ausgeschalteten Server
`recovery.lockdown-player-logins` und
`recovery.experimental-explicit-resolution` aktivieren. Dann unter den
unterstützten Voraussetzungen (Linux ext4, Paper 26.3-278) in bestehende
Quarantäne starten. Ausschließlich an der **lokalen Konsole**:

1. `chestflow recovery preview`: Nur-Lese-Vorschau mit kurz gültiger
   Bestätigung. Bei Ablehnung offline lassen.
2. `chestflow recovery stage <Vorschau-Bestätigung> backup-confirmed no-player-activity-confirmed`:
   Legt ausschließlich das private unveränderliche Wiederherstellungsjournal
   an, ohne Katalog, Spielerdatei oder bisherigen Abschlussnachweis zu ändern.
3. `chestflow recovery status`: Exakte Phase und Prüfsumme auslesen.
4. `chestflow recovery resume <exakte Journal-SHA-256> backup-confirmed no-player-activity-confirmed`:
   Ausgewählten Plan ausdrücklich anwenden oder fortsetzen. Nur die
   kontrollierte virtuelle Lagerseite wird an die vorhandene dauerhafte
   Spielerdatei angepasst, niemals umgekehrt. Ein eigener
   Wiederherstellungsnachweis kommt vor der geordneten Entfernung der
   ausgewählten Journale. Bei Unklarheit bleibt die Quarantäne erhalten;
   nach einem Schreibfehler nicht blind wiederholen, sondern den Server
   stoppen und erneut nur in qualifizierte Wartung starten.

Auch nach Erfolg bleiben Dirty-Marker und Quarantäne bestehen, die beim
Start geladene Ansicht kann veraltet sein. Server vollständig stoppen,
übrige Physik-, Welt- und Spielerdaten separat anhand der Sicherung
abgleichen. Keine automatische Entsperrung. Normale GUI-, Hopper-, Welt-
und Automatisierungstransfers sind nicht abgedeckt. Kein Hot-Reload:
Wiederaktivierung derselben Plugininstanz erzwingt Quarantäne.

**`state.running`, `transfer-intent.pending`, `transfer-completion.last` und
`transfer-resolution.pending` nicht einfach löschen.** Server stoppen, Plugin-, Welt- und Spielerdaten samt
Nachweisen vollständig sichern und offline abgleichen. Nur bei einem
konsistenten vollständigen Datenstand den Server wieder starten. Bei
Unsicherheit den Server ausgeschaltet lassen. Die Lock-Datei niemals
entfernen, solange eine andere Instanz laufen könnte.

Das ist eine konservative Schutzmaßnahme und eine eng begrenzte
experimentelle Transaktion, keine vollständige Wiederherstellung über
Spieler-, Chunk- und Weltdaten. Zwischen zwei unabhängigen Speichervorgängen
können weiterhin abweichende Bestände auftreten. **Keine automatische
Wiederherstellung**, keine vollständige Garantie gegen Duplizierung oder
Verlust.

## Entwicklung

Der nur manuell gestartete GitHub-Actions-Workflow **Paper blocked-crafter memory QA** misst wahlweise 72.000 (eine Stunde) oder 360.000 (fünf Stunden) isolierte Paper-Ticks mit sechs blockierten Werkbänken, prüft alle 6.000 bzw. 12.000 Ticks Lagerbestände und Heap nach expliziter Garbage Collection mit laufender Log-Ausgabe sowie die exakte Wiederaufnahme. Der Fünf-Stunden-Modus lässt innerhalb des sechsstündigen Hosted-Runner-Limits Zeit für Einrichtung und Logs. Er erfordert die Minecraft-EULA-Bestätigung und den SHA-256-Wert der zuvor geprüften Release-JAR. Log und Prüfsummen werden gespeichert; kein Release wird erzeugt. Die Messung belegt weder Produktionslast noch allgemeine Speicherleckfreiheit.
`./gradlew clean build` mit JDK 25 baut und testet. `./gradlew qaJar` erstellt eine zusätzliche, nicht produktiv installierbare QA-JAR. `RUN_PAPER_QA_EULA=true scripts/migration-qa.sh` wiederholt den synthetischen Migrationstest auf einer isolierten Testwelt; mit dem Argument `pair` werden ausdrücklich gelistete Doppeltruhen und Ablehnungsfälle geprüft. `RUN_PAPER_QA_EULA=true scripts/persistence-qa.sh` prüft simulierte Schreibfehler, Quarantäne und unveränderte letzte Sicherung. Dokumentation der tatsächlich durchgeführten Tests: [TEST_REPORT.md](TEST_REPORT.md). Bekannte Lücken: [docs/PARITY.md](docs/PARITY.md).

## Mitwirkende

Exadious

<div align="center">

EXADIOUS

BUILDING TOOLS. CREATING EXPERIENCES.

Made with passion by Exadious.

</div>
