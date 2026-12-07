package com.rashid.umlstudio.code;

import static com.rashid.umlstudio.code.CodeTestHilfe.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.KlassenLayout;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Punkt 5: Records im Diagramm, im erzeugten Code, beim Import und beim Abgleich. */
class RecordTest {

    @TempDir
    Path ordner;

    private Diagram beispiel() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Geld");
        Node betragbar = klasse(d, "interface", "Betragbar", List.of(), List.of("+ wert(): double"));
        Node geld = klasse(d, "record", "Geld",
                List.of("- betrag: double", "- waehrung: String", "+ {static} NULL_EURO: int = 0"),
                List.of("+ Geld(betrag: double, waehrung: String)", "+ Geld(betrag: double)",
                        "+ betrag(): double", "+ wert(): double", "+ plus(anderes: Geld): Geld"));
        linie(d, "realization", geld, betragbar);
        Node konto = klasse(d, "class", "Konto", List.of(), List.of());
        linie(d, "association", konto, geld);
        return d;
    }

    @Test
    void katalogUndStereotyp() {
        assertTrue(Catalog.typ(Catalog.KLASSENDIAGRAMM).orElseThrow().nodeKinds().stream()
                .anyMatch(k -> k.id().equals("record")));
        assertEquals("«record»", KlassenLayout.stereotyp("record"));
        assertTrue(KlassenInhalt.unterstuetzt("record"));
    }

    @Test
    void erzeugterRecordKompiliert() throws Exception {
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(beispiel(), "bank");
        String code = JavaGenerator.quelltext(r.klasse("Geld"), r).replace("\r", "");
        assertTrue(code.contains("public record Geld(double betrag, String waehrung) implements Betragbar"), code);
        assertTrue(code.contains("public Geld {"), code);
        assertTrue(code.contains("this(betrag, null);"), code);
        assertFalse(code.contains("double betrag()"), "Accessor erzeugt Java selbst:\n" + code);
        assertTrue(code.contains("static int NULL_EURO = 0;"), code);
        assertTrue(r.hinweise().stream().anyMatch(h -> h.contains("automatisch")), r.hinweise().toString());
        JavaGenerator.schreiben(JavaGenerator.planen(beispiel(), ordner, "bank"));
        kompiliert(ordner.resolve("src"), Files.createDirectories(ordner.resolve("bin-test")));
    }

    @Test
    void importLiestRecords() throws Exception {
        datei(ordner, "src/bank/Geld.java", """
                package bank;
                public record Geld(double betrag, String waehrung) implements Betragbar {
                    public double wert() { return betrag; }
                }
                """);
        datei(ordner, "src/bank/Betragbar.java", "package bank; public interface Betragbar { double wert(); }");
        datei(ordner, "src/bank/Konto.java", "package bank; public record Konto(String iban, Geld stand) { }");
        CodeLeser.Ergebnis r = CodeLeser.lesen(ordner);
        assertTrue(r.hinweise().stream().noneMatch(h -> h.contains("nicht unterstützt")), r.hinweise().toString());
        Diagram d = DiagrammBauer.bauen(r.klassen(), "Import");
        Node geld = d.getNodes().stream().filter(n -> n.getName().equals("Geld")).findFirst().orElseThrow();
        assertEquals("record", geld.getKind());
        assertEquals(List.of("- betrag: double", "- waehrung: String"), KlassenInhalt.attribute(geld));
        assertTrue(d.getEdges().stream().anyMatch(e -> e.getKind().equals("realization")));
        assertTrue(d.getEdges().stream().anyMatch(e -> e.getKind().equals("association")), "Konto -> Geld");
    }

    @Test
    void abgleichMachtNurVorschlaegeFuerKomponenten() throws Exception {
        datei(ordner, "src/Geld.java", "public record Geld(double betrag) { }");
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "G");
        Node i = klasse(d, "interface", "Zahl", List.of(), List.of());
        Node g = klasse(d, "record", "Geld", List.of("- betrag: double", "- waehrung: String"), List.of());
        linie(d, "realization", g, i);
        CodeAbgleich.Plan plan = CodeAbgleich.planen(d, ordner);
        assertTrue(plan.getVorschlaege().stream().anyMatch(v -> v.contains("waehrung")), plan.vorschau());
        CodeAbgleich.ausfuehren(plan);
        String code = Files.readString(ordner.resolve("src/Geld.java"));
        assertTrue(code.contains("public record Geld(double betrag) implements Zahl { }"), code);
        kompiliert(ordner.resolve("src"), Files.createDirectories(ordner.resolve("bin-test")));
    }
}