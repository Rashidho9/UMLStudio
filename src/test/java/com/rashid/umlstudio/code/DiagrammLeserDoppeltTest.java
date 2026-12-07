package com.rashid.umlstudio.code;

import static com.rashid.umlstudio.code.CodeTestHilfe.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;
import com.rashid.umlstudio.model.catalog.Catalog;
import com.rashid.umlstudio.model.validation.DiagramPruefer;

/** Punkt 1: Linie und gleiches Attribut ergeben nur EIN Feld (kein "kunde2"). */
class DiagrammLeserDoppeltTest {

    private Diagram d;
    private Node rechnung;
    private Node kunde;
    private Node position;

    private void aufbauen(List<String> attributeRechnung) {
        d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Faktura");
        kunde = klasse(d, "class", "Kunde", List.of("- name: String"), List.of());
        position = klasse(d, "class", "Position", List.of("- menge: int"), List.of());
        rechnung = klasse(d, "class", "Rechnung", attributeRechnung, List.of());
        Edge a = linie(d, "association", rechnung, kunde);
        VerbindungsDaten.setzen(a, VerbindungsDaten.MULT_ZIEL, "1");
        VerbindungsDaten.setzen(a, VerbindungsDaten.MULT_QUELLE, "*");
        VerbindungsDaten.setzen(a, VerbindungsDaten.RICHTUNG, VerbindungsDaten.RICHTUNG_ZIEL);
        Edge k = linie(d, "composition", rechnung, position);
        VerbindungsDaten.setzen(k, VerbindungsDaten.MULT_ZIEL, "1..*");
    }

    @Test
    void attributUndLinieWerdenZuEinemFeld() {
        aufbauen(List.of("- nummer: String", "- kunde: Kunde", "- positionen: List<Position>"));
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        KlassenModell k = r.klasse("Rechnung");
        assertNull(k.feld("kunde2"), "kein zweites Feld kunde2");
        assertNull(k.feld("positionListe"), "kein zweites Feld positionListe");
        assertEquals(3, k.getFelder().size());
        KlassenModell.Feld kundeFeld = k.feld("kunde");
        assertTrue(kundeFeld.istBeziehung());
        assertEquals("Kunde", kundeFeld.typ());
        KlassenModell.Feld pos = k.feld("positionen");
        assertEquals("Komposition", pos.umlArt());
        assertEquals("new ArrayList<>()", pos.startwert());
        assertEquals(2, r.hinweise().stream().filter(h -> h.contains("beschreiben dasselbe")).count(),
                r.hinweise().toString());
    }

    @Test
    void erzeugterCodeHatGenauEinKundeFeld() {
        aufbauen(List.of("- kunde: Kunde"));
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        String code = JavaGenerator.quelltext(r.klasse("Rechnung"), r);
        assertEquals(1, code.split("private Kunde ", -1).length - 1, code);
        assertFalse(code.contains("kunde2"), code);
    }

    @Test
    void ohneAttributBleibtEsWieBisher() {
        aufbauen(List.of("- nummer: String"));
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        assertNotNull(r.klasse("Rechnung").feld("kunde"));
        assertNotNull(r.klasse("Rechnung").feld("positionListe"));
        assertTrue(r.hinweise().isEmpty(), r.hinweise().toString());
    }

    @Test
    void anderesAttributMitGleichemTypUndAndererRolleBleibtGetrennt() {
        aufbauen(List.of("- rechnungsKunde: Kunde"));
        Edge a = d.getEdges().get(0);
        VerbindungsDaten.setzen(a, VerbindungsDaten.ROLLE_ZIEL, "kunde");
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        assertNotNull(r.klasse("Rechnung").feld("rechnungsKunde"));
        assertNotNull(r.klasse("Rechnung").feld("kunde"));
    }

    @Test
    void typBeschreibtErkenntListenUndArrays() {
        assertTrue(DiagrammLeser.typBeschreibt("Kunde", "Kunde"));
        assertTrue(DiagrammLeser.typBeschreibt("List<Kunde>", "Kunde"));
        assertTrue(DiagrammLeser.typBeschreibt("Set< Kunde >", "Kunde"));
        assertTrue(DiagrammLeser.typBeschreibt("Kunde[]", "Kunde"));
        assertFalse(DiagrammLeser.typBeschreibt("Stammkunde", "Kunde"));
        assertFalse(DiagrammLeser.typBeschreibt("Map<String,Kunde>", "Kunde"));
    }

    @Test
    void pruefungMeldetDoppelteBeziehung() {
        aufbauen(List.of("- kunde: Kunde"));
        var funde = DiagramPruefer.pruefe(d);
        assertTrue(funde.stream().anyMatch(f -> f.code().equals("BEZIEHUNG_DOPPELT")
                && f.text().contains("kunde")), funde.toString());
    }
}