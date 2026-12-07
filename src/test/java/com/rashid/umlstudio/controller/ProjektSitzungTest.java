package com.rashid.umlstudio.controller;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rashid.umlstudio.model.Project;
import com.rashid.umlstudio.persistence.ProjectStore;

/** Punkt 7: mehrere Diagramme in einem Projekt. */
class ProjektSitzungTest {

    @TempDir
    Path ordner;

    @Test
    void leeresProjektBekommtEinDiagramm() {
        ProjektSitzung s = new ProjektSitzung(new Project("P"));
        assertEquals(1, s.namen().size());
        assertNotNull(s.controller());
    }

    @Test
    void neuWechselnUmbenennenLoeschen() {
        ProjektSitzung s = new ProjektSitzung(new Project("P"));
        long v0 = s.gesamtVersion();
        s.neuesDiagramm("Bestellung");
        assertEquals(List.of("Klassendiagramm", "Bestellung"), s.namen());
        assertEquals(1, s.getAktuell());
        assertTrue(s.gesamtVersion() > v0);

        DocumentController zweiter = s.controller();
        zweiter.elementHinzufuegen("class", "Artikel", 10, 10);
        assertTrue(s.wechseln(0));
        assertEquals(0, s.controller().getDiagram().getNodes().size(), "eigene Inhalte je Diagramm");
        assertTrue(s.wechseln(1));
        assertSame(zweiter, s.controller(), "Controller (und Undo) bleibt erhalten");
        assertFalse(s.wechseln(1));
        assertFalse(s.wechseln(5));

        assertNull(s.umbenennen("Bestellungen"));
        assertNotNull(s.umbenennen(" "));
        assertEquals("Bestellungen", s.namen().get(1));

        long vorher = s.gesamtVersion();
        assertNull(s.loeschen());
        assertEquals(List.of("Klassendiagramm"), s.namen());
        assertTrue(s.gesamtVersion() > vorher, "Löschen zählt als Änderung");
        assertNotNull(s.loeschen(), "letztes Diagramm bleibt");
    }

    @Test
    void freierNameIstEindeutig() {
        ProjektSitzung s = new ProjektSitzung(new Project("P"));
        s.neuesDiagramm(null);
        assertEquals("Diagramm 2", s.namen().get(1));
        assertEquals("Diagramm 3", s.freierName());
    }

    @Test
    void mehrereDiagrammeWerdenGespeichertUndGeladen() throws Exception {
        ProjektSitzung s = new ProjektSitzung(new Project("P"));
        s.controller().elementHinzufuegen("class", "Kunde", 10, 10);
        s.neuesDiagramm("Lager");
        s.controller().elementHinzufuegen("class", "Regal", 10, 10);
        Path datei = ProjectStore.speichern(s.getProjekt(), ordner.resolve("p.umls"));
        Project geladen = ProjectStore.laden(datei);
        assertEquals(2, geladen.getDiagrams().size());
        assertEquals("Lager", geladen.getDiagrams().get(1).getName());
        assertEquals("Regal", geladen.getDiagrams().get(1).getNodes().get(0).getName());
    }
}