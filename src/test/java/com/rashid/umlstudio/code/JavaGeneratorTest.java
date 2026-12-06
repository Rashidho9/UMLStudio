package com.rashid.umlstudio.code;

import static com.rashid.umlstudio.code.CodeTestHilfe.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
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
import com.rashid.umlstudio.model.catalog.Catalog;

/** Tests für UML -> Code (V1). Alle Dateien landen nur in einem Temp-Ordner. */
class JavaGeneratorTest {

    @TempDir
    Path temp;

    private Diagram d;
    private Node kurs;
    private Node termin;
    private Node person;
    private Node kunde;
    private Node zahlbar;
    private Node status;

    @BeforeEach
    void aufbauen() {
        d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Test");
        Node paket = Catalog.neuesElement(Catalog.KLASSENDIAGRAMM, "package", "schule", 0, 0);
        d.addNode(paket);
        kurs = klasse(d, "class", "Kurs", List.of("- titel: String"),
                List.of("+ Kurs(titel: String)", "+ anzahlTermine(): int"));
        termin = klasse(d, "class", "Termin", List.of("- datum: LocalDate"), List.of());
        person = klasse(d, "class", "Person", List.of("# name: String"),
                List.of("+ {abstract} rolle(): String", "+ getName(): String"));
        KlassenInhalt.setAbstrakt(person, true);
        kunde = klasse(d, "class", "Kunde", List.of(), List.of());
        zahlbar = klasse(d, "interface", "Zahlbar", List.of(), List.of("+ bezahlen(betrag: double): boolean"));
        status = klasse(d, "enum", "Status", List.of("OFFEN", "BEZAHLT"), List.of());
        kurs.setParentId(paket.getId());
        termin.setParentId(paket.getId());

        Edge e = linie(d, "composition", kurs, termin);
        ziel(e, "*", "termine");
        linie(d, "generalization", kunde, person);
        linie(d, "realization", kunde, zahlbar);
        Edge s = linie(d, "association", kunde, status);
        ziel(s, "1", null);
    }

    @Test
    void linieMitSternWirdListe() {
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        String code = JavaGenerator.quelltext(r.klasse("Kurs"), r);
        assertTrue(code.startsWith("package schule;"));
        assertTrue(code.contains("import java.util.ArrayList;"));
        assertTrue(code.contains("import java.util.List;"));
        assertTrue(code.contains("// UML: Komposition"));
        assertTrue(code.contains("private List<Termin> termine = new ArrayList<>();"));
        assertTrue(code.contains("public Kurs(String titel) {"));
        assertTrue(code.contains("this.titel = titel;"), "Konstruktor weist gleichnamiges Feld zu");
        assertTrue(code.contains("public int anzahlTermine() {"));
        assertTrue(code.contains("// TODO Implementieren"));
        assertTrue(code.contains("return 0;"));
    }

    @Test
    void vererbungRealisierungUndStubs() {
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        String code = JavaGenerator.quelltext(r.klasse("Kunde"), r);
        assertTrue(code.contains("public class Kunde extends Person implements Zahlbar {"));
        assertTrue(code.contains("private Status status;"), "Einfaches Feld aus Linie mit 1");
        assertTrue(code.contains("@Override"));
        assertTrue(code.contains("public boolean bezahlen(double betrag) {"), "Methode aus Schnittstelle");
        assertTrue(code.contains("public String rolle() {"), "abstrakte Methode der Oberklasse");
        assertTrue(code.contains("import schule.") == false);
    }

    @Test
    void abstraktSchnittstelleUndAufzaehlung() {
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        String p = JavaGenerator.quelltext(r.klasse("Person"), r);
        assertTrue(p.contains("public abstract class Person {"));
        assertTrue(p.contains("public abstract String rolle();"));
        assertTrue(p.contains("protected String name;"));
        String z = JavaGenerator.quelltext(r.klasse("Zahlbar"), r);
        assertTrue(z.contains("public interface Zahlbar {"));
        assertTrue(z.contains("boolean bezahlen(double betrag);"));
        String s = JavaGenerator.quelltext(r.klasse("Status"), r);
        assertTrue(s.contains("public enum Status {"));
        assertTrue(s.contains("OFFEN,"));
        assertTrue(s.contains("BEZAHLT;"));
    }

