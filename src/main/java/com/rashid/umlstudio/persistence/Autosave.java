package com.rashid.umlstudio.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import com.rashid.umlstudio.model.Project;

/**
 * Automatische Sicherung des aktuellen Projekts.
 * Die Datei liegt standardmäßig unter Benutzerordner/.umlstudio/autosave.umls.
 * Nutzt intern den sicheren ProjectStore (Temp-Datei, dann ersetzen).
 */
public final class Autosave {

    /** Dateiname der automatischen Sicherung. */
    public static final String DATEINAME = "autosave" + ProjectStore.ENDUNG;

    /** NEU (Punkt 16): so viele Stände werden aufgehoben (neuester + ältere). */
    public static final int STANDARD_ANZAHL = 5;

    private final Path datei;
    private final Path ordner;
    private final int anzahl;
    private final java.time.Duration abstand;

    /**
     * @param ordner Ordner für die Sicherung; wird beim Speichern bei Bedarf angelegt
     */
    public Autosave(Path ordner) {
        this(ordner, STANDARD_ANZAHL, STANDARD_ABSTAND);
    }

    /** NEU (Punkt 16): ein neuer älterer Stand entsteht höchstens alle 5 Minuten. */
    public static final java.time.Duration STANDARD_ABSTAND = java.time.Duration.ofMinutes(5);

    /**
     * NEU (Punkt 16): mit rotierenden Ständen.
     *
     * @param anzahl  wie viele Stände insgesamt aufgehoben werden (mindestens 1)
     * @param abstand Mindestalter des neuesten Stands, bevor er zu einem älteren Stand wird;
     *                jüngere Stände werden einfach überschrieben (sonst wären alle Stände
     *                nur 30 Sekunden auseinander)
     */
    public Autosave(Path ordner, int anzahl, java.time.Duration abstand) {
        if (ordner == null) {
            throw new IllegalArgumentException("Ordner darf nicht null sein.");
        }
        if (anzahl < 1) {
            throw new IllegalArgumentException("Anzahl muss mindestens 1 sein.");
        }
        this.ordner = ordner;
        this.anzahl = anzahl;
        this.abstand = abstand == null ? java.time.Duration.ZERO : abstand;
        this.datei = ordner.resolve(DATEINAME);
    }

    /** NEU (Punkt 16): Datei eines älteren Stands, z. B. autosave-2.umls (1 = vorletzter). */
    public Path alterStand(int nummer) {
        return ordner.resolve("autosave-" + nummer + ProjectStore.ENDUNG);
    }

    /**
     * NEU (Punkt 16): alle vorhandenen Stände, neuester zuerst
     * (autosave.umls, autosave-1.umls, autosave-2.umls, ...).
     */
    public List<Path> staende() {
        List<Path> liste = new ArrayList<>();
        if (Files.isRegularFile(datei)) {
            liste.add(datei);
        }
        for (int i = 1; i < anzahl; i++) {
            if (Files.isRegularFile(alterStand(i))) {
                liste.add(alterStand(i));
            }
        }
        return liste;
    }

    /** NEU (Punkt 16): lädt einen bestimmten Stand aus {@link #staende()}. */
    public Project laden(Path stand) throws ProjektDateiException {
        return ProjectStore.laden(stand);
    }

    /**
     * Schiebt den neuesten Stand in die Reihe der älteren Stände:
     * autosave-3 -> autosave-4, ..., autosave -> autosave-1. Der älteste fällt weg.
     */
    private void rotieren(boolean immer) throws IOException {
        if (!Files.isRegularFile(datei)) {
            return;
        }
        if (!immer) {
            long alter = System.currentTimeMillis() - Files.getLastModifiedTime(datei).toMillis();
            if (alter < abstand.toMillis()) {
                return; // zu jung: wird überschrieben
            }
        }
        if (anzahl == 1) {
            return; // nur ein Stand: wird einfach überschrieben
        }
        Files.deleteIfExists(alterStand(anzahl - 1));
        for (int i = anzahl - 2; i >= 1; i--) {
            if (Files.isRegularFile(alterStand(i))) {
                Files.move(alterStand(i), alterStand(i + 1), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Files.copy(datei, alterStand(1), StandardCopyOption.REPLACE_EXISTING);
    }

    /** Sicherung im Benutzerordner, z. B. C:\Users\rashi\.umlstudio. */
    public static Autosave standard() {
        return new Autosave(Path.of(System.getProperty("user.home"), ".umlstudio"));
    }

    /** Pfad der Sicherungsdatei. */
    public Path getDatei() {
        return datei;
    }

    /**
     * Schreibt das Projekt in die Sicherungsdatei.
     * GEÄNDERT (Punkt 16): der bisherige Stand wird vorher als autosave-1 aufgehoben.
     */
    public void speichern(Project projekt) throws ProjektDateiException {
        try {
            rotieren(false);
        } catch (IOException e) {
            // Rotieren ist nicht kritisch: der neue Stand wird trotzdem gespeichert.
            System.err.println("Ältere Autosave-Stände konnten nicht verschoben werden: " + e.getMessage());
        }
        ProjectStore.speichern(projekt, datei);
    }

    /** true, wenn eine Sicherung vom letzten Mal existiert. */
    public boolean vorhanden() {
        return Files.isRegularFile(datei);
    }

    /** Lädt die Sicherung und prüft sie wie eine normale Projektdatei. */
    public Project laden() throws ProjektDateiException {
        return ProjectStore.laden(datei);
    }

    /**
     * Entfernt die (neueste) Sicherung; ein Fehler dabei ist nicht kritisch.
     * GEÄNDERT (Punkt 16): der Stand bleibt als autosave-1 erhalten, damit man
     * ihn über „Datei → Ältere Sicherung öffnen …“ noch zurückholen kann.
     */
    public void loeschen() {
        try {
            rotieren(true);
            Files.deleteIfExists(datei);
        } catch (IOException e) {
            System.err.println("Autosave konnte nicht gelöscht werden: " + e.getMessage());
        }
    }
}