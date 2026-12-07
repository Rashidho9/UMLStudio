package com.rashid.umlstudio.model;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.controller.DocumentController;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Punkt 12: Raster und Einrasten. */
class RasterTest {

    @Test
    void einrasten() {
        assertEquals(40, Raster.einrasten(47, 20));
        assertEquals(60, Raster.einrasten(51, 20));
        assertEquals(47.3, Raster.einrasten(47.3, 0), "aus");
        assertEquals(13, Raster.verschiebung(107, 13, 20)); // 107 + 13 = 120
        assertEquals(-7, Raster.verschiebung(107, 0, 20)); // 107 -> 100
    }

    @Test
    void ziehenRastetEinUndNeueElementeAuch() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        DocumentController c = new DocumentController(d);
        c.setRaster(20);
        Node n = c.elementHinzufuegen("class", "A", 33, 51);
        assertEquals(40, n.getX());
        assertEquals(60, n.getY());
        c.zugBeginnen(n);
        c.zugAktualisieren(27, 3);
        c.zugAbschliessen();
        assertEquals(60, n.getX());
        assertEquals(60, n.getY());
        double rechts = n.getX() + n.getW();
        c.groesseBeginnen(n);
        c.zugAktualisieren(13, 0);
        c.zugAbschliessen();
        assertEquals(0, (n.getX() + n.getW()) % 20, 0.001, "rechte Kante auf dem Raster");
        assertTrue(n.getX() + n.getW() >= rechts);
    }

    @Test
    void ohneRasterBleibtAllesGenau() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        DocumentController c = new DocumentController(d);
        Node n = c.elementHinzufuegen("class", "A", 33, 51);
        assertEquals(33, n.getX());
        c.zugBeginnen(n);
        c.zugAktualisieren(1, 1);
        c.zugAbschliessen();
        assertEquals(34, n.getX());
    }
}