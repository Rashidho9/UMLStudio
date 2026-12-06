package com.rashid.umlstudio.view;

import java.util.ArrayList;
import java.util.List;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.Node;

/**
 * Reine Rechenlogik für die Zeichenfläche (ohne JavaFX, daher gut testbar).
 *
 * GEÄNDERT Schritt 12: Verbindungen können per Mausklick getroffen werden.
 */
public final class Geometrie {

    private Geometrie() {
    }

    /** Liegt der Punkt (px, py) innerhalb des Elements? */
    public static boolean enthaelt(Node n, double px, double py) {
        return px >= n.getX() && px <= n.getX() + n.getW()
            && py >= n.getY() && py <= n.getY() + n.getH();
    }

    /** Verschachtelungstiefe: 0 = oberste Ebene, 1 = in einem Paket usw. */
    public static int tiefe(Diagram d, Node n) {
        int tiefe = 0;
        String parent = n.getParentId();
        while (parent != null && tiefe < 100) {          // 100 = Schutz gegen Schleifen
            Node p = d.node(parent).orElse(null);
            if (p == null) {
                break;
            }
            tiefe++;
            parent = p.getParentId();
        }
        return tiefe;
    }

    /**
     * Findet das Element unter dem Mauszeiger.
     * Bei Überlappung gewinnt das am tiefsten verschachtelte, bei gleicher Tiefe das zuletzt gezeichnete.
     *
     * @return das getroffene Element oder null
     */
    public static Node treffer(Diagram d, double px, double py) {
        Node bester = null;
        int besteTiefe = -1;
        for (Node n : d.getNodes()) {
            if (enthaelt(n, px, py)) {
                int t = tiefe(d, n);
                if (t >= besteTiefe) {
                    bester = n;
                    besteTiefe = t;
                }
            }
        }
        return bester;
    }

    /** Alle Nachkommen eines Elements (Kinder, Enkel, ...). */
    public static List<Node> nachkommen(Diagram d, Node eltern) {
        List<Node> ergebnis = new ArrayList<>();
        List<String> offen = new ArrayList<>(List.of(eltern.getId()));
        while (!offen.isEmpty()) {
            String id = offen.remove(0);
            for (Node n : d.getNodes()) {
                if (id.equals(n.getParentId()) && !ergebnis.contains(n)) {
                    ergebnis.add(n);
                    offen.add(n.getId());
                }
            }
        }
        return ergebnis;
    }

    /**
     * Punkt auf dem Rand des Elements in Richtung (zielX, zielY).
     * Damit beginnen und enden Linien am Rahmen statt in der Mitte.
     *
     * @return Feld {x, y}
     */
    public static double[] randpunkt(Node n, double zielX, double zielY) {
        double cx = n.getX() + n.getW() / 2;
        double cy = n.getY() + n.getH() / 2;
        double dx = zielX - cx;
        double dy = zielY - cy;
        if (dx == 0 && dy == 0) {
            return new double[] { cx, cy };
        }
        double halbB = n.getW() / 2;
        double halbH = n.getH() / 2;
        double t = Math.min(
                dx == 0 ? Double.MAX_VALUE : halbB / Math.abs(dx),
                dy == 0 ? Double.MAX_VALUE : halbH / Math.abs(dy));
        return new double[] { cx + dx * t, cy + dy * t };
    }

    /** Mittelpunkt eines Elements als {x, y}. */
    public static double[] mitte(Node n) {
        return new double[] { n.getX() + n.getW() / 2, n.getY() + n.getH() / 2 };
    }

    /** NEU Schritt 12: Klick-Toleranz für Verbindungen in Pixeln. */
    public static final double VERBINDUNG_TOLERANZ = 5.0;

    /**
     * NEU Schritt 12: Kürzester Abstand des Punktes (px, py) zur Strecke
     * von (ax, ay) nach (bx, by).
     */
    public static double abstandZurStrecke(double px, double py,
            double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double laenge2 = dx * dx + dy * dy;
        if (laenge2 == 0) {
            return Math.hypot(px - ax, py - ay);   // Strecke ist nur ein Punkt
        }
        // Lotfußpunkt auf die Strecke begrenzen (t zwischen 0 und 1).
        double t = ((px - ax) * dx + (py - ay) * dy) / laenge2;
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
    }

    /**
     * NEU Schritt 12: Findet die Verbindung unter dem Mauszeiger.
     * Die Linie verläuft wie beim Zeichnen von Rand zu Rand der Elemente.
     * Bei mehreren Treffern gewinnt die zuletzt gezeichnete (oberste).
     *
     * @return die getroffene Verbindung oder null
     */
    public static Edge verbindungTreffer(Diagram d, double px, double py) {
        Edge beste = null;
        for (Edge kante : d.getEdges()) {
            Node quelle = d.node(kante.getSourceId()).orElse(null);
            Node ziel = d.node(kante.getTargetId()).orElse(null);
            if (quelle == null || ziel == null) {
                continue;
            }
            double[] mq = mitte(quelle);
            double[] mz = mitte(ziel);
            double[] a = randpunkt(quelle, mz[0], mz[1]);
            double[] b = randpunkt(ziel, mq[0], mq[1]);
            if (abstandZurStrecke(px, py, a[0], a[1], b[0], b[1]) <= VERBINDUNG_TOLERANZ) {
                beste = kante;
            }
        }
        return beste;
    }

    /**
     * NEU (UML-Code-Abgleich): Punkt für eine Beschriftung am Linienende,
     * z. B. die Multiplizität. Er liegt 22 Pixel vom Ende entfernt auf der
     * Linie und ist um "seitlich" Pixel quer zur Linie verschoben.
     *
     * @param ende    Endpunkt der Linie am Element {x, y}
     * @param anderes anderer Endpunkt {x, y}
     * @param seitlich Abstand quer zur Linie (positiv = eine Seite, negativ = andere Seite)
     */
    public static double[] endBeschriftung(double[] ende, double[] anderes, double seitlich) {
        double dx = anderes[0] - ende[0];
        double dy = anderes[1] - ende[1];
        double laenge = Math.hypot(dx, dy);
        if (laenge == 0) {
            return new double[] { ende[0], ende[1] - seitlich };
        }
        double ux = dx / laenge;
        double uy = dy / laenge;
        double entlang = Math.min(22, laenge / 2);
        return new double[] { ende[0] + ux * entlang - uy * seitlich,
                ende[1] + uy * entlang + ux * seitlich };
    }}
