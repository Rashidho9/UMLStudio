package com.rashid.umlstudio;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/** Punkt 13: Version im Programm = Version in der pom.xml; LICENSE vorhanden. */
class VersionTest {

    private static Path projektOrdner() {
        Path p = Path.of("").toAbsolutePath();
        while (p != null && !Files.exists(p.resolve("pom.xml"))) {
            p = p.getParent();
        }
        return p;
    }

    @Test
    void versionPasstZurPom() throws Exception {
        Path ordner = projektOrdner();
        assumeTrue(ordner != null, "pom.xml nicht gefunden (Test läuft außerhalb des Projekts)");
        String pom = Files.readString(ordner.resolve("pom.xml"));
        assertTrue(pom.contains("<version>" + UmlStudioApp.VERSION + "</version>"), "pom.xml-Version anders");
        String lizenz = Files.readString(ordner.resolve("LICENSE"));
        assertTrue(lizenz.startsWith("MIT License") && lizenz.contains("Rashid Hosseini"));
    }
}