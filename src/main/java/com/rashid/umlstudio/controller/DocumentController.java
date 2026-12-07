package com.rashid.umlstudio.controller;

import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.KlassenLayout;
import com.rashid.umlstudio.model.VerbindungsDaten;
import com.rashid.umlstudio.code.DiagrammLeser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.rashid.umlstudio.command.Command;
import com.rashid.umlstudio.command.CommandHistory;
import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.ElementBearbeitung;
import com.rashid.umlstudio.model.ElementStand;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.Catalog;

/**
 * Vermittelt zwischen Oberfläche und Modell, ohne JavaFX zu benötigen.
 * Änderungen aus der Oberfläche werden hier als Befehle gespeichert.
 *
 * GEÄNDERT Schritt 12: Verbindungen können ausgewählt werden, und Elemente
 * oder Verbindungen lassen sich als ein einziger Undo-Schritt löschen.
 */
public class DocumentController {

    private final Diagram diagram;
    private final CommandHistory history = new CommandHistory();
    private Runnable nachAenderung;
    private String ausgewaehltId;
    /** NEU Schritt 12: ID der ausgewählten Verbindung (oder null). */
    private String ausgewaehlteVerbindungId;

    private Node zugElement;
    private List<ElementStand> zugStart;
    private boolean zugAktiv;
    /** NEU (Punkt 8): alle Elemente, die beim Zug mitbewegt werden. */
    private List<Node> zugElemente = List.of();
    /** NEU (Punkt 8): true = Größe ändern statt verschieben. */
    private boolean zugGroesse;
    /** NEU (Punkt 12): Rasterabstand zum Einrasten, 0 = aus. */
    private double raster;
    /** NEU (Punkt 8): weitere ausgewählte Elemente neben dem Haupt-Element. */
    private final java.util.LinkedHashSet<String> weitereIds = new java.util.LinkedHashSet<>();

    /** NEU Schritt 9: zählt jede echte Änderung (auch Undo/Redo), nicht das Auswählen. */
    private long version;

    public DocumentController(Diagram diagram) {
        this.diagram = diagram;
    }

    public Diagram getDiagram() {
        return diagram;
    }

    public CommandHistory getHistory() {
        return history;
    }

    /** NEU Schritt 9: aktuelle Änderungsnummer zum Erkennen ungespeicherter Änderungen. */
    public long getVersion() {
        return version;
    }

    /** Meldet Änderungen an die Oberfläche, auch während einer Ziehvorschau. */
    public void setNachAenderung(Runnable nachAenderung) {
        this.nachAenderung = nachAenderung;
    }

    public Optional<Node> getAusgewaehlt() {
        return ausgewaehltId == null
                ? Optional.empty() : diagram.node(ausgewaehltId);
    }

    /**
     * Wählt ein Element aus (null = nichts auswählen).
     * GEÄNDERT Schritt 12: Eine ausgewählte Verbindung wird dabei abgewählt.
     */
    public void auswaehlen(Node n) {
        ausgewaehltId = n == null ? null : n.getId();
        ausgewaehlteVerbindungId = null;
        weitereIds.clear(); // NEU (Punkt 8)
        benachrichtigen();
    }

    // ------------------------------------------------------------ NEU (Punkt 8): Mehrfachauswahl

    /** Alle ausgewählten Elemente, das Haupt-Element zuerst. */
    public List<Node> getMehrfachauswahl() {
        List<Node> liste = new ArrayList<>();
        getAusgewaehlt().ifPresent(liste::add);
        for (String id : weitereIds) {
            diagram.node(id).ifPresent(liste::add);
        }
        return liste;
    }

    /** true, wenn das Element zur Auswahl gehört. */
    public boolean istAusgewaehlt(Node n) {
        return n != null && (n.getId().equals(ausgewaehltId) || weitereIds.contains(n.getId()));
    }

    /** Strg+Klick: Element zur Auswahl hinzufügen oder wieder entfernen. */
    public void auswahlUmschalten(Node n) {
        if (n == null) {
            return;
        }
        ausgewaehlteVerbindungId = null;
        if (n.getId().equals(ausgewaehltId)) {
            ausgewaehltId = weitereIds.isEmpty() ? null : weitereIds.iterator().next();
            weitereIds.remove(ausgewaehltId);
        } else if (!weitereIds.remove(n.getId())) {
            if (ausgewaehltId == null) {
                ausgewaehltId = n.getId();
            } else {
                weitereIds.add(n.getId());
            }
        }
        benachrichtigen();
    }

