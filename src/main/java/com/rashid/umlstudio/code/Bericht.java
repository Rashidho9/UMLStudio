package com.rashid.umlstudio.code;

import java.util.List;

/** Kleine Hilfe zum Zusammenbauen der Vorschau- und Berichtstexte. */
final class Bericht {

    private Bericht() {
    }

    /** Hängt eine Überschrift mit Liste an, aber nur, wenn die Liste nicht leer ist. */
    static void liste(StringBuilder sb, String titel, List<String> eintraege) {
        if (eintraege == null || eintraege.isEmpty()) {
            return;
        }
        sb.append('\n').append(titel).append(" (").append(eintraege.size()).append("):\n");
        for (String e : eintraege) {
            sb.append("  - ").append(e).append('\n');
        }
    }
}