package com.rashid.umlstudio.code;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.rashid.umlstudio.code.KlassenModell.Art;
import com.rashid.umlstudio.code.KlassenModell.Feld;
import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.KlassenLayout;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;
import com.rashid.umlstudio.model.catalog.Catalog;

/**
 * Richtung Code -> UML, Teil 2: baut aus {@link KlassenModell}-Objekten ein
 * Klassendiagramm mit Paketen, Klassen und Linien. Die Elemente werden
 * einfach im Raster angeordnet; danach kann man sie mit der Maus verschieben.
 */
public final class DiagrammBauer {

    private static final double RAND = 40;
    private static final double ABSTAND = 40;
    private static final int SPALTEN = 4;

    private DiagrammBauer() {
    }

    /** Erzeugt ein neues Klassendiagramm aus den gelesenen Klassen. */
    public static Diagram bauen(List<KlassenModell> klassen, String name) {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM,
                name == null || name.isBlank() ? "Aus Code" : name);
        Map<String, Node> nachName = new LinkedHashMap<>();
        Map<String, KlassenModell> modellNachName = new LinkedHashMap<>();
        // Pakete sortiert, Standardpaket ("") zuerst
        Map<String, List<Node>> nachPaket = new TreeMap<>();

        // 1. Klassen anlegen
        for (KlassenModell k : klassen) {
            if (nachName.containsKey(k.getName())) {
                continue; // gleicher Name in zwei Paketen: nur die erste Klasse zeigen
            }
            Node n = Catalog.neuesElement(Catalog.KLASSENDIAGRAMM, kind(k.getArt()), k.getName(), 0, 0);
            // NEU (Punkt 15): Generics im Namen (Box<T>), innere Klassen als "Aussen.Innen"
            if (k.getAeussere() != null) {
                n.setName(k.getAeussere() + "." + k.anzeigeName());
                n.getProps().put(DiagrammLeser.JAVA_INNERE, k.getAeussere());
            } else {
                n.setName(k.anzeigeName());
            }
            if (!k.getAnnotationen().isEmpty()) {
                n.getProps().put(DiagrammLeser.JAVA_ANNOTATIONEN, new ArrayList<>(k.getAnnotationen()));
            }
            inhaltSetzen(n, k);
            nachName.put(k.getName(), n);
            modellNachName.put(k.getName(), k);
            nachPaket.computeIfAbsent(k.getPaket(), p -> new ArrayList<>()).add(n);
        }

        // 2. Anordnen: jedes Paket als Rahmen, Klassen im Raster darin
        double y = RAND;
        for (Map.Entry<String, List<Node>> e : nachPaket.entrySet()) {
            boolean mitPaket = !e.getKey().isEmpty();
            double innenX = RAND + (mitPaket ? 20 : 0);
            double innenY = y + (mitPaket ? 40 : 0);
            double[] groesse = raster(e.getValue(), innenX, innenY);
            if (mitPaket) {
                Node paket = Catalog.neuesElement(Catalog.KLASSENDIAGRAMM, "package", e.getKey(), RAND, y);
                paket.setGroesse(Math.max(200, groesse[0] + 40), groesse[1] + 60);
                d.addNode(paket); // Paket vor den Klassen, damit es darunter gezeichnet wird
                for (Node n : e.getValue()) {
                    n.setParentId(paket.getId());
                }
                y += paket.getH() + ABSTAND;
            } else {
                y += groesse[1] + ABSTAND;
            }
            e.getValue().forEach(d::addNode);
        }

