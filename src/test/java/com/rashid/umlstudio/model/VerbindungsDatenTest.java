package com.rashid.umlstudio.model;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Tests für Multiplizität, Rolle und Richtung einer Verbindung. */
class VerbindungsDatenTest {

    @Test
    void vieleErkennen() {
        assertTrue(VerbindungsDaten.istViele("*"));
        assertTrue(VerbindungsDaten.istViele("1..*"));
        assertTrue(VerbindungsDaten.istViele("0..5"));
        assertTrue(VerbindungsDaten.istViele("3"));
        assertFalse(VerbindungsDaten.istViele("1"));
        assertFalse(VerbindungsDaten.istViele("0..1"));
        assertFalse(VerbindungsDaten.istViele(""));
    }

    @Test
    void pruefen() {
        assertNull(VerbindungsDaten.pruefeMultiplizitaet("0..*"));
        assertNull(VerbindungsDaten.pruefeMultiplizitaet(""));
        assertNotNull(VerbindungsDaten.pruefeMultiplizitaet("viele"));
        assertNull(VerbindungsDaten.pruefeRolle("termine"));
        assertNotNull(VerbindungsDaten.pruefeRolle("meine termine"));
        assertNotNull(VerbindungsDaten.pruefeRichtung("links"));
    }

    @Test
    void standardRichtungIstZiel() {
        Edge e = new Edge("association", "a", "b");
        assertEquals("", VerbindungsDaten.richtungGesetzt(e));
        assertTrue(VerbindungsDaten.zumZielNavigierbar(e));
        assertFalse(VerbindungsDaten.zurQuelleNavigierbar(e));
        VerbindungsDaten.setzen(e, VerbindungsDaten.RICHTUNG, "beide");
        assertTrue(VerbindungsDaten.zurQuelleNavigierbar(e));
        VerbindungsDaten.setzen(e, VerbindungsDaten.RICHTUNG, "");
        assertFalse(e.getProps().containsKey(VerbindungsDaten.RICHTUNG));
    }
}