    /** Wählt alle Elemente, die ganz im Rechteck liegen (Auswahlrahmen). */
    public void rahmenAuswaehlen(double x1, double y1, double x2, double y2, boolean dazu) {
        double links = Math.min(x1, x2);
        double rechts = Math.max(x1, x2);
        double oben = Math.min(y1, y2);
        double unten = Math.max(y1, y2);
        if (!dazu) {
            ausgewaehltId = null;
            weitereIds.clear();
        }
        ausgewaehlteVerbindungId = null;
        for (Node n : diagram.getNodes()) {
            if (n.getX() >= links && n.getY() >= oben
                    && n.getX() + n.getW() <= rechts && n.getY() + n.getH() <= unten
                    && !istAusgewaehlt(n)) {
                if (ausgewaehltId == null) {
                    ausgewaehltId = n.getId();
                } else {
                    weitereIds.add(n.getId());
                }
            }
        }
        benachrichtigen();
    }

    /** Strg+A: alle Elemente auswählen. */
    public void alleAuswaehlen() {
        rahmenAuswaehlen(-1e9, -1e9, 1e9, 1e9, false);
    }

    /** Ausgewählte Elemente ohne die, deren Paket schon ausgewählt ist. */
    private List<Node> oberste(List<Node> auswahl) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        auswahl.forEach(n -> ids.add(n.getId()));
        List<Node> ergebnis = new ArrayList<>();
        for (Node n : auswahl) {
            boolean innen = false;
            String p = n.getParentId();
            for (int schutz = 0; p != null && schutz < 100; schutz++) {
                if (ids.contains(p)) {
                    innen = true;
                    break;
                }
                p = diagram.node(p).map(Node::getParentId).orElse(null);
            }
            if (!innen) {
                ergebnis.add(n);
            }
        }
        return ergebnis;
    }

    /** Art der Ausrichtung. */
    public enum Ausrichtung { LINKS, RECHTS, OBEN, UNTEN, MITTE_WAAGRECHT, MITTE_SENKRECHT,
        VERTEILEN_WAAGRECHT, VERTEILEN_SENKRECHT }

    /**
     * Richtet die ausgewählten Elemente aneinander aus (ein Undo-Schritt).
     *
     * @return true, wenn sich etwas bewegt hat
     */
    public boolean ausrichten(Ausrichtung art) {
        List<Node> auswahl = oberste(getMehrfachauswahl());
        if (auswahl.size() < 2) {
            return false;
        }
        return alsSchritt("Ausrichten", () -> {
            double links = auswahl.stream().mapToDouble(Node::getX).min().orElse(0);
            double rechts = auswahl.stream().mapToDouble(n -> n.getX() + n.getW()).max().orElse(0);
            double oben = auswahl.stream().mapToDouble(Node::getY).min().orElse(0);
            double unten = auswahl.stream().mapToDouble(n -> n.getY() + n.getH()).max().orElse(0);
            switch (art) {
                case LINKS -> auswahl.forEach(n -> bewegen(n, links - n.getX(), 0));
                case RECHTS -> auswahl.forEach(n -> bewegen(n, rechts - n.getW() - n.getX(), 0));
                case OBEN -> auswahl.forEach(n -> bewegen(n, 0, oben - n.getY()));
                case UNTEN -> auswahl.forEach(n -> bewegen(n, 0, unten - n.getH() - n.getY()));
                case MITTE_WAAGRECHT -> auswahl.forEach(
                        n -> bewegen(n, 0, (oben + unten) / 2 - n.getH() / 2 - n.getY()));
                case MITTE_SENKRECHT -> auswahl.forEach(
                        n -> bewegen(n, (links + rechts) / 2 - n.getW() / 2 - n.getX(), 0));
                case VERTEILEN_WAAGRECHT -> verteilen(auswahl, true, links, rechts);
                case VERTEILEN_SENKRECHT -> verteilen(auswahl, false, oben, unten);
            }
        });
    }

    /** Gleiche Abstände zwischen den Elementen (erstes und letztes bleiben stehen). */
    private void verteilen(List<Node> auswahl, boolean waagrecht, double anfang, double ende) {
        if (auswahl.size() < 3) {
            return;
        }
        List<Node> sortiert = new ArrayList<>(auswahl);
        sortiert.sort(java.util.Comparator.comparingDouble(n -> waagrecht ? n.getX() : n.getY()));
        double belegt = sortiert.stream().mapToDouble(n -> waagrecht ? n.getW() : n.getH()).sum();
        double luecke = (ende - anfang - belegt) / (sortiert.size() - 1);
        double pos = anfang;
        for (Node n : sortiert) {
            if (waagrecht) {
                bewegen(n, pos - n.getX(), 0);
                pos += n.getW() + luecke;
            } else {
                bewegen(n, 0, pos - n.getY());
                pos += n.getH() + luecke;
            }
        }
    }

    private void bewegen(Node n, double dx, double dy) {
        if (dx != 0 || dy != 0) {
            ElementBearbeitung.verschiebenMitNachkommen(diagram, n, dx, dy);
        }
    }

    /**
     * Führt eine Änderung an Positionen/Größen als EINEN Undo-Schritt aus.
     * Vorher und nachher werden alle Elemente gemerkt.
     */
    private boolean alsSchritt(String name, Runnable aenderung) {
        zugZuerstBeenden();
        List<ElementStand> vorher = new ArrayList<>();
        diagram.getNodes().forEach(n -> vorher.add(new ElementStand(n)));
        aenderung.run();
        List<ElementStand> nachher = new ArrayList<>();
        diagram.getNodes().forEach(n -> nachher.add(new ElementStand(n)));
        if (vorher.equals(nachher)) {
            return false;
        }
        stellenHer(vorher);
        String haupt = ausgewaehltId;
        List<String> weitere = new ArrayList<>(weitereIds);
        history.ausfuehren(new Command(name, () -> {
            stellenHer(nachher);
            auswahlSetzen(haupt, weitere);
        }, () -> {
            stellenHer(vorher);
            auswahlSetzen(haupt, weitere);
        }));
        version++;
        benachrichtigen();
        return true;
    }

    private void auswahlSetzen(String haupt, List<String> weitere) {
        ausgewaehltId = haupt;
        weitereIds.clear();
        weitereIds.addAll(weitere);
        ausgewaehlteVerbindungId = null;
    }

    /** Kopiert die Auswahl (mit Paketinhalt) in die Ablage. @return Anzahl kopierter Elemente */
    public int kopieren(Zwischenablage ablage) {
        List<Node> auswahl = getMehrfachauswahl();
        if (auswahl.isEmpty()) {
            return 0;
        }
        java.util.Set<String> ids = new java.util.LinkedHashSet<>();
        for (Node n : auswahl) {
            ids.add(n.getId());
            ids.addAll(diagram.descendants(n.getId()));
        }
        List<Node> knoten = new ArrayList<>();
        for (Node n : diagram.getNodes()) {
            if (ids.contains(n.getId())) {
                knoten.add(n); // Reihenfolge des Diagramms: Pakete vor ihrem Inhalt
            }
        }
        ablage.setzen(knoten, diagram.getEdges());
        return knoten.size();
    }

    /**
     * Fügt Kopien aus der Ablage ein (ein Undo-Schritt) und wählt sie aus.
     *
     * @param x linke obere Ecke oder Double.NaN für „etwas versetzt“
     * @return Anzahl eingefügter Elemente
     */
    public int einfuegen(Zwischenablage ablage, double x, double y) {
        zugZuerstBeenden();
        if (ablage == null || ablage.istLeer()) {
            return 0;
        }
        Zwischenablage.Einfuegung e = ablage.neueKopien(x, y);
        List<String> neueIds = new ArrayList<>();
        e.knoten().forEach(n -> neueIds.add(n.getId()));
        String haupt = neueIds.get(0);
        List<String> weitere = new ArrayList<>(neueIds.subList(1, neueIds.size()));
        history.ausfuehren(new Command("Einfügen", () -> {
            for (Node n : e.knoten()) {
                if (!diagram.getNodes().contains(n)) {
                    diagram.addNode(n);
                }
            }
            for (Edge k : e.kanten()) {
                if (!diagram.getEdges().contains(k)) {
                    diagram.addEdge(k);
                }
            }
            auswahlSetzen(haupt, weitere);
        }, () -> {
            diagram.getEdges().removeAll(e.kanten());
            diagram.getNodes().removeAll(e.knoten());
            auswahlSetzen(null, List.of());
        }));
        version++;
        benachrichtigen();
        return e.knoten().size();
    }

    /** Löscht alle ausgewählten Elemente samt Inhalt und Linien als EIN Undo-Schritt. */
    private boolean mehrereLoeschen(List<Node> auswahl) {
        List<String> ids = new ArrayList<>();
        for (Node n : auswahl) {
            ids.add(n.getId());
            ids.addAll(diagram.descendants(n.getId()));
        }
        List<Node> knoten = new ArrayList<>();
        for (Node n : diagram.getNodes()) {
            if (ids.contains(n.getId())) {
                knoten.add(n);
            }
        }
        Loeschung loeschung = new Loeschung(diagram, knoten, diagram.edgesOf(ids));
        String haupt = ausgewaehltId;
        List<String> weitere = new ArrayList<>(weitereIds);
        history.ausfuehren(new Command("Elemente löschen", () -> {
            loeschung.entfernen();
            auswahlSetzen(null, List.of());
        }, () -> {
            loeschung.einfuegen();
            auswahlSetzen(haupt, weitere);
        }));
        version++;
        benachrichtigen();
        return true;
    }

    /**
     * NEU Schritt 12: Liefert die ausgewählte Verbindung.
     * Ist gleichzeitig ein Element ausgewählt, hat das Element Vorrang
     * und es wird keine Verbindung geliefert.
     */
    public Optional<Edge> getAusgewaehlteVerbindung() {
        if (ausgewaehlteVerbindungId == null || getAusgewaehlt().isPresent()) {
            return Optional.empty();
        }
        return diagram.getEdges().stream()
                .filter(k -> k.getId().equals(ausgewaehlteVerbindungId))
                .findFirst();
    }

    /**
     * NEU Schritt 12: Wählt eine Verbindung aus (null = nichts auswählen).
     * Ein ausgewähltes Element wird dabei abgewählt.
     */
    public void verbindungAuswaehlen(Edge kante) {
        ausgewaehlteVerbindungId = kante == null ? null : kante.getId();
        ausgewaehltId = null;
        weitereIds.clear(); // NEU (Punkt 8)
        benachrichtigen();
    }

    /** NEU Schritt 12: true, wenn ein Element oder eine Verbindung ausgewählt ist. */
    public boolean kannLoeschen() {
        return getAusgewaehlt().isPresent() || getAusgewaehlteVerbindung().isPresent();
    }

    /** Während des Ziehens ist Undo gesperrt. */
    public boolean kannRueckgaengig() {
        return !zugAktiv && history.kannRueckgaengig();
    }

    /** Während des Ziehens ist Redo gesperrt. */
    public boolean kannWiederholen() {
        return !zugAktiv && history.kannWiederholen();
    }

    public void rueckgaengig() {
        if (!kannRueckgaengig()) {
            return;
        }
        ausgewaehlteVerbindungId = null; // NEU Schritt 12: nur Löschen-Undo wählt sie neu aus
        history.rueckgaengig();
        version++; // NEU Schritt 9
        auswahlBereinigen(); // GEÄNDERT Schritt 12
        benachrichtigen();
    }

    public void wiederholen() {
        if (!kannWiederholen()) {
            return;
        }
        ausgewaehlteVerbindungId = null; // NEU Schritt 12
        history.wiederholen();
        version++; // NEU Schritt 9
        auswahlBereinigen(); // NEU Schritt 12
        benachrichtigen();
    }

    /** NEU (Punkt 12): Einrasten am Raster (abstand 0 = aus). */
    public void setRaster(double abstand) {
        this.raster = Math.max(0, abstand);
    }

    public double getRaster() {
        return raster;
    }

    /** Fügt ein Element hinzu; Redo verwendet dasselbe Objekt mit derselben ID. */
    public Node elementHinzufuegen(String nodeKindId, String name, double x, double y) {
        zugZuerstBeenden();
        x = com.rashid.umlstudio.model.Raster.einrasten(x, raster); // NEU (Punkt 12)
        y = com.rashid.umlstudio.model.Raster.einrasten(y, raster);
        Node neu = Catalog.neuesElement(diagram.getType(), nodeKindId, name, x, y);
        Command befehl = new Command("Element hinzufügen",
                () -> {
                    if (!diagram.getNodes().contains(neu)) {
                        diagram.addNode(neu);
                    }
                    ausgewaehltId = neu.getId();
                },
                () -> {
                    diagram.getNodes().remove(neu);
                    ausgewaehltId = null;
                });
        history.ausfuehren(befehl);
        version++; // NEU Schritt 9
        benachrichtigen();
        return neu;
    }

    /** Verbindet vorhandene, unterschiedliche Elemente. */
    public boolean verbindungHinzufuegen(String art, Node von, Node nach) {
        zugZuerstBeenden();
        if (von == null || nach == null || von == nach) {
            return false;
        }
        if (diagram.node(von.getId()).isEmpty()
                || diagram.node(nach.getId()).isEmpty()) {
            return false;
        }
        Edge kante = new Edge(art, von.getId(), nach.getId());
        Command befehl = new Command("Verbindung hinzufügen",
                () -> {
                    if (!diagram.getEdges().contains(kante)) {
                        diagram.addEdge(kante);
                    }
                },
                () -> diagram.getEdges().remove(kante));
        history.ausfuehren(befehl);
        version++; // NEU Schritt 9
        benachrichtigen();
        return true;
    }

    /**
     * Übernimmt geprüfte Eigenschaften und merkt Vorher-/Nachher-Zustände.
     * Ungültige oder unveränderte Eingaben erzeugen keinen neuen Befehl.
     * Attribute und Methoden bleiben dabei unverändert.
     *
     * @return Fehlermeldung oder null bei Erfolg
     */
    public String eigenschaftenUebernehmen(Node element,
            String name, String xText, String yText,
            String breiteText, String hoeheText) {
        return eigenschaftenUebernehmen(element, name, xText, yText,
                breiteText, hoeheText, null, null);
    }

    /**
     * NEU Schritt 11: Übernimmt Name, Position, Größe, Attribute und Methoden
     * als einen einzigen Undo-Schritt. Bei Klassen, Schnittstellen und
     * Aufzählungen wächst der Kasten automatisch, wenn der Inhalt nicht passt.
     *
     * @param attributeText eine Zeile pro Attribut; null = unverändert lassen
     * @param methodenText  eine Zeile pro Methode; null = unverändert lassen
     * @return Fehlermeldung oder null bei Erfolg
     */
    public String eigenschaftenUebernehmen(Node element,
            String name, String xText, String yText,
            String breiteText, String hoeheText,
            String attributeText, String methodenText) {
        if (element == null) {
            return "Kein Element ausgewählt.";
        }
        zugZuerstBeenden();

        // Erst alles prüfen, dann ändern: so bleibt das Modell bei Fehlern unberührt.
        boolean klasse = KlassenInhalt.unterstuetzt(element);
        List<String> attribute = attributeText == null
                ? KlassenInhalt.attribute(element) : KlassenInhalt.zeilen(attributeText);
        List<String> methoden = methodenText == null
                ? KlassenInhalt.methoden(element) : KlassenInhalt.zeilen(methodenText);
        if (klasse) {
            String inhaltFehler = KlassenInhalt.pruefe(attribute, methoden);
            if (inhaltFehler != null) {
                return inhaltFehler;
            }
        }

        List<ElementStand> vorher = standVon(element);
        String fehler = ElementBearbeitung.anwenden(
                diagram, element, name, xText, yText, breiteText, hoeheText);
        if (fehler != null) {
            return fehler;
        }
        if (klasse) {
            KlassenInhalt.setzen(element, attribute, methoden);
            KlassenLayout.groesseAnpassen(element);
        }
        List<ElementStand> nachher = standVon(element);
        if (vorher.equals(nachher)) {
            return null;
        }
        String id = element.getId();
        Command befehl = new Command("Eigenschaften ändern",
                () -> {
                    stellenHer(nachher);
                    ausgewaehltId = id;
                },
                () -> {
                    stellenHer(vorher);
                    ausgewaehltId = id;
                });
        history.aufnehmen(befehl);
        version++; // NEU Schritt 9
        ausgewaehltId = id;
        benachrichtigen();
        return null;
    }

    // ------------------------------------------------------- NEU Schritt 12

    /**
     * Löscht die aktuelle Auswahl: zuerst ein ausgewähltes Element,
     * sonst eine ausgewählte Verbindung. Ohne Auswahl passiert nichts
     * und es entsteht kein Eintrag in der Undo-Historie.
     *
     * @return true, wenn etwas gelöscht wurde
     */
    public boolean loeschen() {
        zugZuerstBeenden();
        List<Node> mehrere = getMehrfachauswahl();
        if (mehrere.size() > 1) {
            return mehrereLoeschen(mehrere); // NEU (Punkt 8)
        }
        Optional<Node> element = getAusgewaehlt();
        if (element.isPresent()) {
            return elementLoeschen(element.get());
        }
        Optional<Edge> kante = getAusgewaehlteVerbindung();
        if (kante.isPresent()) {
            return verbindungLoeschen(kante.get());
        }
        return false;
    }

    /**
     * Löscht ein Element samt allen enthaltenen Elementen (Kinder, Enkel, ...)
     * und allen Verbindungen, die eines davon berühren – als EIN Undo-Schritt.
     * Rückgängig stellt dieselben Objekte (gleiche IDs) an ihren alten
     * Listenpositionen wieder her.
     *
     * @param element das zu löschende Element
     * @return true, wenn gelöscht wurde; false, wenn es nicht im Diagramm liegt
     */
    public boolean elementLoeschen(Node element) {
        if (element == null || diagram.node(element.getId()).isEmpty()) {
            return false;
        }
        zugZuerstBeenden();

        List<String> ids = new ArrayList<>();
        ids.add(element.getId());
        ids.addAll(diagram.descendants(element.getId()));

        List<Node> knoten = new ArrayList<>();
        for (Node n : diagram.getNodes()) {
            if (ids.contains(n.getId())) {
                knoten.add(n);
            }
        }
        List<Edge> kanten = diagram.edgesOf(ids);

        Loeschung loeschung = new Loeschung(diagram, knoten, kanten);
        String id = element.getId();
        Command befehl = new Command("Element löschen",
                () -> {
                    loeschung.entfernen();
                    ausgewaehltId = null;
                    ausgewaehlteVerbindungId = null;
                },
                () -> {
                    loeschung.einfuegen();
                    ausgewaehltId = id;
                    ausgewaehlteVerbindungId = null;
                });
        history.ausfuehren(befehl);
        version++;
        benachrichtigen();
        return true;
    }

    /**
     * Löscht nur eine Verbindung; die Elemente bleiben erhalten.
     *
     * @param kante die zu löschende Verbindung
     * @return true, wenn gelöscht wurde; false, wenn sie nicht im Diagramm liegt
     */
    public boolean verbindungLoeschen(Edge kante) {
        if (kante == null || !diagram.getEdges().contains(kante)) {
            return false;
        }
        zugZuerstBeenden();
        Loeschung loeschung = new Loeschung(diagram, List.of(), List.of(kante));
        String id = kante.getId();
        Command befehl = new Command("Verbindung löschen",
                () -> {
                    loeschung.entfernen();
                    ausgewaehltId = null;
                    ausgewaehlteVerbindungId = null;
                },
                () -> {
                    loeschung.einfuegen();
                    ausgewaehltId = null;
                    ausgewaehlteVerbindungId = id;
                });
        history.ausfuehren(befehl);
        version++;
        benachrichtigen();
        return true;
    }

    /** Entfernt Auswahl-IDs, deren Element bzw. Verbindung nicht mehr existiert. */
    private void auswahlBereinigen() {
        weitereIds.removeIf(id -> diagram.node(id).isEmpty()); // NEU (Punkt 8)
        if (ausgewaehltId != null && diagram.node(ausgewaehltId).isEmpty()) {
            ausgewaehltId = null;
        }
        if (ausgewaehlteVerbindungId != null && diagram.getEdges().stream()
                .noneMatch(k -> k.getId().equals(ausgewaehlteVerbindungId))) {
            ausgewaehlteVerbindungId = null;
        }
    }

    /**
     * NEU Schritt 12: Merkt sich gelöschte Elemente und Verbindungen mit ihren
     * ursprünglichen Positionen in den Listen, damit Undo die alte
     * Reihenfolge (und damit die Zeichenreihenfolge) exakt wiederherstellt.
     */
    private static final class Loeschung {

        private final Diagram diagram;
        private final List<Node> knoten;
        private final List<Integer> knotenPos = new ArrayList<>();
        private final List<Edge> kanten;
        private final List<Integer> kantenPos = new ArrayList<>();

        /**
         * @param diagram betroffenes Diagramm
         * @param knoten  zu löschende Elemente in Listenreihenfolge
         * @param kanten  zu löschende Verbindungen in Listenreihenfolge
         */
        Loeschung(Diagram diagram, List<Node> knoten, List<Edge> kanten) {
            this.diagram = diagram;
            this.knoten = new ArrayList<>(knoten);
            this.kanten = new ArrayList<>(kanten);
            // Positionen aufsteigend merken (Listen sind bereits in dieser Reihenfolge).
            for (Node n : this.knoten) {
                knotenPos.add(diagram.getNodes().indexOf(n));
            }
            for (Edge k : this.kanten) {
                kantenPos.add(diagram.getEdges().indexOf(k));
            }
        }

        /** Entfernt erst die Verbindungen, dann die Elemente. */
        void entfernen() {
            diagram.getEdges().removeAll(kanten);
            diagram.getNodes().removeAll(knoten);
        }

        /**
         * Fügt erst die Elemente, dann die Verbindungen wieder ein.
         * Aufsteigendes Einfügen an den alten Positionen ergibt genau
         * die ursprüngliche Reihenfolge.
         */
        void einfuegen() {
            for (int i = 0; i < knoten.size(); i++) {
                Node n = knoten.get(i);
                if (!diagram.getNodes().contains(n)) {
                    int pos = Math.min(Math.max(knotenPos.get(i), 0), diagram.getNodes().size());
                    diagram.getNodes().add(pos, n);
                }
            }
            for (int i = 0; i < kanten.size(); i++) {
                Edge k = kanten.get(i);
                if (!diagram.getEdges().contains(k)) {
                    int pos = Math.min(Math.max(kantenPos.get(i), 0), diagram.getEdges().size());
                    diagram.getEdges().add(pos, k);
                }
            }
        }
    }

    // ------------------------------------------------------------ NEU: UML-Code-Abgleich

    /**
     * NEU: Übernimmt Beschriftung, Multiplizitäten, Rollen und Richtung einer
     * Verbindung als einen Undo-Schritt. Erst wird alles geprüft, dann geändert.
     *
     * @return Fehlermeldung oder null bei Erfolg
     */
    public String verbindungUebernehmen(Edge kante, String name, String multQuelle, String multZiel,
            String rolleQuelle, String rolleZiel, String richtung) {
        if (kante == null || !diagram.getEdges().contains(kante)) {
            return "Keine Verbindung ausgewählt.";
        }
        zugZuerstBeenden();
        for (String fehler : new String[] {
                VerbindungsDaten.pruefeMultiplizitaet(multQuelle),
                VerbindungsDaten.pruefeMultiplizitaet(multZiel),
                VerbindungsDaten.pruefeRolle(rolleQuelle),
                VerbindungsDaten.pruefeRolle(rolleZiel),
                VerbindungsDaten.pruefeRichtung(richtung) }) {
            if (fehler != null) {
                return fehler;
            }
        }
        String vorherName = kante.getName();
        java.util.Map<String, Object> vorher = new java.util.HashMap<>(kante.getProps());

        // Probeweise setzen, um den Nachher-Zustand zu kennen
        kante.setName(name);
        VerbindungsDaten.setzen(kante, VerbindungsDaten.MULT_QUELLE, multQuelle);
        VerbindungsDaten.setzen(kante, VerbindungsDaten.MULT_ZIEL, multZiel);
        VerbindungsDaten.setzen(kante, VerbindungsDaten.ROLLE_QUELLE, rolleQuelle);
        VerbindungsDaten.setzen(kante, VerbindungsDaten.ROLLE_ZIEL, rolleZiel);
        VerbindungsDaten.setzen(kante, VerbindungsDaten.RICHTUNG, richtung);
        String nachherName = kante.getName();
        java.util.Map<String, Object> nachher = new java.util.HashMap<>(kante.getProps());
        if (vorherName.equals(nachherName) && vorher.equals(nachher)) {
            return null; // nichts geändert -> kein Undo-Schritt
        }
        String id = kante.getId();
        Command befehl = new Command("Verbindung bearbeiten",
                () -> {
                    kante.setName(nachherName);
                    kante.getProps().clear();
                    kante.getProps().putAll(nachher);
                    ausgewaehlteVerbindungId = id;
                },
                () -> {
                    kante.setName(vorherName);
                    kante.getProps().clear();
                    kante.getProps().putAll(vorher);
                    ausgewaehlteVerbindungId = id;
                });
        history.ausfuehren(befehl);
        ausgewaehltId = null;
        version++;
        benachrichtigen();
        return null;
    }

    /** NEU: Markiert eine Klasse als abstrakt oder nicht (ein Undo-Schritt). */
    public void abstraktSetzen(Node element, boolean abstrakt) {
        if (element == null || !"class".equals(element.getKind())
                || KlassenInhalt.istAbstrakt(element) == abstrakt) {
            return;
        }
        zugZuerstBeenden();
        List<ElementStand> vorher = standVon(element);
        String id = element.getId();
        Command befehl = new Command(abstrakt ? "Abstrakt setzen" : "Abstrakt entfernen",
                () -> {
                    KlassenInhalt.setAbstrakt(element, abstrakt);
                    KlassenLayout.groesseAnpassen(element); // Kopf wird höher
                    ausgewaehltId = id;
                },
                () -> {
                    KlassenInhalt.setAbstrakt(element, !abstrakt);
                    stellenHer(vorher);
                    ausgewaehltId = id;
                });
        history.ausfuehren(befehl);
        version++;
        benachrichtigen();
    }

    /**
     * NEU: Merkt sich zu jedem Element den vollen Java-Klassennamen
     * (nach Erzeugen oder Abgleich). Daran erkennt der nächste Abgleich
     * Umbenennungen. Kein Undo-Schritt, aber die Datei gilt als geändert.
     */
    public void javaNamenMerken(java.util.Map<String, String> namen) {
        boolean geaendert = false;
        for (java.util.Map.Entry<String, String> e : namen.entrySet()) {
            Node n = diagram.node(e.getKey()).orElse(null);
            if (n != null && !e.getValue().equals(n.getProps().get(DiagrammLeser.JAVA_KLASSE))) {
                n.getProps().put(DiagrammLeser.JAVA_KLASSE, e.getValue());
                geaendert = true;
            }
        }
        if (geaendert) {
            version++;
            benachrichtigen();
        }
    }

    /**
     * NEU (Punkt 6): ordnet alle Elemente automatisch an. Ein Undo-Schritt.
     *
     * @return true, wenn sich etwas bewegt hat
     */
    public boolean neuAnordnen() {
        zugZuerstBeenden();
        List<ElementStand> vorher = new ArrayList<>();
        diagram.getNodes().forEach(n -> vorher.add(new ElementStand(n)));
        com.rashid.umlstudio.model.AutoLayout.anordnen(diagram);
        List<ElementStand> nachher = new ArrayList<>();
        diagram.getNodes().forEach(n -> nachher.add(new ElementStand(n)));
        if (vorher.equals(nachher)) {
            return false;
        }
        stellenHer(vorher);
        history.ausfuehren(new Command("Neu anordnen", () -> stellenHer(nachher), () -> stellenHer(vorher)));
        version++;
        benachrichtigen();
        return true;
    }

    // ------------------------------------------------------------ Ziehen mit der Maus

    /** Speichert den Ausgangszustand von Element und Nachkommen. */
    public void zugBeginnen(Node element) {
        if (element == null) {
            return;
        }
        zugZuerstBeenden();
        zugElement = element;
        zugGroesse = false;
        // NEU (Punkt 8): Gehört das Element zu einer Mehrfachauswahl, wandern alle mit.
        if (istAusgewaehlt(element) && !weitereIds.isEmpty()) {
            zugElemente = oberste(getMehrfachauswahl());
        } else {
            zugElemente = List.of(element);
            ausgewaehltId = element.getId();
            weitereIds.clear();
        }
        zugStart = standVonAllen(zugElemente);
        zugAktiv = true;
        benachrichtigen();
    }

    /** NEU (Punkt 8): Größe mit der Maus ändern (Anfasser unten rechts). */
    public void groesseBeginnen(Node element) {
        if (element == null) {
            return;
        }
        zugZuerstBeenden();
        zugElement = element;
        zugElemente = List.of(element);
        zugGroesse = true;
        zugStart = List.of(new ElementStand(element));
        zugAktiv = true;
        ausgewaehltId = element.getId();
        weitereIds.clear();
        benachrichtigen();
    }

    private List<ElementStand> standVonAllen(List<Node> elemente) {
        List<ElementStand> liste = new ArrayList<>();
        for (Node n : elemente) {
            liste.addAll(standVon(n));
        }
        return liste;
    }

    /**
     * Zeigt die Verschiebung relativ zum Startpunkt an.
     * Noch kein Eintrag in der Befehlshistorie.
     */
    public void zugAktualisieren(double dx, double dy) {
        if (!zugAktiv || zugElement == null || zugStart == null) {
            return;
        }
        stellenHer(zugStart);
        if (raster > 0) {
            // NEU (Punkt 12): Ecke (verschieben) bzw. rechte untere Kante (Größe) einrasten
            double bx = zugGroesse ? zugElement.getX() + zugElement.getW() : zugElement.getX();
            double by = zugGroesse ? zugElement.getY() + zugElement.getH() : zugElement.getY();
            dx = com.rashid.umlstudio.model.Raster.verschiebung(bx, dx, raster);
            dy = com.rashid.umlstudio.model.Raster.verschiebung(by, dy, raster);
        }
        if (zugGroesse) {
            // NEU (Punkt 8): nicht kleiner als der Inhalt
            double w = Math.max(com.rashid.umlstudio.model.KlassenLayout.mindestBreite(zugElement),
                    zugElement.getW() + dx);
            double h = Math.max(com.rashid.umlstudio.model.KlassenLayout.mindestHoehe(zugElement),
                    zugElement.getH() + dy);
            zugElement.setGroesse(Math.max(40, w), Math.max(30, h));
        } else {
            for (Node n : zugElemente) {
                ElementBearbeitung.verschiebenMitNachkommen(diagram, n, dx, dy);
            }
        }
        benachrichtigen();
    }

    /** Fasst den gesamten Mauszug zu einem Undo-Schritt zusammen. */
    public void zugAbschliessen() {
        if (!zugAktiv || zugElement == null || zugStart == null) {
            zugAktiv = false;
            return;
        }
        List<ElementStand> ende = zugGroesse ? List.of(new ElementStand(zugElement)) : standVonAllen(zugElemente);
        List<ElementStand> start = zugStart;
        String id = ausgewaehltId != null ? ausgewaehltId : zugElement.getId();
        List<String> weitere = new ArrayList<>(weitereIds);
        String name = zugGroesse ? "Größe ändern" : "Verschieben";
        zugAktiv = false;
        zugElement = null;
        zugElemente = List.of();
        zugStart = null;
        zugGroesse = false;
        if (start.equals(ende)) {
            benachrichtigen();
            return;
        }
        Command befehl = new Command(name,
                () -> {
                    stellenHer(ende);
                    auswahlSetzen(id, weitere);
                },
                () -> {
                    stellenHer(start);
                    auswahlSetzen(id, weitere);
                });
        history.aufnehmen(befehl);
        version++; // NEU Schritt 9
        benachrichtigen();
    }

    private void zugZuerstBeenden() {
        if (zugAktiv) {
            zugAbschliessen();
        }
    }

    /** Erstellt Momentaufnahmen des Elements und aller Nachkommen. */
    private List<ElementStand> standVon(Node element) {
        List<ElementStand> liste = new ArrayList<>();
        liste.add(new ElementStand(element));
        for (String id : diagram.descendants(element.getId())) {
            diagram.node(id).ifPresent(n -> liste.add(new ElementStand(n)));
        }
        return liste;
    }

    private void stellenHer(List<ElementStand> staende) {
        for (ElementStand stand : staende) {
            stand.wiederherstellen(diagram);
        }
    }

    private void benachrichtigen() {
        if (nachAenderung != null) {
            nachAenderung.run();
        }
    }
}