package com.rashid.umlstudio.code;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Findet den Quellordner (source folder) eines Java-Projekts und seine .java-Dateien. */
public final class QuellOrdner {

    /** Ordner, die nie durchsucht werden (Build-Ausgaben, Git, Sicherungen). */
    private static final Set<String> AUSLASSEN = Set.of(".git", "target", "bin", "build", "out",
            ".gradle", ".idea", ".settings", "node_modules", Sicherung.ORDNER);

    private QuellOrdner() {
    }

    /**
     * Quellordner für vorhandenen Code: src/main/java (Maven/Gradle),
     * sonst src (Eclipse), sonst der Ordner selbst.
     */
    public static Path finden(Path projekt) {
        Path maven = projekt.resolve("src").resolve("main").resolve("java");
        if (Files.isDirectory(maven)) {
            return maven;
        }
        Path src = projekt.resolve("src");
        if (Files.isDirectory(src)) {
            return src;
        }
        return projekt;
    }

    /** Quellordner für neuen Code: wie {@link #finden}, aber legt bei Bedarf "src" an. */
    public static Path fuerNeuenCode(Path projekt) {
        Path vorhanden = finden(projekt);
        if (!vorhanden.equals(projekt)) {
            return vorhanden;
        }
        if (Files.exists(projekt.resolve("pom.xml")) || Files.exists(projekt.resolve("build.gradle"))) {
            return projekt.resolve("src").resolve("main").resolve("java");
        }
        return projekt.resolve("src");
    }

    /** Liefert alle .java-Dateien unterhalb des Ordners (ohne Testordner und Build-Ausgaben). */
    public static List<Path> javaDateien(Path wurzel) throws IOException {
        List<Path> ergebnis = new ArrayList<>();
        if (!Files.isDirectory(wurzel)) {
            return ergebnis;
        }
        try (Stream<Path> alle = Files.walk(wurzel)) {
            alle.filter(p -> p.toString().endsWith(".java"))
                .filter(Files::isRegularFile)
                .filter(p -> !ausgelassen(wurzel, p))
                .sorted()
                .forEach(ergebnis::add);
        }
        return ergebnis;
    }

    private static boolean ausgelassen(Path wurzel, Path datei) {
        Path relativ = wurzel.relativize(datei);
        // Vorgänger merken, damit auch "src" als Wurzel mit "test" darunter erkannt wird
        String vorher = wurzel.getFileName() == null ? "" : wurzel.getFileName().toString();
        for (int i = 0; i < relativ.getNameCount() - 1; i++) {
            String teil = relativ.getName(i).toString();
            if (AUSLASSEN.contains(teil)) {
                return true;
            }
            // src/test/... enthält Tests, keine Fachklassen
            if (teil.equals("test") && vorher.equals("src")) {
                return true;
            }
            vorher = teil;
        }
        return false;
    }
}