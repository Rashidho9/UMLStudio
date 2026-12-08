package com.rashid.umlstudio.view.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.model.catalog.Catalog;
import com.rashid.umlstudio.model.catalog.DiagramType;

/** Oberfläche 1A: Werkzeugleiste, Überlauf, Palette und Symbole ohne Fenster testen. */
class OberflaechePlanTest {

    @Test
    void symbolPfadeSindGueltig() {
        for (Symbol s : Symbol.values()) {
            assertTrue(s.pfad().startsWith("M"), s + " muss mit M beginnen");
            assertTrue(s.pfad().matches("[MmLlHhVvCcSsQqTtAaZz0-9 .,\\-]+"), s + " hat ungültige Zeichen");
        }
    }

    @Test
    void leisteHatEindeutigeIdsUndTooltipsMitKuerzel() {
        Set<String> ids = new HashSet<>();
        for (LeistenPlan.Knopf k : LeistenPlan.KNOEPFE) {
            assertTrue(ids.add(k.id()), "doppelte id " + k.id());
            assertFalse(k.tooltip().isBlank());
        }
        assertEquals("Speichern (Strg+S)", LeistenPlan.KNOEPFE.get(2).tooltip());
        assertEquals("Diagramm prüfen", LeistenPlan.KNOEPFE.stream()
                .filter(k -> k.id().equals(LeistenPlan.PRUEFEN)).findFirst().orElseThrow().tooltip());
        // nur die häufigsten Aktionen: höchstens 12 Knöpfe
        assertTrue(LeistenPlan.KNOEPFE.size() <= 12);
    }

    @Test
    void ueberlaufAllesPasst() {
        assertEquals(3, Ueberlauf.sichtbar(List.of(30.0, 30.0, 30.0), 4, 98, 30));
        assertEquals(0, Ueberlauf.sichtbar(List.of(), 4, 100, 30));
    }

    @Test
    void ueberlaufLaesstPlatzFuerDenPfeil() {
        // 4 x 30 + 3 x 4 = 132 > 100 -> Platz für » (30) abziehen: 100 - 30 - 4 = 66 -> 2 Knöpfe (64)
        assertEquals(2, Ueberlauf.sichtbar(List.of(30.0, 30.0, 30.0, 30.0), 4, 100, 30));
        assertEquals(0, Ueberlauf.sichtbar(List.of(80.0, 30.0), 4, 60, 30));
    }

    @Test
    void paletteNutztNurBekannteArten() {
        DiagramType typ = Catalog.typ(Catalog.KLASSENDIAGRAMM).orElseThrow();
        Set<String> elemente = new HashSet<>();
        typ.nodeKinds().forEach(k -> elemente.add(k.id()));
        Set<String> linien = new HashSet<>();
        typ.edgeKinds().forEach(k -> linien.add(k.id()));
        for (PalettenPlan.Eintrag e : PalettenPlan.ELEMENTE) {
            assertTrue(elemente.contains(e.art()), e.art());
        }
        for (PalettenPlan.Eintrag e : PalettenPlan.LINIEN) {
            assertTrue(linien.contains(e.art()), e.art());
        }
        // alle Linienarten des Katalogs sind in der Palette
        assertEquals(linien.size(), PalettenPlan.LINIEN.size());
        assertTrue(PalettenPlan.ELEMENTE.stream().anyMatch(PalettenPlan.Eintrag::abstrakt));
        assertEquals("Vererbung", PalettenPlan.linienName("generalization"));
        assertEquals("xyz", PalettenPlan.linienName("xyz"));
    }

    @Test
    void statusTipps() {
        assertTrue(StatusTexte.tipp(new StatusTexte.Lage(false, "generalization", 0, null, false))
                .contains("Esc beendet"));
        assertTrue(StatusTexte.tipp(new StatusTexte.Lage(true, null, 0, null, false)).startsWith("Leeres Diagramm"));
        assertTrue(StatusTexte.tipp(new StatusTexte.Lage(false, null, 1, "Kunde", false)).startsWith("„Kunde“"));
        assertTrue(StatusTexte.tipp(new StatusTexte.Lage(false, null, 3, null, false)).startsWith("3 Elemente"));
        assertTrue(StatusTexte.tipp(new StatusTexte.Lage(false, null, 0, null, true)).startsWith("Linie ausgewählt"));
        assertTrue(StatusTexte.tipp(new StatusTexte.Lage(false, null, 0, null, false)).startsWith("Tipp"));
    }

    @Test
    void zaehlerEinzahlUndMehrzahl() {
        assertEquals("1 Element · 1 Linie", StatusTexte.zaehler(1, 1));
        assertEquals("7 Elemente · 0 Linien", StatusTexte.zaehler(7, 0));
    }
}