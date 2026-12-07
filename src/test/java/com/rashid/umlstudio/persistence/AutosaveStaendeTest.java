package com.rashid.umlstudio.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rashid.umlstudio.model.Project;
import com.rashid.umlstudio.model.catalog.Catalog;

/** Punkt 16: mehrere rotierende Autosave-Stände (nur im Temp-Ordner). */
class AutosaveStaendeTest {

    @TempDir
    Path ordner;

    private static Project projekt(String name) {
        Project p = new Project(name);
        p.addDiagram(Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "D"));
        return p;
    }

    @Test
    void neuesterZuerstUndHoechstensAnzahl() throws Exception {
        Autosave a = new Autosave(ordner, 3, Duration.ZERO);
        for (int i = 1; i <= 5; i++) {
            a.speichern(projekt("Stand " + i));
        }
        List<Path> staende = a.staende();
        assertEquals(3, staende.size());
        assertEquals("Stand 5", a.laden(staende.get(0)).getName());
        assertEquals("Stand 4", a.laden(staende.get(1)).getName());
        assertEquals("Stand 3", a.laden(staende.get(2)).getName());
        assertEquals("Stand 5", a.laden().getName()); // alte API: neuester Stand
    }

    @Test
    void loeschenBehaeltStandAlsAelteren() throws Exception {
        Autosave a = new Autosave(ordner, 3, Duration.ZERO);
        a.speichern(projekt("A"));
        a.loeschen();
        assertFalse(a.vorhanden(), "keine Absturz-Frage beim nächsten Start");
        assertEquals(1, a.staende().size());
        assertEquals("A", a.laden(a.staende().get(0)).getName());
    }

    @Test
    void einStandUeberschreibtNur() throws Exception {
        Autosave a = new Autosave(ordner, 1, Duration.ZERO);
        a.speichern(projekt("A"));
        a.speichern(projekt("B"));
        assertEquals(1, a.staende().size());
        assertEquals("B", a.laden().getName());
        assertTrue(a.vorhanden());
    }

    @Test
    void jungeStaendeWerdenUeberschrieben() throws Exception {
        Autosave a = new Autosave(ordner, 3, Duration.ofMinutes(5));
        a.speichern(projekt("A"));
        a.speichern(projekt("B")); // A ist erst Sekunden alt -> überschrieben
        assertEquals(1, a.staende().size());
        // A künstlich alt machen: dann entsteht ein älterer Stand
        java.nio.file.Files.setLastModifiedTime(a.getDatei(), java.nio.file.attribute.FileTime
                .fromMillis(System.currentTimeMillis() - Duration.ofMinutes(10).toMillis()));
        a.speichern(projekt("C"));
        assertEquals(2, a.staende().size());
        assertEquals("B", a.laden(a.staende().get(1)).getName());
    }

    @Test
    void ungueltigeAnzahl() {
        assertThrows(IllegalArgumentException.class, () -> new Autosave(ordner, 0, Duration.ZERO));
    }
}