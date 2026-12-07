package com.rashid.umlstudio.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Punkt 6: Ordnet ein Diagramm automatisch an ("Neu anordnen").
 *
 * Idee (vereinfachtes Schichten-Layout, englisch "layered layout"):
 * 1. Oberklassen und Schnittstellen stehen ÜBER ihren Unterklassen.
 * 2. In jeder Schicht wird nach den Nachbarn darüber sortiert (weniger Kreuzungen).
 * 3. Zu breite Schichten werden umgebrochen (höchstens {@link #MAX_PRO_REIHE} Elemente).
 * 4. Pakete werden zuerst innen angeordnet und dann wie ein großes Element behandelt.
 *
 * Reine Logik ohne JavaFX, daher gut testbar.
 */
public final class AutoLayout {

    public static final double RAND = 40;
    public static final double ABSTAND_X = 60;
    public static final double ABSTAND_Y = 80;
    public static final int MAX_PRO_REIHE = 5;
    private static final double PAKET_INNEN = 20;
    private static final double PAKET_KOPF = 40;

    private AutoLayout() {
    }

    /** Ordnet alle Elemente neu an. Größen bleiben gleich, nur Pakete wachsen mit. */
    public static void anordnen(Diagram d) {
        gruppe(d, null, RAND, RAND);
    }

    /**
     * Ordnet alle direkten Kinder von elternId (null = oberste Ebene) ab (x0, y0) an.
     *
     * @return {Breite, Höhe} des belegten Bereichs
     */
    private static double[] gruppe(Diagram d, String elternId, double x0, double y0) {
        List<Node> glieder = new ArrayList<>();
        for (Node n : d.getNodes()) {
            if (Objects.equals(n.getParentId(), elternId)
                    || (elternId == null && n.getParentId() != null && d.node(n.getParentId()).isEmpty())) {
                glieder.add(n);
            }
        }
        if (glieder.isEmpty()) {
            return new double[] { 0, 0 };
        }
        // Pakete: erst den Inhalt anordnen, dann die Größe anpassen
        for (Node n : glieder) {
            if (!d.childrenOf(n.getId()).isEmpty()) {
                double[] innen = gruppe(d, n.getId(), n.getX() + PAKET_INNEN, n.getY() + PAKET_KOPF);
                // Paket passend zum Inhalt (mindestens 200 breit)
                n.setGroesse(Math.max(200, innen[0] + 2 * PAKET_INNEN), innen[1] + PAKET_KOPF + PAKET_INNEN);
            }
        }

        Map<String, Node> nachId = new LinkedHashMap<>();
        glieder.forEach(n -> nachId.put(n.getId(), n));
        Map<String, Integer> schicht = schichten(d, nachId);

        // Schichten sammeln, zuerst nach bisheriger Lage sortiert (stabil für den Nutzer)
        int maxSchicht = schicht.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<List<Node>> schichten = new ArrayList<>();
        for (int i = 0; i <= maxSchicht; i++) {
            schichten.add(new ArrayList<>());
        }
        glieder.stream()
                .sorted(Comparator.comparingDouble(Node::getY).thenComparingDouble(Node::getX)
                        .thenComparing(Node::getName, Comparator.nullsFirst(Comparator.naturalOrder())))
                .forEach(n -> schichten.get(schicht.get(n.getId())).add(n));

        // Nachbarn in der Schicht darüber bestimmen die Reihenfolge (Schwerpunkt)
        Map<String, Double> position = new HashMap<>();
        List<List<Node>> reihen = new ArrayList<>();
        for (List<Node> s : schichten) {
            if (s.isEmpty()) {
                continue;
            }
            Map<String, Double> schwerpunkt = new HashMap<>();
            for (int i = 0; i < s.size(); i++) {
                Node n = s.get(i);
                double summe = 0;
                int anzahl = 0;
                for (Edge e : d.getEdges()) {
                    String andere = andereSeite(d, e, n.getId(), nachId);
                    if (andere != null && position.containsKey(andere)) {
                        summe += position.get(andere);
                        anzahl++;
                    }
                }
                schwerpunkt.put(n.getId(), anzahl == 0 ? 1000 + i : summe / anzahl);
            }
            s.sort(Comparator.comparingDouble(n -> schwerpunkt.get(n.getId())));
            for (int start = 0; start < s.size(); start += MAX_PRO_REIHE) {
                List<Node> reihe = s.subList(start, Math.min(s.size(), start + MAX_PRO_REIHE));
                for (int i = 0; i < reihe.size(); i++) {
                    position.put(reihe.get(i).getId(), (double) i);
                }
                reihen.add(new ArrayList<>(reihe));
            }
        }

        // Reihen zentriert untereinander setzen
        double maxBreite = 0;
        for (List<Node> r : reihen) {
            maxBreite = Math.max(maxBreite, reihenBreite(r));
        }
        double y = y0;
        for (List<Node> r : reihen) {
            double x = x0 + (maxBreite - reihenBreite(r)) / 2;
            double hoehe = 0;
            for (Node n : r) {
                verschieben(d, n, x - n.getX(), y - n.getY());
                x += n.getW() + ABSTAND_X;
                hoehe = Math.max(hoehe, n.getH());
            }
            y += hoehe + ABSTAND_Y;
        }
        return new double[] { maxBreite, Math.max(0, y - y0 - ABSTAND_Y) };
    }

    /**
     * Schicht je Element: Oberklasse/Schnittstelle 0, Unterklasse eine Schicht tiefer.
     * Zyklen (ungültig, aber möglich) werden nach höchstens n Runden abgebrochen.
     */
    static Map<String, Integer> schichten(Diagram d, Map<String, Node> glieder) {
        Map<String, Integer> schicht = new HashMap<>();
        glieder.keySet().forEach(id -> schicht.put(id, 0));
        for (int runde = 0; runde < glieder.size(); runde++) {
            boolean geaendert = false;
            for (Edge e : d.getEdges()) {
                if (!"generalization".equals(e.getKind()) && !"realization".equals(e.getKind())) {
                    continue;
                }
                String kind = vertreter(d, e.getSourceId(), glieder);
                String eltern = vertreter(d, e.getTargetId(), glieder);
                if (kind == null || eltern == null || kind.equals(eltern)) {
                    continue;
                }
                int soll = schicht.get(eltern) + 1;
                if (schicht.get(kind) < soll && soll < glieder.size()) {
                    schicht.put(kind, soll);
                    geaendert = true;
                }
            }
            if (!geaendert) {
                break;
            }
        }
        return schicht;
    }

    /** Element dieser Gruppe, das den Knoten enthält (er selbst oder ein Paket darüber). */
    private static String vertreter(Diagram d, String id, Map<String, Node> glieder) {
        String aktuell = id;
        for (int schutz = 0; aktuell != null && schutz < 100; schutz++) {
            if (glieder.containsKey(aktuell)) {
                return aktuell;
            }
            aktuell = d.node(aktuell).map(Node::getParentId).orElse(null);
        }
        return null;
    }

    private static String andereSeite(Diagram d, Edge e, String id, Map<String, Node> glieder) {
        String q = vertreter(d, e.getSourceId(), glieder);
        String z = vertreter(d, e.getTargetId(), glieder);
        if (id.equals(q) && z != null && !z.equals(id)) {
            return z;
        }
        if (id.equals(z) && q != null && !q.equals(id)) {
            return q;
        }
        return null;
    }

    private static double reihenBreite(List<Node> reihe) {
        double b = 0;
        for (Node n : reihe) {
            b += n.getW();
        }
        return b + Math.max(0, reihe.size() - 1) * ABSTAND_X;
    }

    /** Verschiebt ein Element mitsamt Inhalt (bei Paketen). */
    private static void verschieben(Diagram d, Node n, double dx, double dy) {
        n.verschieben(dx, dy);
        for (String id : d.descendants(n.getId())) {
            d.node(id).ifPresent(k -> k.verschieben(dx, dy));
        }
    }
}