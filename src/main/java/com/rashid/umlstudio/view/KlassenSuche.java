package com.rashid.umlstudio.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;

/**
 * Punkt 9: Suche nach Klassen (Strg+F). Findet Elemente über den Namen und
 * über Attribute oder Methoden. Bessere Treffer stehen vorne. Ohne JavaFX.
 */
public final class KlassenSuche {

    /** Ein Treffer mit Grund, z. B. "Name" oder "Attribut - kunde: Kunde". */
    public record Treffer(Node element, int rang, String grund) {
    }

    private KlassenSuche() {
    }

    /**
     * @param text Suchtext, Groß/Klein egal; leer = keine Treffer
     * @return Treffer, beste zuerst (gleicher Name, Name beginnt so, Name enthält, Inhalt)
     */
    public static List<Treffer> suchen(Diagram d, String text) {
        List<Treffer> liste = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return liste;
        }
        String s = text.trim().toLowerCase(Locale.ROOT);
        for (Node n : d.getNodes()) {
            String name = n.getName() == null ? "" : n.getName().toLowerCase(Locale.ROOT);
            if (name.equals(s)) {
                liste.add(new Treffer(n, 0, "Name"));
            } else if (name.startsWith(s)) {
                liste.add(new Treffer(n, 1, "Name beginnt so"));
            } else if (name.contains(s)) {
                liste.add(new Treffer(n, 2, "Name enthält"));
            } else if (KlassenInhalt.unterstuetzt(n)) {
                String fund = inhalt(n, s);
                if (fund != null) {
                    liste.add(new Treffer(n, 3, fund));
                }
            }
        }
        liste.sort(Comparator.comparingInt(Treffer::rang)
                .thenComparing(t -> t.element().getName(), String.CASE_INSENSITIVE_ORDER));
        return liste;
    }

    private static String inhalt(Node n, String s) {
        for (String z : KlassenInhalt.attribute(n)) {
            if (z.toLowerCase(Locale.ROOT).contains(s)) {
                return "Attribut " + z.trim();
            }
        }
        for (String z : KlassenInhalt.methoden(n)) {
            if (z.toLowerCase(Locale.ROOT).contains(s)) {
                return "Methode " + z.trim();
            }
        }
        return null;
    }

    /** Nächster Index beim wiederholten Suchen (Enter oder F3), springt am Ende zum Anfang. */
    public static int naechster(int aktuell, int anzahl) {
        return anzahl <= 0 ? -1 : Math.floorMod(aktuell + 1, anzahl);
    }
}