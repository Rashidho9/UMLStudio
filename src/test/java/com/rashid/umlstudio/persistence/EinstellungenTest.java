package com.rashid.umlstudio.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Oberfläche 1A: Einstellungen nur im Temp-Ordner testen. */
class EinstellungenTest {

    @TempDir
    Path ordner;

    @Test
    void standardwerte() {
        Einstellungen e = new Einstellungen(ordner);
        assertTrue(e.einfuehrungZeigen());
        assertEquals(Einstellungen.DESIGN_HELL, e.design());
    }

    @Test
    void speichernUndWiederLesen() {
        Einstellungen e = new Einstellungen(ordner.resolve("neu"));
        e.setEinfuehrungZeigen(false);
        e.setDesign(Einstellungen.DESIGN_DUNKEL);
        Einstellungen wieder = new Einstellungen(ordner.resolve("neu"));
        assertFalse(wieder.einfuehrungZeigen());
        assertEquals(Einstellungen.DESIGN_DUNKEL, wieder.design());
    }

    @Test
    void kaputteDateiGibtStandardwerte() throws Exception {
        Files.writeString(ordner.resolve(Einstellungen.DATEINAME), "design=\\u00zz kaputt");
        Einstellungen e = new Einstellungen(ordner);
        assertEquals(Einstellungen.DESIGN_HELL, e.design());
        e.setDesign("quatsch");
        assertEquals(Einstellungen.DESIGN_HELL, e.design());
    }

    @Test
    void ladenAusReaderMeldetFehlerVerstaendlich() {
        var ex = org.junit.jupiter.api.Assertions.assertThrows(ProjektDateiException.class,
                () -> ProjectStore.laden(new StringReader("{\"app\":\"anderes\"}"), "test.umls"));
        assertTrue(ex.getMessage().contains("test.umls"));
    }
}