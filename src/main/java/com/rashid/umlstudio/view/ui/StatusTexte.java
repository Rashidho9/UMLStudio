package com.rashid.umlstudio.view.ui;

/**
 * Oberfläche 1A: Texte der Statuszeile, passend zur Lage (kontextabhängige Tipps).
 * Ohne JavaFX, daher mit JUnit testbar.
 */
public final class StatusTexte {

    /**
     * Was gerade los ist.
     *
     * @param leer          Diagramm hat keine Elemente
     * @param linienArt     aktives Linienwerkzeug (z. B. "generalization") oder null
     * @param ausgewaehlt   Anzahl ausgewählter Elemente
     * @param elementName   Name des einen ausgewählten Elements oder null
     * @param linieGewaehlt eine Linie ist ausgewählt
     */
    public record Lage(boolean leer, String linienArt, int ausgewaehlt, String elementName, boolean linieGewaehlt) {
    }

    private StatusTexte() {
    }

    /** Tipp für die Statuszeile. */
    public static String tipp(Lage l) {
        if (l.linienArt() != null) {
            return "Linie „" + PalettenPlan.linienName(l.linienArt()) + "“: Von der Startklasse zur Zielklasse "
                    + "ziehen und dort loslassen – Esc beendet das Linienwerkzeug.";
        }
        if (l.leer()) {
            return "Leeres Diagramm: Links ein Element wählen oder die Startkarte nutzen. F1 öffnet die Hilfe.";
        }
        if (l.linieGewaehlt()) {
            return "Linie ausgewählt: Rechts Multiplizität und Rollen eintragen – Entf löscht die Linie.";
        }
        if (l.ausgewaehlt() > 1) {
            return l.ausgewaehlt() + " Elemente ausgewählt: Ziehen verschiebt alle, Rechtsklick → Ausrichten, "
                    + "Entf löscht.";
        }
        if (l.ausgewaehlt() == 1) {
            String name = l.elementName() == null || l.elementName().isBlank() ? "Element" : "„" + l.elementName() + "“";
            return name + " ausgewählt: Rechts bearbeiten, blaue Ecke ziehen = Größe, "
                    + "Umschalt + Ziehen = Linie.";
        }
        return "Tipp: Element links wählen oder Rechtsklick auf die Fläche. Strg+Mausrad = Zoom, "
                + "Leertaste + Ziehen = Verschieben.";
    }

    /** Zähler, z. B. "7 Elemente · 1 Linie". */
    public static String zaehler(int elemente, int linien) {
        return elemente + (elemente == 1 ? " Element" : " Elemente") + " · "
                + linien + (linien == 1 ? " Linie" : " Linien");
    }
}