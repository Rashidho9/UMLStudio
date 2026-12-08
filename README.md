# UMLStudio

![Build](https://github.com/Rashidho9/UMLStudio/actions/workflows/build.yml/badge.svg)

UMLStudio ist ein kleines UML-Werkzeug für den Desktop (Java 21, JavaFX), Version **1.0.0**.
Man zeichnet Klassendiagramme und kann daraus Java-Code erzeugen, aus Java-Code
ein Diagramm machen und beides sicher abgleichen.

## Screenshots

Hauptfenster (1366 × 768) mit Werkzeugleiste, Palette links, Eigenschaften rechts und Statuszeile:

![Hauptfenster](docs/hauptfenster.png)

Einführung beim ersten Start (lässt sich abschalten):

![Startkarte mit Einführung](docs/startkarte.png)

Die Bilder wurden automatisch aus dem Programm erzeugt (JavaFX-Schnappschuss).

## Funktionen

**Zeichnen**
- Elemente: Klasse, Schnittstelle (interface), Aufzählung (enum), Record, Paket (package), Notiz
- Attribute und Methoden als UML-Zeilen, z. B. `- name: String` oder `+ getName(): String`
- Abstrakte Klassen (Häkchen „Abstrakte Klasse“, wird als «abstract» angezeigt)
- Generics im Namen, z. B. `Box<T>` oder `Paar<K, V>`; Aufzählungswerte auch mit Argumenten, z. B. `ROT("#f00")`
- Verbindungen: Assoziation, Aggregation, Komposition, Vererbung (Generalisierung),
  Realisierung, Abhängigkeit («use»), Notiz-Linie
- Für Verbindungen: Multiplizität (z. B. `1`, `0..1`, `*`, `1..*`), Rollenname an beiden Enden
  und Richtung (Navigierbarkeit, mit offenem Pfeil)
- Mehrfachauswahl (Strg+Klick oder Rahmen ziehen), Ausrichten, Kopieren/Einfügen, Duplizieren
- Größe ändern am blauen Anfasser, Raster mit Einrasten
- Automatisches Anordnen (Oberklassen oben, Pakete zusammen)
- Mehrere Diagramme in einem Projekt (Auswahlliste oben, Menü „Diagramm“)
- Suche nach Klassen (Strg+F), Zoom, Übersichtskarte (Minimap)
- Rückgängig/Wiederholen (Undo/Redo), Prüfung des Diagramms, auch der UML-Zeilen

**Dateien**
- Speichern und Öffnen im Format `.umls` (JSON); ältere `.umls`-Dateien lassen sich weiter öffnen
- Automatische Sicherung alle 30 Sekunden, bis zu 5 ältere Stände
- Export als PNG und SVG

**Code**
- **UML → Code:** Java-Klassen aus dem Diagramm erzeugen. Vorhandene Dateien werden nie überschrieben.
- **Code → UML:** Ein Java-Projekt einlesen (mit JavaParser) und daraus ein Diagramm bauen.
  Felder mit bekannten Klassen werden zu Linien (`List<X>` → Multiplizität `*`, `Optional<X>` → `0..1`).
  Records, Generics, Annotationen am Typ, Enum-Werte mit Argumenten und innere Klassen werden gelesen.
- **Abgleich:** Neue Teile aus dem Diagramm (Felder, Methoden, Konstruktoren, Enum-Werte,
  extends/implements, neue Klassen) werden in die vorhandenen Dateien eingefügt.
  Vorhandener Code, Formatierung, Kommentare und Methodenrümpfe bleiben unverändert.
  Umbenennen, Ändern und Löschen wird **nur vorgeschlagen**, nie automatisch gemacht.
  Vor jedem Schreiben gibt es eine Vorschau und eine Sicherung in `.uml-sicherungen`.

## Handbuch

Im Programm: **F1** (Handbuch) und Menü **Hilfe → Tastenkürzel**.

### Bedienung (Oberfläche)
- **Menüs** oben: Datei, Bearbeiten, Ansicht, Diagramm, Code, Hilfe. Mit der Tastatur:
  **Alt + unterstrichener Buchstabe** (z. B. Alt+D für Datei). Export steht unter **Datei → Exportieren**.
- **Werkzeugleiste**: nur das Wichtigste – Neu, Öffnen, Speichern, Rückgängig, Wiederholen,
  Verkleinern, Vergrößern, Einpassen, Neu anordnen, Prüfen, Hilfe. Fährt man mit der Maus darüber,
  erscheint der Name mit Tastenkürzel. Ist das Fenster zu schmal, liegen die übrigen Knöpfe hinter **»**.
  Rechts: Auswahl des Diagramms und das Suchfeld.
- **Palette links** (wie bei draw.io): *Auswählen*; Elemente Klasse, abstrakte Klasse, Interface, Enum,
  Record, Paket, Notiz; Linien Assoziation, Vererbung, Realisierung, Aggregation, Komposition,
  Abhängigkeit, Notiz-Linie – jeweils mit Symbol und Text. Ein Klick auf ein Element setzt es in die Mitte
  der Ansicht, danach steht der Cursor rechts im Namensfeld.
- **Rechts**: *Übersicht* (Minimap) und *Eigenschaften* – für ein Element Name, Art/Stereotyp,
  Attribute und Methoden; für eine Linie Typ, Multiplizitäten, Rollen und Richtung.
  **Enter** oder „Übernehmen“ speichert.
- **Statuszeile unten**: ein Tipp für den nächsten Schritt (z. B. beim Linienwerkzeug), Anzahl der
  Elemente und Linien, Zoomstufe. Nach Speichern oder Export steht hier eine kurze Bestätigung.
- **Leeres Diagramm**: eine Startkarte mit *Neue Klasse*, *Beispiel öffnen* (Webshop-Beispiel),
  *Java-Code importieren* und *Hilfe*. Beim ersten Start gibt es eine Einführung in 4 Schritten;
  das Häkchen „Einführung beim Start zeigen“ schaltet sie ab. Wieder öffnen: **Hilfe → Einführung zeigen**.
- **Ansicht → Dunkles Design**: dunkle Leisten und Seiten; die Zeichenfläche bleibt hell.
  Die Einstellungen stehen in `<Benutzerordner>/.umlstudio/einstellungen.properties`.

### Elemente anlegen und bearbeiten
1. Element in der Palette links wählen oder **Rechtsklick auf die Fläche** → neues Element hier.
2. Element anklicken → rechts im Bereich „Eigenschaften“ Name, Attribute und Methoden eintragen
   (eine Zeile pro Attribut bzw. Methode). Mit „Übernehmen“ speichern.
   - Attribut: `- name: String`
   - Methode: `+ bezahlen(betrag: double): boolean` (jeder Parameter braucht `name: Typ`)
3. Für eine abstrakte Klasse das Häkchen **„Abstrakte Klasse“** setzen.
4. Größe ändern: das **blaue Quadrat unten rechts** am ausgewählten Element ziehen.
5. Rechtsklick auf ein Element oder eine Linie öffnet ein **Kontextmenü**
   (Löschen, Kopieren, Duplizieren, Ausrichten, Abstrakt, Neu anordnen …).

### Verbindungen
1. Links unter **Linien** die Art wählen (z. B. Vererbung) und von der Startklasse zur Zielklasse ziehen.
   Das Linienwerkzeug bleibt an, bis du **Esc** drückst oder **Auswählen** klickst.
   Schneller: **Umschalttaste + ziehen** (nimmt die zuletzt gewählte Art, sonst Assoziation).
2. Linie anklicken → rechts im Bereich „Verbindung“ Multiplizität und Rolle am Start und am Ziel
   eintragen und die Richtung wählen. Mit „Übernehmen“ speichern (geht mit Undo zurück).
   - Multiplizität `*` oder `1..*` am Ziel bedeutet: im Code wird daraus eine Liste (`List<Ziel>`).
   - Die Rolle wird zum Feldnamen. Ohne Rolle heißt das Feld wie die Zielklasse (klein geschrieben).
3. Eine Beziehung **nur als Linie** zeichnen, nicht zusätzlich als Attribut. Sonst warnt die Prüfung
   („beschreiben dasselbe“).

### Mehrere Elemente
- **Strg+Klick** fügt Elemente zur Auswahl hinzu, **Rahmen ziehen** auf freier Fläche wählt alle darin.
- Gruppe verschieben: ein ausgewähltes Element ziehen.
- Menü **Bearbeiten**: Ausschneiden, Kopieren, Einfügen, Duplizieren, Alles auswählen, Ausrichten
  (links, oben, Mitte).

### Mehrere Diagramme
- Menü **Diagramm**: Neu (Strg+T), Umbenennen, Löschen, Nächstes/Voriges (Strg+Bild ab / Strg+Bild auf).
- Jedes Diagramm hat eine eigene Rückgängig-Liste. Code-Befehle nutzen das **gerade angezeigte** Diagramm.

### Zoom, Übersicht, Raster
Zoom ändert nur die Darstellung, nicht die gespeicherten Positionen
und nicht den Export als PNG oder SVG (der bleibt immer bei 100 %).
- **Strg+Mausrad:** Zoom um die Mausposition (10 % bis 400 %)
- **Strg++ / Strg+− / Strg+1 / Strg+0:** Vergrößern / Verkleinern / 100 % / Einpassen
- **Leertaste + ziehen** oder **mittlere Maustaste:** Ansicht verschieben
- **Übersichtskarte** rechts oben: der blaue Rahmen ist der sichtbare Teil; klicken oder ziehen springt dorthin.
- **Strg+G:** Raster anzeigen, **Strg+Umschalt+G:** am Raster einrasten.
- **Strg+L:** Diagramm automatisch neu anordnen (ein Schritt, mit Strg+Z rückgängig).
- **Strg+F:** Klasse suchen, **Enter** oder **F3:** nächster Treffer.

### Menü „Code“
1. **Java-Code erzeugen …**
   Den **Projektordner** wählen (z. B. einen leeren Ordner im Eclipse-Workspace),
   nicht den Unterordner `src` oder `bin`. Danach das Basis-Paket eingeben.
   Vorher werden die UML-Zeilen geprüft; bei Fehlern kannst du abbrechen oder trotzdem weitermachen.
   Die Vorschau zeigt alle neuen Dateien. „Übernehmen“ schreibt sie, „Abbrechen“ schreibt nichts.
   Ist der Ordner leer, werden auch `.project`, `.classpath` und
   `.settings/org.eclipse.jdt.core.prefs` für Eclipse angelegt (Compiler bleibt auf **Java 21**).
2. **Aus Java-Code importieren …**
   Projektordner wählen. UMLStudio liest `src/main/java`, sonst `src`, sonst den Ordner selbst
   (ohne Testordner). Es entsteht ein neues, noch nicht gespeichertes Diagramm.
3. **Mit Code abgleichen …**
   Projektordner wählen. Die Vorschau zeigt:
   - **Wird automatisch hinzugefügt:** das wird beim Klick auf „Übernehmen“ in die Dateien geschrieben.
   - **Nur Vorschläge:** z. B. „Attribut heißt im Diagramm anders“ oder „Methode fehlt im Diagramm“.
     Das musst du selbst in Eclipse ändern (z. B. *Refactor → Rename*).
   Vor dem Schreiben wird `.uml-sicherungen/<Datum-Uhrzeit>/` mit den alten Dateien angelegt
   (die letzten 10 Sicherungen bleiben).

### Speichern und Sicherungen
- **Strg+S** speichert als `.umls`.
- Alle 30 Sekunden entsteht eine automatische Sicherung im Ordner `<Benutzerordner>/.umlstudio`.
  Nach einem Absturz fragt UMLStudio beim Start, ob sie wiederhergestellt werden soll.
- Bis zu 5 Stände werden aufgehoben (ein neuer älterer Stand höchstens alle 5 Minuten):
  **Datei → Ältere Sicherung öffnen …**
- Klappt die automatische Sicherung nicht, erscheint ein Hinweis-Fenster. Unerwartete Fehler
  werden ebenfalls in einem Fenster gemeldet.

## Tastenkürzel

| Taste | Wirkung |
|-------|---------|
| F1 | Hilfe (Handbuch) |
| Alt + Buchstabe | Menü öffnen (z. B. Alt+D = Datei) |
| Esc | Linienwerkzeug beenden / Einführung schließen / Auswahl aufheben |
| Strg+N / Strg+O | Neu / Öffnen |
| Strg+S / Strg+Umschalt+S | Speichern / Speichern unter |
| Strg+Z / Strg+Y (oder Strg+Umschalt+Z) | Rückgängig / Wiederholen |
| Entf oder Rücktaste | Auswahl löschen |
| Strg+Klick / Rahmen ziehen | Mehrere Elemente auswählen |
| Strg+A | Alles auswählen |
| Strg+C / Strg+X / Strg+V | Kopieren / Ausschneiden / Einfügen |
| Strg+D | Duplizieren |
| Strg+F, dann Enter / F3 | Klasse suchen / nächster Treffer |
| Umschalt + ziehen | Linie zeichnen |
| Rechtsklick | Kontextmenü |
| Strg+Mausrad | Zoom um den Mauszeiger |
| Strg++ / Strg+− / Strg+1 / Strg+0 | Vergrößern / Verkleinern / 100 % / Einpassen |
| Leertaste + ziehen / mittlere Maustaste | Ansicht verschieben |
| Strg+L | Neu anordnen |
| Strg+G / Strg+Umschalt+G | Raster anzeigen / einrasten |
| Strg+T | Neues Diagramm |
| Strg+Bild ab / Strg+Bild auf | Nächstes / voriges Diagramm |
| Strg+E / Strg+Umschalt+E | Export PNG / SVG |

Die Ablage-Tasten (Strg+C/X/V/D/A) wirken auf das Diagramm nur, wenn kein Textfeld aktiv ist.

## Grenzen
- Ändern und Löschen im Code passiert nie automatisch, nur als Vorschlag.
- Umbenennungen von Attributen werden geraten (gleicher Typ, gleiche Position) – deshalb nur Vorschlag.
- Innere Klassen werden beim Import nur angezeigt („Aussen.Innen“), aber nicht als eigene Datei erzeugt
  oder abgeglichen.
- Annotationen werden nur am Typ (Klasse, Record …) übernommen, nicht an Feldern und Methoden.
  Eigene Annotations-Typen (`@interface`) werden übersprungen.
- Generische Methoden (z. B. `<T> T erstes(List<T> liste)`) werden nicht unterstützt.
- Nur Klassendiagramme. Andere Diagrammarten (z. B. Anwendungsfall- oder Aktivitätsdiagramm) gibt es nicht.
- Änderungen im Code aktualisieren das Diagramm nicht automatisch; dafür neu importieren.

## Bauen und Starten

- Maven-Projekt (`pom.xml`), Java 21, JavaFX 21, Gson, JavaParser, JUnit 5.
- Ein Maven Wrapper liegt bei: `mvnw` / `mvnw.cmd` (Maven muss nicht installiert sein).
- Eclipse: *File → Import → Maven → Existing Maven Projects*; Maven lädt die Bibliotheken beim ersten Mal.
- Start: Klasse `com.rashid.umlstudio.Launcher` (*Run As → Java Application*) oder `mvnw javafx:run`.
- Tests: `mvnw test` oder in Eclipse *Run As → JUnit Test*.
- GitHub Actions baut und testet bei jedem Push (`.github/workflows/build.yml`).
- Windows-Programm mit `jpackage`: siehe [packaging/README.md](packaging/README.md).

## Lizenz

MIT-Lizenz, © 2026 Rashid Hosseini – siehe [LICENSE](LICENSE).

## Entstehung

Rashid hat UMLStudio selbst begonnen und in den Schritten 1 bis 12 aufgebaut
(Zeichenfläche, Elemente, Verbindungen, Speichern, Export, Undo, Attribute und Methoden, Löschen).

Danach wurde mit KI-Unterstützung weitergebaut, und zwar zum großen Teil von der KI geschrieben:
- die Funktion „UML ↔ Java-Code“ (Menü „Code“, Verbindungs-Eigenschaften, abstrakte Klassen,
  Import mit JavaParser, sicherer Abgleich mit Sicherung),
- Zoom und Verschieben der Zeichenfläche,
- die 16 Verbesserungen aus Schritt 16 (unter anderem Prüfungen, Hilfe und Kontextmenü, Records,
  automatisches Anordnen, mehrere Diagramme, Mehrfachauswahl, Suche, Raster, Maven Wrapper,
  GitHub Actions, jpackage, Lizenz, Aufteilung von Klassen, Generics und innere Klassen,
  Übersichtskarte und mehrere Autosave-Stände),
- die neue Oberfläche („Oberfläche 1A“: Werkzeugleiste mit Symbolen und Überlauf, Palette mit
  Linienwerkzeugen, Seitenleiste, Statuszeile, Startkarte mit Einführung, Webshop-Beispiel,
  CSS-Design mit dunkler Variante) – sie wurde zum großen Teil von der KI überarbeitet,
- die zugehörigen Tests und diese README.

Ziel ist, diesen Code Schritt für Schritt selbst zu verstehen und erklären zu können.