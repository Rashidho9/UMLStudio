package com.rashid.umlstudio.code;

import static com.rashid.umlstudio.code.CodeTestHilfe.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Punkt 2: UML-Zeilen vor dem Erzeugen prüfen. */
class UmlPruefungTest {

    @Test
    void gueltigeZeilenSindOk() {
        assertNull(UmlPruefung.methodeFehler("+ bezahlen(betrag: double): boolean"));
        assertNull(UmlPruefung.methodeFehler("+ getName(): String"));
        assertNull(UmlPruefung.methodeFehler("+ {static} summe(werte: List<Integer>, m: Map<String, Kunde>): int"));
        assertNull(UmlPruefung.methodeFehler("+ Kunde(name: String)"));
        assertNull(UmlPruefung.methodeFehler("+ rechne(double, int): double"), "nur Typen sind erlaubt");
        assertNull(UmlPruefung.attributFehler("- positionen: List<Position> = new ArrayList<>()"));
        assertNull(UmlPruefung.attributFehler("- werte: int[]"));
    }

    @Test
    void parameterOhneTypWirdGemeldet() {
        String f = UmlPruefung.methodeFehler("+ hinzufuegen(artikel, menge, preis): void");
        assertNotNull(f);
        assertTrue(f.contains("'artikel'") && f.contains("keinen Typ"), f);
    }

    @Test
    void zweiMethodenInEinerZeile() {
        String f = UmlPruefung.methodeFehler("+ netto() / umsatzsteuer(): double");
        assertTrue(f.contains("mehrere Methoden"), f);
    }

    @Test
    void javaSchreibweiseWirdErklaert() {
        String f = UmlPruefung.methodeFehler("+ setPreis(double preis): void");
        assertTrue(f.contains("preis: double"), f);
        String a = UmlPruefung.attributFehler("- String name");
        assertTrue(a.contains("name: String"), a);
    }

    @Test
    void weitereFehler() {
        assertNull(UmlPruefung.methodeFehler("+ get(): ")); // leerer Rückgabetyp = kein Rückgabetyp
        assertNotNull(UmlPruefung.methodeFehler("+ get() String"));
        assertNotNull(UmlPruefung.methodeFehler("+ get(a: ): int"));
        assertNotNull(UmlPruefung.methodeFehler("+ get(a: List<String): int"));
        assertNotNull(UmlPruefung.methodeFehler("+ 1get(): int"));
        assertNotNull(UmlPruefung.attributFehler("- name"));
        assertNotNull(UmlPruefung.attributFehler("+ bezahlen()"));
    }

    @Test
    void diagrammPruefungNenntKlasseUndZeile() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        klasse(d, "class", "Rechnung", List.of("- nummer: String"),
                List.of("+ netto() / umsatzsteuer(): double", "+ summe(): double"));
        klasse(d, "enum", "Status", List.of("OFFEN", "BEZAHLT"), List.of());
        List<String> fehler = UmlPruefung.pruefen(d);
        assertEquals(1, fehler.size(), fehler.toString());
        assertTrue(fehler.get(0).startsWith("Rechnung, Methode"), fehler.get(0));
    }

    @Test
    void fehlerhafteMethodeErzeugtKeinenKaputtenCode() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "T");
        klasse(d, "class", "Warenkorb", List.of(),
                List.of("+ hinzufuegen(artikel, menge): void", "+ leeren(): void"));
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        KlassenModell k = r.klasse("Warenkorb");
        assertEquals(1, k.getMethoden().size());
        assertEquals("leeren", k.getMethoden().get(0).name());
        assertTrue(r.hinweise().get(0).contains("übersprungen"), r.hinweise().toString());
    }
}