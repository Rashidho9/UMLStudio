package com.rashid.umlstudio.view;

import java.util.List;

import com.rashid.umlstudio.controller.DocumentController;
import com.rashid.umlstudio.export.ExportBereich;
import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.KlassenLayout;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;

import javafx.geometry.VPos;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.image.WritablePixelFormat;
import javafx.scene.Cursor;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Zeichenfläche für ein Diagramm.
 *
 * Verschieben und Verbinden laufen über den Controller, damit Undo und Redo
 * möglich sind. Ein vollständiger Mauszug zählt als ein Änderungsschritt.
 *
 * Verbinden funktioniert per Shift, rechter Maustaste oder Verbinden-Modus.
 *
 * GEÄNDERT Schritt 11: Klassen zeigen Attribute und Methoden in drei Abschnitten.
 *
 * GEÄNDERT Schritt 12: Verbindungen lassen sich anklicken (blau markiert),
 * und ein Klick holt den Tastaturfokus auf die Zeichenfläche, damit die
 * Entf-Taste das Diagramm erreicht und nicht ein Textfeld.
 *
 * NEU: Zoom und Verschieben betreffen nur die Ansicht. Mauskoordinaten
 * werden in Diagrammkoordinaten umgerechnet, der Export bleibt bei 100 %.
 */
public class DiagramView extends Pane {

    /**
     * Sichtbarer Ausschnitt (ScrollPane) für Zoom um einen Punkt
     * und für das Verschieben mit der mittleren Maustaste.
     */
    public interface BildAusschnitt {
        double fensterBreite();
        double fensterHoehe();
        double scrollX();
        double scrollY();
        void scrollSetzen(double x, double y);
    }

    private static final Color AUSWAHL = Color.web("#1e88e5");
    private static final double PFEIL = 14;

    private final Canvas canvas = new Canvas();
    private final DocumentController controller;
    private final Diagram diagram;

    private Node ausgewaehlt;
    /** NEU Schritt 12: ausgewählte Verbindung (oder null). */
    private Edge ausgewaehlteKante;
    private Node verbindungsStart;
    private double letzteX;
    private double letzteY;
    private double startX;
    private double startY;
    private String verbindungsart = "association";
    private boolean verbindenModus = false;

    private double zoom = AnsichtZoom.NORMAL;
    private double logischeBreite = 1100;
    private double logischeHoehe = 750;
    private BildAusschnitt ausschnitt;
    private Runnable nachZoom;
    /** true, solange die Leertaste gehalten wird. */
    private boolean verschiebenModus;
    private boolean verschiebeZug;
    private double panStartBildschirmX;
    private double panStartBildschirmY;
    private double panStartScrollX;
    private double panStartScrollY;
    /** NEU (Punkt 3): Rechtsklick ohne Ziehen öffnet das Kontextmenü. */
    private boolean rechtsKlick;
    private double rechtsStartX;
    private double rechtsStartY;
    private java.util.function.BiConsumer<KontextMenuePlan.Eintrag, double[]> kontextAktion;
    private javafx.scene.control.ContextMenu offenesMenue;
    /** NEU (Punkt 8): IDs aller markierten Elemente (Mehrfachauswahl). */
    private java.util.Set<String> markiert = new java.util.HashSet<>();
    /** NEU (Punkt 8): Auswahlrahmen mit der Maus auf freier Fläche. */
    private boolean rahmenAktiv;
    private boolean rahmenDazu;
    /** NEU (Punkt 12): Rasterabstand zum Anzeigen, 0 = unsichtbar. */
    private double rasterAnzeige;
    /** NEU (Punkt 8): Größe des Anfassers unten rechts in Bildschirm-Pixeln. */
    private static final double ANFASSER = 9;

    /** Erstellt die Zeichenfläche für das Diagramm des Controllers. */
    public DiagramView(DocumentController controller) {
        this.controller = controller;
        this.diagram = controller.getDiagram();
        getChildren().add(canvas);

        // Die Canvas-Größe folgt der Größe dieses Pane.
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        canvas.widthProperty().addListener(o -> zeichnen());
        canvas.heightProperty().addListener(o -> zeichnen());

        canvas.setOnMousePressed(this::mausGedrueckt);
        canvas.setOnMouseDragged(this::mausGezogen);
        canvas.setOnMouseReleased(this::mausLosgelassen);
        canvas.setOnMouseMoved(e -> { // NEU (Punkt 8): Zeiger über dem Anfasser
            if (verschiebenModus) {
                return;
            }
            boolean anfasser = ausgewaehlt != null && markiert.size() <= 1
                    && imAnfasser(ausgewaehlt, dx(e), dy(e));
            canvas.setCursor(anfasser ? Cursor.SE_RESIZE : Cursor.DEFAULT);
        });
        canvas.setFocusTraversable(true);
    }

