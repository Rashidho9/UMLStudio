package com.rashid.umlstudio.view;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.Catalog;
import com.rashid.umlstudio.model.catalog.NodeKind;

/** Punkt 3: Kontextmenü und Hilfe-Texte. */
class KontextMenuePlanTest {

    private static final List<NodeKind> ARTEN =
            Catalog.typ(Catalog.KLASSENDIAGRAMM).orElseThrow().nodeKinds();

    @Test
    void leereFlaecheBietetNeueElemente() {
        var liste = KontextMenuePlan.eintraege(ARTEN, null, null);
        long neu = liste.stream().filter(e -> e.aktion() == KontextMenuePlan.Aktion.NEU_ELEMENT).count();
        assertEquals(ARTEN.size(), neu);
        assertTrue(liste.stream().anyMatch(e -> "class".equals(e.art())));
        assertEquals(KontextMenuePlan.Aktion.HILFE, liste.get(liste.size() - 1).aktion());
    }

    @Test
    void klasseBietetLoeschenUndAbstrakt() {
        Node k = Catalog.neuesElement("class", "class", "Kunde", 0, 0);
        var liste = KontextMenuePlan.eintraege(ARTEN, k, null);
        assertEquals(KontextMenuePlan.Aktion.LOESCHEN, liste.get(0).aktion());
        assertTrue(liste.get(0).text().contains("Kunde"));
        assertTrue(liste.stream().anyMatch(e -> e.aktion() == KontextMenuePlan.Aktion.ABSTRAKT));
        assertTrue(liste.stream().noneMatch(e -> e.aktion() == KontextMenuePlan.Aktion.NEU_ELEMENT));
    }

    @Test
    void notizHatKeinAbstrakt() {
        Node n = Catalog.neuesElement("class", "note", "Hinweis", 0, 0);
        var liste = KontextMenuePlan.eintraege(ARTEN, n, null);
        assertTrue(liste.stream().noneMatch(e -> e.aktion() == KontextMenuePlan.Aktion.ABSTRAKT));
    }

    @Test
    void linieBietetLoeschen() {
        Edge e = new Edge("association", "a", "b");
        var liste = KontextMenuePlan.eintraege(ARTEN, null, e);
        assertEquals("Linie löschen (Entf)", liste.get(0).text());
    }

    @Test
    void hilfeTexteSindVollstaendig() {
        assertTrue(Hilfe.tastenText().contains("F1"));
        assertTrue(Hilfe.tastenText().contains("Strg+Z"));
        assertTrue(Hilfe.HANDBUCH.contains("name: Typ"));
        assertTrue(Hilfe.WILLKOMMEN.contains("Rechtsklick"));
    }
}