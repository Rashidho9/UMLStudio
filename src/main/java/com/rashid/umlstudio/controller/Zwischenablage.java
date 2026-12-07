package com.rashid.umlstudio.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.Node;

/**
 * Punkt 8: Interne Zwischenablage für Elemente und Linien (Kopieren/Einfügen).
 * Hält tiefe Kopien, damit spätere Änderungen am Original nichts verändern.
 * Eine Ablage kann für alle Diagramme der Sitzung benutzt werden.
 */
public final class Zwischenablage {

    /** Versatz je Einfügen, damit die Kopie nicht genau auf dem Original liegt. */
    public static final double VERSATZ = 30;

    /** Kopien; die Reihenfolge entspricht {@link #alteIds}. */
    private final List<Node> knoten = new ArrayList<>();
    /** Ursprüngliche IDs (für Linien und Pakete innerhalb der Kopie). */
    private final List<String> alteIds = new ArrayList<>();
    /** Ursprüngliche Eltern-ID je Kopie. */
    private final List<String> alteEltern = new ArrayList<>();
    private final List<Edge> kanten = new ArrayList<>();
    private int einfuegungen;

    public boolean istLeer() {
        return knoten.isEmpty();
    }

    public int anzahl() {
        return knoten.size();
    }

    /** Merkt sich Kopien der Elemente und der Linien zwischen ihnen. */
    void setzen(List<Node> neueKnoten, List<Edge> alleKanten) {
        knoten.clear();
        kanten.clear();
        alteIds.clear();
        alteEltern.clear();
        einfuegungen = 0;
        Map<String, Node> ids = new HashMap<>();
        neueKnoten.forEach(n -> ids.put(n.getId(), n));
        for (Node n : neueKnoten) {
            knoten.add(kopie(n));
            alteIds.add(n.getId());
            alteEltern.add(n.getParentId());
        }
        for (Edge e : alleKanten) {
            if (ids.containsKey(e.getSourceId()) && ids.containsKey(e.getTargetId())) {
                kanten.add(kopie(e, e.getSourceId(), e.getTargetId()));
            }
        }
    }

    /** Ergebnis eines Einfügens: neue Objekte mit neuen IDs. */
    record Einfuegung(List<Node> knoten, List<Edge> kanten) {
    }

    /**
     * Erstellt frische Kopien mit neuen IDs. Jedes weitere Einfügen liegt
     * etwas weiter rechts unten.
     *
     * @param zielX falls nicht NaN: linke obere Ecke der Einfügung (z. B. Rechtsklick-Position)
     */
    Einfuegung neueKopien(double zielX, double zielY) {
        einfuegungen++;
        double dx = VERSATZ * einfuegungen;
        double dy = VERSATZ * einfuegungen;
        if (!Double.isNaN(zielX) && !knoten.isEmpty()) {
            double minX = knoten.stream().mapToDouble(Node::getX).min().orElse(0);
            double minY = knoten.stream().mapToDouble(Node::getY).min().orElse(0);
            dx = zielX - minX;
            dy = zielY - minY;
        }
        Map<String, String> neueIds = new LinkedHashMap<>();
        List<Node> neu = new ArrayList<>();
        for (int i = 0; i < knoten.size(); i++) {
            Node k = kopie(knoten.get(i));
            k.verschieben(dx, dy);
            neueIds.put(alteIds.get(i), k.getId());
            neu.add(k);
        }
        for (int i = 0; i < knoten.size(); i++) {
            String alterVater = alteEltern.get(i);
            if (alterVater != null && neueIds.containsKey(alterVater)) {
                neu.get(i).setParentId(neueIds.get(alterVater)); // Paket mitkopiert
            }
        }
        List<Edge> neueKanten = new ArrayList<>();
        for (Edge e : kanten) {
            neueKanten.add(kopie(e, neueIds.get(e.getSourceId()), neueIds.get(e.getTargetId())));
        }
        return new Einfuegung(neu, neueKanten);
    }

    /** Tiefe Kopie mit neuer ID und ohne Elternteil. */
    private static Node kopie(Node n) {
        Node k = new Node(n.getKind(), n.getName(), n.getX(), n.getY());
        k.setGroesse(n.getW(), n.getH());
        n.getProps().forEach((s, w) -> k.getProps().put(s, tief(w)));
        return k;
    }

    private static Edge kopie(Edge e, String quelle, String ziel) {
        Edge k = new Edge(e.getKind(), quelle, ziel);
        k.setName(e.getName());
        e.getProps().forEach((s, w) -> k.getProps().put(s, tief(w)));
        return k;
    }

    private static Object tief(Object w) {
        if (w instanceof List<?> l) {
            List<Object> kopie = new ArrayList<>();
            l.forEach(x -> kopie.add(tief(x)));
            return kopie;
        }
        if (w instanceof Map<?, ?> m) {
            Map<Object, Object> kopie = new LinkedHashMap<>();
            m.forEach((a, b) -> kopie.put(a, tief(b)));
            return kopie;
        }
        return w;
    }
}