    /** Verbindet die Zeichenfläche mit dem sichtbaren Ausschnitt. */
    public void setAusschnitt(BildAusschnitt ausschnitt) {
        this.ausschnitt = ausschnitt;
    }

    /** Wird nach jeder Zoom-Änderung aufgerufen (z. B. für die Prozentanzeige). */
    public void setNachZoom(Runnable nachZoom) {
        this.nachZoom = nachZoom;
    }

    public double getZoom() {
        return zoom;
    }

    /**
     * Setzt die Größe der Zeichenfläche in Diagramm-Pixeln
     * (vor dem Zoom). Der sichtbare Canvas wird daraus und dem Zoom berechnet.
     */
    public void setLogischeGroesse(double breite, double hoehe) {
        this.logischeBreite = Math.max(1, breite);
        this.logischeHoehe = Math.max(1, hoehe);
        groesseAnwenden();
    }

    /** Hält die Leertaste den Verschieben-Modus. */
    public void setVerschiebenModus(boolean an) {
        this.verschiebenModus = an;
        if (verschiebeZug) {
            return;
        }
        canvas.setCursor(an ? Cursor.OPEN_HAND : Cursor.DEFAULT);
    }

    /** Zoom auf einen festen Wert, ohne den Ausschnitt zu verschieben. */
    public void zoomSetzen(double neu) {
        double begrenzt = AnsichtZoom.begrenzen(neu);
        if (begrenzt == zoom) {
            if (nachZoom != null) {
                nachZoom.run();
            }
            return;
        }
        zoom = begrenzt;
        groesseAnwenden();
        zeichnen();
        if (nachZoom != null) {
            nachZoom.run();
        }
    }

    /**
     * Setzt den Zoom so, dass der Diagrammpunkt unter der Canvas-Position
     * an derselben Stelle im Fenster bleibt.
     */
    public void zoomAufPunkt(double neu, double canvasX, double canvasY) {
        double alt = zoom;
        neu = AnsichtZoom.begrenzen(neu);
        if (neu == alt) {
            return;
        }
        double dx = AnsichtZoom.nachDiagramm(canvasX, alt);
        double dy = AnsichtZoom.nachDiagramm(canvasY, alt);
        double mausX = canvasX;
        double mausY = canvasY;
        if (ausschnitt != null) {
            mausX = canvasX - ausschnitt.scrollX();
            mausY = canvasY - ausschnitt.scrollY();
        }
        zoomSetzen(neu);
        if (ausschnitt != null) {
            ausschnitt.scrollSetzen(
                    AnsichtZoom.scrollNachZoom(dx, neu, mausX),
                    AnsichtZoom.scrollNachZoom(dy, neu, mausY));
        }
    }

    /** Zoom um eine Position in Szenen-Koordinaten (Mausrad). */
    public void zoomUmSzene(double szeneX, double szeneY, double deltaY) {
        var lokal = canvas.sceneToLocal(szeneX, szeneY);
        zoomAufPunkt(AnsichtZoom.radFaktor(zoom, deltaY), lokal.getX(), lokal.getY());
    }

    /** Zoom-Schritt um die Mitte des sichtbaren Fensters. */
    public void zoomSchrittUmMitte(boolean vergroessern) {
        double neu = vergroessern ? AnsichtZoom.vergroessern(zoom) : AnsichtZoom.verkleinern(zoom);
        zoomAufPunkt(neu, mitteCanvasX(), mitteCanvasY());
    }

    /** 100 %, der bisherige Mittelpunkt bleibt in der Mitte. */
    public void zoomHundert() {
        zoomAufPunkt(AnsichtZoom.NORMAL, mitteCanvasX(), mitteCanvasY());
    }

