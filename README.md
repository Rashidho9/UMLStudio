# UMLStudio

UMLStudio ist ein kleines UML-Werkzeug für den Desktop (Java 21, JavaFX).
Man zeichnet Klassendiagramme und kann daraus Java-Code erzeugen, aus Java-Code
ein Diagramm machen und beides sicher abgleichen.

## Funktionen

**Zeichnen**
- Elemente: Klasse, Schnittstelle (interface), Aufzählung (enum), Paket (package), Notiz
- Attribute und Methoden als UML-Zeilen, z. B. `- name: String` oder `+ getName(): String`
- Abstrakte Klassen (Häkchen „Abstrakte Klasse“, wird als «abstract» angezeigt)
- Verbindungen: Assoziation, Aggregation, Komposition, Vererbung (Generalisierung),
  Realisierung, Abhängigkeit, Notiz-Linie
- Für Verbindungen: Multiplizität (z. B. `1`, `0..1`, `*`, `1..*`), Rollenname an beiden Enden
  und Richtung (Navigierbarkeit, mit offenem Pfeil)
- Rückgängig/Wiederholen (Undo/Redo), Löschen mit Entf, Prüfung des Diagramms

**Dateien**
- Speichern und Öffnen im Format `.umls` (JSON), automatisches Zwischenspeichern
- Export als PNG und SVG

**Code (neu)**
- **UML → Code:** Java-Klassen aus dem Diagramm erzeugen. Vorhandene Dateien werden nie überschrieben.
- **Code → UML:** Ein Java-Projekt einlesen (mit JavaParser) und daraus ein Diagramm bauen.
  Felder mit bekannten Klassen werden zu Linien (`List<X>` → Multiplizität `*`, `Optional<X>` → `0..1`).
- **Abgleich:** Neue Teile aus dem Diagramm (Felder, Methoden, Konstruktoren, Enum-Werte,
  extends/implements, neue Klassen) werden in die vorhandenen Dateien eingefügt.
  Vorhandener Code, Formatierung, Kommentare und Methodenrümpfe bleiben unverändert.
  Umbenennen, Ändern und Löschen wird **nur vorgeschlagen**, nie automatisch gemacht.
  Vor jedem Schreiben gibt es eine Vorschau und eine Sicherung in `.uml-sicherungen`.

## Handbuch

### Klassen und Verbindungen
1. Klasse auswählen → rechts im Bereich „Eigenschaften“ Name, Attribute und Methoden eintragen
   (eine Zeile pro Attribut bzw. Methode).
2. Für eine abstrakte Klasse das Häkchen **„Abstrakte Klasse“** setzen.
3. Verbindung auswählen → rechts im Bereich „Verbindung“ Multiplizität und Rolle am Start und am Ziel
   eintragen und die Richtung wählen. Mit „Übernehmen“ speichern (geht mit Undo zurück).
   - Multiplizität `*` oder `1..*` am Ziel bedeutet: im Code wird daraus eine Liste (`List<Ziel>`).
   - Die Rolle wird zum Feldnamen. Ohne Rolle heißt das Feld wie die Zielklasse (klein geschrieben).

### Zoom und Übersicht
Bei einem großen Diagramm (zum Beispiel nach dem Import) kannst du die Ansicht vergrößern
und verkleinern. Das ändert nur die Darstellung, nicht die gespeicherten Positionen
und nicht den Export als PNG oder SVG (der bleibt immer bei 100 %).

- **Strg+Mausrad:** Zoom um die Mausposition (10 % bis 400 %)
- **Strg++** oder **Strg+=:** Vergrößern
- **Strg+−:** Verkleinern
- **Strg+1:** 100 % (normale Größe)
- **Strg+0:** Ganzes Diagramm einpassen
- **Bildlaufleisten**, **mittlere Maustaste ziehen** oder **Leertaste und ziehen:** Verschieben
- Das normale Mausrad (ohne Strg) bewegt den sichtbaren Ausschnitt

Die gleichen Befehle stehen im Menü **Ansicht** und als Knöpfe in der Leiste
(mit der aktuellen Prozentanzeige).

### Menü „Code“
1. **Java-Code erzeugen …**
   Den **Projektordner** wählen (z. B. einen leeren Ordner im Eclipse-Workspace),
   nicht den Unterordner `src` oder `bin`. Danach das Basis-Paket eingeben.
   Die Vorschau zeigt alle neuen Dateien. „Übernehmen“ schreibt sie, „Abbrechen“ schreibt nichts.
   Sieht der Ordner unpassend aus (Name `src`/`bin` oder innerhalb eines anderen Eclipse-Projekts),
   erscheint zuerst eine Warnung.
   Ist der Ordner leer, werden auch `.project`, `.classpath` und
   `.settings/org.eclipse.jdt.core.prefs` für Eclipse angelegt. Damit bleibt der Compiler
   auf **Java 21**, auch wenn der Eclipse-Arbeitsbereich eine neuere Version als Standard hat
   (danach in Eclipse: *File → Import → Existing Projects into Workspace*).
2. **Aus Java-Code importieren …**
   Projektordner wählen. UMLStudio liest `src/main/java`, sonst `src`, sonst den Ordner selbst
   (ohne Testordner). Es entsteht ein neues, noch nicht gespeichertes Diagramm.
3. **Mit Code abgleichen …**
   Projektordner wählen. Die Vorschau zeigt:
   - **Wird automatisch hinzugefügt:** das wird beim Klick auf „Übernehmen“ in die Dateien geschrieben.
   - **Nur Vorschläge:** z. B. „Attribut heißt im Diagramm anders“ oder „Methode fehlt im Diagramm“.
     Das musst du selbst in Eclipse ändern (z. B. *Refactor → Rename*).
   Vor dem Schreiben wird `.uml-sicherungen/<Datum-Uhrzeit>/` mit den alten Dateien angelegt
   (die letzten 10 Sicherungen bleiben). Zum Zurückholen einfach die Datei von dort zurückkopieren.
4. **Kurzanleitung** zeigt diese Schritte im Programm.

### Grenzen
- Records, Annotationen und innere (verschachtelte) Klassen werden beim Import nicht dargestellt.
- Ändern und Löschen im Code passiert nie automatisch, nur als Vorschlag.
- Umbenennungen von Attributen werden geraten (gleicher Typ, gleiche Position) – deshalb nur Vorschlag.
- Der Abgleich nutzt das erste Diagramm des Projekts.
- Änderungen im Code aktualisieren das Diagramm nicht automatisch; dafür neu importieren.

## Bauen und Starten

- Maven-Projekt (`pom.xml`), Java 21, JavaFX 21, Gson, JavaParser, JUnit 5.
- Eclipse: *Import → Existing Maven Projects*; Maven lädt die Bibliotheken beim ersten Mal aus dem Internet.
- Start: Klasse `com.rashid.umlstudio.Launcher` oder `mvn javafx:run`.
- Tests: `mvn test` oder in Eclipse *Run As → JUnit Test*.

## Entstehung

Rashid hat UMLStudio selbst begonnen und in den Schritten 1 bis 12 aufgebaut
(Zeichenfläche, Elemente, Verbindungen, Speichern, Export, Undo, Attribute und Methoden, Löschen).
Die Funktion „UML ↔ Java-Code“ (Menü „Code“, Verbindungs-Eigenschaften, abstrakte Klassen,
Import mit JavaParser, sicherer Abgleich mit Sicherung, die zugehörigen Tests und diese README)
wurde zum großen Teil mit KI-Unterstützung geschrieben. Ziel ist, diesen Code Schritt für Schritt
selbst zu verstehen und erklären zu können.