package com.rashid.umlstudio.code;

import static com.rashid.umlstudio.code.CodeTestHilfe.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;

/** Tests für Code -> UML (V2) mit einem kleinen Beispielprojekt im Temp-Ordner. */
class CodeLeserTest {

    @TempDir
    Path projekt;

    @BeforeEach
    void beispielprojekt() throws Exception {
        datei(projekt, "src/shop/Kunde.java", """
                package shop;

                import java.util.ArrayList;
                import java.util.List;

                public class Kunde extends Person implements Zahlbar, java.io.Serializable {
                    private String name;
                    private List<Bestellung> bestellungen = new ArrayList<>();
                    private Adresse adresse;
                    // UML: Aggregation
                    private List<Gutschein> gutscheine;

                    public Kunde(String name) {
                        this.name = name;
                        this.adresse = new Adresse();
                    }

                    public boolean bezahlen(double betrag) {
                        return betrag > 0;
                    }
                }
                """);
        datei(projekt, "src/shop/Person.java", "package shop; public abstract class Person { protected int alter; public abstract String rolle(); }");
        datei(projekt, "src/shop/Zahlbar.java", "package shop; public interface Zahlbar { boolean bezahlen(double betrag); }");
        datei(projekt, "src/shop/Adresse.java", "package shop; public class Adresse { String strasse; }");
        datei(projekt, "src/shop/Gutschein.java", "package shop; public class Gutschein { }");
        datei(projekt, "src/shop/Bestellung.java", "package shop; public class Bestellung { private Kunde kunde; private Status status; }");
        datei(projekt, "src/shop/Status.java", "package shop; public enum Status { OFFEN, BEZAHLT }");
        datei(projekt, "src/shop/Kaputt.java", "package shop; public class Kaputt { int x = ; }");
        datei(projekt, "src/test/java/shop/KundeTest.java", "package shop; class KundeTest { }");
    }

    private Diagram importieren() throws Exception {
        CodeLeser.Ergebnis r = CodeLeser.lesen(projekt);
        return DiagrammBauer.bauen(r.klassen(), "Shop");
    }

    private Node knoten(Diagram d, String name) {
        return d.getNodes().stream().filter(n -> n.getName().equals(name)).findFirst().orElseThrow();
    }

    private Optional<Edge> linie(Diagram d, String art, String von, String nach) {
        String a = knoten(d, von).getId();
        String b = knoten(d, nach).getId();
        return d.getEdges().stream().filter(e -> e.getKind().equals(art)
                && e.getSourceId().equals(a) && e.getTargetId().equals(b)).findFirst();
    }

    @Test
    void liestKlassenUndMeldetKaputteDatei() throws Exception {
        CodeLeser.Ergebnis r = CodeLeser.lesen(projekt);
        assertEquals(7, r.klassen().size(), "Kaputt.java und Testordner zählen nicht");
        assertEquals(1, r.fehler().size());
        assertTrue(r.fehler().get(0).contains("Kaputt.java"));
    }

    @Test
    void felderWerdenLinienMitMultiplizitaet() throws Exception {
        Diagram d = importieren();
        // Kunde hat List<Bestellung>, Bestellung hat Kunde -> EINE Linie in beide Richtungen
        Optional<Edge> hin = linie(d, "association", "Kunde", "Bestellung");
        Optional<Edge> rueck = linie(d, "association", "Bestellung", "Kunde");
        assertTrue(hin.isPresent() ^ rueck.isPresent(), "genau eine Linie");
        Edge e = hin.orElseGet(rueck::get);
        assertEquals("beide", VerbindungsDaten.richtungGesetzt(e));
        boolean kundeIstQuelle = hin.isPresent();
        String multBeiBestellung = kundeIstQuelle ? VerbindungsDaten.multZiel(e) : VerbindungsDaten.multQuelle(e);
        String rolleBeiBestellung = kundeIstQuelle ? VerbindungsDaten.rolleZiel(e) : VerbindungsDaten.rolleQuelle(e);
        String multBeiKunde = kundeIstQuelle ? VerbindungsDaten.multQuelle(e) : VerbindungsDaten.multZiel(e);
        assertEquals("*", multBeiBestellung);
        assertEquals("bestellungen", rolleBeiBestellung);
        assertEquals("1", multBeiKunde);
    }

    @Test
    void kompositionUndAggregationWerdenErkannt() throws Exception {
        Diagram d = importieren();
        Edge adresse = linie(d, "composition", "Kunde", "Adresse").orElseThrow();
        assertEquals("1", VerbindungsDaten.multZiel(adresse));
        assertTrue(linie(d, "aggregation", "Kunde", "Gutschein").isPresent(), "Merk-Kommentar zählt");
    }

    @Test
    void vererbungRealisierungUndFremdeTypen() throws Exception {
        Diagram d = importieren();
        assertTrue(linie(d, "generalization", "Kunde", "Person").isPresent());
        assertTrue(linie(d, "realization", "Kunde", "Zahlbar").isPresent());
        Node kunde = knoten(d, "Kunde");
        assertEquals(List.of("java.io.Serializable"), kunde.getProps().get(DiagrammLeser.JAVA_IMPLEMENTS));
        assertEquals("shop.Kunde", kunde.getProps().get(DiagrammLeser.JAVA_KLASSE));
        assertTrue(KlassenInhalt.istAbstrakt(knoten(d, "Person")));
    }

    @Test
    void attributeMethodenUndPakete() throws Exception {
        Diagram d = importieren();
        Node kunde = knoten(d, "Kunde");
        assertEquals(List.of("- name: String"), KlassenInhalt.attribute(kunde));
        assertEquals(List.of("+ Kunde(name: String)", "+ bezahlen(betrag: double): boolean"),
                KlassenInhalt.methoden(kunde));
        assertEquals(List.of("OFFEN", "BEZAHLT"), KlassenInhalt.attribute(knoten(d, "Status")));
        assertEquals(List.of("+ {abstract} rolle(): String"), KlassenInhalt.methoden(knoten(d, "Person")));
        Node paket = knoten(d, "shop");
        assertEquals("package", paket.getKind());
        assertEquals(paket.getId(), kunde.getParentId());
        assertTrue(kunde.getX() >= paket.getX() && kunde.getY() >= paket.getY(), "Klasse liegt im Paket");
    }

    @Test
    void importUndErneutesErzeugenPassenZusammen() throws Exception {
        // Code -> UML -> Code: gleiche Felder und Methoden wie vorher
        Diagram d = importieren();
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        KlassenModell kunde = r.klasse("Kunde");
        assertEquals("shop", kunde.getPaket());
        assertEquals("Person", kunde.getOberklasse());
        assertTrue(kunde.getSchnittstellen().containsAll(List.of("Zahlbar", "java.io.Serializable")));
        assertEquals("List<Bestellung>", kunde.feld("bestellungen").typ());
        assertEquals("Komposition", kunde.feld("adresse").umlArt());
        assertEquals("Kunde", r.klasse("Bestellung").feld("kunde").typ());
        assertTrue(kunde.hatMethode("bezahlen(double)"));
    }
}