    /** Passt das ganze Diagramm in das Fenster ein. */
    public void einpassen(Diagram d) {
        if (ausschnitt == null || d == null || ausschnitt.fensterBreite() <= 0) {
            zoomSetzen(AnsichtZoom.NORMAL);
            return;
        }
        var bereich = ExportBereich.berechnen(d, AnsichtZoom.EINPASS_RAND);
        double z = AnsichtZoom.einpassen(bereich.breite(), bereich.hoehe(),
                ausschnitt.fensterBreite(), ausschnitt.fensterHoehe());
        zoomSetzen(z);
        ausschnitt.scrollSetzen(
                AnsichtZoom.einpassScroll(bereich.x(), bereich.breite(), z, ausschnitt.fensterBreite()),
                AnsichtZoom.einpassScroll(bereich.y(), bereich.hoehe(), z, ausschnitt.fensterHoehe()));
    }

    private void groesseAnwenden() {
        double w = logischeBreite * zoom;
        double h = logischeHoehe * zoom;
        setMinSize(w, h);
        setPrefSize(w, h);
        setMaxSize(w, h);
    }

    private double mitteCanvasX() {
        return ausschnitt == null ? logischeBreite * zoom / 2
                : ausschnitt.scrollX() + ausschnitt.fensterBreite() / 2;
    }

    private double mitteCanvasY() {
        return ausschnitt == null ? logischeHoehe * zoom / 2
                : ausschnitt.scrollY() + ausschnitt.fensterHoehe() / 2;
    }

    /** Mausposition in Diagramm-Koordinaten. */
    private double dx(MouseEvent e) {
        return AnsichtZoom.nachDiagramm(e.getX(), zoom);
    }

    private double dy(MouseEvent e) {
        return AnsichtZoom.nachDiagramm(e.getY(), zoom);
    }

    /**
     * NEU (Punkt 3): Wird aufgerufen, wenn ein Eintrag im Kontextmenü gewählt wird.
     * Das zweite Argument ist die Klickposition in Diagramm-Koordinaten.
     */
    public void setKontextAktion(java.util.function.BiConsumer<KontextMenuePlan.Eintrag, double[]> aktion) {
        this.kontextAktion = aktion;
    }

    /** NEU (Punkt 9): scrollt so, dass das Element in der Mitte des Fensters steht. */
    public void zeigen(Node n) {
        if (n == null || ausschnitt == null) {
            return;
        }
        double mx = (n.getX() + n.getW() / 2) * zoom;
        double my = (n.getY() + n.getH() / 2) * zoom;
        ausschnitt.scrollSetzen(mx - ausschnitt.fensterBreite() / 2, my - ausschnitt.fensterHoehe() / 2);
    }

    /** NEU (Punkt 12): Raster zeigen (abstand > 0) oder ausblenden (0). */
    public void setRasterAnzeige(double abstand) {
        this.rasterAnzeige = Math.max(0, abstand);
        zeichnen();
    }

    /** Bestimmt die Art neu erstellter Verbindungen. */
    public void setVerbindungsart(String art) {
        this.verbindungsart = art;
    }

    /** Aktiviert oder deaktiviert das Verbinden ohne Tastatur. */
    public void setVerbindenModus(boolean an) {
        this.verbindenModus = an;
    }

    public Node getAusgewaehlt() {
        return ausgewaehlt;
    }

    /** NEU Schritt 12: die ausgewählte Verbindung oder null. */
    public Edge getAusgewaehlteKante() {
        return ausgewaehlteKante;
    }

    /**
     * Übernimmt die Auswahl aus dem Controller und zeichnet neu.
     * Ruft den Controller nicht erneut auf, damit keine Rückkopplung entsteht.
     */
    public void aktualisieren() {
        ausgewaehlt = controller.getAusgewaehlt().orElse(null);
        ausgewaehlteKante = controller.getAusgewaehlteVerbindung().orElse(null); // NEU Schritt 12
        markiert = new java.util.HashSet<>();
        controller.getMehrfachauswahl().forEach(n -> markiert.add(n.getId())); // NEU (Punkt 8)
        zeichnen();
    }

    // ------------------------------------------------------------------ Maus