        // 3. Linien
        for (KlassenModell k : modellNachName.values()) {
            Node n = nachName.get(k.getName());
            if (k.getArt() == Art.KLASSE && k.getOberklasse() != null) {
                Node ober = nachName.get(Typen.rohTyp(k.getOberklasse()));
                if (ober != null && "class".equals(ober.getKind())) {
                    d.addEdge(new Edge("generalization", n.getId(), ober.getId()));
                } else {
                    n.getProps().put(DiagrammLeser.JAVA_EXTENDS, k.getOberklasse());
                }
            }
            List<String> fremd = new ArrayList<>();
            for (String s : k.getSchnittstellen()) {
                Node ziel = nachName.get(Typen.rohTyp(s));
                if (ziel != null && "interface".equals(ziel.getKind())) {
                    String art = k.getArt() == Art.SCHNITTSTELLE ? "generalization" : "realization";
                    d.addEdge(new Edge(art, n.getId(), ziel.getId()));
                } else {
                    fremd.add(s);
                }
            }
            if (!fremd.isEmpty()) {
                n.getProps().put(DiagrammLeser.JAVA_IMPLEMENTS, fremd);
            }
        }
        beziehungen(d, modellNachName, nachName);
        com.rashid.umlstudio.model.AutoLayout.anordnen(d); // NEU (Punkt 6): Oberklassen oben
        return d;
    }

    /** Legt Attribute, Methoden und Merkmale im Element ab und passt die Größe an. */
    private static void inhaltSetzen(Node n, KlassenModell k) {
        List<String> attribute = new ArrayList<>(k.getEnumWerte());
        for (Feld f : k.getFelder()) {
            if (!f.istBeziehung()) {
                attribute.add(UmlZeilen.alsZeile(new UmlZeilen.Attribut(f.sichtbarkeit(), f.name(),
                        f.typ(), f.startwert(), f.statisch())));
            }
        }
        List<String> methoden = new ArrayList<>();
        for (UmlZeilen.Methode m : k.getMethoden()) {
            methoden.add(UmlZeilen.alsZeile(m));
        }
        KlassenInhalt.setzen(n, attribute, methoden);
        KlassenInhalt.setAbstrakt(n, k.isAbstrakt());
        n.getProps().put(DiagrammLeser.JAVA_KLASSE, k.vollerName());
        KlassenLayout.groesseAnpassen(n);
    }

    /** Ordnet die Elemente im Raster an. @return {Breite, Höhe} des belegten Bereichs */
    private static double[] raster(List<Node> knoten, double x0, double y0) {
        int spalten = Math.min(SPALTEN, Math.max(1, (int) Math.ceil(Math.sqrt(knoten.size()))));
        double spaltenBreite = 0;
        for (Node n : knoten) {
            spaltenBreite = Math.max(spaltenBreite, n.getW());
        }
        spaltenBreite += ABSTAND;
        double y = y0;
        double breite = 0;
        for (int start = 0; start < knoten.size(); start += spalten) {
            double zeilenHoehe = 0;
            for (int i = start; i < Math.min(start + spalten, knoten.size()); i++) {
                Node n = knoten.get(i);
                double x = x0 + (i - start) * spaltenBreite;
                n.verschieben(x - n.getX(), y - n.getY());
                zeilenHoehe = Math.max(zeilenHoehe, n.getH());
                breite = Math.max(breite, x - x0 + n.getW());
            }
            y += zeilenHoehe + ABSTAND;
        }
        return new double[] { breite, Math.max(0, y - y0 - ABSTAND) };
    }

    /**
     * Felder zu bekannten Klassen werden Linien. Haben zwei Klassen je ein
     * Feld aufeinander (beide Assoziation), wird daraus EINE Linie in beide Richtungen.
     */
    private static void beziehungen(Diagram d, Map<String, KlassenModell> modelle, Map<String, Node> knoten) {
        Set<String> erledigt = new HashSet<>();
        for (KlassenModell k : modelle.values()) {
            for (Feld f : k.getFelder()) {
                String schluessel = k.getName() + "#" + f.name();
                if (!f.istBeziehung() || erledigt.contains(schluessel) || !knoten.containsKey(f.zielKlasse())) {
                    continue;
                }
                erledigt.add(schluessel);
                Node quelle = knoten.get(k.getName());
                Node ziel = knoten.get(f.zielKlasse());
                Feld zurueck = null;
                if ("Assoziation".equals(f.umlArt())) {
                    KlassenModell andere = modelle.get(f.zielKlasse());
                    for (Feld g : andere.getFelder()) {
                        String s2 = andere.getName() + "#" + g.name();
                        if (g.istBeziehung() && "Assoziation".equals(g.umlArt())
                                && k.getName().equals(g.zielKlasse()) && !erledigt.contains(s2)) {
                            zurueck = g;
                            erledigt.add(s2);
                            break;
                        }
                    }
                }
                String art = switch (f.umlArt() == null ? "" : f.umlArt()) {
                    case "Komposition" -> "composition";
                    case "Aggregation" -> "aggregation";
                    default -> "association";
                };
                Edge e = new Edge(art, quelle.getId(), ziel.getId());
                VerbindungsDaten.setzen(e, VerbindungsDaten.MULT_ZIEL, mult(k, f));
                VerbindungsDaten.setzen(e, VerbindungsDaten.ROLLE_ZIEL, f.name());
                if (zurueck != null) {
                    VerbindungsDaten.setzen(e, VerbindungsDaten.MULT_QUELLE, mult(modelle.get(f.zielKlasse()), zurueck));
                    VerbindungsDaten.setzen(e, VerbindungsDaten.ROLLE_QUELLE, zurueck.name());
                    VerbindungsDaten.setzen(e, VerbindungsDaten.RICHTUNG, VerbindungsDaten.RICHTUNG_BEIDE);
                } else {
                    // NEU (Punkt 4): einseitige Linie behält ihre Richtung (Pfeil zum Ziel)
                    VerbindungsDaten.setzen(e, VerbindungsDaten.RICHTUNG, VerbindungsDaten.RICHTUNG_ZIEL);
                    String gegen = k.gegenMult(f.name());
                    if (gegen != null) {
                        VerbindungsDaten.setzen(e, VerbindungsDaten.MULT_QUELLE, gegen);
                    }
                }
                d.addEdge(e);
            }
        }
        // NEU (Punkt 4): «use»-Abhängigkeiten als gestrichelte Linie
        for (KlassenModell k : modelle.values()) {
            Node quelle = knoten.get(k.getName());
            for (String name : k.getAbhaengigkeiten()) {
                Node ziel = knoten.get(name);
                if (ziel == null || ziel == quelle || verbunden(d, quelle, ziel)) {
                    continue;
                }
                Edge e = new Edge("dependency", quelle.getId(), ziel.getId());
                e.setName("«use»");
                d.addEdge(e);
            }
        }
    }

    /** true, wenn zwischen den beiden Elementen schon eine Linie (gleich welche Richtung) liegt. */
    private static boolean verbunden(Diagram d, Node a, Node b) {
        return d.getEdges().stream().anyMatch(e ->
                (e.getSourceId().equals(a.getId()) && e.getTargetId().equals(b.getId()))
                || (e.getSourceId().equals(b.getId()) && e.getTargetId().equals(a.getId())));
    }

    /** NEU (Punkt 4): gemerkte Multiplizität (z. B. "1..*") hat Vorrang. */
    private static String mult(KlassenModell k, Feld f) {
        String gemerkt = k == null ? null : k.mult(f.name());
        return gemerkt != null ? gemerkt : mult(f);
    }

    private static String mult(Feld f) {
        if (f.viele()) return "*";
        if (f.optional()) return "0..1";
        return "1";
    }

    private static String kind(Art art) {
        return switch (art) {
            case SCHNITTSTELLE -> "interface";
            case AUFZAEHLUNG -> "enum";
            case RECORD -> "record";
            default -> "class";
        };
    }
}