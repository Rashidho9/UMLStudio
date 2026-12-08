package com.rashid.umlstudio.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Project;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** NEU (Oberfläche 1A): Das mitgelieferte Beispiel „Webshop“ muss sich laden lassen. */
class BeispielRessourceTest {

    @Test
    void webshopBeispielLaesstSichLaden() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/com/rashid/umlstudio/beispiele/webshop.umls")) {
            assertNotNull(in, "Beispieldatei fehlt im Programm");
            Project p = ProjectStore.laden(new InputStreamReader(in, StandardCharsets.UTF_8), "webshop.umls");
            assertEquals(1, p.getDiagrams().size());
            Diagram d = p.getDiagrams().get(0);
            assertEquals("class", d.getType());
            assertEquals(9, d.getNodes().size());
            assertEquals(8, d.getEdges().size());
            // jede Linie zeigt auf vorhandene Elemente
            d.getEdges().forEach(e -> {
                assertTrue(d.node(e.getSourceId()).isPresent());
                assertTrue(d.node(e.getTargetId()).isPresent());
            });
        }
    }
}