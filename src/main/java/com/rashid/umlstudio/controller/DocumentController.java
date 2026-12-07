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
        benachrichtigen();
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

    /** Fügt ein Element hinzu; Redo verwendet dasselbe Objekt mit derselben ID. */
    public Node elementHinzufuegen(String nodeKindId, String name, double x, double y) {
        zugZuerstBeenden();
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
        zugStart = standVon(element);
        zugAktiv = true;
        ausgewaehltId = element.getId();
        benachrichtigen();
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
        ElementBearbeitung.verschiebenMitNachkommen(diagram, zugElement, dx, dy);
        benachrichtigen();
    }

    /** Fasst den gesamten Mauszug zu einem Undo-Schritt zusammen. */
    public void zugAbschliessen() {
        if (!zugAktiv || zugElement == null || zugStart == null) {
            zugAktiv = false;
            return;
        }
        List<ElementStand> ende = standVon(zugElement);
        List<ElementStand> start = zugStart;
        String id = zugElement.getId();
        zugAktiv = false;
        zugElement = null;
        zugStart = null;
        if (start.equals(ende)) {
            benachrichtigen();
            return;
        }
        Command befehl = new Command("Verschieben",
                () -> {
                    stellenHer(ende);
                    ausgewaehltId = id;
                },
                () -> {
                    stellenHer(start);
                    ausgewaehltId = id;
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