    private void mausGedrueckt(MouseEvent e) {
        // NEU Schritt 12: Fokus weg aus dem Eigenschaftsfeld, damit Entf hier ankommt.
        requestFocus();
        if (offenesMenue != null) {
            offenesMenue.hide();
            offenesMenue = null;
        }
        rechtsKlick = e.getButton() == MouseButton.SECONDARY;
        rechtsStartX = e.getScreenX();
        rechtsStartY = e.getScreenY();

        // Verschieben: mittlere Maustaste oder Leertaste plus linke Taste.
        if (e.getButton() == MouseButton.MIDDLE
                || (verschiebenModus && e.getButton() == MouseButton.PRIMARY)) {
            verschiebeZug = true;
            canvas.setCursor(Cursor.CLOSED_HAND);
            panStartBildschirmX = e.getScreenX();
            panStartBildschirmY = e.getScreenY();
            if (ausschnitt != null) {
                panStartScrollX = ausschnitt.scrollX();
                panStartScrollY = ausschnitt.scrollY();
            }
            e.consume();
            return;
        }

        boolean verbinden = e.isShiftDown()
                || e.isSecondaryButtonDown() || verbindenModus;

        double x = dx(e);
        double y = dy(e);

        // NEU Schritt 12: Eine angeklickte Linie wird ausgewählt (nicht beim Verbinden).
        if (!verbinden) {
            Edge kante = Geometrie.verbindungTreffer(diagram, x, y);
            if (kante != null) {
                verbindungsStart = null;
                startX = x;
                startY = y;
                letzteX = x;
                letzteY = y;
                controller.verbindungAuswaehlen(kante);
                zeichnen();
                return;
            }
        }

        startX = x;
        startY = y;
        letzteX = x;
        letzteY = y;

        // NEU (Punkt 8): Anfasser unten rechts = Größe ändern
        if (!verbinden && e.getButton() == MouseButton.PRIMARY && ausgewaehlt != null
                && markiert.size() <= 1 && imAnfasser(ausgewaehlt, x, y)) {
            verbindungsStart = null;
            controller.groesseBeginnen(ausgewaehlt);
            zeichnen();
            return;
        }

        Node n = Geometrie.treffer(diagram, x, y);
        verbindungsStart = (n != null && verbinden) ? n : null;

        // NEU (Punkt 8): Strg+Klick schaltet ein Element in der Auswahl um
        if (!verbinden && e.isShortcutDown() && e.getButton() == MouseButton.PRIMARY) {
            if (n != null) {
                controller.auswahlUmschalten(n);
            } else {
                rahmenAktiv = true;
                rahmenDazu = true;
            }
            zeichnen();
            return;
        }

        if (n != null && !verbinden && controller.istAusgewaehlt(n)
                && controller.getMehrfachauswahl().size() > 1) {
            controller.zugBeginnen(n); // ganze Auswahl verschieben
        } else {
            controller.auswaehlen(n);
            if (n != null && !verbinden) {
                controller.zugBeginnen(n);
            }
        }
        if (n == null && !verbinden && e.getButton() == MouseButton.PRIMARY) {
            rahmenAktiv = true; // NEU (Punkt 8): Auswahlrahmen aufziehen
            rahmenDazu = false;
        }
        zeichnen();
    }

    /** NEU (Punkt 8): true, wenn der Punkt auf dem Größen-Anfasser liegt. */
    private boolean imAnfasser(Node n, double x, double y) {
        double a = ANFASSER / zoom;
        double rx = n.getX() + n.getW();
        double ry = n.getY() + n.getH();
        return x >= rx - a && x <= rx + a / 2 && y >= ry - a && y <= ry + a / 2;
    }

    private void mausGezogen(MouseEvent e) {
        if (verschiebeZug) {
            if (ausschnitt != null) {
                double dxBild = e.getScreenX() - panStartBildschirmX;
                double dyBild = e.getScreenY() - panStartBildschirmY;
                ausschnitt.scrollSetzen(panStartScrollX - dxBild, panStartScrollY - dyBild);
            }
            e.consume();
            return;
        }

        letzteX = dx(e);
        letzteY = dy(e);

        if (rahmenAktiv) {
            zeichnen(); // NEU (Punkt 8): nur den Rahmen neu zeichnen
            return;
        }
        if (verbindungsStart == null && controller.getAusgewaehlt().isPresent()) {
            // Der Abstand bezieht sich immer auf den Anfang des gesamten Zugs.
            controller.zugAktualisieren(letzteX - startX, letzteY - startY);
        }
        zeichnen();
    }

