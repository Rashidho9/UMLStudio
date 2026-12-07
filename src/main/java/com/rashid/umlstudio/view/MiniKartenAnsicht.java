package com.rashid.umlstudio.view;

import java.util.function.BiConsumer;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Node;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * NEU (Punkt 16): kleine Übersichtskarte (Minimap) des ganzen Diagramms.
 * Graue Kästen = Elemente, blauer Rahmen = sichtbarer Ausschnitt.
 * Klicken oder Ziehen verschiebt die Ansicht dorthin.
 */
public final class MiniKartenAnsicht extends Canvas {

    public static final double BREITE = 260;
    public static final double HOEHE = 160;

    private double massstab = 1;
    private double zoom = 1;
    private double fensterBreite;
    private double fensterHoehe;
    private BiConsumer<Double, Double> scrollZiel = (x, y) -> { };

    public MiniKartenAnsicht() {
        super(BREITE, HOEHE);
        setOnMousePressed(e -> springen(e.getX(), e.getY()));
        setOnMouseDragged(e -> springen(e.getX(), e.getY()));
    }

    /** Wird mit der neuen Scroll-Position (Canvas-Pixel) aufgerufen. */
    public void setScrollZiel(BiConsumer<Double, Double> ziel) {
        this.scrollZiel = ziel == null ? (x, y) -> { } : ziel;
    }

    private void springen(double x, double y) {
        double[] s = MiniKarte.zielScroll(x, y, fensterBreite, fensterHoehe, zoom, massstab);
        scrollZiel.accept(s[0], s[1]);
    }

    /** Zeichnet die Karte neu. */
    public void zeichnen(Diagram d, double diagrammBreite, double diagrammHoehe,
            double scrollX, double scrollY, double fensterBreite, double fensterHoehe, double zoom) {
        this.zoom = zoom;
        this.fensterBreite = fensterBreite;
        this.fensterHoehe = fensterHoehe;
        massstab = MiniKarte.massstab(diagrammBreite, diagrammHoehe, getWidth(), getHeight());
        GraphicsContext g = getGraphicsContext2D();
        g.setFill(Color.web("#f4f4f4"));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setStroke(Color.web("#bbbbbb"));
        g.strokeRect(0.5, 0.5, getWidth() - 1, getHeight() - 1);
        if (d != null) {
            for (Node n : d.getNodes()) {
                boolean paket = "package".equals(n.getKind());
                g.setFill(paket ? Color.web("#e6e6e6") : Color.web("#9e9e9e"));
                g.fillRect(n.getX() * massstab, n.getY() * massstab,
                        Math.max(2, n.getW() * massstab), Math.max(2, n.getH() * massstab));
            }
        }
        MiniKarte.Rahmen r = MiniKarte.ausschnitt(scrollX, scrollY, fensterBreite, fensterHoehe,
                zoom, massstab);
        g.setStroke(DiagrammZeichner.AUSWAHL);
        g.setLineWidth(1.5);
        g.strokeRect(r.x(), r.y(), Math.min(r.w(), getWidth()), Math.min(r.h(), getHeight()));
    }
}