package com.rashid.umlstudio.view;

/**
 * Reine Rechenregeln für den Zoom der Zeichenfläche.
 * Der Zoom ändert nur die Ansicht, nicht das Diagramm und nicht den Export.
 */
public final class AnsichtZoom {

    /** Kleinster Zoom: 10 %. */
    public static final double MIN = 0.10;
    /** Größter Zoom: 400 %. */
    public static final double MAX = 4.00;
    /** Normalgröße (100 %). */
    public static final double NORMAL = 1.00;
    /** Faktor bei Menü und Knöpfen. */
    public static final double SCHRITT = 1.25;
    /** Faktor beim Mausrad mit Strg (pro typischer Radstufe). */
    public static final double RAD_SCHRITT = 1.10;
    /** Typische JavaFX-Radstufe, an der {@link #RAD_SCHRITT} genau gilt. */
    public static final double RAD_DELTA = 40;
    /** Rand in Diagramm-Pixeln beim Einpassen. */
    public static final double EINPASS_RAND = 40;

    private AnsichtZoom() {
    }

    /** Begrenzt den Zoom auf 10 % bis 400 %. Ungültige Werte werden zu 100 %. */
    public static double begrenzen(double zoom) {
        if (Double.isNaN(zoom) || Double.isInfinite(zoom)) {
            return NORMAL;
        }
        return Math.max(MIN, Math.min(MAX, zoom));
    }

    /** Einen Menüschritt größer. */
    public static double vergroessern(double zoom) {
        return begrenzen(zoom * SCHRITT);
    }

    /** Einen Menüschritt kleiner. */
    public static double verkleinern(double zoom) {
        return begrenzen(zoom / SCHRITT);
    }

    /**
     * Zoom nach einem Mausrad-Schritt.
     * Positives deltaY vergrößert, negatives verkleinert.
     */
    public static double radFaktor(double zoom, double deltaY) {
        if (deltaY == 0) {
            return begrenzen(zoom);
        }
        return begrenzen(zoom * Math.pow(RAD_SCHRITT, deltaY / RAD_DELTA));
    }

    /** Canvas-Koordinate (gezoomt) in eine Diagramm-Koordinate umrechnen. */
    public static double nachDiagramm(double canvas, double zoom) {
        return canvas / begrenzen(zoom);
    }

    /** Diagramm-Koordinate in eine Canvas-Koordinate (gezoomt) umrechnen. */
    public static double nachCanvas(double diagramm, double zoom) {
        return diagramm * begrenzen(zoom);
    }

    /**
     * Neue Scroll-Position in Canvas-Pixeln, damit der Diagrammpunkt
     * unter der Maus bleibt.
     *
     * @param diagramm       Diagramm-Koordinate unter der Maus
     * @param neuerZoom      Zoom nach dem Schritt
     * @param mausImFenster  Mausposition im sichtbaren Ausschnitt
     */
    public static double scrollNachZoom(double diagramm, double neuerZoom, double mausImFenster) {
        return nachCanvas(diagramm, neuerZoom) - mausImFenster;
    }

    /**
     * Zoom, der einen Bereich vollständig in das Fenster legt.
     * Leere oder ungültige Maße ergeben {@link #NORMAL}.
     */
    public static double einpassen(double bereichBreite, double bereichHoehe,
            double fensterBreite, double fensterHoehe) {
        if (bereichBreite <= 0 || bereichHoehe <= 0 || fensterBreite <= 0 || fensterHoehe <= 0) {
            return NORMAL;
        }
        return begrenzen(Math.min(fensterBreite / bereichBreite, fensterHoehe / bereichHoehe));
    }

    /**
     * Scroll-Position, die den Bereich auf dieser Achse in der Mitte des Fensters hält.
     */
    public static double einpassScroll(double bereichUrsprung, double bereichMass,
            double zoom, double fenster) {
        return nachCanvas(bereichUrsprung, zoom)
                - (fenster - nachCanvas(bereichMass, zoom)) / 2.0;
    }

    /**
     * Wandelt eine Scroll-Position in Pixeln in den ScrollPane-Wert 0..1 um.
     * Liegt der Inhalt vollständig im Fenster, ist das Ergebnis 0.
     */
    public static double scrollWert(double scrollPixel, double inhalt, double fenster) {
        double max = inhalt - fenster;
        if (max <= 0) {
            return 0;
        }
        double begrenzt = Math.max(0, Math.min(max, scrollPixel));
        return begrenzt / max;
    }

    /** Text für die Anzeige, z. B. "100 %". */
    public static String prozentText(double zoom) {
        return Math.round(begrenzen(zoom) * 100) + " %";
    }
}