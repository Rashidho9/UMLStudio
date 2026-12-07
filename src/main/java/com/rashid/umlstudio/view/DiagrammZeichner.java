package com.rashid.umlstudio.view;

import java.util.List;
import java.util.Set;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.KlassenLayout;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Punkt 14: Zeichnet den Diagramminhalt (Elemente und Linien) auf einen
 * GraphicsContext. Aus DiagramView herausgelöst, damit die Zeichenfläche nur
 * noch Maus, Zoom und Auswahl verwaltet. Wird für Bildschirm und Export benutzt.
 */
final class DiagrammZeichner {

    static final Color AUSWAHL = Color.web("#1e88e5");
    private static final double PFEIL = 14;

    private final Diagram diagram;
    private Node ausgewaehlt;
    private Edge ausgewaehlteKante;
    private Set<String> markiert = Set.of();

    DiagrammZeichner(Diagram diagram) {
        this.diagram = diagram;
    }

    /** Welche Elemente/Linie blau markiert werden (null/leer = keine, z. B. beim Export). */
    void auswahlSetzen(Node element, Edge kante, Set<String> mehrere) {
        this.ausgewaehlt = element;
        this.ausgewaehlteKante = kante;
        this.markiert = mehrere == null ? Set.of() : mehrere;
    }

    /** Erst die Elemente (Eltern vor Kindern), danach die Verbindungen. */
    void inhaltZeichnen(GraphicsContext g) {
        List<Node> sortiert = diagram.getNodes().stream()
                .sorted((a, b) -> Integer.compare(
                        Geometrie.tiefe(diagram, a),
                        Geometrie.tiefe(diagram, b)))
                .toList();
        for (Node n : sortiert) {
            zeichneElement(g, n);
        }
        for (Edge kante : diagram.getEdges()) {
            zeichneVerbindung(g, kante);
        }
    }
    /** Zeichnet ein Element passend zu seiner Art. */
    private void zeichneElement(GraphicsContext g, Node n) {
        double x = n.getX();
        double y = n.getY();
        double w = n.getW();
        double h = n.getH();

        boolean sel = n == ausgewaehlt || markiert.contains(n.getId()); // NEU (Punkt 8)
        g.setLineWidth(sel ? 2.5 : 1.2);
        g.setStroke(sel ? AUSWAHL : Color.BLACK);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);

