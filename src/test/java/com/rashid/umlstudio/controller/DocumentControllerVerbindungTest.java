package com.rashid.umlstudio.controller;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rashid.umlstudio.code.DiagrammLeser;
import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.Project;
import com.rashid.umlstudio.model.VerbindungsDaten;
import com.rashid.umlstudio.model.catalog.Catalog;
import com.rashid.umlstudio.persistence.ProjectStore;
import com.rashid.umlstudio.view.Geometrie;

/** NEU (UML-Code-Abgleich): Verbindungseigenschaften, abstrakt und Java-Namen über den Controller. */
class DocumentControllerVerbindungTest {

    @TempDir
    Path temp;

    private Diagram diagram;
    private DocumentController controller;
    private Node kurs;
    private Node termin;
    private Edge kante;

    @BeforeEach
    void aufbauen() {
        diagram = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "D");
        controller = new DocumentController(diagram);
        kurs = controller.elementHinzufuegen("class", "Kurs", 10, 10);
        termin = controller.elementHinzufuegen("class", "Termin", 300, 10);
        controller.verbindungHinzufuegen("composition", kurs, termin);
        kante = diagram.getEdges().get(0);
    }

    @Test
    void verbindungBearbeitenMitUndoUndRedo() {
        long version = controller.getVersion();
        assertNull(controller.verbindungUebernehmen(kante, "hat", "1", "*", "", "termine", "ziel"));
        assertEquals("*", VerbindungsDaten.multZiel(kante));
        assertEquals("termine", VerbindungsDaten.rolleZiel(kante));
        assertEquals("hat", kante.getName());
        assertTrue(controller.getVersion() > version);
        assertEquals(kante, controller.getAusgewaehlteVerbindung().orElseThrow());

        controller.rueckgaengig();
        assertEquals("", VerbindungsDaten.multZiel(kante));
        assertEquals("", kante.getName());
        controller.wiederholen();
        assertEquals("*", VerbindungsDaten.multZiel(kante));
    }

    @Test
    void ungueltigeEingabeAendertNichts() {
        int undo = controller.getHistory().undoAnzahl();
        assertNotNull(controller.verbindungUebernehmen(kante, "", "", "viele", "", "", ""));
        assertNotNull(controller.verbindungUebernehmen(kante, "", "", "*", "", "meine termine", ""));
        assertEquals("", VerbindungsDaten.multZiel(kante));
        assertEquals(undo, controller.getHistory().undoAnzahl());
    }

    @Test
    void ohneAenderungKeinUndoSchritt() {
        int undo = controller.getHistory().undoAnzahl();
        assertNull(controller.verbindungUebernehmen(kante, "", "", "", "", "", ""));
        assertEquals(undo, controller.getHistory().undoAnzahl());
    }

    @Test
    void abstraktSetzenUndRueckgaengig() {
        double hoehe = kurs.getH();
        controller.abstraktSetzen(kurs, true);
        assertTrue(KlassenInhalt.istAbstrakt(kurs));
        assertTrue(kurs.getH() >= hoehe);
        controller.rueckgaengig();
        assertFalse(KlassenInhalt.istAbstrakt(kurs));
        assertEquals(hoehe, kurs.getH());
    }

    @Test
    void schnittstelleKannNichtAbstraktWerden() {
        Node s = controller.elementHinzufuegen("interface", "Zahlbar", 10, 300);
        int undo = controller.getHistory().undoAnzahl();
        controller.abstraktSetzen(s, true);
        assertFalse(KlassenInhalt.istAbstrakt(s));
        assertEquals(undo, controller.getHistory().undoAnzahl());
    }

    @Test
    void javaNamenMerkenZaehltAlsAenderung() {
        long version = controller.getVersion();
        controller.javaNamenMerken(Map.of(kurs.getId(), "schule.Kurs"));
        assertEquals("schule.Kurs", kurs.getProps().get(DiagrammLeser.JAVA_KLASSE));
        assertTrue(controller.getVersion() > version);
        long danach = controller.getVersion();
        controller.javaNamenMerken(Map.of(kurs.getId(), "schule.Kurs"));
        assertEquals(danach, controller.getVersion(), "gleicher Name ist keine Änderung");
    }

    @Test
    void verbindungsdatenBleibenBeimSpeichernErhalten() throws Exception {
        controller.verbindungUebernehmen(kante, "", "1", "1..*", "kurs", "termine", "beide");
        controller.abstraktSetzen(kurs, true);
        Project p = new Project("P");
        p.addDiagram(diagram);
        Path datei = ProjectStore.speichern(p, temp.resolve("test.umls"));
        Diagram geladen = ProjectStore.laden(datei).getDiagrams().get(0);
        Edge e = geladen.getEdges().get(0);
        assertEquals("1..*", VerbindungsDaten.multZiel(e));
        assertEquals("kurs", VerbindungsDaten.rolleQuelle(e));
        assertEquals("beide", VerbindungsDaten.richtung(e));
        Node k = geladen.node(kurs.getId()).orElseThrow();
        assertTrue(KlassenInhalt.istAbstrakt(k));
    }

    @Test
    void beschriftungLiegtNebenDemLinienende() {
        double[] p = Geometrie.endBeschriftung(new double[] { 0, 0 }, new double[] { 100, 0 }, 10);
        assertEquals(22, p[0], 0.001);
        assertEquals(10, p[1], 0.001);
    }
}