package com.rashid.umlstudio.view.ui;

import javafx.scene.Group;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Scale;

/** Oberfläche 1A: macht aus einem {@link Symbol} ein JavaFX-Bild (Node). */
public final class SymbolGrafik {

    private SymbolGrafik() {
    }

    /**
     * Symbol in der gewünschten Größe. Die Farbe kommt aus dem Stylesheet
     * (Klasse "symbol"), damit helles und dunkles Design passen.
     */
    public static Group erzeugen(Symbol s, double groesse) {
        SVGPath p = new SVGPath();
        p.setContent(s.pfad());
        p.getStyleClass().add(s.gefuellt() ? "symbol-gefuellt" : "symbol");
        p.setStrokeWidth(1.4);
        p.setStrokeLineCap(StrokeLineCap.ROUND);
        p.setStrokeLineJoin(StrokeLineJoin.ROUND);
        if (s.gestrichelt()) {
            p.getStrokeDashArray().addAll(2.5, 2.0);
        }
        double f = groesse / 16.0;
        // Unsichtbarer Rahmen hält die Größe fest, auch wenn der Pfad kleiner ist.
        Rectangle rahmen = new Rectangle(0, 0, 16, 16);
        rahmen.setFill(null);
        rahmen.setStroke(null);
        Group innen = new Group(rahmen, p);
        innen.getTransforms().add(new Scale(f, f, 0, 0));
        return new Group(innen);
    }
}