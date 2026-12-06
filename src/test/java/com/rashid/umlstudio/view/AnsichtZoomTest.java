package com.rashid.umlstudio.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.export.ExportBereich;
import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Node;

/** Tests für die Zoom-Rechnung, unabhängig von der Oberfläche. */
class AnsichtZoomTest {

    private static final double GENAU = 0.0001;

    @Test
    void begrenzenHaeltMinUndMax() {
        assertEquals(AnsichtZoom.MIN, AnsichtZoom.begrenzen(0.01), GENAU);
        assertEquals(AnsichtZoom.MAX, AnsichtZoom.begrenzen(9), GENAU);
        assertEquals(1.0, AnsichtZoom.begrenzen(1.0), GENAU);
        assertEquals(AnsichtZoom.NORMAL, AnsichtZoom.begrenzen(Double.NaN), GENAU);
        assertEquals(AnsichtZoom.NORMAL, AnsichtZoom.begrenzen(Double.POSITIVE_INFINITY), GENAU);
    }

    @Test
    void menueSchrittWirdBegrenzt() {
        assertEquals(1.25, AnsichtZoom.vergroessern(1.0), GENAU);
        assertEquals(AnsichtZoom.MAX, AnsichtZoom.vergroessern(AnsichtZoom.MAX), GENAU);
        assertEquals(0.8, AnsichtZoom.verkleinern(1.0), GENAU);
        assertEquals(AnsichtZoom.MIN, AnsichtZoom.verkleinern(AnsichtZoom.MIN), GENAU);
    }

    @Test
    void mausradVergroessertUndVerkleinert() {
        assertEquals(1.10, AnsichtZoom.radFaktor(1.0, 40), GENAU);
        assertEquals(1.0 / 1.10, AnsichtZoom.radFaktor(1.0, -40), GENAU);
        assertEquals(1.0, AnsichtZoom.radFaktor(1.0, 0), GENAU);
        assertEquals(AnsichtZoom.MAX, AnsichtZoom.radFaktor(AnsichtZoom.MAX, 40), GENAU);
        assertEquals(AnsichtZoom.MIN, AnsichtZoom.radFaktor(AnsichtZoom.MIN, -40), GENAU);
    }

    @Test
    void koordinateHinUndZurueck() {
        assertEquals(100, AnsichtZoom.nachDiagramm(200, 2.0), GENAU);
        assertEquals(200, AnsichtZoom.nachCanvas(100, 2.0), GENAU);
        assertEquals(50, AnsichtZoom.nachDiagramm(25, 0.5), GENAU);
        // 400 % wird auf 4.0 begrenzt, 80 / 4 = 20
        assertEquals(20, AnsichtZoom.nachDiagramm(80, 8.0), GENAU);
    }

    @Test
    void zoomUmPunktLaesstMausUeberDemGleichenDiagrammpunkt() {
        // Zoom 1, Maus auf Canvas 150, Scroll 50 → Maus im Fenster = 100, Diagramm = 150
        double zoomAlt = 1.0;
        double canvasX = 150;
        double scrollX = 50;
        double diagramm = AnsichtZoom.nachDiagramm(canvasX, zoomAlt);
        assertEquals(150, diagramm, GENAU);
        double mausImFenster = canvasX - scrollX;

        double zoomNeu = 2.0;
        double scrollNeu = AnsichtZoom.scrollNachZoom(diagramm, zoomNeu, mausImFenster);
        assertEquals(200, scrollNeu, GENAU);

        double canvasNeu = AnsichtZoom.nachCanvas(diagramm, zoomNeu);
        assertEquals(300, canvasNeu, GENAU);
        assertEquals(mausImFenster, canvasNeu - scrollNeu, GENAU);
    }

    @Test
    void einpassenWaehltDenEngerenFaktorUndBegrenzt() {
        assertEquals(0.5, AnsichtZoom.einpassen(1000, 500, 500, 500), GENAU);
        assertEquals(AnsichtZoom.MAX, AnsichtZoom.einpassen(100, 100, 800, 800), GENAU);
        assertEquals(AnsichtZoom.NORMAL, AnsichtZoom.einpassen(0, 100, 200, 200), GENAU);
        assertEquals(AnsichtZoom.NORMAL, AnsichtZoom.einpassen(100, 100, 0, 200), GENAU);
    }

    @Test
    void einpassenNutztDenElementRahmenMitRand() {
        Diagram d = new Diagram("class", "Gross");
        d.addNode(new Node("class", "A", 0, 0));      // 100 x 60
        d.addNode(new Node("class", "B", 800, 600));  // bis 900 x 660
        ExportBereich b = ExportBereich.berechnen(d, AnsichtZoom.EINPASS_RAND);
        // 0-40 bis 900+40 → 980 breit, 0-40 bis 660+40 → 740 hoch
        assertEquals(-40, b.x(), GENAU);
        assertEquals(980, b.breite(), GENAU);
        assertEquals(740, b.hoehe(), GENAU);
        double zoom = AnsichtZoom.einpassen(b.breite(), b.hoehe(), 490, 370);
        assertEquals(0.5, zoom, GENAU);
    }

    @Test
    void einpassScrollZentriertDenBereich() {
        // Bereich 0..200, Zoom 1, Fenster 400 → Scroll = 0 - (400-200)/2 = -100,
        // später durch scrollWert auf 0 begrenzt, wenn der Inhalt nicht größer ist.
        assertEquals(-100, AnsichtZoom.einpassScroll(0, 200, 1.0, 400), GENAU);
        // Bereich 100..300 (Maß 200), Zoom 2 → Canvas 200..600, Fenster 200
        // scroll = 200 - (200 - 400)/2 = 200 - (-100) = 300
        assertEquals(300, AnsichtZoom.einpassScroll(100, 200, 2.0, 200), GENAU);
    }

    @Test
    void scrollWertIstAnteilUndWirdBegrenzt() {
        assertEquals(0.5, AnsichtZoom.scrollWert(100, 300, 100), GENAU);
        assertEquals(0.0, AnsichtZoom.scrollWert(-20, 300, 100), GENAU);
        assertEquals(1.0, AnsichtZoom.scrollWert(999, 300, 100), GENAU);
        assertEquals(0.0, AnsichtZoom.scrollWert(50, 100, 200), GENAU);
    }

    @Test
    void prozentTextIstGanzzahlig() {
        assertEquals("100 %", AnsichtZoom.prozentText(1.0));
        assertEquals("10 %", AnsichtZoom.prozentText(0.10));
        assertEquals("400 %", AnsichtZoom.prozentText(4.0));
        assertEquals("125 %", AnsichtZoom.prozentText(1.25));
        assertEquals("10 %", AnsichtZoom.prozentText(0.01));
    }

    @Test
    void verschiebenAendertNurDenAusschnitt() {
        // Ziehen um 40 Pixel nach rechts zeigt Inhalt weiter links.
        double start = 80;
        double neu = start - 40;
        assertEquals(0.2, AnsichtZoom.scrollWert(neu, 300, 100), GENAU);
        assertTrue(AnsichtZoom.scrollWert(neu, 300, 100)
                < AnsichtZoom.scrollWert(start, 300, 100));
    }
}