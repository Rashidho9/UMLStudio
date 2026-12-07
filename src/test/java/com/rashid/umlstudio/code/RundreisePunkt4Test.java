package com.rashid.umlstudio.code;

import static com.rashid.umlstudio.code.CodeTestHilfe.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;
import com.rashid.umlstudio.model.catalog.Catalog;

/**
 * Punkt 4: UML -> Code -> UML behält Richtung, "1..*", die andere Seite,
 * @Override bei Oberklassen und «use»-Abhängigkeiten.
 */
class RundreisePunkt4Test {

    @TempDir
    Path ordner;

    private Diagram beispiel() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Faktura");
        Node kunde = klasse(d, "class", "Kunde", List.of("- name: String"),
                List.of("+ rabatt(): double", "+ toString(): String"));
        Node sonder = klasse(d, "class", "Sonderkunde", List.of(), List.of("+ rabatt(): double"));
        Node position = klasse(d, "class", "Position", List.of("- menge: int"), List.of());
        Node drucker = klasse(d, "class", "Drucker", List.of(), List.of());
        Node rechnung = klasse(d, "class", "Rechnung", List.of("- nummer: String"),
                List.of("+ drucken(d: Drucker): void"));
        linie(d, "generalization", sonder, kunde);
        Edge a = linie(d, "association", rechnung, kunde);
        VerbindungsDaten.setzen(a, VerbindungsDaten.MULT_QUELLE, "*");
        VerbindungsDaten.setzen(a, VerbindungsDaten.MULT_ZIEL, "1");
        VerbindungsDaten.setzen(a, VerbindungsDaten.RICHTUNG, VerbindungsDaten.RICHTUNG_ZIEL);
        Edge k = linie(d, "composition", rechnung, position);
        ziel(k, "1..*", "positionen");
        linie(d, "dependency", rechnung, drucker);
        return d;
    }

    @Test
    void codeEnthaeltMerkKommentarUndOverride() throws Exception {
        JavaGenerator.schreiben(JavaGenerator.planen(beispiel(), ordner, "faktura"));
        Path src = ordner.resolve("src/faktura");
        String rechnung = Files.readString(src.resolve("Rechnung.java"));
        assertTrue(rechnung.contains("// UML: Komposition 1..*"), rechnung);
        assertTrue(rechnung.contains("// UML: Assoziation (andere Seite: *)"), rechnung);
        String sonder = Files.readString(src.resolve("Sonderkunde.java"));
        assertTrue(sonder.replace("\r", "").contains("@Override\n    public double rabatt()"), sonder);
        String kunde = Files.readString(src.resolve("Kunde.java"));
        assertTrue(kunde.replace("\r", "").contains("@Override\n    public String toString()"), kunde);
        kompiliert(ordner.resolve("src"), Files.createDirectories(ordner.resolve("bin-test")));
    }

    @Test
    void importBehaeltRichtungMultiplizitaetUndUse() throws Exception {
        JavaGenerator.schreiben(JavaGenerator.planen(beispiel(), ordner, "faktura"));
        CodeLeser.Ergebnis r = CodeLeser.lesen(ordner);
        Diagram d = DiagrammBauer.bauen(r.klassen(), "Import");

        Edge zuKunde = kante(d, "association", "Rechnung", "Kunde");
        assertEquals(VerbindungsDaten.RICHTUNG_ZIEL, VerbindungsDaten.richtungGesetzt(zuKunde));
        assertEquals("1", VerbindungsDaten.multZiel(zuKunde));
        assertEquals("*", VerbindungsDaten.multQuelle(zuKunde));

        Edge zuPosition = kante(d, "composition", "Rechnung", "Position");
        assertEquals("1..*", VerbindungsDaten.multZiel(zuPosition));

        Edge use = kante(d, "dependency", "Rechnung", "Drucker");
        assertEquals("«use»", use.getName());
        assertNotNull(kante(d, "generalization", "Sonderkunde", "Kunde"));
    }

    @Test
    void normaleMultiplizitaetErzeugtKeinenKommentar() {
        KlassenModell.Feld f = new KlassenModell.Feld("-", "kunde", "Kunde", null, false,
                "Assoziation", "Kunde", false, false);
        assertFalse(JavaGenerator.feldCode(f, KlassenModell.Art.KLASSE, "1", null).contains("UML:"));
        assertNull(JavaGenerator.besondereMult(f, "1"));
        KlassenModell.Feld liste = new KlassenModell.Feld("-", "p", "List<P>", null, false,
                "Assoziation", "P", true, false);
        assertNull(JavaGenerator.besondereMult(liste, "0..*"));
        assertEquals("1..*", JavaGenerator.besondereMult(liste, "1..*"));
    }

    private static Edge kante(Diagram d, String art, String von, String nach) {
        String vonId = id(d, von);
        String nachId = id(d, nach);
        return d.getEdges().stream().filter(e -> e.getKind().equals(art)
                && e.getSourceId().equals(vonId) && e.getTargetId().equals(nachId))
                .findFirst().orElseThrow(() -> new AssertionError(art + " " + von + "->" + nach
                        + " fehlt: " + d.getEdges()));
    }

    private static String id(Diagram d, String name) {
        return d.getNodes().stream().filter(n -> n.getName().equals(name)).findFirst().orElseThrow().getId();
    }
}