    @Test
    void beideRichtungenErgebenZweiFelder() {
        Diagram d2 = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Zwei");
        Node a = klasse(d2, "class", "Lehrer", List.of(), List.of());
        Node b = klasse(d2, "class", "Klasse", List.of(), List.of());
        Edge e = linie(d2, "association", a, b);
        ziel(e, "0..*", null);
        VerbindungsDaten.setzen(e, VerbindungsDaten.MULT_QUELLE, "1");
        VerbindungsDaten.setzen(e, VerbindungsDaten.RICHTUNG, "beide");
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d2, "");
        assertEquals("List<Klasse>", r.klasse("Lehrer").feld("klasseListe").typ());
        assertEquals("Lehrer", r.klasse("Klasse").feld("lehrer").typ());
    }

    @Test
    void ungueltigeNamenWerdenGemeldet() {
        klasse(d, "class", "Mein Kunde", List.of(), List.of());
        DiagrammLeser.Ergebnis r = DiagrammLeser.lesen(d, "");
        assertEquals(1, r.fehler().size());
        assertNull(r.klasse("Mein Kunde"));
    }

    @Test
    void erzeugtProjektDasKompiliert() throws Exception {
        Path projekt = temp.resolve("Neu");
        JavaGenerator.Plan plan = JavaGenerator.planen(d, projekt, "com.rashid");
        assertTrue(plan.fehler().isEmpty(), plan.fehler().toString());
        List<Path> geschrieben = JavaGenerator.schreiben(plan);
        assertTrue(Files.exists(projekt.resolve("src/com/rashid/schule/Kurs.java")));
        assertTrue(Files.exists(projekt.resolve("src/com/rashid/Kunde.java")));
        assertTrue(Files.exists(projekt.resolve(".project")));
        assertTrue(Files.exists(projekt.resolve(".classpath")));
        Path prefs = JavaGenerator.jdtPrefsDatei(projekt);
        assertTrue(Files.exists(prefs), "Eclipse-Compiler-Einstellungen fehlen");
        String prefsText = Files.readString(prefs);
        assertTrue(prefsText.contains("org.eclipse.jdt.core.compiler.compliance=21"));
        assertTrue(prefsText.contains("org.eclipse.jdt.core.compiler.source=21"));
        assertTrue(prefsText.contains("org.eclipse.jdt.core.compiler.codegen.targetPlatform=21"));
        assertTrue(prefsText.contains("org.eclipse.jdt.core.compiler.release=enabled"));
        assertEquals(9, geschrieben.size(), "6 Klassen + .project + .classpath + JDT-Einstellungen");
        kompiliert(projekt.resolve("src"), temp.resolve("klassen"));
    }

    @Test
    void vorhandeneJdtEinstellungenWerdenNichtUeberschrieben() throws Exception {
        Path projekt = temp.resolve("MitPrefs");
        Path prefs = JavaGenerator.jdtPrefsDatei(projekt);
        datei(projekt, ".settings/org.eclipse.jdt.core.prefs", "eclipse.preferences.version=1\nalt=ja\n");
        JavaGenerator.Plan plan = JavaGenerator.planen(d, projekt, "");
        assertFalse(plan.neueDateien().containsKey(prefs), "vorhandene prefs dürfen nicht im Plan stehen");
        JavaGenerator.schreiben(plan);
        assertEquals("eclipse.preferences.version=1\nalt=ja\n", Files.readString(prefs));
    }

    @Test
    void zielWarnungBeiSrcOderBin() throws Exception {
        Path src = temp.resolve("src");
        Files.createDirectories(src);
        Optional<String> wSrc = JavaGenerator.zielWarnung(src);
        assertTrue(wSrc.isPresent());
        assertTrue(wSrc.get().contains("src"));
        assertTrue(wSrc.get().contains("Projektordner"));

        Path bin = temp.resolve("BIN");
        Files.createDirectories(bin);
        Optional<String> wBin = JavaGenerator.zielWarnung(bin);
        assertTrue(wBin.isPresent());
        assertTrue(wBin.get().toLowerCase().contains("bin"));

        Path ok = temp.resolve("kurs");
        Files.createDirectories(ok);
        assertTrue(JavaGenerator.zielWarnung(ok).isEmpty(), "ein normaler Projektordner soll keine Warnung geben");
        assertTrue(JavaGenerator.zielWarnung(null).isEmpty());
    }

    @Test
    void zielWarnungBeiUebergeordnetemEclipseProjekt() throws Exception {
        Path eclipse = temp.resolve("MeinProjekt");
        Files.createDirectories(eclipse);
        Files.writeString(eclipse.resolve(".project"), "<projectDescription/>");
        Path unter = eclipse.resolve("src");
        Files.createDirectories(unter);

        // Der Projektordner selbst ist der richtige Zielort.
        assertTrue(JavaGenerator.zielWarnung(eclipse).isEmpty());

        Optional<String> w = JavaGenerator.zielWarnung(unter);
        assertTrue(w.isPresent());
        assertTrue(w.get().contains("src"));
        assertTrue(w.get().contains("MeinProjekt"), w.get());
        assertTrue(w.get().contains("Trotzdem diesen Ordner verwenden?"));
    }

    @Test
    void vorhandeneDateiWirdNichtUeberschrieben() throws Exception {
        Path projekt = temp.resolve("Alt");
        Path kursDatei = datei(projekt, "src/schule/Kurs.java", "package schule; public class Kurs { int meins; }");
        JavaGenerator.Plan plan = JavaGenerator.planen(d, projekt, "");
        assertTrue(plan.vorhanden().contains(kursDatei));
        assertTrue(plan.vorschau().contains("NICHT überschrieben"));
        JavaGenerator.schreiben(plan);
        assertEquals("package schule; public class Kurs { int meins; }", Files.readString(kursDatei));
    }
}