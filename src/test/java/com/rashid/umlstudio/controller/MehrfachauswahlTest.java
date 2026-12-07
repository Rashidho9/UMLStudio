package com.rashid.umlstudio.controller;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Punkt 8: Mehrfachauswahl, Ausrichten, Kopieren/Einfügen, Größe ziehen. */
class MehrfachauswahlTest {

    private Diagram d;
    private DocumentController c;
    private Node a;
    private Node b;
    private Node x;

    @BeforeEach
    void aufbauen() {
        d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        c = new DocumentController(d);
        a = c.elementHinzufuegen("class", "A", 100, 100);
        b = c.elementHinzufuegen("class", "B", 400, 160);
        x = c.elementHinzufuegen("class", "X", 900, 900);
        KlassenInhalt.setzen(a, List.of("- name: String"), List.of());
        d.addEdge(new Edge("association", a.getId(), b.getId()));
        d.addEdge(new Edge("association", a.getId(), x.getId()));
        c.auswaehlen(null);
    }

    @Test
    void strgKlickUndRahmen() {
        c.auswahlUmschalten(a);
        c.auswahlUmschalten(b);
        assertEquals(List.of(a, b), c.getMehrfachauswahl());
        c.auswahlUmschalten(a);
        assertEquals(List.of(b), c.getMehrfachauswahl());
        c.rahmenAuswaehlen(0, 0, 700, 400, false);
        assertEquals(2, c.getMehrfachauswahl().size());
        assertFalse(c.istAusgewaehlt(x));
        c.alleAuswaehlen();
        assertEquals(3, c.getMehrfachauswahl().size());
        c.auswaehlen(x);
        assertEquals(List.of(x), c.getMehrfachauswahl());
    }

    @Test
    void ganzeAuswahlZiehenIstEinSchritt() {
        c.rahmenAuswaehlen(0, 0, 700, 400, false);
        c.zugBeginnen(b);
        c.zugAktualisieren(10, 20);
        c.zugAbschliessen();
        assertEquals(110, a.getX());
        assertEquals(410, b.getX());
        assertEquals(900, x.getX());
        c.rueckgaengig();
        assertEquals(100, a.getX());
        assertEquals(400, b.getX());
        assertEquals(2, c.getMehrfachauswahl().size(), "Auswahl bleibt nach Undo");
    }

    @Test
    void ausrichtenUndVerteilen() {
        c.alleAuswaehlen();
        assertTrue(c.ausrichten(DocumentController.Ausrichtung.LINKS));
        assertEquals(100, b.getX());
        assertEquals(100, x.getX());
        c.rueckgaengig();
        assertEquals(400, b.getX());
        assertTrue(c.ausrichten(DocumentController.Ausrichtung.OBEN));
        assertEquals(100, x.getY());
        c.rueckgaengig();
        assertTrue(c.ausrichten(DocumentController.Ausrichtung.VERTEILEN_WAAGRECHT));
        double luecke1 = b.getX() - (a.getX() + a.getW());
        double luecke2 = x.getX() - (b.getX() + b.getW());
        assertEquals(luecke1, luecke2, 0.001);
        c.auswaehlen(a);
        assertFalse(c.ausrichten(DocumentController.Ausrichtung.LINKS), "ein Element: nichts zu tun");
    }

    @Test
    void kopierenUndEinfuegenMitLinienUndUndo() {
        Zwischenablage ablage = new Zwischenablage();
        c.auswahlUmschalten(a);
        c.auswahlUmschalten(b);
        assertEquals(2, c.kopieren(ablage));
        int knotenVorher = d.getNodes().size();
        int kantenVorher = d.getEdges().size();
        assertEquals(2, c.einfuegen(ablage, Double.NaN, Double.NaN));
        assertEquals(knotenVorher + 2, d.getNodes().size());
        assertEquals(kantenVorher + 1, d.getEdges().size(), "nur die Linie A-B wird mitkopiert");
        List<Node> neu = c.getMehrfachauswahl();
        assertEquals(2, neu.size());
        Node kopieA = neu.get(0);
        assertNotEquals(a.getId(), kopieA.getId());
        assertEquals("A", kopieA.getName());
        assertEquals(a.getX() + Zwischenablage.VERSATZ, kopieA.getX());
        assertEquals(List.of("- name: String"), KlassenInhalt.attribute(kopieA));
        KlassenInhalt.setzen(a, List.of("- geaendert: int"), List.of());
        assertEquals(List.of("- name: String"), KlassenInhalt.attribute(kopieA), "tiefe Kopie");
        c.rueckgaengig();
        assertEquals(knotenVorher, d.getNodes().size());
        assertEquals(kantenVorher, d.getEdges().size());
        c.einfuegen(ablage, 1000, 50);
        assertEquals(1000, c.getMehrfachauswahl().get(0).getX(), "Einfügen an der Mausposition");
    }

    @Test
    void paketWirdMitInhaltKopiert() {
        Node paket = c.elementHinzufuegen("package", "shop", 50, 50);
        a.setParentId(paket.getId());
        c.auswaehlen(paket);
        Zwischenablage ablage = new Zwischenablage();
        assertEquals(2, c.kopieren(ablage));
        c.einfuegen(ablage, Double.NaN, Double.NaN);
        List<Node> neu = c.getMehrfachauswahl();
        Node neuesPaket = neu.stream().filter(n -> n.getKind().equals("package")).findFirst().orElseThrow();
        Node neuesA = neu.stream().filter(n -> n.getName().equals("A")).findFirst().orElseThrow();
        assertEquals(neuesPaket.getId(), neuesA.getParentId());
    }

    @Test
    void mehrereLoeschenIstEinSchritt() {
        c.alleAuswaehlen();
        assertTrue(c.loeschen());
        assertTrue(d.getNodes().isEmpty());
        assertTrue(d.getEdges().isEmpty());
        c.rueckgaengig();
        assertEquals(3, d.getNodes().size());
        assertEquals(2, d.getEdges().size());
    }

    @Test
    void groesseZiehenMitMindestgroesse() {
        double w = a.getW();
        c.groesseBeginnen(a);
        c.zugAktualisieren(50, 30);
        c.zugAbschliessen();
        assertEquals(w + 50, a.getW());
        c.groesseBeginnen(a);
        c.zugAktualisieren(-1000, -1000);
        c.zugAbschliessen();
        assertTrue(a.getW() >= 40 && a.getH() >= 30);
        c.rueckgaengig();
        c.rueckgaengig();
        assertEquals(w, a.getW());
    }
}