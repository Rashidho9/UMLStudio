package com.rashid.umlstudio.view;

import java.util.List;

/**
 * Punkt 3: Texte für das Hilfe-Menü (F1), die Tastenkürzel und den
 * Willkommens-Hinweis. Ohne JavaFX, daher testbar.
 */
public final class Hilfe {

    /** Ein Tastenkürzel mit Wirkung. */
    public record Kuerzel(String taste, String wirkung) {
    }

    /** Alle Tastenkürzel (Strg = Steuerung-Taste). Neue Kürzel hier eintragen. */
    public static final List<Kuerzel> KUERZEL = List.of(
            new Kuerzel("F1", "Hilfe (Handbuch)"),
            new Kuerzel("Alt + Buchstabe", "Menü öffnen, z. B. Alt+D = Datei, Alt+H = Hilfe"),
            new Kuerzel("Esc", "Linienwerkzeug beenden / Einführung schließen / Auswahl aufheben"),
            new Kuerzel("Strg+N / Strg+O", "Neu / Öffnen"),
            new Kuerzel("Strg+S / Strg+Umschalt+S", "Speichern / Speichern unter"),
            new Kuerzel("Strg+Z / Strg+Y", "Rückgängig / Wiederholen"),
            new Kuerzel("Entf oder Rücktaste", "Auswahl löschen"),
            new Kuerzel("Strg + Klick / Rahmen ziehen", "Mehrere Elemente auswählen"),
            new Kuerzel("Strg+A", "Alles auswählen"),
            new Kuerzel("Strg+F, dann Enter / F3", "Klasse suchen / nächster Treffer"),
            new Kuerzel("Strg+C / Strg+X / Strg+V", "Kopieren / Ausschneiden / Einfügen"),
            new Kuerzel("Strg+D", "Duplizieren"),
            new Kuerzel("Blaues Quadrat unten rechts ziehen", "Größe ändern"),
            new Kuerzel("Umschalt + ziehen", "Linie zeichnen (auch rechte Maustaste ziehen oder Linienwerkzeug links)"),
            new Kuerzel("Rechtsklick", "Kontextmenü (Fläche, Element oder Linie)"),
            new Kuerzel("Strg + Mausrad", "Zoom um den Mauszeiger"),
            new Kuerzel("Strg++ / Strg+- / Strg+1 / Strg+0", "Vergrößern / Verkleinern / 100 % / Einpassen"),
            new Kuerzel("Leertaste + ziehen / mittlere Maustaste", "Ansicht verschieben"),
            new Kuerzel("Strg+L", "Neu anordnen (automatisches Layout)"),
            new Kuerzel("Strg+G / Strg+Umschalt+G", "Raster anzeigen / am Raster einrasten"),
            new Kuerzel("Strg+T", "Neues Diagramm im Projekt"),
            new Kuerzel("Strg+Bild ab / Strg+Bild auf", "Nächstes / voriges Diagramm"),
            new Kuerzel("Strg+E / Strg+Umschalt+E", "Export PNG / SVG"));

    public static final String WILLKOMMEN =
            "Willkommen! Elemente links in der Palette oder per Rechtsklick auf die Fläche anlegen. "
            + "Linien: links ein Linienwerkzeug wählen und von Klasse zu Klasse ziehen. F1 öffnet die Hilfe.";

    public static final String HANDBUCH = """
            UMLStudio – Handbuch (kurz)

            0. Das Fenster
               - Oben: Menüs (Alt + unterstrichener Buchstabe) und eine schlanke Werkzeugleiste.
                 Jedes Symbol zeigt beim Darüberfahren seinen Namen und das Tastenkürzel.
                 Ist das Fenster schmal, liegen weitere Knöpfe hinter „»“.
               - Links: Palette mit Werkzeug, Elementen und Linien.
               - Rechts: Übersicht und Eigenschaften des ausgewählten Elements oder der Linie.
               - Unten: Statuszeile mit Tipp für den nächsten Schritt, Anzahl und Zoom.
               - Leeres Diagramm: Startkarte mit „Neue Klasse“, „Beispiel öffnen“,
                 „Java-Code importieren“ und „Hilfe“. Die Einführung gibt es unter Hilfe → Einführung zeigen.

            1. Elemente anlegen
               - Palette links: Klasse, abstrakte Klasse, Interface, Enum, Record, Paket, Notiz.
                 Ein Klick setzt das Element in die Mitte; danach rechts den Namen eintragen.
               - Oder Rechtsklick auf eine freie Stelle → „Neue Klasse hier“.

            2. Eigenschaften bearbeiten
               - Element anklicken, rechts Name, Attribute und Methoden eintragen.
               - Attribut:  - name: String
               - Methode:   + bezahlen(betrag: double): boolean
               - Jede Methode in eine eigene Zeile. Jeder Parameter braucht name: Typ.
               - Enter oder „Übernehmen“ speichert die Änderung (rückgängig mit Strg+Z).

            3. Verbinden
               - Links unter „Linien“ die Art wählen (z. B. Vererbung), dann von der
                 Startklasse zur Zielklasse ziehen. Das Werkzeug bleibt an, bis du
                 Esc drückst oder „Auswählen“ klickst.
               - Schneller: Umschalt + Maus ziehen (nimmt die zuletzt gewählte Art,
                 sonst Assoziation).
               - Linie anklicken: rechts Beschriftung, Multiplizität, Rolle, Richtung.
               - Eine Beziehung NUR als Linie zeichnen, nicht zusätzlich als Attribut.

            4. Prüfen und Code
               - Häkchen-Symbol oben oder Diagramm → Prüfen zeigt Fehler, auch Zeilen, die nicht zu Java passen.
               - Menü Code: Java-Code erzeugen, aus Java-Code importieren, abgleichen.

            5. Speichern
               - Strg+S speichert als .umls. Alle 30 Sekunden gibt es eine
                 automatische Sicherung, die nach einem Absturz angeboten wird.
               - Bis zu 5 ältere Stände (mindestens 5 Minuten auseinander):
                 Datei → „Ältere Sicherung öffnen …“.

            6. Übersicht
               - Rechts oben zeigt die Übersichtskarte das ganze Diagramm.
                 Der blaue Rahmen ist der sichtbare Teil. Klicken oder ziehen springt dorthin.

            7. Java-Besonderheiten
               - Generics im Namen: Box<T> oder Paar<K, V>.
               - Aufzählungswerte auch mit Argumenten: ROT("#f00").
               - Innere Klassen erscheinen beim Import als „Aussen.Innen“ (nur zur Ansicht).

            8. Aussehen
               - Ansicht → Dunkles Design schaltet Leisten und Seiten dunkel.
                 Die Zeichenfläche bleibt hell wie Papier (so sieht auch der Export aus).
            """;

    private Hilfe() {
    }

    /** Tastenkürzel als Tabelle in Textform. */
    public static String tastenText() {
        int breite = KUERZEL.stream().mapToInt(k -> k.taste().length()).max().orElse(10);
        StringBuilder sb = new StringBuilder();
        for (Kuerzel k : KUERZEL) {
            sb.append(String.format("%-" + breite + "s   %s%n", k.taste(), k.wirkung()));
        }
        return sb.toString();
    }
}