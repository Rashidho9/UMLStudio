package com.rashid.umlstudio.view;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.Catalog;

/** NEU Schritt 12: Prüft das Anklicken von Verbindungen. */
class GeometrieVerbindungTest {

    @Test
    void abstandZurStrecke() {
        assertEquals(5, Geometrie.abstandZurStrecke(50, 5, 0, 0, 100, 0), 0.001);
        // Hinter dem Endpunkt zählt der Abstand zum Endpunkt.
        assertEquals(10, Geometrie.abstandZurStrecke(110, 0, 0, 0, 100, 0), 0.001);
        // Strecke ohne Länge
        assertEquals(5, Geometrie.abstandZurStrecke(3, 4, 0, 0, 0, 0), 0.001);
    }

    @Test
    void verbindungWirdGetroffenUndDanebenNicht() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "D");
        Node a = Catalog.neuesElement("class", "class", "A", 0, 0);
        Node b = Catalog.neuesElement("class", "class", "B", 400, 0);
        d.addNode(a);
        d.addNode(b);
        Edge kante = new Edge("association", a.getId(), b.getId());
        d.addEdge(kante);

        // Beide Elemente sind gleich hoch: die Linie verläuft waagerecht auf Höhe der Mitte.
        double mitteY = a.getY() + a.getH() / 2;
        double zwischenX = (a.getX() + a.getW() + b.getX()) / 2;
        assertSame(kante, Geometrie.verbindungTreffer(d, zwischenX, mitteY + 3));
        assertNull(Geometrie.verbindungTreffer(d, zwischenX, mitteY + 40));
    }
}