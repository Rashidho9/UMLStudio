package com.rashid.umlstudio.code;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Tests für das Lesen und Schreiben der UML-Zeilen. */
class UmlZeilenTest {

    @Test
    void einfachesAttribut() {
        UmlZeilen.Attribut a = UmlZeilen.attribut("- name: String");
        assertEquals("-", a.sichtbarkeit());
        assertEquals("name", a.name());
        assertEquals("String", a.typ());
        assertNull(a.startwert());
        assertFalse(a.statisch());
    }

    @Test
    void attributMitGenerikStartwertUndStatic() {
        UmlZeilen.Attribut a = UmlZeilen.attribut("+ {static} preise: Map<String, Double> = new HashMap<>()");
        assertEquals("preise", a.name());
        assertEquals("Map<String, Double>", a.typ());
        assertEquals("new HashMap<>()", a.startwert());
        assertTrue(a.statisch());
        assertTrue(UmlZeilen.attribut("# static zaehler: int").statisch());
    }

    @Test
    void attributOhneNamenIstNull() {
        assertNull(UmlZeilen.attribut("- : String"));
        assertNull(UmlZeilen.attribut("   "));
    }

    @Test
    void methodeMitParameternUndRueckgabe() {
        UmlZeilen.Methode m = UmlZeilen.methode("+ bezahlen(betrag: double, art: String): boolean");
        assertEquals("bezahlen", m.name());
        assertEquals(List.of(new UmlZeilen.Parameter("betrag", "double"),
                new UmlZeilen.Parameter("art", "String")), m.parameter());
        assertEquals("boolean", m.rueckgabe());
        assertEquals("bezahlen(double,String)", m.signatur());
    }

    @Test
    void methodeNurMitTypenUndAbstrakt() {
        UmlZeilen.Methode m = UmlZeilen.methode("# {abstract} flaeche(double, Map<String, Integer>)");
        assertTrue(m.abstrakt());
        assertNull(m.rueckgabe());
        assertEquals("p1", m.parameter().get(0).name());
        assertEquals("Map<String, Integer>", m.parameter().get(1).typ());
    }

    @Test
    void keineMethodeOhneKlammern() {
        assertNull(UmlZeilen.methode("- name: String"));
    }

    @Test
    void zeileHinUndZurueck() {
        String a = "- {static} zaehler: int = 0";
        assertEquals(a, UmlZeilen.alsZeile(UmlZeilen.attribut(a)));
        String m = "+ {abstract} flaeche(breite: double): double";
        assertEquals(m, UmlZeilen.alsZeile(UmlZeilen.methode(m)));
    }

    @Test
    void sichtbarkeitUebersetzen() {
        assertEquals("public", UmlZeilen.javaSichtbarkeit("+", "x"));
        assertEquals("private", UmlZeilen.javaSichtbarkeit("-", "x"));
        assertEquals("protected", UmlZeilen.javaSichtbarkeit("#", "x"));
        assertEquals("", UmlZeilen.javaSichtbarkeit("~", "x"));
        assertEquals("x", UmlZeilen.javaSichtbarkeit("", "x"));
    }

    @Test
    void typenNormalisieren() {
        assertEquals("List<Kunde>", Typen.normalisieren("java.util.List< shop.Kunde >"));
        assertEquals("String[]", Typen.normalisieren("String..."));
        assertEquals("0", Typen.standardwert("int"));
        assertEquals("null", Typen.standardwert("Kunde"));
        assertFalse(Typen.istName("class"));
        assertFalse(Typen.istName("Mein Kunde"));
    }
}