package com.rashid.umlstudio.code;

import static com.rashid.umlstudio.code.CodeTestHilfe.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.Catalog;

/**
 * Tests für den sicheren Abgleich (V3): Hinzufügen wird geschrieben,
 * Ändern und Löschen nur vorgeschlagen, vorher gibt es eine Sicherung.
 */
class CodeAbgleichTest {

    /** Originaldatei mit eigener Formatierung, Kommentaren und Methodenrumpf. */
    private static final String KURS = """
            package schule;

            /** Ein Kurs – von Rashid geschrieben. */
            public class Kurs {

                private String titel;   // Titel des Kurses
                private int raum;

                public Kurs(String titel) {
                    this.titel = titel;
                }

                // Wichtige Logik, darf nicht verloren gehen!
                public String beschreibung() {
                    if (titel == null)   {
                        return "ohne Titel";
                    }
                    return "Kurs: " + titel + " in Raum " + raum;
                }

                public void alteMethode() {
                    System.out.println("alt");
                }
            }
            """.replace("\n", "\r\n");

    @TempDir
    Path projekt;

    private Path kursDatei;

    @BeforeEach
    void aufbauen() throws Exception {
        kursDatei = datei(projekt, "src/schule/Kurs.java", KURS);
    }

    /** Importiert das Projekt wie über das Menü. */
    private Diagram importieren() throws Exception {
        return DiagrammBauer.bauen(CodeLeser.lesen(projekt).klassen(), "Test");
    }

