package com.rashid.umlstudio.view;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Punkt 9: Klassensuche. */
class KlassenSucheTest {

    private static Node k(Diagram d, String name, List<String> attr) {
        Node n = Catalog.neuesElement(Catalog.KLASSENDIAGRAMM, "class", name, 0, 0);
        KlassenInhalt.setzen(n, attr, List.of());
        d.addNode(n);
        return n;
    }

    @Test
    void besteTrefferZuerst() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        Node stamm = k(d, "Stammkunde", List.of());
        Node kunde = k(d, "Kunde", List.of());
        Node kundenKarte = k(d, "KundenKarte", List.of());
        Node rechnung = k(d, "Rechnung", List.of("- kunde: Kunde"));
        k(d, "Artikel", List.of());
        var t = KlassenSuche.suchen(d, "kunde");
        assertEquals(List.of(kunde, kundenKarte, stamm, rechnung), t.stream().map(KlassenSuche.Treffer::element).toList());
        assertTrue(t.get(3).grund().startsWith("Attribut"));
    }

    @Test
    void leerUndNichtGefunden() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        k(d, "Kunde", List.of());
        assertTrue(KlassenSuche.suchen(d, "  ").isEmpty());
        assertTrue(KlassenSuche.suchen(d, "xyz").isEmpty());
    }

    @Test
    void naechsterSpringtZumAnfang() {
        assertEquals(0, KlassenSuche.naechster(-1, 3));
        assertEquals(2, KlassenSuche.naechster(1, 3));
        assertEquals(0, KlassenSuche.naechster(2, 3));
        assertEquals(-1, KlassenSuche.naechster(0, 0));
    }
}