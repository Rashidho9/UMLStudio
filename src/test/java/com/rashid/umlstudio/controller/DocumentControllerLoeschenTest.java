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

/**
 * NEU Schritt 12: Prüft das Löschen von Elementen und Verbindungen
 * mit Undo und Redo – ganz ohne JavaFX.
 */
class DocumentControllerLoeschenTest {

    private DocumentController controller;
    private Diagram diagram;
    private Node a;
    private Node b;
    private Node c;
    private Edge ab;
    private Edge bc;

    /** Baut A – B – C mit zwei Verbindungen auf (A→B und B→C). */
    @BeforeEach
    void aufbauen() {
        diagram = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "D");
        controller = new DocumentController(diagram);
        a = controller.elementHinzufuegen("class", "A", 0, 0);
        b = controller.elementHinzufuegen("class", "B", 300, 0);
        c = controller.elementHinzufuegen("class", "C", 600, 0);
        assertTrue(controller.verbindungHinzufuegen("association", a, b));
        assertTrue(controller.verbindungHinzufuegen("generalization", b, c));
        ab = diagram.getEdges().get(0);
        bc = diagram.getEdges().get(1);
    }

    @Test
    void elementLoeschenEntferntAuchVerbindungen() {
        controller.auswaehlen(b);
        assertTrue(controller.loeschen());
        assertEquals(List.of(a, c), diagram.getNodes());
        assertTrue(diagram.getEdges().isEmpty());
        assertTrue(controller.getAusgewaehlt().isEmpty());
        assertFalse(controller.kannLoeschen());
    }

    @Test
    void undoStelltAllesMitGleichenIdsUndReihenfolgeWiederHer() {
        String idB = b.getId();
        controller.auswaehlen(b);
        controller.loeschen();
        controller.rueckgaengig();

        assertEquals(List.of(a, b, c), diagram.getNodes());
        assertEquals(List.of(ab, bc), diagram.getEdges());
        assertSame(b, diagram.getNodes().get(1));
        assertSame(ab, diagram.getEdges().get(0));
        assertEquals(idB, diagram.getNodes().get(1).getId());
        assertEquals(300, b.getX(), 0.001);
        assertEquals(idB, controller.getAusgewaehlt().orElseThrow().getId());
    }

    @Test
    void redoLoeschtErneut() {
        controller.auswaehlen(b);
        controller.loeschen();
        controller.rueckgaengig();
        controller.wiederholen();
        assertEquals(List.of(a, c), diagram.getNodes());
        assertTrue(diagram.getEdges().isEmpty());
        assertTrue(controller.getAusgewaehlt().isEmpty());
        // Und noch einmal zurück: alles wieder da.
        controller.rueckgaengig();
        assertEquals(3, diagram.getNodes().size());
        assertEquals(2, diagram.getEdges().size());
    }

    @Test
    void loeschenIstGenauEinUndoSchritt() {
        int vorher = controller.getHistory().undoAnzahl();
        controller.auswaehlen(b);
        controller.loeschen();
        assertEquals(vorher + 1, controller.getHistory().undoAnzahl());
    }

    @Test
    void nurVerbindungLoeschen() {
        controller.verbindungAuswaehlen(ab);
        assertSame(ab, controller.getAusgewaehlteVerbindung().orElseThrow());
        assertTrue(controller.loeschen());
        assertEquals(List.of(a, b, c), diagram.getNodes());
        assertEquals(List.of(bc), diagram.getEdges());
        assertTrue(controller.getAusgewaehlteVerbindung().isEmpty());

        controller.rueckgaengig();
        assertEquals(List.of(ab, bc), diagram.getEdges());
        assertSame(ab, controller.getAusgewaehlteVerbindung().orElseThrow());

        controller.wiederholen();
        assertEquals(List.of(bc), diagram.getEdges());
    }

    @Test
    void ohneAuswahlPassiertNichts() {
        controller.auswaehlen(null);
        int undo = controller.getHistory().undoAnzahl();
        long version = controller.getVersion();
        assertFalse(controller.kannLoeschen());
        assertFalse(controller.loeschen());
        assertEquals(undo, controller.getHistory().undoAnzahl());
        assertEquals(version, controller.getVersion());
        assertEquals(3, diagram.getNodes().size());
        assertEquals(2, diagram.getEdges().size());
    }

    @Test
    void andereElementeBleibenUnveraendert() {
        KlassenInhalt.setzen(a, List.of("- name: String"), List.of("+ getName(): String"));
        double[] rechteckA = a.rect();
        double[] rechteckC = c.rect();
        controller.auswaehlen(c);
        controller.loeschen();

        assertSame(a, diagram.getNodes().get(0));
        assertSame(b, diagram.getNodes().get(1));
        assertArrayEquals(rechteckA, a.rect(), 0.001);
        assertEquals("A", a.getName());
        assertEquals(List.of("- name: String"), KlassenInhalt.attribute(a));
        assertEquals(List.of(ab), diagram.getEdges());

        controller.rueckgaengig();
        assertArrayEquals(rechteckC, c.rect(), 0.001);
    }

    @Test
    void paketLoeschenEntferntKinderUndDerenVerbindungen() {
        Node paket = controller.elementHinzufuegen("package", "p", 0, 300);
        Node kind = controller.elementHinzufuegen("class", "K", 20, 340);
        kind.setParentId(paket.getId());
        assertTrue(controller.verbindungHinzufuegen("dependency", a, kind));
        Edge zumKind = diagram.getEdges().get(2);

        controller.auswaehlen(paket);
        controller.loeschen();
        assertEquals(List.of(a, b, c), diagram.getNodes());
        assertEquals(List.of(ab, bc), diagram.getEdges());

        controller.rueckgaengig();
        assertEquals(List.of(a, b, c, paket, kind), diagram.getNodes());
        assertEquals(List.of(ab, bc, zumKind), diagram.getEdges());
        assertEquals(paket.getId(), kind.getParentId());
    }

    @Test
    void loeschenErhoehtVersionUndUndoAuch() {
        long start = controller.getVersion();
        controller.auswaehlen(a);
        controller.loeschen();
        assertEquals(start + 1, controller.getVersion());
        controller.rueckgaengig();
        assertEquals(start + 2, controller.getVersion());
    }

    @Test
    void elementauswahlHatVorrangVorVerbindung() {
        controller.verbindungAuswaehlen(ab);
        assertTrue(controller.getAusgewaehlt().isEmpty());
        controller.auswaehlen(c);
        assertTrue(controller.getAusgewaehlteVerbindung().isEmpty());
        controller.loeschen();
        // c und bc sind weg, ab bleibt erhalten.
        assertEquals(List.of(ab), diagram.getEdges());
    }
}