        switch (n.getKind()) {
            case "package" -> {
                // Paket mit Reiter und Rumpf.
                g.setFill(Color.web("#f5f5f5"));
                g.fillRect(x, y, w * 0.4, 20);
                g.strokeRect(x, y, w * 0.4, 20);
                g.fillRect(x, y + 20, w, h - 20);
                g.strokeRect(x, y + 20, w, h - 20);
                text(g, n.getName(), x + w * 0.2, y + 10, true);
            }
            case "note" -> {
                // Notiz mit umgeknickter Ecke.
                double e = 12;
                double[] px = { x, x + w - e, x + w, x + w, x };
                double[] py = { y, y, y + e, y + h, y + h };
                g.setFill(Color.web("#fff9c4"));
                g.fillPolygon(px, py, 5);
                g.strokePolygon(px, py, 5);
                g.strokeLine(x + w - e, y, x + w - e, y + e);
                g.strokeLine(x + w - e, y + e, x + w, y + e);
                text(g, n.getName(), x + w / 2, y + h / 2, false);
            }
            default -> {
                // Klasse, Interface oder Enum mit drei Abschnitten (Schritt 11).
                g.setFill(Color.web("#e3f2fd"));
                g.fillRect(x, y, w, h);
                g.strokeRect(x, y, w, h);

                String stereotyp = KlassenLayout.stereotypVon(n); // GEÄNDERT: auch «abstract»
                if (stereotyp != null) {
                    text(g, stereotyp, x + w / 2, y + 12, false);
                    text(g, n.getName(), x + w / 2, y + 28, true);
                } else {
                    text(g, n.getName(), x + w / 2, y + 14, true);
                }

                KlassenLayout layout = KlassenLayout.fuer(n);
                double attributeOben = layout.attributeOben(y);
                double methodenOben = layout.methodenOben(y);
                g.strokeLine(x, attributeOben, x + w, attributeOben);
                g.strokeLine(x, methodenOben, x + w, methodenOben);

                zeilen(g, KlassenInhalt.attribute(n), x, attributeOben);
                zeilen(g, KlassenInhalt.methoden(n), x, methodenOben);
            }
        }
    }

    /** NEU Schritt 11: Zeichnet Einträge linksbündig untereinander. */
    private void zeilen(GraphicsContext g, List<String> eintraege,
            double x, double abschnittOben) {
        g.setTextAlign(TextAlignment.LEFT);
        for (int i = 0; i < eintraege.size(); i++) {
            text(g, eintraege.get(i), x + KlassenLayout.TEXT_EINZUG,
                    KlassenLayout.zeileY(abschnittOben, i), false);
        }
        g.setTextAlign(TextAlignment.CENTER);
    }

    /** Zeichnet eine Beschriftung (zentriert, außer bei Klasseneinträgen). */
    private void text(GraphicsContext g, String s,
            double x, double y, boolean fett) {
        g.setFill(Color.BLACK);
        g.setFont(Font.font("Segoe UI",
                fett ? FontWeight.BOLD : FontWeight.NORMAL, 12));
        g.fillText(s == null ? "" : s, x, y);
    }

    /** Zeichnet eine Verbindung mit der zugehörigen UML-Pfeilspitze. */
    private void zeichneVerbindung(GraphicsContext g, Edge kante) {
        Node quelle = diagram.node(kante.getSourceId()).orElse(null);
        Node ziel = diagram.node(kante.getTargetId()).orElse(null);
        if (quelle == null || ziel == null) {
            return;
        }

        double[] mq = Geometrie.mitte(quelle);
        double[] mz = Geometrie.mitte(ziel);
        double[] a = Geometrie.randpunkt(quelle, mz[0], mz[1]);
        double[] b = Geometrie.randpunkt(ziel, mq[0], mq[1]);

        String art = kante.getKind();
        boolean gestrichelt = art.equals("realization")
                || art.equals("dependency") || art.equals("note_link");

        // GEÄNDERT Schritt 12: ausgewählte Verbindung blau und dicker.
        boolean markiert = ausgewaehlteKante != null
                && ausgewaehlteKante.getId().equals(kante.getId());
        g.setStroke(markiert ? AUSWAHL : Color.BLACK);
        g.setLineWidth(markiert ? 2.5 : 1.2);
        if (gestrichelt) {
            g.setLineDashes(6, 4);
        } else {
            g.setLineDashes();
        }
        g.strokeLine(a[0], a[1], b[0], b[1]);
        g.setLineDashes();

        switch (art) {
            case "generalization", "realization" -> dreieck(g, a, b);
            case "dependency" -> offenerPfeil(g, a, b);
            case "aggregation" -> raute(g, b, a, false);
            case "composition" -> raute(g, b, a, true);
            default -> {
                // Assoziationen und Notizverbindungen ohne Pfeilspitze.
            }
        }

        if (kante.getName() != null && !kante.getName().isBlank()) {
            text(g, kante.getName(),
                    (a[0] + b[0]) / 2,
                    (a[1] + b[1]) / 2 - 10, false);
        }

        // NEU (UML-Code-Abgleich): Multiplizität und Rolle an beiden Enden
        if (VerbindungsDaten.istBeziehung(art)) {
            String richtung = VerbindungsDaten.richtungGesetzt(kante);
            if (art.equals("association") && richtung.equals(VerbindungsDaten.RICHTUNG_ZIEL)) {
                offenerPfeil(g, a, b);
            } else if (art.equals("association") && richtung.equals(VerbindungsDaten.RICHTUNG_QUELLE)) {
                offenerPfeil(g, b, a);
            }
            endText(g, VerbindungsDaten.multZiel(kante), Geometrie.endBeschriftung(b, a, 10));
            endText(g, VerbindungsDaten.rolleZiel(kante), Geometrie.endBeschriftung(b, a, -10));
            endText(g, VerbindungsDaten.multQuelle(kante), Geometrie.endBeschriftung(a, b, 10));
            endText(g, VerbindungsDaten.rolleQuelle(kante), Geometrie.endBeschriftung(a, b, -10));
        }
    }

    /** NEU: kleine Beschriftung am Linienende (leere Texte werden übersprungen). */
    private void endText(GraphicsContext g, String s, double[] p) {
        if (s == null || s.isBlank()) {
            return;
        }
        g.setFill(Color.web("#37474f"));
        g.setFont(Font.font("Segoe UI", FontWeight.NORMAL, 11));
        g.fillText(s, p[0], p[1]);
    }

    /** Zeichnet ein hohles Dreieck mit der Spitze bei b. */
    private void dreieck(GraphicsContext g, double[] a, double[] b) {
        double winkel = Math.atan2(b[1] - a[1], b[0] - a[0]);
        double[] px = {
                b[0],
                b[0] - PFEIL * Math.cos(winkel - 0.45),
                b[0] - PFEIL * Math.cos(winkel + 0.45)
        };
        double[] py = {
                b[1],
                b[1] - PFEIL * Math.sin(winkel - 0.45),
                b[1] - PFEIL * Math.sin(winkel + 0.45)
        };
        g.setFill(Color.WHITE);
        g.fillPolygon(px, py, 3);
        g.strokePolygon(px, py, 3);
    }

    /** Zeichnet eine offene Pfeilspitze bei b. */
    private void offenerPfeil(GraphicsContext g, double[] a, double[] b) {
        double winkel = Math.atan2(b[1] - a[1], b[0] - a[0]);
        g.strokeLine(b[0], b[1],
                b[0] - PFEIL * Math.cos(winkel - 0.45),
                b[1] - PFEIL * Math.sin(winkel - 0.45));
        g.strokeLine(b[0], b[1],
                b[0] - PFEIL * Math.cos(winkel + 0.45),
                b[1] - PFEIL * Math.sin(winkel + 0.45));
    }

    /** Zeichnet eine hohle oder gefüllte Raute an der angegebenen Spitze. */
    private void raute(GraphicsContext g,
            double[] von, double[] spitze, boolean gefuellt) {
        double winkel = Math.atan2(
                spitze[1] - von[1], spitze[0] - von[0]);
        double laenge = PFEIL;
        double breite = 6;

        double mx = spitze[0] - laenge * Math.cos(winkel);
        double my = spitze[1] - laenge * Math.sin(winkel);
        double ex = spitze[0] - 2 * laenge * Math.cos(winkel);
        double ey = spitze[1] - 2 * laenge * Math.sin(winkel);
        double nx = -Math.sin(winkel) * breite;
        double ny = Math.cos(winkel) * breite;

        double[] px = { spitze[0], mx + nx, ex, mx - nx };
        double[] py = { spitze[1], my + ny, ey, my - ny };
        g.setFill(gefuellt ? Color.BLACK : Color.WHITE);
        g.fillPolygon(px, py, 4);
        g.strokePolygon(px, py, 4);
    }
}
