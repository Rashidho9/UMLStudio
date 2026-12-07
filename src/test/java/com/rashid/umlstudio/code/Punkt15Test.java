package com.rashid.umlstudio.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.github.javaparser.ast.CompilationUnit;
import com.rashid.umlstudio.model.catalog.Catalog;
import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;

/** Punkt 15: Generics, innere Klassen, Annotationen, Enum-Werte mit Argumenten. */
class Punkt15Test {

    private static List<KlassenModell> lesen(String code) {
        CompilationUnit cu = CodeLeser.parser().parse(code).getResult().orElseThrow();
        List<String> hinweise = new ArrayList<>();
        return CodeLeser.modelle(List.of(new CodeLeser.Datei(Path.of("X.java"), code,
                java.nio.charset.StandardCharsets.UTF_8, cu, false)), hinweise);
    }

    private static KlassenModell klasse(List<KlassenModell> ks, String name) {
        return ks.stream().filter(k -> k.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void genericsInnereKlassenUndAnnotationenWerdenGelesen() {
        List<KlassenModell> ks = lesen("""
                package shop;
                @Deprecated
                public class Box<T extends Comparable<T>> {
                    private T wert;
                    private Teil teil;
                    static class Teil { private int nr; }
                }
                """);
        KlassenModell box = klasse(ks, "Box");
        assertEquals("T extends Comparable<T>", box.getTypParameter());
        assertEquals("Box<T extends Comparable<T>>", box.anzeigeName());
        assertEquals(List.of("@Deprecated"), box.getAnnotationen());
        assertNull(box.getAeussere());
        KlassenModell teil = klasse(ks, "Teil");
        assertEquals("Box", teil.getAeussere());
        // Feld vom Typ der inneren Klasse wird eine Linie
        assertTrue(box.feld("teil").istBeziehung());
    }

    @Test
    void enumWerteMitArgumenten() {
        List<KlassenModell> ks = lesen("""
                public enum Farbe {
                    ROT("#f00"), GRUEN("#0f0");
                    private final String code;
                    Farbe(String code) { this.code = code; }
                }
                """);
        assertEquals(List.of("ROT(\"#f00\")", "GRUEN(\"#0f0\")"), klasse(ks, "Farbe").getEnumWerte());
        assertTrue(DiagrammLeser.istEnumWert("ROT(\"a:b\")"));
        assertTrue(DiagrammLeser.istEnumWert("OFFEN"));
        assertFalse(DiagrammLeser.istEnumWert("farbe: String"));
        assertEquals("ROT", DiagrammLeser.enumName("ROT(\"#f00\")"));
    }

    @Test
    void rundreiseDiagrammUndCode() {
        List<KlassenModell> ks = lesen("""
                @Deprecated
                public class Box<T> {
                    private T wert;
                    class Innen { }
                }
                enum Farbe { ROT("#f00"); Farbe(String c) { } }
                """);
        Diagram d = DiagrammBauer.bauen(ks, "Test");
        Node box = d.getNodes().stream().filter(n -> n.getName().equals("Box<T>")).findFirst().orElse(null);
        assertNotNull(box, "Generics stehen im Namen");
        assertTrue(d.getNodes().stream().anyMatch(n -> n.getName().equals("Box.Innen")));

        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        assertTrue(r.fehler().isEmpty(), r.fehler().toString());
        assertTrue(r.hinweise().stream().anyMatch(h -> h.contains("innere Klasse")));
        KlassenModell k = r.klasse("Box");
        assertEquals("T", k.getTypParameter());
        String code = JavaGenerator.quelltext(k, r);
        assertTrue(code.contains("@Deprecated\npublic class Box<T> {"), code);
        assertTrue(code.contains("private T wert;"), code);
        assertNull(r.klasse("Innen"), "innere Klasse wird keine eigene Datei");

        String farbe = JavaGenerator.quelltext(r.klasse("Farbe"), r);
        assertTrue(farbe.contains("ROT(\"#f00\");"), farbe);
        assertTrue(CodeLeser.parser().parse(code).isSuccessful());
        assertTrue(UmlPruefung.pruefen(d).isEmpty(), UmlPruefung.pruefen(d).toString());
    }

    @Test
    void genericsImDiagrammEintippen() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "D");
        Node n = Catalog.neuesElement(Catalog.KLASSENDIAGRAMM, "class", "Paar<K, V>", 0, 0);
        KlassenInhalt.setzen(n, List.of("- links: K", "- rechts: V"), List.of());
        d.addNode(n);
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        assertTrue(r.fehler().isEmpty(), r.fehler().toString());
        String code = JavaGenerator.quelltext(r.klasse("Paar"), r);
        assertTrue(code.contains("public class Paar<K, V> {"), code);
        assertTrue(CodeLeser.parser().parse(code).isSuccessful());
    }
}