    private Node knoten(Diagram d, String name) {
        return d.getNodes().stream().filter(n -> n.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void ohneAenderungGibtEsNichtsZuTun() throws Exception {
        CodeAbgleich.Plan plan = CodeAbgleich.planen(importieren(), projekt);
        assertFalse(plan.hatAenderungen(), plan.vorschau());
        assertTrue(plan.getVorschlaege().isEmpty(), plan.vorschau());
    }

    @Test
    void ergaenzungenLandenInDerOriginaldateiUndRuempfeBleiben() throws Exception {
        Diagram d = importieren();
        Node kurs = knoten(d, "Kurs");
        // Im Diagramm: neues Attribut, neue Methode, alteMethode gelöscht, raum umbenannt in zimmer
        List<String> attribute = new ArrayList<>(List.of("- titel: String", "- zimmer: int", "- maxTeilnehmer: int"));
        List<String> methoden = new ArrayList<>(List.of("+ Kurs(titel: String)", "+ beschreibung(): String",
                "+ istVoll(anzahl: int): boolean"));
        KlassenInhalt.setzen(kurs, attribute, methoden);
        // Neue Klasse Termin mit Linie Kurs 1 -> * Termin (Komposition)
        Node termin = klasse(d, "class", "Termin", List.of("- datum: LocalDate"), List.of());
        termin.setParentId(kurs.getParentId());
        Edge e = linie(d, "composition", kurs, termin);
        ziel(e, "*", "termine");

        CodeAbgleich.Plan plan = CodeAbgleich.planen(d, projekt);
        String vorschau = plan.vorschau();
        assertTrue(vorschau.contains("Feld 'maxTeilnehmer'"), vorschau);
        assertTrue(vorschau.contains("Feld 'termine'"), vorschau);
        assertTrue(vorschau.contains("Methode istVoll(int)"), vorschau);
        assertTrue(vorschau.contains("neue Datei für Klasse 'Termin'"), vorschau);
        // Ändern/Löschen nur als Vorschlag
        assertTrue(plan.getVorschlaege().stream().anyMatch(v -> v.contains("'raum' heißt im Diagramm 'zimmer'")), vorschau);
        assertTrue(plan.getVorschlaege().stream().anyMatch(v -> v.contains("alteMethode()")), vorschau);
        assertFalse(vorschau.contains("Feld 'zimmer'"), "Umbenennung darf kein neues Feld erzeugen");

        CodeAbgleich.Ergebnis erg = CodeAbgleich.ausfuehren(plan);
        assertTrue(erg.probleme().isEmpty(), erg.bericht());
        String neu = Files.readString(kursDatei);

        // Original unverändert enthalten (Formatierung, Kommentare, Rümpfe)
        assertTrue(neu.contains("/** Ein Kurs – von Rashid geschrieben. */"));
        assertTrue(neu.contains("    private String titel;   // Titel des Kurses"));
        assertTrue(neu.contains("        if (titel == null)   {\r\n            return \"ohne Titel\";"));
        assertTrue(neu.contains("// Wichtige Logik, darf nicht verloren gehen!"));
        assertTrue(neu.contains("public void alteMethode()"), "Löschen nie automatisch");
        assertTrue(neu.contains("private int raum;"), "Umbenennen nie automatisch");
        // Ergänzungen
        assertTrue(neu.contains("private int maxTeilnehmer;"));
        assertTrue(neu.contains("private List<Termin> termine = new ArrayList<>();"));
        assertTrue(neu.contains("import java.util.List;"));
        assertTrue(neu.contains("import java.util.ArrayList;"));
        assertTrue(neu.contains("public boolean istVoll(int anzahl)"));
        assertFalse(neu.replace("\r\n", "").contains("\n"), "Zeilenenden bleiben Windows-Zeilenenden");
        // Neue Klasse
        Path terminDatei = projekt.resolve("src/schule/Termin.java");
        assertTrue(Files.exists(terminDatei));
        assertTrue(Files.readString(terminDatei).contains("import java.time.LocalDate;"));
        // Sicherung mit der Originaldatei
        assertNotNull(erg.sicherung());
        assertEquals(KURS, Files.readString(erg.sicherung().resolve("src/schule/Kurs.java")));
        assertTrue(Files.exists(erg.sicherung().resolve("bericht.txt")));
        // Alles kompiliert
        kompiliert(projekt.resolve("src"), projekt.resolve("bin-test"));
    }

    @Test
    void zweiterAbgleichFindetNichtsNeues() throws Exception {
        Diagram d = importieren();
        KlassenInhalt.setzen(knoten(d, "Kurs"), List.of("- titel: String", "- raum: int", "- neu: String"),
                KlassenInhalt.methoden(knoten(d, "Kurs")));
        CodeAbgleich.ausfuehren(CodeAbgleich.planen(d, projekt));
        CodeAbgleich.Plan zweiter = CodeAbgleich.planen(d, projekt);
        assertFalse(zweiter.hatAenderungen(), zweiter.vorschau());
    }

    @Test
    void schnittstelleWirdErgaenztMitPflichtMethode() throws Exception {
        Diagram d = importieren();
        Node zahlbar = klasse(d, "interface", "Zahlbar", List.of(), List.of("+ preis(): double"));
        zahlbar.setParentId(knoten(d, "Kurs").getParentId());
        linie(d, "realization", knoten(d, "Kurs"), zahlbar);
        CodeAbgleich.ausfuehren(CodeAbgleich.planen(d, projekt));
        String neu = Files.readString(kursDatei);
        assertTrue(neu.contains("public class Kurs implements Zahlbar"), neu);
        assertTrue(neu.contains("@Override"), neu);
        assertTrue(neu.contains("public double preis()"), neu);
        kompiliert(projekt.resolve("src"), projekt.resolve("bin-test"));
    }

    @Test
    void geaenderteDateiNachVorschauBrichtAb() throws Exception {
        Diagram d = importieren();
        KlassenInhalt.setzen(knoten(d, "Kurs"), List.of("- titel: String", "- raum: int", "- x: int"),
                KlassenInhalt.methoden(knoten(d, "Kurs")));
        CodeAbgleich.Plan plan = CodeAbgleich.planen(d, projekt);
        Files.writeString(kursDatei, KURS + "// in Eclipse geändert\r\n", StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> CodeAbgleich.ausfuehren(plan));
        assertTrue(Files.readString(kursDatei).endsWith("// in Eclipse geändert\r\n"));
    }

    @Test
    void typAenderungIstNurVorschlag() throws Exception {
        Diagram d = importieren();
        KlassenInhalt.setzen(knoten(d, "Kurs"), List.of("- titel: String", "- raum: String"),
                KlassenInhalt.methoden(knoten(d, "Kurs")));
        CodeAbgleich.Plan plan = CodeAbgleich.planen(d, projekt);
        assertFalse(plan.hatAenderungen());
        assertTrue(plan.getVorschlaege().stream().anyMatch(v -> v.contains("'raum' hat im Code den Typ 'int'")));
    }

    @Test
    void klasseNurImCodeWirdNichtGeloescht() throws Exception {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Leer");
        CodeAbgleich.Plan plan = CodeAbgleich.planen(d, projekt);
        assertFalse(plan.hatAenderungen());
        assertTrue(plan.getVorschlaege().get(0).contains("schule.Kurs"));
    }

    @Test
    void sicherungBehaeltNurDieLetztenZehn() throws Exception {
        for (int i = 0; i < 12; i++) {
            Sicherung.anlegen(projekt, List.of(kursDatei), "Lauf " + i);
        }
        try (Stream<Path> s = Files.list(projekt.resolve(Sicherung.ORDNER))) {
            assertEquals(Sicherung.BEHALTEN, s.filter(Files::isDirectory).count());
        }
        assertTrue(Files.exists(projekt.resolve(Sicherung.ORDNER).resolve(".gitignore")));
    }

    @Test
    void neueTeileSindSauberEingerueckt() throws Exception {
        Diagram d = importieren();
        Node kurs = knoten(d, "Kurs");
        Node lehrer = klasse(d, "class", "Lehrer", List.of("- name: String"), List.of());
        lehrer.setParentId(kurs.getParentId());
        // Komposition Kurs -> Lehrer mit "viele" (List<Lehrer>)
        ziel(linie(d, "composition", kurs, lehrer), "*", "lehrer");
        List<String> methoden = new ArrayList<>(KlassenInhalt.methoden(kurs));
        methoden.add("+ anzahl(): int");
        KlassenInhalt.setzen(kurs, KlassenInhalt.attribute(kurs), methoden);

        CodeAbgleich.ausfuehren(CodeAbgleich.planen(d, projekt));
        String nachher = Files.readString(kursDatei, StandardCharsets.UTF_8);

        // Neues Feld steht eingerückt direkt nach den alten Feldern, mit Kompositions-Marker
        assertTrue(nachher.contains("    private int raum;\r\n    // UML: Komposition\r\n"
                + "    private List<Lehrer> lehrer = new ArrayList<>();\r\n"), nachher);
        // Neue Methode am Ende, eingerückt, mit TODO-Kommentar
        assertTrue(nachher.contains("\r\n\r\n    public int anzahl() {\r\n        // TODO Implementieren\r\n"
                + "        return 0;\r\n    }\r\n}"), nachher);
        // Importe nach dem package mit Leerzeile davor und danach
        assertTrue(nachher.startsWith("package schule;\r\n\r\nimport java.util."), nachher);
        assertTrue(nachher.contains("import java.util.List;\r\n") && nachher.contains("import java.util.ArrayList;\r\n"));
        // Kein einziges Zeilenende ohne \r (Windows-Datei bleibt Windows-Datei)
        assertFalse(nachher.replace("\r\n", "").contains("\n"));
        // Der alte Text ist unverändert vorhanden (nur ergänzt)
        String ohneNeues = nachher
                .replace("import java.util.List;\r\n", "").replace("import java.util.ArrayList;\r\n", "")
                .replace("    // UML: Komposition\r\n    private List<Lehrer> lehrer = new ArrayList<>();\r\n", "")
                .replace("\r\n    public int anzahl() {\r\n        // TODO Implementieren\r\n        return 0;\r\n    }\r\n", "")
                .replaceFirst("package schule;\r\n\r\n\r\n", "package schule;\r\n\r\n");
        assertEquals(KURS, ohneNeues);
        kompiliert(projekt.resolve("src"), projekt.resolve("bin"));
    }
}