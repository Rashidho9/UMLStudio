package com.rashid.umlstudio.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Oberfläche 1A: kleine Einstellungen der Oberfläche (Ersteinführung, Design).
 * Datei: Benutzerordner/.umlstudio/einstellungen.properties.
 * Fehler beim Lesen oder Schreiben sind nicht schlimm: dann gelten die Standardwerte.
 */
public final class Einstellungen {

    public static final String DATEINAME = "einstellungen.properties";
    public static final String EINFUEHRUNG = "einfuehrung.zeigen";
    public static final String DESIGN = "design";
    public static final String DESIGN_HELL = "hell";
    public static final String DESIGN_DUNKEL = "dunkel";

    private final Path datei;
    private final Properties werte = new Properties();

    public Einstellungen(Path ordner) {
        this.datei = ordner.resolve(DATEINAME);
        if (Files.isRegularFile(datei)) {
            try (InputStream in = Files.newInputStream(datei)) {
                werte.load(in);
            } catch (IOException | IllegalArgumentException e) {
                werte.clear(); // kaputte Datei: Standardwerte
            }
        }
    }

    /** Einstellungen im Benutzerordner (gleicher Ordner wie die automatische Sicherung). */
    public static Einstellungen standard() {
        return new Einstellungen(Path.of(System.getProperty("user.home"), ".umlstudio"));
    }

    public boolean einfuehrungZeigen() {
        return !"false".equals(werte.getProperty(EINFUEHRUNG));
    }

    public void setEinfuehrungZeigen(boolean an) {
        werte.setProperty(EINFUEHRUNG, Boolean.toString(an));
        speichern();
    }

    public String design() {
        return DESIGN_DUNKEL.equals(werte.getProperty(DESIGN)) ? DESIGN_DUNKEL : DESIGN_HELL;
    }

    public void setDesign(String design) {
        werte.setProperty(DESIGN, DESIGN_DUNKEL.equals(design) ? DESIGN_DUNKEL : DESIGN_HELL);
        speichern();
    }

    /** @return true, wenn gespeichert wurde */
    boolean speichern() {
        try {
            Files.createDirectories(datei.getParent());
            try (OutputStream out = Files.newOutputStream(datei)) {
                werte.store(out, "UMLStudio Einstellungen");
            }
            return true;
        } catch (IOException e) {
            System.err.println("Einstellungen konnten nicht gespeichert werden: " + e.getMessage());
            return false;
        }
    }

    public Path getDatei() {
        return datei;
    }
}