    private void mausLosgelassen(MouseEvent e) {
        if (verschiebeZug) {
            verschiebeZug = false;
            canvas.setCursor(verschiebenModus ? Cursor.OPEN_HAND : Cursor.DEFAULT);
            e.consume();
            return;
        }

        // NEU (Punkt 3): Rechtsklick ohne Ziehen = Kontextmenü statt Verbindung.
        if (rechtsKlick && e.getButton() == MouseButton.SECONDARY
                && Math.abs(e.getScreenX() - rechtsStartX) < 5
                && Math.abs(e.getScreenY() - rechtsStartY) < 5) {
            rechtsKlick = false;
            verbindungsStart = null;
            kontextMenueZeigen(dx(e), dy(e), e.getScreenX(), e.getScreenY());
            zeichnen();
            return;
        }
        rechtsKlick = false;

        if (rahmenAktiv) {
            // NEU (Punkt 8): Auswahlrahmen abschließen
            rahmenAktiv = false;
            double x2 = dx(e);
            double y2 = dy(e);
            if (Math.abs(x2 - startX) > 3 || Math.abs(y2 - startY) > 3) {
                controller.rahmenAuswaehlen(startX, startY, x2, y2, rahmenDazu);
            }
            zeichnen();
            return;
        }

        if (verbindungsStart != null) {
            Node ziel = Geometrie.treffer(diagram, dx(e), dy(e));
            controller.verbindungHinzufuegen(
                    verbindungsart, verbindungsStart, ziel);
            verbindungsStart = null;
        } else {
            controller.zugAbschliessen();
        }

        letzteX = dx(e);
        letzteY = dy(e);
        zeichnen();
    }

    /** NEU (Punkt 3): Kontextmenü für Fläche, Element oder Linie. */
    private void kontextMenueZeigen(double x, double y, double bildschirmX, double bildschirmY) {
        Node n = Geometrie.treffer(diagram, x, y);
        Edge k = n == null ? Geometrie.verbindungTreffer(diagram, x, y) : null;
        if (n != null) {
            if (!controller.istAusgewaehlt(n)) {
                controller.auswaehlen(n); // NEU (Punkt 8): Mehrfachauswahl bleibt erhalten
            }
        } else if (k != null) {
            controller.verbindungAuswaehlen(k);
        } else {
            controller.auswaehlen(null);
        }
        var arten = com.rashid.umlstudio.model.catalog.Catalog.typ(diagram.getType())
                .map(t -> t.nodeKinds()).orElse(List.of());
        javafx.scene.control.ContextMenu menue = new javafx.scene.control.ContextMenu();
        int anzahl = n == null ? 0 : controller.getMehrfachauswahl().size();
        for (KontextMenuePlan.Eintrag eintrag : KontextMenuePlan.eintraege(arten, n, k, anzahl)) {
            if (eintrag.aktion() == KontextMenuePlan.Aktion.TRENNER) {
                menue.getItems().add(new javafx.scene.control.SeparatorMenuItem());
                continue;
            }
            javafx.scene.control.MenuItem item = new javafx.scene.control.MenuItem(eintrag.text());
            item.setOnAction(ev -> {
                if (kontextAktion != null) {
                    kontextAktion.accept(eintrag, new double[] { x, y });
                }
            });
            menue.getItems().add(item);
        }
        offenesMenue = menue;
        menue.show(canvas, bildschirmX, bildschirmY);
    }

    // -------------------------------------------------------------- Zeichnen

