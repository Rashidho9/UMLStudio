package com.rashid.umlstudio.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.controller.DocumentController;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Punkt 6: automatisches Anordnen. */
class AutoLayoutTest {

    private static Node element(Diagram d, String kind, String name) {
        Node n = Catalog.neuesElement(Catalog.KLASSENDIAGRAMM, kind, name, 500, 500); // alle übereinander
        d.addNode(n);
        return n;
    }

    private static boolean ueberlappen(Node a, Node b) {
        return a.getX() < b.getX() + b.getW() && b.getX() < a.getX() + a.getW()
                && a.getY() < b.getY() + b.getH() && b.getY() < a.getY() + a.getH();
    }

    @Test
    void oberklasseStehtUeberUnterklassenOhneUeberlappung() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        Node person = element(d, "class", "Person");
        Node kunde = element(d, "class", "Kunde");
        Node mitarbeiter = element(d, "class", "Mitarbeiter");
        Node zahlbar = element(d, "interface", "Zahlbar");
        Node chef = element(d, "class", "Chef");
        d.addEdge(new Edge("generalization", kunde.getId(), person.getId()));
        d.addEdge(new Edge("generalization", mitarbeiter.getId(), person.getId()));
        d.addEdge(new Edge("realization", kunde.getId(), zahlbar.getId()));
        d.addEdge(new Edge("generalization", chef.getId(), mitarbeiter.getId()));

        AutoLayout.anordnen(d);

        assertTrue(person.getY() + person.getH() <= kunde.getY());
        assertTrue(zahlbar.getY() + zahlbar.getH() <= kunde.getY());
        assertTrue(mitarbeiter.getY() + mitarbeiter.getH() <= chef.getY());
        List<Node> alle = d.getNodes();
        for (int i = 0; i < alle.size(); i++) {
            for (int j = i + 1; j < alle.size(); j++) {
                assertFalse(ueberlappen(alle.get(i), alle.get(j)), alle.get(i) + " / " + alle.get(j));
            }
        }
        assertTrue(alle.stream().allMatch(n -> n.getX() >= AutoLayout.RAND && n.getY() >= AutoLayout.RAND));
    }

    @Test
    void breiteSchichtWirdUmgebrochen() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        for (int i = 0; i < 12; i++) {
            element(d, "class", "K" + i);
        }
        AutoLayout.anordnen(d);
        long reihen = d.getNodes().stream().mapToDouble(Node::getY).distinct().count();
        assertEquals(3, reihen); // 5 + 5 + 2
    }

    @Test
    void paketUmschliesstSeinenInhalt() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        Node paket = element(d, "package", "shop");
        Node a = element(d, "class", "A");
        Node b = element(d, "class", "B");
        Node draussen = element(d, "class", "Draussen");
        a.setParentId(paket.getId());
        b.setParentId(paket.getId());
        AutoLayout.anordnen(d);
        for (Node k : List.of(a, b)) {
            assertTrue(k.getX() >= paket.getX() && k.getX() + k.getW() <= paket.getX() + paket.getW(), k.toString());
            assertTrue(k.getY() >= paket.getY() && k.getY() + k.getH() <= paket.getY() + paket.getH(), k.toString());
        }
        assertFalse(ueberlappen(paket, draussen));
        assertFalse(ueberlappen(a, b));
    }

    @Test
    void zyklusHaengtNicht() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        Node a = element(d, "class", "A");
        Node b = element(d, "class", "B");
        d.addEdge(new Edge("generalization", a.getId(), b.getId()));
        d.addEdge(new Edge("generalization", b.getId(), a.getId()));
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(2), () -> AutoLayout.anordnen(d));
        assertFalse(ueberlappen(a, b));
    }

    @Test
    void neuAnordnenIstEinUndoSchritt() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        Node a = element(d, "class", "A");
        Node b = element(d, "class", "B");
        DocumentController c = new DocumentController(d);
        assertTrue(c.neuAnordnen());
        double ax = a.getX();
        assertNotEquals(500, ax);
        c.rueckgaengig();
        assertEquals(500, a.getX());
        assertEquals(500, b.getX());
        c.wiederholen();
        assertEquals(ax, a.getX());
        assertFalse(c.neuAnordnen(), "zweimal anordnen ändert nichts mehr");
    }
}