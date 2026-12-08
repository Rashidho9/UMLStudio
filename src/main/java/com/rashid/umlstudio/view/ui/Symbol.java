package com.rashid.umlstudio.view.ui;

/**
 * Oberfläche 1A: alle Symbole (icons) als SVG-Pfade im 16×16-Raster.
 * Selbst gezeichnet im Code, also keine fremden Bilddateien mit unklarer Lizenz.
 * Die Pfade werden als Linie gezeichnet (Umriss-Stil).
 */
public enum Symbol {
    // Werkzeugleiste
    NEU("M4 1.5h6l3 3v10H4z M10 1.5v3h3 M8.5 7v5 M6 9.5h5"),
    OEFFNEN("M1.5 4.5v9h13v-7H7.5l-1.5-2z"),
    SPEICHERN("M2.5 2.5h9l2 2v9h-11z M5 2.5v3.5h5V2.5 M5 13.5v-4h6v4"),
    RUECKGAENGIG("M5 2.5L2 5.5l3 3 M2 5.5h7.5a4 4 0 0 1 0 8H6"),
    WIEDERHOLEN("M11 2.5l3 3-3 3 M14 5.5H6.5a4 4 0 0 0 0 8H10"),
    ZOOM_PLUS("M2 7a5 5 0 1 0 10 0a5 5 0 1 0 -10 0 M10.6 10.6L14.5 14.5 M7 4.5v5 M4.5 7h5"),
    ZOOM_MINUS("M2 7a5 5 0 1 0 10 0a5 5 0 1 0 -10 0 M10.6 10.6L14.5 14.5 M4.5 7h5"),
    EINPASSEN("M1.5 5.5v-4h4 M10.5 1.5h4v4 M14.5 10.5v4h-4 M5.5 14.5h-4v-4"),
    ANORDNEN("M6 1.5h4v3H6z M1.5 11.5h4v3h-4z M10.5 11.5h4v3h-4z M8 4.5v3.5 M3.5 11.5V8h9v3.5"),
    PRUEFEN("M2 8.5l4 4 8-9"),
    HILFE("M1.5 8a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0 M6 6a2 2 0 1 1 2.5 1.9c-0.5 0.2-0.5 0.6-0.5 1.1 M8 11v1"),
    SUCHEN("M2 6.5a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0 M9.8 9.8L14.5 14.5"),
    IMPORT("M8 1.5v8 M4.5 6l3.5 3.5L11.5 6 M2 11v3.5h12V11"),
    // Palette: Werkzeug und Elemente
    AUSWAHL("M3 1.5v12l3.5-3.5 2.5 5 2-1-2.5-5h5z"),
    KLASSE("M2 2.5h12v11H2z M2 6h12 M2 9.5h12"),
    ABSTRAKTE_KLASSE("M2 2.5h12v11H2z M2 6h12 M6 12.5l2-4.5 2 4.5 M6.8 11h2.4"),
    INTERFACE("M8 2.5a3 3 0 1 0 0.01 0z M8 8.5v6 M5 14.5h6"),
    ENUM("M2 2.5h12v11H2z M4.5 6h7 M4.5 8.5h7 M4.5 11h7"),
    RECORD("M2 2.5h12v11H2z M6.5 5c-1 0-1 0.5-1 1.5v0.5c0 0.8-0.5 1-1 1 0.5 0 1 0.2 1 1v0.5c0 1 0 1.5 1 1.5 "
            + "M9.5 5c1 0 1 0.5 1 1.5v0.5c0 0.8 0.5 1 1 1-0.5 0-1 0.2-1 1v0.5c0 1 0 1.5-1 1.5"),
    PAKET("M1.5 4.5v-2h5v2 M1.5 4.5h13v9h-13z"),
    NOTIZ("M2.5 1.5h8l3 3v10h-11z M10.5 1.5v3h3"),
    // Palette: Linien (waagrecht, Spitze rechts)
    ASSOZIATION("M1 8h14"),
    VERERBUNG("M1 8h8 M9 3.5v9L15 8z"),
    REALISIERUNG("M1 8h8 M9 3.5v9L15 8z", true, false),
    AGGREGATION("M1 8h7 M8 8l3.5-3 3.5 3-3.5 3z"),
    KOMPOSITION("M1 8h7 M8 8l3.5-3 3.5 3-3.5 3z", false, true),
    ABHAENGIGKEIT("M1 8h13 M10 4.5L14.5 8 10 11.5", true, false),
    NOTIZLINIE("M1 8h14", true, false);

    private final String pfad;
    private final boolean gestrichelt;
    private final boolean gefuellt;

    Symbol(String pfad) {
        this(pfad, false, false);
    }

    Symbol(String pfad, boolean gestrichelt, boolean gefuellt) {
        this.pfad = pfad;
        this.gestrichelt = gestrichelt;
        this.gefuellt = gefuellt;
    }

    /** SVG-Pfad im 16×16-Raster. */
    public String pfad() {
        return pfad;
    }

    /** true = gestrichelte Linie (z. B. Realisierung, Abhängigkeit). */
    public boolean gestrichelt() {
        return gestrichelt;
    }

    /** true = Form ausgefüllt (z. B. Raute der Komposition). */
    public boolean gefuellt() {
        return gefuellt;
    }
}