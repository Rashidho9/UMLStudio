package com.rashid.umlstudio.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Punkt 16: Rechnen der Übersichtskarte und Fehlertexte. */
class MiniKarteTest {

    @Test
    void massstabPasstDiagrammEin() {
        assertEquals(0.1, MiniKarte.massstab(2000, 1000, 200, 200), 1e-9);
        assertEquals(1, MiniKarte.massstab(100, 100, 200, 200), 1e-9); // nie vergrößern
        assertEquals(1, MiniKarte.massstab(0, 0, 200, 200), 1e-9);
    }

    @Test
    void ausschnittMitZoom() {
        // Zoom 200 %: 800 Pixel Fenster = 400 Diagramm-Einheiten, Maßstab 0,1 = 40 Karten-Pixel
        MiniKarte.Rahmen r = MiniKarte.ausschnitt(1000, 0, 800, 600, 2.0, 0.1);
        assertEquals(50, r.x(), 1e-9);
        assertEquals(40, r.w(), 1e-9);
        assertEquals(30, r.h(), 1e-9);
    }

    @Test
    void klickZentriertAnsicht() {
        // Kartenpunkt (50, 30) bei Maßstab 0,1 = Diagramm (500, 300); Zoom 1
        assertArrayEquals(new double[] { 100, 0 },
                MiniKarte.zielScroll(50, 30, 800, 600, 1.0, 0.1), 1e-9);
    }

    @Test
    void fehlerTextKurzUndVerstaendlich() {
        assertEquals("kaputt (IllegalStateException)",
                FehlerText.kurz(new IllegalStateException("kaputt")));
        // Ohne eigene Meldung zählt die Ursache
        assertEquals("innen (IOException)",
                FehlerText.kurz(new RuntimeException(null, new java.io.IOException("innen"))));
        assertTrue(FehlerText.kurz(new NullPointerException()).startsWith("Unerwarteter Fehler"));
        assertEquals("Unbekannter Fehler.", FehlerText.kurz(null));
    }
}