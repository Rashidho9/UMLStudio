package com.rashid.umlstudio.code;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Gemeinsame Hilfen für die Tests der UML-Code-Funktionen. */
final class CodeTestHilfe {

    private CodeTestHilfe() {
    }

    /** Legt ein Element mit Inhalt im Diagramm an. */
    static Node klasse(Diagram d, String kind, String name, List<String> attribute, List<String> methoden) {
        Node n = Catalog.neuesElement(Catalog.KLASSENDIAGRAMM, kind, name, 10, 10);
        KlassenInhalt.setzen(n, attribute, methoden);
        d.addNode(n);
        return n;
    }

    /** Legt eine Verbindung an. */
    static Edge linie(Diagram d, String art, Node von, Node nach) {
        Edge e = new Edge(art, von.getId(), nach.getId());
        d.addEdge(e);
        return e;
    }

    /** Setzt Multiplizität und Rolle am Ziel. */
    static void ziel(Edge e, String mult, String rolle) {
        VerbindungsDaten.setzen(e, VerbindungsDaten.MULT_ZIEL, mult);
        VerbindungsDaten.setzen(e, VerbindungsDaten.ROLLE_ZIEL, rolle);
    }

    /** Schreibt eine Datei (legt Ordner an). */
    static Path datei(Path wurzel, String relativ, String inhalt) throws IOException {
        Path p = wurzel.resolve(relativ);
        Files.createDirectories(p.getParent());
        Files.writeString(p, inhalt, StandardCharsets.UTF_8);
        return p;
    }

    /**
     * Kompiliert alle .java-Dateien unter dem Ordner mit dem echten Java-Compiler.
     * So prüfen die Tests, dass erzeugter Code wirklich gültig ist.
     */
    static void kompiliert(Path quellen, Path ausgabe) throws IOException {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        List<String> args = new ArrayList<>(List.of("-d", ausgabe.toString(), "-encoding", "UTF-8",
                "-proc:none", "-Xlint:none"));
        try (var s = Files.walk(quellen)) {
            s.filter(p -> p.toString().endsWith(".java"))
             .filter(p -> !p.toString().contains(Sicherung.ORDNER))
             .forEach(p -> args.add(p.toString()));
        }
        java.io.ByteArrayOutputStream fehler = new java.io.ByteArrayOutputStream();
        int code = javac.run(null, null, fehler, args.toArray(String[]::new));
        assertTrue(code == 0, "Der Code kompiliert nicht:\n" + fehler.toString(StandardCharsets.UTF_8));
    }
}