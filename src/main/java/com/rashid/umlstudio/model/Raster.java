package com.rashid.umlstudio.model;

/**
 * Punkt 12: Raster (englisch "grid") zum Einrasten ("snapping") von Elementen.
 * Reine Rechenlogik, ohne JavaFX.
 */
public final class Raster {

    /** Standard-Abstand der Rasterlinien in Diagramm-Pixeln. */
    public static final double STANDARD = 20;

    private Raster() {
    }

    /** Rundet auf das nächste Vielfache von abstand; abstand <= 0 = kein Raster. */
    public static double einrasten(double wert, double abstand) {
        if (abstand <= 0) {
            return wert;
        }
        return Math.round(wert / abstand) * abstand;
    }

    /**
     * Verschiebung so anpassen, dass die linke obere Ecke auf dem Raster landet.
     *
     * @param start Position am Anfang des Zugs
     * @param delta gewünschte Verschiebung
     * @return angepasste Verschiebung
     */
    public static double verschiebung(double start, double delta, double abstand) {
        return einrasten(start + delta, abstand) - start;
    }
}