    /** Zeichnet alle Elemente, Verbindungen und die Verbindungsvorschau. */
    public void zeichnen() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(Color.WHITE);
        g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());

        g.save();
        g.scale(zoom, zoom);
        if (rasterAnzeige > 0 && rasterAnzeige * zoom >= 4) {
            // NEU (Punkt 12): helle Rasterlinien, nur auf dem Bildschirm
            g.setStroke(Color.web("#e6ecf2"));
            g.setLineWidth(1 / zoom);
            for (double rx = 0; rx <= logischeBreite; rx += rasterAnzeige) {
                g.strokeLine(rx, 0, rx, logischeHoehe);
            }
            for (double ry = 0; ry <= logischeHoehe; ry += rasterAnzeige) {
                g.strokeLine(0, ry, logischeBreite, ry);
            }
        }
        inhaltZeichnen(g);
        if (diagram.getNodes().isEmpty()) {
            // NEU (Punkt 3): Hinweis auf leerer Fläche (nur Bildschirm, nicht im Export)
            g.setFill(Color.GRAY);
            g.setFont(Font.font(16));
            g.setTextAlign(TextAlignment.CENTER);
            g.fillText("Leeres Diagramm – Rechtsklick hier oder Palette links. F1 = Hilfe",
                    logischeBreite / 2, logischeHoehe / 3);
            g.setTextAlign(TextAlignment.LEFT);
        }

        // NEU (Punkt 8): Anfasser und Auswahlrahmen (nur auf dem Bildschirm)
        if (ausgewaehlt != null && markiert.size() <= 1) {
            double a = ANFASSER / zoom;
            g.setFill(AUSWAHL);
            g.fillRect(ausgewaehlt.getX() + ausgewaehlt.getW() - a, ausgewaehlt.getY() + ausgewaehlt.getH() - a, a, a);
        }
        if (rahmenAktiv) {
            g.setStroke(AUSWAHL);
            g.setLineWidth(1 / zoom);
            g.setLineDashes(5 / zoom);
            g.strokeRect(Math.min(startX, letzteX), Math.min(startY, letzteY),
                    Math.abs(letzteX - startX), Math.abs(letzteY - startY));
            g.setLineDashes();
        }

        // Vorschau während des Verbindens (nur auf dem Bildschirm).
        if (verbindungsStart != null) {
            double[] m = Geometrie.mitte(verbindungsStart);
            g.setStroke(AUSWAHL);
            g.setLineDashes(4);
            g.strokeLine(m[0], m[1], letzteX, letzteY);
            g.setLineDashes();
        }
        g.restore();
    }

    /**
     * Zeichnet nur den Diagramminhalt: erst die Elemente (Eltern vor
     * Kindern), danach die Verbindungen. Wird für Bildschirm und Export genutzt.
     */
    private void inhaltZeichnen(GraphicsContext g) {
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

    /**
     * Zeichnet den Exportbereich auf eine unsichtbare Canvas und liefert
     * das Ergebnis als Bild. Die Auswahl wird dabei nicht markiert.
     *
     * Muss im JavaFX-Thread aufgerufen werden (z. B. aus einem Menü).
     * Der aktuelle Ansichts-Zoom wird absichtlich nicht verwendet,
     * der Export ist immer in Diagramm-Koordinaten (100 %).
     *
     * @param bereich Ausschnitt des Diagramms, siehe {@link ExportBereich}
     * @param skala   Vergrößerung, z. B. 2 für ein schärferes Bild
     * @return das fertige Bild
     */
    public WritableImage alsBild(ExportBereich bereich, double skala) {
        if (skala <= 0) {
            throw new IllegalArgumentException("Die Skala muss größer als 0 sein.");
        }
        int breite = (int) Math.ceil(bereich.breite() * skala);
        int hoehe = (int) Math.ceil(bereich.hoehe() * skala);

        Canvas export = new Canvas(breite, hoehe);
        GraphicsContext g = export.getGraphicsContext2D();
        g.setFill(Color.WHITE);
        g.fillRect(0, 0, breite, hoehe);

        // Vergrößern und so verschieben, dass der Bereich bei (0, 0) beginnt.
        g.save();
        g.scale(skala, skala);
        g.translate(-bereich.x(), -bereich.y());

        // Auswahl kurz ausblenden, damit sie nicht blau im Bild erscheint.
        Node gemerkt = ausgewaehlt;
        Edge gemerkteKante = ausgewaehlteKante; // NEU Schritt 12
        java.util.Set<String> gemerktMarkiert = markiert; // NEU (Punkt 8)
        ausgewaehlt = null;
        ausgewaehlteKante = null;
        markiert = java.util.Set.of();
        try {
            inhaltZeichnen(g);
        } finally {
            ausgewaehlt = gemerkt;
            ausgewaehlteKante = gemerkteKante;
            markiert = gemerktMarkiert;
            g.restore();
        }

        SnapshotParameters parameter = new SnapshotParameters();
        parameter.setFill(Color.WHITE);
        return export.snapshot(parameter, null);
    }

    /**
     * Liest alle Pixel eines Bildes als ARGB-Zahlen aus,
     * Zeile für Zeile. Passt direkt zu PngExporter.speichern(...).
     */
    public static int[] pixel(Image bild) {
        int breite = (int) bild.getWidth();
        int hoehe = (int) bild.getHeight();
        int[] argb = new int[breite * hoehe];
        bild.getPixelReader().getPixels(0, 0, breite, hoehe,
                WritablePixelFormat.getIntArgbInstance(), argb, 0, breite);
        return argb;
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