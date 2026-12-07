package com.rashid.umlstudio.view;

/**
 * NEU (Punkt 16): Rechnen für die Übersichtskarte (Minimap). Ohne JavaFX,
 * damit es mit JUnit getestet werden kann.
 *
 * Koordinaten: "Diagramm" = ungezoomt, "Canvas" = gezoomt (Scroll-Pixel),
 * "Karte" = Pixel in der kleinen Übersicht.
 */
public final class MiniKarte {

    /** Rechteck, z. B. der sichtbare Ausschnitt in Karten-Pixeln. */
    public record Rahmen(double x, double y, double w, double h) {
    }

    private MiniKarte() {
    }

    /** Maßstab, damit das ganze Diagramm in die Karte passt (nie größer als 1). */
    public static double massstab(double diagrammBreite, double diagrammHoehe,
            double karteBreite, double karteHoehe) {
        if (diagrammBreite <= 0 || diagrammHoehe <= 0 || karteBreite <= 0 || karteHoehe <= 0) {
            return 1;
        }
        return Math.min(1, Math.min(karteBreite / diagrammBreite, karteHoehe / diagrammHoehe));
    }

    /** Sichtbarer Ausschnitt des Hauptfensters als Rahmen in der Karte. */
    public static Rahmen ausschnitt(double scrollX, double scrollY, double fensterBreite,
            double fensterHoehe, double zoom, double massstab) {
        double z = AnsichtZoom.begrenzen(zoom);
        return new Rahmen(scrollX / z * massstab, scrollY / z * massstab,
                fensterBreite / z * massstab, fensterHoehe / z * massstab);
    }

    /**
     * Scroll-Position (Canvas-Pixel), damit der angeklickte Kartenpunkt in der
     * Mitte des Fensters liegt. Nie kleiner als 0.
     */
    public static double[] zielScroll(double karteX, double karteY, double fensterBreite,
            double fensterHoehe, double zoom, double massstab) {
        double z = AnsichtZoom.begrenzen(zoom);
        double m = massstab <= 0 ? 1 : massstab;
        double x = AnsichtZoom.nachCanvas(karteX / m, z) - fensterBreite / 2;
        double y = AnsichtZoom.nachCanvas(karteY / m, z) - fensterHoehe / 2;
        return new double[] { Math.max(0, x), Math.max(0, y) };
    }
}