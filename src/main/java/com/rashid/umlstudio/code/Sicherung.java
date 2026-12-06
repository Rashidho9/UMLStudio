package com.rashid.umlstudio.code;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Legt vor jedem Schreiben in vorhandene Dateien eine Sicherung (backup) an:
 * {@code <Projekt>/.uml-sicherungen/<Datum-Uhrzeit>/...}. Es bleiben die letzten 10.
 */
public final class Sicherung {

    /** Name des Sicherungsordners im Zielprojekt. */
    public static final String ORDNER = ".uml-sicherungen";
    /** So viele Sicherungen bleiben erhalten. */
    public static final int BEHALTEN = 10;

    private static final DateTimeFormatter STEMPEL = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private Sicherung() {
    }

    /**
     * Kopiert die Dateien in einen neuen Sicherungsordner und schreibt den Bericht dazu.
     *
     * @param projekt Wurzel des Zielprojekts
     * @param dateien vorhandene Dateien, die gleich geändert werden
     * @param bericht Text für bericht.txt (was geändert wird)
     * @return der neue Sicherungsordner
     */
    public static Path anlegen(Path projekt, Collection<Path> dateien, String bericht) throws IOException {
        Path basis = projekt.resolve(ORDNER);
        Files.createDirectories(basis);
        // Git soll die Sicherungen nicht hochladen
        Path ignorieren = basis.resolve(".gitignore");
        if (!Files.exists(ignorieren)) {
            Files.writeString(ignorieren, "*\n", StandardCharsets.UTF_8);
        }
        String stempel = LocalDateTime.now().format(STEMPEL);
        Path ziel = basis.resolve(stempel);
        int nr = 2;
        while (Files.exists(ziel)) {
            ziel = basis.resolve(stempel + "-" + nr++);
        }
        Files.createDirectories(ziel);
        for (Path datei : dateien) {
            if (!Files.isRegularFile(datei)) {
                continue;
            }
            Path relativ = datei.toAbsolutePath().startsWith(projekt.toAbsolutePath())
                    ? projekt.toAbsolutePath().relativize(datei.toAbsolutePath())
                    : datei.getFileName();
            Path kopie = ziel.resolve(relativ.toString());
            Files.createDirectories(kopie.getParent());
            Files.copy(datei, kopie, StandardCopyOption.COPY_ATTRIBUTES);
        }
        Files.writeString(ziel.resolve("bericht.txt"),
                bericht == null ? "" : bericht.replace("\n", System.lineSeparator()), StandardCharsets.UTF_8);
        aufraeumen(basis);
        return ziel;
    }

    /** Löscht die ältesten Sicherungsordner, bis nur noch {@link #BEHALTEN} übrig sind. */
    static void aufraeumen(Path basis) throws IOException {
        List<Path> ordner = new ArrayList<>();
        try (Stream<Path> s = Files.list(basis)) {
            s.filter(Files::isDirectory)
             .filter(p -> p.getFileName().toString().matches("\\d{8}-\\d{6}(-\\d+)?"))
             .sorted()
             .forEach(ordner::add);
        }
        // Namen sind Datum-Uhrzeit, daher sortiert die Textreihenfolge von alt nach neu.
        while (ordner.size() > BEHALTEN) {
            loeschen(ordner.remove(0));
        }
    }

    private static void loeschen(Path ordner) throws IOException {
        try (Stream<Path> s = Files.walk(ordner)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }
}