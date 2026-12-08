package com.rashid.umlstudio;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import com.rashid.umlstudio.controller.DateiZustand;
import com.rashid.umlstudio.controller.DocumentController;
import com.rashid.umlstudio.controller.ProjektSitzung;
import com.rashid.umlstudio.controller.Zwischenablage;
import com.rashid.umlstudio.export.ExportBereich;
import com.rashid.umlstudio.export.PngExporter;
import com.rashid.umlstudio.export.SvgExporter;
import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.KlassenLayout;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.Project;
import com.rashid.umlstudio.model.Raster;
import com.rashid.umlstudio.model.catalog.Catalog;
import com.rashid.umlstudio.persistence.Autosave;
import com.rashid.umlstudio.persistence.ProjectStore;
import com.rashid.umlstudio.persistence.ProjektDateiException;
import com.rashid.umlstudio.view.AnsichtZoom;
import com.rashid.umlstudio.view.CodeDialoge;
import com.rashid.umlstudio.view.DiagramView;
import com.rashid.umlstudio.view.EigenschaftenPanel;
import com.rashid.umlstudio.view.Hilfe;
import com.rashid.umlstudio.view.TastenBelegung;
import com.rashid.umlstudio.view.FehlerText;
import com.rashid.umlstudio.view.MiniKartenAnsicht;
import com.rashid.umlstudio.view.TastenBelegung.Befehl;
import com.rashid.umlstudio.view.KontextMenuePlan;
import com.rashid.umlstudio.view.KlassenSuche;
import com.rashid.umlstudio.view.Palette;
import com.rashid.umlstudio.view.PruefDialog;
import com.rashid.umlstudio.view.VerbindungPanel;
import com.rashid.umlstudio.view.ui.LeistenPlan;
import com.rashid.umlstudio.view.ui.PalettenPlan;
import com.rashid.umlstudio.view.ui.Startkarte;
import com.rashid.umlstudio.view.ui.StatusLeiste;
import com.rashid.umlstudio.view.ui.StatusTexte;
import com.rashid.umlstudio.view.ui.Symbol;
import com.rashid.umlstudio.view.ui.SymbolGrafik;
import com.rashid.umlstudio.view.ui.Werkzeugleiste;
import com.rashid.umlstudio.persistence.Einstellungen;
import com.rashid.umlstudio.code.CodeAbgleich;
import com.rashid.umlstudio.code.CodeLeser;
import com.rashid.umlstudio.code.DiagrammBauer;
import com.rashid.umlstudio.code.DiagrammLeser;
import com.rashid.umlstudio.code.JavaGenerator;
import com.rashid.umlstudio.code.UmlPruefung;
import com.rashid.umlstudio.code.KlassenModell;
import java.nio.file.Files;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Hauptfenster mit Datei-Menü, Autosave, Undo/Redo, Modellprüfung und Export.
 * GEÄNDERT Schritt 11: Das Startbeispiel zeigt Attribute und Methoden.
 * GEÄNDERT Schritt 12: Menü „Bearbeiten“ → „Löschen“ (Entf, zusätzlich Rücktaste).
 * NEU (UML-Code-Abgleich): Menü „Code“ mit Java-Code erzeugen, Import aus Java-Code
 * und sicherem Abgleich; Eigenschaften für Verbindungen (Multiplizität, Rolle).
 * NEU: Menü „Ansicht“ mit Zoom, Einpassen und Verschieben der Zeichenfläche.
 */
public class UmlStudioApp extends Application {

    public static final String TITEL = "UMLStudio";
    /** NEU (Punkt 13): Programmversion, muss zur pom.xml passen (Test prüft das). */
    public static final String VERSION = "1.0.0";

    /** Abstand der automatischen Sicherung in Sekunden. */
    private static final int AUTOSAVE_SEKUNDEN = 30;
    /** Vergrößerung beim PNG-Export (2 = doppelt so scharf). */
    private static final double PNG_SKALA = 2.0;

    private static final List<String> VERBINDUNGEN = List.of(
            "association", "aggregation", "composition",
            "generalization", "realization", "dependency", "note_link");

    private final BorderPane wurzel = new BorderPane();
    private final DateiZustand zustand = new DateiZustand();
    private final Autosave autosave = Autosave.standard();

    private Stage stage;
    private Project projekt;
    private DocumentController controller;
    /** NEU (Punkt 7): alle Diagramme des Projekts mit ihren Controllern. */
    private ProjektSitzung sitzung;
    /** NEU (Punkt 8): Ablage für Kopieren/Einfügen, gilt für alle Diagramme. */
    private final Zwischenablage ablage = new Zwischenablage();
    /** NEU (Punkt 9): Suchfeld, Statuszeile und Stand der Suche. */
    private javafx.scene.control.TextField suchfeld;
    /** NEU (Punkt 12): Raster-Schalter im Menü Ansicht. */
    private javafx.scene.control.CheckMenuItem rasterZeigen;
    private javafx.scene.control.CheckMenuItem rasterEinrasten;
    private StatusLeiste statusLeiste; // GEÄNDERT (Oberfläche 1A): statt einfachem Label
    private MenuBar menueLeiste;
    private Werkzeugleiste werkzeugleiste;
    private Palette palette;
    private EigenschaftenPanel eigenschaftenPanel;
    private String linienWerkzeug; // null = Auswählen
    private javafx.scene.layout.StackPane zeichenStapel;
    private Startkarte startkarte;
    private int kartenZustand = -1; // 0 = keine, 1 = Startkarte, 2 = Einführung
    private boolean einfuehrungOffen;
    private Scene szene;
    private final Einstellungen einstellungen = Einstellungen.standard();
    private static final String BEISPIEL = "/com/rashid/umlstudio/beispiele/webshop.umls";
    private String letzteSuche;
    private int suchIndex = -1;
    private DiagramView ansicht;
    private long autosaveVersion;
    private Timeline autosaveTimer;
    /** NEU Schritt 12: Menüeintrag „Löschen“, wird je nach Auswahl gesperrt. */
    private MenuItem loeschenEintrag;
    /** NEU: zuletzt gewählter Ordner für die Code-Funktionen. */
    private Path letzterCodeOrdner;
    /** NEU: Bildlauf der Zeichenfläche, für Zoom und Verschieben. */
    private ScrollPane diagrammScroll;
    // NEU (Punkt 16): Übersichtskarte und Autosave-Fehlermeldung
    private MiniKartenAnsicht miniKarte;
    private double logischeBreite = 1100;
    private double logischeHoehe = 750;
    private boolean autosaveFehlerGemeldet;
    private boolean fehlerDialogOffen;


    @Override
    public void start(Stage stage) {
        this.stage = stage;
        // NEU (Punkt 16): unerwartete Fehler im Fenster melden, nicht nur in der Konsole
        Thread.currentThread().setUncaughtExceptionHandler((thread, ex) -> {
            ex.printStackTrace();
            Platform.runLater(() -> {
                if (fehlerDialogOffen) {
                    return; // nicht viele Dialoge hintereinander öffnen
                }
                fehlerDialogOffen = true;
                try {
                    fehler("Unerwarteter Fehler",
                            FehlerText.kurz(ex) + "\n\nTipp: Projekt speichern und UMLStudio neu starten.");
                } finally {
                    fehlerDialogOffen = false;
                }
            });
        });
        menueLeiste = menue();
        wurzel.setTop(menueLeiste);
        einfuehrungOffen = einstellungen.einfuehrungZeigen(); // NEU (Oberfläche 1A): Ersteinführung

        // 1. Gibt es eine Sicherung vom letzten (abgestürzten) Lauf?
        boolean wiederhergestellt = false;
        Project start = null;
        if (autosave.vorhanden()) {
            if (wiederherstellenFragen()) {
                try {
                    start = autosave.laden();
                    wiederhergestellt = true;
                } catch (ProjektDateiException ex) {
                    fehler("Wiederherstellen fehlgeschlagen", ex.getMessage());
                }
            } else {
                autosave.loeschen();
            }
        }
        if (start == null) {
            start = beispielProjekt();
        }
        projektAnzeigen(start, null);
        if (wiederhergestellt) {
            // Inhalt stammt aus der Sicherung und ist noch in keiner Datei.
            zustand.alsUngespeichertMarkieren();
            titelAktualisieren();
        }

        // 2. Fenster aufbauen
        szene = new Scene(wurzel, 1250, 750);
        designAnwenden(Einstellungen.DESIGN_DUNKEL.equals(einstellungen.design())); // NEU (Oberfläche 1A): CSS-Stylesheet
        stage.setMinWidth(900);
        stage.setMinHeight(520);
        szene.addEventFilter(KeyEvent.KEY_PRESSED, this::tastenkuerzel);
        szene.addEventFilter(KeyEvent.KEY_RELEASED, this::tasteLosgelassen);
        stage.setScene(szene);
        stage.setOnCloseRequest(e -> {
            if (aenderungenKlaeren()) {
                aufraeumen();
            } else {
                e.consume(); // Schließen abbrechen
            }
        });
        stage.show();
        ansicht.zeichnen();
        Platform.runLater(() -> ansicht.requestFocus()); // NEU (Oberfläche 1A): Fokus auf die Zeichenfläche

        // 3. Autosave-Timer starten
        autosaveTimer = new Timeline(new KeyFrame(
                Duration.seconds(AUTOSAVE_SEKUNDEN), e -> autoSichern()));
        autosaveTimer.setCycleCount(Animation.INDEFINITE);
        autosaveTimer.play();
    }

    // ------------------------------------------------------------ Aufbau

    /** Baut den Arbeitsbereich mit einem neuen Controller für das Projekt auf. */
    private void projektAnzeigen(Project p, Path datei) {
        if (p.getDiagrams().isEmpty()) {
            p.addDiagram(Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Klassendiagramm"));
        }
        projekt = p;
        // NEU (Punkt 7): Sitzung mit einem Controller je Diagramm (eigene Undo-Historie)
        sitzung = new ProjektSitzung(p);
        arbeitsbereichAufbauen();
        if (datei == null) {
            zustand.neu(sitzung.gesamtVersion());
        } else {
            zustand.gespeichert(datei, sitzung.gesamtVersion());
        }
        autosaveVersion = sitzung.gesamtVersion();
        titelAktualisieren();
    }

    /**
     * NEU (Punkt 7): baut den Arbeitsbereich für das aktuelle Diagramm der Sitzung auf.
     * GEÄNDERT (Oberfläche 1A): schlanke Werkzeugleiste mit Symbolen und Überlauf „»“,
     * Werkzeugpalette links, Klappbereiche rechts, Statuszeile und Startkarte.
     */
    private void arbeitsbereichAufbauen() {
        controller = sitzung.controller();

        ansicht = new DiagramView(controller);
        ansicht.setMinSize(1100, 750);
        ansicht.setPrefSize(1100, 750);
        ansichtGroesseAnpassen(controller.getDiagram()); // NEU: große Importe bleiben erreichbar
        EigenschaftenPanel eigenschaften = new EigenschaftenPanel(controller);
        VerbindungPanel verbindung = new VerbindungPanel(controller); // NEU
        eigenschaftenPanel = eigenschaften;
        palette = new Palette(this::paletteElement, this::linienWerkzeugSetzen);

        // NEU (Punkt 9): Suchfeld (Strg+F), Enter springt zum nächsten Treffer
        suchfeld = new javafx.scene.control.TextField();
        suchfeld.setPromptText("Klasse suchen (Strg+F)");
        suchfeld.setPrefColumnCount(12);
        suchfeld.setAccessibleText("Klasse suchen");
        suchfeld.setTooltip(new Tooltip("Klasse, Attribut oder Methode suchen – Enter oder F3 = nächster Treffer"));
        suchfeld.setOnAction(e -> suchen(suchfeld.getText()));
        suchfeld.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                ansicht.requestFocus();
            }
        });

        // GEÄNDERT (Oberfläche 1A): nur die häufigsten Aktionen, als Symbol mit Tooltip
        java.util.Map<String, Runnable> aktionen = new java.util.HashMap<>();
        aktionen.put(LeistenPlan.NEU, this::neu);
        aktionen.put(LeistenPlan.OEFFNEN, this::oeffnen);
        aktionen.put(LeistenPlan.SPEICHERN, this::speichern);
        aktionen.put(LeistenPlan.RUECKGAENGIG, () -> controller.rueckgaengig());
        aktionen.put(LeistenPlan.WIEDERHOLEN, () -> controller.wiederholen());
        aktionen.put(LeistenPlan.ZOOM_MINUS, this::zoomVerkleinern);
        aktionen.put(LeistenPlan.ZOOM_PLUS, this::zoomVergroessern);
        aktionen.put(LeistenPlan.EINPASSEN, this::zoomEinpassen);
        aktionen.put(LeistenPlan.ANORDNEN, this::neuAnordnen);
        aktionen.put(LeistenPlan.PRUEFEN, () -> PruefDialog.anzeigen(stage, controller.getDiagram()));
        aktionen.put(LeistenPlan.HILFE, this::hilfeZeigen);
        Label diagrammText = new Label("Diagramm:");
        diagrammText.getStyleClass().add("leisten-text");
        ComboBox<String> auswahl = diagrammAuswahl(); // NEU (Punkt 7)
        auswahl.setPrefWidth(170);
        diagrammText.setLabelFor(auswahl);
        HBox suche = new HBox(6, SymbolGrafik.erzeugen(Symbol.SUCHEN, 16), suchfeld);
        suche.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        werkzeugleiste = new Werkzeugleiste(aktionen, diagrammText, auswahl, suche);

        diagrammScroll = new ScrollPane(ansicht);
        diagrammScroll.getStyleClass().add("zeichen-scroll");
        diagrammScroll.setFitToWidth(false);
        diagrammScroll.setFitToHeight(false);
        diagrammScroll.setPannable(false);
        diagrammScroll.addEventFilter(ScrollEvent.SCROLL, e -> {
            if (!e.isControlDown()) {
                return;
            }
            e.consume();
            ansicht.zoomUmSzene(e.getSceneX(), e.getSceneY(), e.getDeltaY());
        });
        DiagramView.BildAusschnitt ausschnitt = new DiagramView.BildAusschnitt() {
            @Override
            public double fensterBreite() {
                return Math.max(0, diagrammScroll.getViewportBounds().getWidth());
            }

            @Override
            public double fensterHoehe() {
                return Math.max(0, diagrammScroll.getViewportBounds().getHeight());
            }

            @Override
            public double scrollX() {
                return scrollPixel(true);
            }

            @Override
            public double scrollY() {
                return scrollPixel(false);
            }

            @Override
            public void scrollSetzen(double x, double y) {
                diagrammScroll.layout();
                diagrammScroll.setHvalue(AnsichtZoom.scrollWert(x,
                        inhaltMass(true), fensterBreite()));
                diagrammScroll.setVvalue(AnsichtZoom.scrollWert(y,
                        inhaltMass(false), fensterHoehe()));
            }
        };
        ansicht.setAusschnitt(ausschnitt);
        // NEU (Punkt 16): Übersichtskarte (Minimap); Klick oder Ziehen verschiebt die Ansicht
        miniKarte = new MiniKartenAnsicht();
        miniKarte.setScrollZiel(ausschnitt::scrollSetzen);
        diagrammScroll.hvalueProperty().addListener((o, a, b) -> miniKarteAktualisieren());
        diagrammScroll.vvalueProperty().addListener((o, a, b) -> miniKarteAktualisieren());
        diagrammScroll.viewportBoundsProperty().addListener((o, a, b) -> miniKarteAktualisieren());
        ansicht.setNachZoom(() -> {
            statusAktualisieren();
            miniKarteAktualisieren();
        });
        ansicht.setKontextAktion(this::kontextAktion); // NEU (Punkt 3)
        rasterAnwenden(); // NEU (Punkt 12): Einstellung gilt auch nach Diagrammwechsel
        linienWerkzeugSetzen(linienWerkzeug); // Werkzeug bleibt beim Diagrammwechsel erhalten
        palette.setLinienWerkzeug(linienWerkzeug);

        // Mitte: Zeichenfläche, darüber bei Bedarf die Startkarte
        zeichenStapel = new javafx.scene.layout.StackPane(diagrammScroll);
        kartenZustand = -1;

        // Links: Palette (mit Bildlauf, falls das Fenster sehr niedrig ist)
        ScrollPane paletteScroll = new ScrollPane(palette);
        paletteScroll.setFitToWidth(true);
        paletteScroll.setFitToHeight(true);
        paletteScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        paletteScroll.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        paletteScroll.getStyleClass().add("seitenleiste");

        // Rechts: Übersicht und Eigenschaften als Klappbereiche
        javafx.scene.control.TitledPane uebersicht = new javafx.scene.control.TitledPane(
                "Übersicht", new VBox(miniKarte));
        uebersicht.setTooltip(new Tooltip("Ganzes Diagramm; blauer Rahmen = sichtbarer Teil. Klicken springt dorthin."));
        VBox eigenschaftenInhalt = new VBox(eigenschaften, verbindung);
        javafx.scene.control.TitledPane eigenschaftenBereich = new javafx.scene.control.TitledPane(
                "Eigenschaften", eigenschaftenInhalt);
        VBox rechts = new VBox(uebersicht, eigenschaftenBereich);
        ScrollPane rechtsScroll = new ScrollPane(rechts);
        rechtsScroll.setFitToWidth(true);
        rechtsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rechtsScroll.setPrefWidth(300);
        rechtsScroll.setMinWidth(300);
        rechtsScroll.getStyleClass().add("seitenleiste");

        BorderPane arbeitsbereich = new BorderPane();
        arbeitsbereich.setLeft(paletteScroll);
        arbeitsbereich.setCenter(zeichenStapel);
        arbeitsbereich.setRight(rechtsScroll);

        // Alle Ansichten werden zentral nach einer Änderung aktualisiert.
        Runnable panelsZeigen = () -> {
            boolean linie = controller.getAusgewaehlteVerbindung().isPresent();
            eigenschaften.setVisible(!linie);
            eigenschaften.setManaged(!linie);
            eigenschaftenBereich.setText(linie ? "Eigenschaften der Linie" : "Eigenschaften des Elements");
        };
        controller.setNachAenderung(() -> {
            ansichtGroesseAnpassen(controller.getDiagram());
            ansicht.aktualisieren();
            eigenschaften.anzeigen(controller.getAusgewaehlt().orElse(null));
            verbindung.anzeigen(controller.getAusgewaehlteVerbindung().orElse(null)); // NEU
            panelsZeigen.run();
            leisteAktualisieren();
            loeschenAktualisieren(); // NEU Schritt 12
            titelAktualisieren();
            statusAktualisieren();
            startkarteAktualisieren();
        });
        panelsZeigen.run();
        loeschenAktualisieren(); // NEU Schritt 12

        wurzel.setTop(new VBox(menueLeiste, werkzeugleiste));
        wurzel.setCenter(arbeitsbereich);
        if (statusLeiste == null) {
            statusLeiste = new StatusLeiste();
        }
        wurzel.setBottom(statusLeiste);

        leisteAktualisieren();
        titelAktualisieren();
        statusAktualisieren();
        startkarteAktualisieren();
        ansicht.zeichnen();
    }

    // ------------------------------------------------------------ NEU (Oberfläche 1A)

    /** Rückgängig/Wiederholen in der Leiste sperren, wenn es nichts gibt. */
    private void leisteAktualisieren() {
        if (werkzeugleiste != null && controller != null) {
            werkzeugleiste.sperren(LeistenPlan.RUECKGAENGIG, !controller.kannRueckgaengig());
            werkzeugleiste.sperren(LeistenPlan.WIEDERHOLEN, !controller.kannWiederholen());
        }
    }

    /** Fügt ein Element aus der Palette in die Mitte des sichtbaren Bereichs ein. */
    private void paletteElement(PalettenPlan.Eintrag e) {
        double zoom = ansicht.getZoom();
        double breite = diagrammScroll.getViewportBounds().getWidth();
        double hoehe = diagrammScroll.getViewportBounds().getHeight();
        int versatz = (controller.getDiagram().getNodes().size() % 6) * 24;
        double x = Math.max(20, (scrollPixel(true) + breite / 2) / zoom - 80 + versatz);
        double y = Math.max(20, (scrollPixel(false) + hoehe / 2) / zoom - 50 + versatz);
        String name = e.text().replace(" ", "");
        Node neu = controller.elementHinzufuegen(e.art(), name, x, y);
        if (e.abstrakt()) {
            controller.abstraktSetzen(neu, true);
        }
        statusMelden(e.text() + " eingefügt – rechts den Namen eintragen und Enter drücken.", false);
        if (eigenschaftenPanel != null) {
            eigenschaftenPanel.nameBearbeiten();
        }
    }

    /** Linienwerkzeug wählen (z. B. "generalization") oder mit null zurück zum Auswählen. */
    private void linienWerkzeugSetzen(String art) {
        linienWerkzeug = art;
        if (ansicht != null) {
            ansicht.setVerbindungsart(art != null ? art : "association");
            ansicht.setVerbindenModus(art != null);
        }
        statusAktualisieren();
    }

    /** Esc: Linienwerkzeug beenden, Einführung schließen oder Auswahl aufheben. */
    private boolean abbrechen() {
        if (linienWerkzeug != null) {
            linienWerkzeugSetzen(null);
            palette.setLinienWerkzeug(null);
            statusMelden("Linienwerkzeug beendet.", false);
            return true;
        }
        if (einfuehrungOffen) {
            einfuehrungSchliessen();
            return true;
        }
        if (controller.getAusgewaehlt().isPresent() || controller.getAusgewaehlteVerbindung().isPresent()) {
            controller.auswaehlen(null);
            return true;
        }
        return false;
    }

    /** Tipp, Zähler und Zoom in der Statuszeile. */
    private void statusAktualisieren() {
        if (statusLeiste == null || controller == null || ansicht == null) {
            return;
        }
        Diagram d = controller.getDiagram();
        int auswahl = controller.getMehrfachauswahl().size();
        String name = controller.getAusgewaehlt().map(Node::getName).orElse(null);
        boolean linie = controller.getAusgewaehlteVerbindung().isPresent();
        statusLeiste.setTipp(StatusTexte.tipp(new StatusTexte.Lage(d.getNodes().isEmpty(), linienWerkzeug,
                auswahl, name, linie)));
        statusLeiste.setZaehler(StatusTexte.zaehler(d.getNodes().size(), d.getEdges().size()));
        statusLeiste.setZoom(AnsichtZoom.prozentText(ansicht.getZoom()));
    }

    /** Kurze Rückmeldung in der Statuszeile (z. B. nach dem Speichern). */
    private void statusMelden(String text, boolean fehler) {
        if (statusLeiste != null) {
            statusLeiste.melden(text, fehler);
        }
    }

    /** Zeigt die Startkarte im leeren Diagramm bzw. die Ersteinführung. */
    private void startkarteAktualisieren() {
        if (zeichenStapel == null || controller == null) {
            return;
        }
        boolean leer = controller.getDiagram().getNodes().isEmpty();
        int zustandNeu = einfuehrungOffen ? 2 : (leer ? 1 : 0);
        if (zustandNeu == kartenZustand) {
            return;
        }
        kartenZustand = zustandNeu;
        zeichenStapel.getChildren().removeIf(n -> n != diagrammScroll);
        startkarte = null;
        if (zustandNeu == 0) {
            return;
        }
        Startkarte.Aktionen a = new Startkarte.Aktionen(
                () -> {
                    einfuehrungOffen = false;
                    paletteElement(PalettenPlan.ELEMENTE.get(0));
                    startkarteAktualisieren();
                },
                this::beispielOeffnen,
                this::codeImportieren,
                this::hilfeZeigen);
        startkarte = zustandNeu == 2
                ? new Startkarte(a, true, einstellungen.einfuehrungZeigen(), this::einfuehrungSchliessen)
                : new Startkarte(a, false, false, null);
        zeichenStapel.getChildren().add(startkarte);
        javafx.scene.layout.StackPane.setAlignment(startkarte, javafx.geometry.Pos.CENTER);
    }

    /** Schließt die Ersteinführung und merkt sich den Schalter „beim Start zeigen“. */
    private void einfuehrungSchliessen() {
        if (startkarte != null && kartenZustand == 2) {
            einstellungen.setEinfuehrungZeigen(startkarte.getEinfuehrungZeigen().isSelected());
        }
        einfuehrungOffen = false;
        startkarteAktualisieren();
        if (ansicht != null) {
            ansicht.requestFocus();
        }
    }

    /** Ersteinführung wieder anzeigen (Menü Hilfe). */
    private void einfuehrungZeigen() {
        einfuehrungOffen = true;
        startkarteAktualisieren();
    }

    /** Öffnet das mitgelieferte Webshop-Beispiel als neues, ungespeichertes Projekt. */
    private void beispielOeffnen() {
        if (!aenderungenKlaeren()) {
            return;
        }
        try (var in = UmlStudioApp.class.getResourceAsStream(BEISPIEL)) {
            if (in == null) {
                fehler("Beispiel fehlt", "Das Beispiel wurde im Programm nicht gefunden.");
                return;
            }
            Project p = ProjectStore.laden(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8),
                    "webshop.umls");
            einfuehrungOffen = false;
            projektAnzeigen(p, null);
            autosave.loeschen();
            statusMelden("Beispiel „Webshop“ geöffnet. Speichern mit Strg+S legt eine eigene Datei an.", false);
            Platform.runLater(this::zoomEinpassen);
        } catch (IOException | ProjektDateiException ex) {
            fehler("Beispiel öffnen fehlgeschlagen", FehlerText.kurz(ex));
        }
    }

    /** Helles oder dunkles Design anwenden. */
    private void designAnwenden(boolean dunkel) {
        if (szene == null) {
            return;
        }
        szene.getStylesheets().setAll(stil("umlstudio.css"));
        if (dunkel) {
            szene.getStylesheets().add(stil("dunkel.css"));
        }
    }

    private static String stil(String datei) {
        var url = UmlStudioApp.class.getResource("ui/" + datei);
        return url == null ? "" : url.toExternalForm();
    }
    /** NEU (Punkt 7): Auswahl des Diagramms in der Werkzeugleiste. */
    private ComboBox<String> diagrammAuswahl() {
        ComboBox<String> wahl = new ComboBox<>();
        wahl.getItems().addAll(sitzung.namen());
        wahl.getSelectionModel().select(sitzung.getAktuell());
        wahl.setTooltip(new Tooltip("Diagramm wechseln (Menü Diagramm: neu, umbenennen, löschen)"));
        wahl.setOnAction(e -> {
            int i = wahl.getSelectionModel().getSelectedIndex();
            if (sitzung.wechseln(i)) {
                Platform.runLater(this::arbeitsbereichAufbauen);
            }
        });
        return wahl;
    }

    /** NEU (Punkt 7): neues Diagramm im Projekt. */
    private void diagrammNeu() {
        javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog(sitzung.freierName());
        dialog.initOwner(stage);
        dialog.setTitle("Neues Diagramm");
        dialog.setHeaderText("Name des neuen Klassendiagramms:");
        dialog.showAndWait().ifPresent(name -> {
            sitzung.neuesDiagramm(name);
            arbeitsbereichAufbauen();
        });
    }

    /** NEU (Punkt 7): aktuelles Diagramm umbenennen. */
    private void diagrammUmbenennen() {
        javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog(
                controller.getDiagram().getName());
        dialog.initOwner(stage);
        dialog.setTitle("Diagramm umbenennen");
        dialog.setHeaderText("Neuer Name:");
        dialog.showAndWait().ifPresent(name -> {
            String f = sitzung.umbenennen(name);
            if (f != null) {
                fehler("Umbenennen nicht möglich", f);
            }
            arbeitsbereichAufbauen();
        });
    }

    /** NEU (Punkt 7): aktuelles Diagramm löschen (mit Nachfrage, nicht rückgängig). */
    private void diagrammLoeschen() {
        if (!CodeDialoge.nachfragen(stage, "Diagramm löschen",
                "Diagramm „" + controller.getDiagram().getName() + "“ löschen?",
                "Das kann NICHT rückgängig gemacht werden. Die Datei ändert sich erst beim Speichern.")) {
            return;
        }
        String f = sitzung.loeschen();
        if (f != null) {
            fehler("Löschen nicht möglich", f);
            return;
        }
        arbeitsbereichAufbauen();
    }

    /** Datei- und Export-Menü mit Tastenkürzeln. */
    private MenuBar menue() {
        MenuItem neu = new MenuItem("_Neu");
        neu.setAccelerator(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN));
        neu.setOnAction(e -> neu());

        MenuItem oeffnen = new MenuItem("Ö_ffnen …");
        oeffnen.setAccelerator(new KeyCodeCombination(KeyCode.O, KeyCombination.SHORTCUT_DOWN));
        oeffnen.setOnAction(e -> oeffnen());

        MenuItem speichern = new MenuItem("_Speichern");
        speichern.setAccelerator(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN));
        speichern.setOnAction(e -> speichern());

        MenuItem speichernUnter = new MenuItem("Speichern _unter …");
        speichernUnter.setAccelerator(new KeyCodeCombination(KeyCode.S,
                KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN));
        speichernUnter.setOnAction(e -> speichernUnter());

        MenuItem beenden = new MenuItem("_Beenden");
        beenden.setOnAction(e -> beenden());

        // NEU (Punkt 16): ältere Autosave-Stände
        MenuItem aeltere = new MenuItem("Ä_ltere Sicherung öffnen …");
        aeltere.setOnAction(e -> aeltereSicherungOeffnen());


        // Neu in Schritt 10: Export
        MenuItem png = new MenuItem("Als _PNG-Bild …");
        png.setAccelerator(new KeyCodeCombination(KeyCode.E, KeyCombination.SHORTCUT_DOWN));
        png.setOnAction(e -> exportPng());

        MenuItem svg = new MenuItem("Als S_VG-Grafik …");
        svg.setAccelerator(new KeyCodeCombination(KeyCode.E,
                KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN));
        svg.setOnAction(e -> exportSvg());

        Menu export = new Menu("_Exportieren");
        export.getItems().addAll(png, svg);

        // NEU (Oberfläche 1A): mitgeliefertes Beispiel
        MenuItem beispiel = new MenuItem("Beisp_iel öffnen (Webshop)");
        beispiel.setOnAction(e -> beispielOeffnen());

        Menu datei = new Menu("_Datei");
        datei.getItems().addAll(neu, oeffnen, beispiel, aeltere, new SeparatorMenuItem(),
                speichern, speichernUnter, new SeparatorMenuItem(), export, new SeparatorMenuItem(), beenden);

        // NEU Schritt 12: Bearbeiten → Löschen mit der Entf-Taste
        loeschenEintrag = new MenuItem("_Löschen");
        loeschenEintrag.setAccelerator(new KeyCodeCombination(KeyCode.DELETE));
        loeschenEintrag.setOnAction(e -> loeschen());
        loeschenEintrag.setDisable(true);

        // NEU (Punkt 8): Kopieren/Einfügen und Ausrichten. Die Tasten laufen über
        // tastenkuerzel(), damit Strg+C/V in Textfeldern normal funktioniert.
        MenuItem ausschneiden = new MenuItem("Aus_schneiden (Strg+X)");
        ausschneiden.setOnAction(e -> ausschneiden());
        MenuItem kopieren = new MenuItem("_Kopieren (Strg+C)");
        kopieren.setOnAction(e -> kopieren());
        MenuItem einfuegen = new MenuItem("_Einfügen (Strg+V)");
        einfuegen.setOnAction(e -> einfuegen(Double.NaN, Double.NaN));
        MenuItem duplizieren = new MenuItem("_Duplizieren (Strg+D)");
        duplizieren.setOnAction(e -> duplizieren());
        MenuItem alles = new MenuItem("_Alles auswählen (Strg+A)");
        alles.setOnAction(e -> controller.alleAuswaehlen());
        Menu ausrichten = new Menu("Aus_richten (ab 2 Elementen)");
        for (DocumentController.Ausrichtung art : DocumentController.Ausrichtung.values()) {
            MenuItem item = new MenuItem(switch (art) {
                case LINKS -> "Links";
                case RECHTS -> "Rechts";
                case OBEN -> "Oben";
                case UNTEN -> "Unten";
                case MITTE_WAAGRECHT -> "Waagrecht mittig";
                case MITTE_SENKRECHT -> "Senkrecht mittig";
                case VERTEILEN_WAAGRECHT -> "Waagrecht verteilen (ab 3)";
                case VERTEILEN_SENKRECHT -> "Senkrecht verteilen (ab 3)";
            });
            item.setOnAction(e -> controller.ausrichten(art));
            ausrichten.getItems().add(item);
        }

        // NEU (Oberfläche 1A): Rückgängig/Wiederholen auch im Menü (Tasten laufen über tastenkuerzel())
        MenuItem rueck = new MenuItem("_Rückgängig (Strg+Z)");
        rueck.setOnAction(e -> controller.rueckgaengig());
        MenuItem wieder = new MenuItem("_Wiederholen (Strg+Y)");
        wieder.setOnAction(e -> controller.wiederholen());
        Menu bearbeiten = new Menu("_Bearbeiten");
        bearbeiten.getItems().addAll(rueck, wieder, new SeparatorMenuItem(), ausschneiden, kopieren, einfuegen, duplizieren, new SeparatorMenuItem(),
                alles, ausrichten, new SeparatorMenuItem(), loeschenEintrag);
        bearbeiten.setOnShowing(e -> {
            loeschenAktualisieren();
            rueck.setDisable(!controller.kannRueckgaengig());
            wieder.setDisable(!controller.kannWiederholen());
        });

        MenuItem vergroessern = new MenuItem("_Vergrößern");
        vergroessern.setAccelerator(new KeyCodeCombination(KeyCode.PLUS, KeyCombination.SHORTCUT_DOWN));
        vergroessern.setOnAction(e -> zoomVergroessern());
        MenuItem verkleinern = new MenuItem("Ver_kleinern");
        verkleinern.setAccelerator(new KeyCodeCombination(KeyCode.MINUS, KeyCombination.SHORTCUT_DOWN));
        verkleinern.setOnAction(e -> zoomVerkleinern());
        MenuItem hundert = new MenuItem("_100 %");
        hundert.setAccelerator(new KeyCodeCombination(KeyCode.DIGIT1, KeyCombination.SHORTCUT_DOWN));
        hundert.setOnAction(e -> zoomHundert());
        MenuItem einpassen = new MenuItem("Ganzes Diagramm _einpassen");
        einpassen.setAccelerator(new KeyCodeCombination(KeyCode.DIGIT0, KeyCombination.SHORTCUT_DOWN));
        einpassen.setOnAction(e -> zoomEinpassen());
        // NEU (Punkt 6): automatisch anordnen
        MenuItem anordnen = new MenuItem("Neu a_nordnen");
        anordnen.setAccelerator(new KeyCodeCombination(KeyCode.L, KeyCombination.SHORTCUT_DOWN));
        anordnen.setOnAction(e -> neuAnordnen());
        // NEU (Punkt 12): Raster anzeigen und Einrasten
        rasterZeigen = new javafx.scene.control.CheckMenuItem("_Raster anzeigen");
        rasterZeigen.setAccelerator(new KeyCodeCombination(KeyCode.G, KeyCombination.SHORTCUT_DOWN));
        rasterZeigen.setOnAction(e -> rasterAnwenden());
        rasterEinrasten = new javafx.scene.control.CheckMenuItem("Am Raster ein_rasten");
        rasterEinrasten.setAccelerator(new KeyCodeCombination(KeyCode.G,
                KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN));
        rasterEinrasten.setOnAction(e -> rasterAnwenden());
        // NEU (Oberfläche 1A): dunkles Design, wird gespeichert
        javafx.scene.control.CheckMenuItem dunkel = new javafx.scene.control.CheckMenuItem("_Dunkles Design");
        dunkel.setSelected(Einstellungen.DESIGN_DUNKEL.equals(einstellungen.design()));
        dunkel.setOnAction(e -> {
            einstellungen.setDesign(dunkel.isSelected() ? Einstellungen.DESIGN_DUNKEL : Einstellungen.DESIGN_HELL);
            designAnwenden(dunkel.isSelected());
        });
        Menu ansichtMenue = new Menu("_Ansicht");
        ansichtMenue.getItems().addAll(vergroessern, verkleinern, hundert, einpassen,
                new SeparatorMenuItem(), anordnen, new SeparatorMenuItem(), rasterZeigen, rasterEinrasten,
                new SeparatorMenuItem(), dunkel);

        // NEU (UML-Code-Abgleich): Menü „Code“
        MenuItem erzeugen = new MenuItem("Java-Code _erzeugen …");
        erzeugen.setOnAction(e -> codeErzeugen());
        MenuItem importieren = new MenuItem("Aus Java-Code _importieren …");
        importieren.setOnAction(e -> codeImportieren());
        MenuItem abgleichen = new MenuItem("Mit Code _abgleichen …");
        abgleichen.setOnAction(e -> codeAbgleichen());
        MenuItem anleitung = new MenuItem("_Kurzanleitung");
        anleitung.setOnAction(e -> CodeDialoge.bericht(stage, "Code – Kurzanleitung",
                "So arbeiten UML und Java-Code zusammen", CodeDialoge.ANLEITUNG));
        Menu code = new Menu("_Code");
        code.getItems().addAll(erzeugen, importieren, abgleichen, new SeparatorMenuItem(), anleitung);

        // NEU (Punkt 3): Menü „Hilfe“
        MenuItem handbuch = new MenuItem("_Handbuch");
        handbuch.setAccelerator(new KeyCodeCombination(KeyCode.F1));
        handbuch.setOnAction(e -> hilfeZeigen());
        MenuItem kuerzel = new MenuItem("_Tastenkürzel");
        kuerzel.setOnAction(e -> CodeDialoge.bericht(stage, "Tastenkürzel", "Alle Tastenkürzel",
                Hilfe.tastenText()));
        MenuItem codeHilfe = new MenuItem("_Code – Kurzanleitung");
        codeHilfe.setOnAction(e -> CodeDialoge.bericht(stage, "Code – Kurzanleitung",
                "So arbeiten UML und Java-Code zusammen", CodeDialoge.ANLEITUNG));
        MenuItem ueber = new MenuItem("Ü_ber UMLStudio");
        ueber.setOnAction(e -> CodeDialoge.bericht(stage, "Über UMLStudio", TITEL + " " + VERSION,
                "UMLStudio – UML-Klassendiagramme mit Java-Code-Abgleich.\n"
                        + "Von Rashid Hosseini, teilweise mit KI-Unterstützung entwickelt.\n"
                        + "Lizenz: MIT (siehe Datei LICENSE)."));
        MenuItem einfuehrung = new MenuItem("_Einführung zeigen");
        einfuehrung.setOnAction(e -> einfuehrungZeigen());
        Menu hilfe = new Menu("_Hilfe");
        hilfe.getItems().addAll(handbuch, einfuehrung, kuerzel, codeHilfe, new SeparatorMenuItem(), ueber);

        // NEU (Punkt 7): Menü „Diagramm“ für mehrere Diagramme im Projekt
        MenuItem diagrammNeuEintrag = new MenuItem("_Neues Diagramm …");
        diagrammNeuEintrag.setAccelerator(new KeyCodeCombination(KeyCode.T, KeyCombination.SHORTCUT_DOWN));
        diagrammNeuEintrag.setOnAction(e -> diagrammNeu());
        MenuItem diagrammUmbenennenEintrag = new MenuItem("_Umbenennen …");
        diagrammUmbenennenEintrag.setOnAction(e -> diagrammUmbenennen());
        MenuItem diagrammLoeschenEintrag = new MenuItem("_Löschen …");
        diagrammLoeschenEintrag.setOnAction(e -> diagrammLoeschen());
        MenuItem naechstes = new MenuItem("Nä_chstes Diagramm");
        naechstes.setAccelerator(new KeyCodeCombination(KeyCode.PAGE_DOWN, KeyCombination.SHORTCUT_DOWN));
        naechstes.setOnAction(e -> diagrammWechseln(1));
        MenuItem voriges = new MenuItem("V_origes Diagramm");
        voriges.setAccelerator(new KeyCodeCombination(KeyCode.PAGE_UP, KeyCombination.SHORTCUT_DOWN));
        voriges.setOnAction(e -> diagrammWechseln(-1));
        MenuItem pruefenEintrag = new MenuItem("_Prüfen …");
        pruefenEintrag.setOnAction(e -> PruefDialog.anzeigen(stage, controller.getDiagram()));
        Menu diagrammMenue = new Menu("D_iagramm");
        diagrammMenue.getItems().addAll(diagrammNeuEintrag, diagrammUmbenennenEintrag, diagrammLoeschenEintrag,
                new SeparatorMenuItem(), pruefenEintrag, new SeparatorMenuItem(), naechstes, voriges);

        return new MenuBar(datei, bearbeiten, ansichtMenue, diagrammMenue, code, hilfe);
    }

    /** NEU (Punkt 7): blättert durch die Diagramme. */
    private void diagrammWechseln(int richtung) {
        int anzahl = sitzung.namen().size();
        if (sitzung.wechseln(Math.floorMod(sitzung.getAktuell() + richtung, anzahl))) {
            arbeitsbereichAufbauen();
        }
    }

    /** NEU (Punkt 12): überträgt die Raster-Einstellung auf Ansicht und Controller. */
    private void rasterAnwenden() {
        if (ansicht == null || rasterZeigen == null) {
            return;
        }
        ansicht.setRasterAnzeige(rasterZeigen.isSelected() ? Raster.STANDARD : 0);
        controller.setRaster(rasterEinrasten.isSelected() ? Raster.STANDARD : 0);
    }

    // ------------------------------------------------------------ NEU (Punkt 9): Suche

    /** Wählt den nächsten Treffer aus und scrollt dorthin. */
    private void suchen(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        List<KlassenSuche.Treffer> treffer = KlassenSuche.suchen(controller.getDiagram(), text);
        if (!text.equals(letzteSuche)) {
            letzteSuche = text;
            suchIndex = -1;
        }
        if (treffer.isEmpty()) {
            statusMelden("Suche: „" + text + "“ nicht gefunden.", true);
            return;
        }
        suchIndex = KlassenSuche.naechster(suchIndex, treffer.size());
        KlassenSuche.Treffer t = treffer.get(suchIndex);
        controller.auswaehlen(t.element());
        ansicht.zeigen(t.element());
        statusLeiste.setTipp("Suche: " + (suchIndex + 1) + " von " + treffer.size() + " – " + t.element().getName()
                + " (" + t.grund() + "). Enter oder F3 = nächster Treffer.");
    }

    // ------------------------------------------------------------ NEU (Punkt 8): Ablage

    private void kopieren() {
        controller.kopieren(ablage);
    }

    private void ausschneiden() {
        if (controller.kopieren(ablage) > 0) {
            controller.loeschen();
        }
    }

    private void einfuegen(double x, double y) {
        controller.einfuegen(ablage, x, y);
    }

    private void duplizieren() {
        Zwischenablage nurHier = new Zwischenablage();
        if (controller.kopieren(nurHier) > 0) {
            controller.einfuegen(nurHier, Double.NaN, Double.NaN);
        }
    }

    /** NEU (Punkt 6): ordnet das Diagramm an (rückgängig mit Strg+Z) und passt es ein. */
    private void neuAnordnen() {
        if (controller.neuAnordnen()) {
            zoomEinpassen();
        }
    }

    /** NEU (Punkt 3): Handbuch mit Tastenkürzeln. */
    private void hilfeZeigen() {
        CodeDialoge.bericht(stage, "Hilfe", "UMLStudio – Handbuch",
                Hilfe.HANDBUCH + "\nTastenkürzel\n" + Hilfe.tastenText());
    }

    /** NEU (Punkt 3): führt einen Eintrag aus dem Kontextmenü aus. */
    private void kontextAktion(KontextMenuePlan.Eintrag eintrag, double[] punkt) {
        switch (eintrag.aktion()) {
            case NEU_ELEMENT -> {
                String label = Catalog.typ(controller.getDiagram().getType()).orElseThrow().nodeKinds()
                        .stream().filter(k -> k.id().equals(eintrag.art())).map(k -> k.label())
                        .findFirst().orElse(eintrag.art());
                controller.elementHinzufuegen(eintrag.art(), label, punkt[0], punkt[1]);
            }
            case LOESCHEN -> loeschen();
            case ABSTRAKT -> controller.getAusgewaehlt().ifPresent(
                    n -> controller.abstraktSetzen(n, !KlassenInhalt.istAbstrakt(n)));
            case EINPASSEN -> zoomEinpassen();
            case NEU_ANORDNEN -> neuAnordnen();
            case KOPIEREN -> kopieren();
            case DUPLIZIEREN -> duplizieren();
            case EINFUEGEN -> einfuegen(punkt[0], punkt[1]);
            case LINKS -> controller.ausrichten(DocumentController.Ausrichtung.LINKS);
            case OBEN -> controller.ausrichten(DocumentController.Ausrichtung.OBEN);
            case MITTE_SENKRECHT -> controller.ausrichten(DocumentController.Ausrichtung.MITTE_SENKRECHT);
            case MITTE_WAAGRECHT -> controller.ausrichten(DocumentController.Ausrichtung.MITTE_WAAGRECHT);
            case HILFE -> hilfeZeigen();
            case TRENNER -> { }
        }
    }

    // ------------------------------------------------------------ Code (NEU: UML <-> Java)

    /** UML -> Code: erzeugt neue Java-Dateien, vorhandene bleiben unberührt. */
    private void codeErzeugen() {
        if (!umlZeilenOk("Java-Code erzeugen")) {
            return;
        }
        Path ordner = codeOrdnerWaehlen("Zielordner für den Java-Code wählen");
        if (ordner == null) {
            return;
        }
        Optional<String> warnung = JavaGenerator.zielWarnung(ordner);
        if (warnung.isPresent() && !CodeDialoge.nachfragen(stage, "Zielordner prüfen",
                "Dieser Ordner sieht unpassend aus.", warnung.get())) {
            return;
        }
        Optional<String> basis = CodeDialoge.basisPaket(stage);
        if (basis.isEmpty()) {
            return; // abgebrochen
        }
        try {
            Diagram d = controller.getDiagram();
            JavaGenerator.Plan plan = JavaGenerator.planen(d, ordner, basis.get());
            if (plan.neueDateien().isEmpty()) {
                CodeDialoge.bericht(stage, "Java-Code erzeugen", "Keine neuen Dateien nötig.", plan.vorschau());
                return;
            }
            if (!CodeDialoge.vorschau(stage, "Java-Code erzeugen – Vorschau",
                    "Diese Dateien werden neu angelegt. Fortfahren?", plan.vorschau())) {
                return;
            }
            List<Path> geschrieben = JavaGenerator.schreiben(plan);
            controller.javaNamenMerken(javaNamen(d, basis.get()));
            CodeDialoge.bericht(stage, "Java-Code erzeugt", geschrieben.size() + " Datei(en) geschrieben.",
                    "Ordner: " + ordner + "\n\nIn Eclipse: Datei > Importieren > Allgemein > Vorhandene Projekte "
                            + "in den Arbeitsbereich (neuer Ordner)\noder im vorhandenen Projekt F5 drücken.\n\n"
                            + "Code wurde nur erzeugt, nicht ausgeführt. Methoden mit TODO selbst ausfüllen.");
        } catch (IOException | RuntimeException ex) {
            fehler("Java-Code erzeugen fehlgeschlagen", ex.getMessage());
        }
    }

    /** Code -> UML: liest einen Java-Ordner und öffnet das Ergebnis als neues Projekt. */
    private void codeImportieren() {
        if (!aenderungenKlaeren()) {
            return;
        }
        Path ordner = codeOrdnerWaehlen("Java-Projekt zum Importieren wählen");
        if (ordner == null) {
            return;
        }
        try {
            CodeLeser.Ergebnis r = CodeLeser.lesen(ordner);
            if (r.klassen().isEmpty()) {
                fehler("Import", "In diesem Ordner wurden keine Java-Klassen gefunden.\n"
                        + String.join("\n", r.fehler()));
                return;
            }
            String name = ordner.getFileName() == null ? "Import" : ordner.getFileName().toString();
            Diagram d = DiagrammBauer.bauen(r.klassen(), name);
            Project p = new Project(name);
            p.addDiagram(d);
            projektAnzeigen(p, null);
            zustand.alsUngespeichertMarkieren(); // noch in keiner .umls-Datei gespeichert
            titelAktualisieren();
            StringBuilder sb = new StringBuilder();
            sb.append("Klassen: ").append(r.klassen().size()).append('\n')
              .append("Linien: ").append(d.getEdges().size()).append("\n\n");
            if (!r.fehler().isEmpty()) {
                sb.append("Nicht lesbar:\n");
                r.fehler().forEach(f -> sb.append("  - ").append(f).append('\n'));
            }
            if (!r.hinweise().isEmpty()) {
                sb.append("Hinweise:\n");
                r.hinweise().forEach(h -> sb.append("  - ").append(h).append('\n'));
            }
            sb.append("\nTipp: Projekt mit Strg+S speichern. Die Elemente kannst du mit der Maus verschieben.");
            CodeDialoge.bericht(stage, "Aus Java-Code importiert", "Import aus " + ordner, sb.toString());
        } catch (IOException | RuntimeException ex) {
            fehler("Import fehlgeschlagen", ex.getMessage());
        }
    }

    /** Sicherer Abgleich: Neues wird geschrieben, Ändern/Löschen nur vorgeschlagen. */
    private void codeAbgleichen() {
        if (!umlZeilenOk("Mit Code abgleichen")) {
            return;
        }
        Path ordner = codeOrdnerWaehlen("Java-Projekt zum Abgleichen wählen");
        if (ordner == null) {
            return;
        }
        try {
            CodeAbgleich.Plan plan = CodeAbgleich.planen(controller.getDiagram(), ordner);
            if (!plan.hatAenderungen()) {
                CodeDialoge.bericht(stage, "Mit Code abgleichen",
                        plan.getVorschlaege().isEmpty() ? "Diagramm und Code passen zusammen."
                                : "Nichts hinzuzufügen – nur Vorschläge (es wird nichts geändert).",
                        plan.vorschau());
                return;
            }
            if (!CodeDialoge.vorschau(stage, "Mit Code abgleichen – Vorschau",
                    "Nur die Einträge mit + werden geschrieben. Fortfahren?", plan.vorschau())) {
                return;
            }
            CodeAbgleich.Ergebnis e = CodeAbgleich.ausfuehren(plan);
            controller.javaNamenMerken(plan.getJavaNamen());
            CodeDialoge.bericht(stage, "Abgleich fertig",
                    "Fertig. In Eclipse das Projekt markieren und F5 drücken.", e.bericht());
        } catch (IOException | RuntimeException ex) {
            fehler("Abgleich fehlgeschlagen", ex.getMessage());
        }
    }

    /**
     * NEU (Punkt 2): Prüft die UML-Zeilen vor dem Erzeugen. Bei Fehlern sieht
     * der Nutzer eine Liste und entscheidet: abbrechen oder fehlerhafte Zeilen überspringen.
     */
    private boolean umlZeilenOk(String titel) {
        List<String> fehler = UmlPruefung.pruefen(controller.getDiagram());
        if (fehler.isEmpty()) {
            return true;
        }
        return CodeDialoge.nachfragen(stage, titel + " – Zeilen prüfen",
                fehler.size() + " Zeile(n) passen nicht zu Java. Trotzdem fortfahren?",
                String.join("\n", fehler)
                        + "\n\nOK = fortfahren (fehlerhafte Methoden werden übersprungen).\n"
                        + "Abbrechen = erst im Eigenschaften-Feld korrigieren.");
    }

    /** Ordnerauswahl; merkt sich den letzten Ordner. @return Ordner oder null */
    private Path codeOrdnerWaehlen(String titel) {
        DirectoryChooser auswahl = new DirectoryChooser();
        auswahl.setTitle(titel);
        Path start = letzterCodeOrdner != null ? letzterCodeOrdner
                : Path.of(System.getProperty("user.home"), "eclipse-workspace");
        if (Files.isDirectory(start)) {
            auswahl.setInitialDirectory(start.toFile());
        }
        File f = auswahl.showDialog(stage);
        if (f == null) {
            return null;
        }
        letzterCodeOrdner = f.toPath();
        return letzterCodeOrdner;
    }

    /** Element-ID -> voller Klassenname, damit spätere Abgleiche Umbenennungen erkennen. */
    private static java.util.Map<String, String> javaNamen(Diagram d, String basis) {
        java.util.Map<String, String> namen = new java.util.LinkedHashMap<>();
        for (KlassenModell k : DiagrammLeser.lesen(d, basis).klassen()) {
            namen.put(k.getKnotenId(), k.vollerName());
        }
        return namen;
    }

    /** Vergrößert die Zeichenfläche, wenn Elemente außerhalb von 1100 x 750 liegen. */
    private void ansichtGroesseAnpassen(Diagram d) {
        double breite = 1100;
        double hoehe = 750;
        for (Node n : d.getNodes()) {
            breite = Math.max(breite, n.getX() + n.getW() + 80);
            hoehe = Math.max(hoehe, n.getY() + n.getH() + 80);
        }
        ansicht.setLogischeGroesse(breite, hoehe);
        logischeBreite = breite;
        logischeHoehe = hoehe;
        miniKarteAktualisieren(); // NEU (Punkt 16)
    }

    /** NEU (Punkt 16): zeichnet die Übersichtskarte mit dem aktuellen Ausschnitt neu. */
    private void miniKarteAktualisieren() {
        if (miniKarte == null || ansicht == null || diagrammScroll == null || controller == null) {
            return;
        }
        miniKarte.zeichnen(controller.getDiagram(), logischeBreite, logischeHoehe,
                scrollPixel(true), scrollPixel(false),
                diagrammScroll.getViewportBounds().getWidth(),
                diagrammScroll.getViewportBounds().getHeight(), ansicht.getZoom());
    }

    private double inhaltMass(boolean waagerecht) {
        return waagerecht
                ? Math.max(ansicht.getPrefWidth(), ansicht.getWidth())
                : Math.max(ansicht.getPrefHeight(), ansicht.getHeight());
    }

    private double scrollPixel(boolean waagerecht) {
        double inhalt = inhaltMass(waagerecht);
        double fenster = waagerecht
                ? diagrammScroll.getViewportBounds().getWidth()
                : diagrammScroll.getViewportBounds().getHeight();
        double wert = waagerecht ? diagrammScroll.getHvalue() : diagrammScroll.getVvalue();
        return wert * Math.max(0, inhalt - Math.max(0, fenster));
    }

    private void zoomVergroessern() {
        if (ansicht != null) {
            ansicht.zoomSchrittUmMitte(true);
        }
    }

    private void zoomVerkleinern() {
        if (ansicht != null) {
            ansicht.zoomSchrittUmMitte(false);
        }
    }

    private void zoomHundert() {
        if (ansicht != null) {
            ansicht.zoomHundert();
        }
    }

    private void zoomEinpassen() {
        if (ansicht != null && controller != null) {
            ansicht.einpassen(controller.getDiagram());
        }
    }

    // ------------------------------------------------------------ Bearbeiten (NEU Schritt 12)

    /**
     * Löscht das ausgewählte Element (mit Kindern und Verbindungen) oder die
     * ausgewählte Verbindung. Steht der Cursor in einem Textfeld, wird
     * stattdessen nur dort ein Zeichen gelöscht – das Diagramm bleibt unberührt.
     */
    private void loeschen() {
        if (textfeldHatFokus()) {
            TextInputControl feld = (TextInputControl) stage.getScene().getFocusOwner();
            feld.deleteNextChar(); // verhält sich wie Entf im Textfeld
            return;
        }
        controller.loeschen();
    }

    /** Sperrt „Löschen“, wenn nichts ausgewählt ist. */
    private void loeschenAktualisieren() {
        if (loeschenEintrag != null && controller != null) {
            loeschenEintrag.setDisable(!controller.kannLoeschen());
        }
    }

    /** true, wenn gerade ein Textfeld oder Textbereich den Tastaturfokus hat. */
    private boolean textfeldHatFokus() {
        return stage != null && stage.getScene() != null
                && stage.getScene().getFocusOwner() instanceof TextInputControl;
    }

    // ------------------------------------------------------------ Datei-Aktionen

    private void neu() {
        if (!aenderungenKlaeren()) {
            return;
        }
        projektAnzeigen(leeresProjekt(), null);
        autosave.loeschen();
    }

    private void oeffnen() {
        if (!aenderungenKlaeren()) {
            return;
        }
        File f = dateiauswahl("Projekt öffnen").showOpenDialog(stage);
        if (f == null) {
            return; // abgebrochen
        }
        try {
            Project geladen = ProjectStore.laden(f.toPath());
            projektAnzeigen(geladen, f.toPath());
            autosave.loeschen();
        } catch (ProjektDateiException ex) {
            fehler("Öffnen fehlgeschlagen", ex.getMessage());
        }
    }

    /** @return true, wenn gespeichert wurde */
    private boolean speichern() {
        Optional<Path> datei = zustand.getDatei();
        return datei.isPresent() ? schreiben(datei.get()) : speichernUnter();
    }

    /** @return true, wenn gespeichert wurde */
    private boolean speichernUnter() {
        FileChooser auswahl = dateiauswahl("Projekt speichern unter");
        auswahl.setInitialFileName(projekt.getName() + ProjectStore.ENDUNG);
        File f = auswahl.showSaveDialog(stage);
        return f != null && schreiben(f.toPath());
    }

    private boolean schreiben(Path ziel) {
        try {
            Path gespeichert = ProjectStore.speichern(projekt, ziel);
            zustand.gespeichert(gespeichert, sitzung.gesamtVersion());
            autosaveVersion = sitzung.gesamtVersion();
            autosave.loeschen(); // Datei ist jetzt sicher gespeichert
            titelAktualisieren();
            statusMelden("Gespeichert: " + gespeichert.getFileName(), false);
            return true;
        } catch (ProjektDateiException ex) {
            fehler("Speichern fehlgeschlagen", ex.getMessage());
            return false;
        }
    }

    private void beenden() {
        if (aenderungenKlaeren()) {
            aufraeumen();
            Platform.exit();
        }
    }

    /**
     * Fragt bei ungespeicherten Änderungen nach.
     *
     * @return true, wenn weitergemacht werden darf
     */
    private boolean aenderungenKlaeren() {
        if (!zustand.istGeaendert(sitzung.gesamtVersion())) {
            return true;
        }
        ButtonType ja = new ButtonType("Speichern");
        ButtonType nein = new ButtonType("Nicht speichern");
        ButtonType abbrechen = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert frage = new Alert(Alert.AlertType.CONFIRMATION,
                "Möchtest du die Änderungen speichern?", ja, nein, abbrechen);
        frage.initOwner(stage);
        frage.setTitle(TITEL);
        frage.setHeaderText("Ungespeicherte Änderungen");
        Optional<ButtonType> wahl = frage.showAndWait();
        if (wahl.isEmpty() || wahl.get() == abbrechen) {
            return false;
        }
        if (wahl.get() == ja) {
            return speichern();
        }
        return true; // Nicht speichern
    }

    // ------------------------------------------------------------ Export

    /** Exportiert das Diagramm als PNG-Bild (ohne Auswahl, mit Rand). */
    private void exportPng() {
        File f = exportAuswahl("Als PNG exportieren",
                "PNG-Bild (*.png)", PngExporter.ENDUNG).showSaveDialog(stage);
        if (f == null) {
            return; // abgebrochen
        }
        try {
            ExportBereich bereich = ExportBereich.berechnen(controller.getDiagram());
            WritableImage bild = ansicht.alsBild(bereich, PNG_SKALA);
            Path ziel = PngExporter.speichern(
                    (int) bild.getWidth(), (int) bild.getHeight(),
                    DiagramView.pixel(bild), f.toPath());
            statusMelden("PNG-Bild gespeichert: " + ziel, false);
        } catch (IOException | RuntimeException ex) {
            fehler("PNG-Export fehlgeschlagen", FehlerText.kurz(ex));
        }
    }

    /** Exportiert das Diagramm als SVG-Vektorgrafik. */
    private void exportSvg() {
        File f = exportAuswahl("Als SVG exportieren",
                "SVG-Grafik (*.svg)", SvgExporter.ENDUNG).showSaveDialog(stage);
        if (f == null) {
            return; // abgebrochen
        }
        try {
            Path ziel = SvgExporter.speichern(controller.getDiagram(), f.toPath());
            statusMelden("SVG-Grafik gespeichert: " + ziel, false);
        } catch (IOException ex) {
            fehler("SVG-Export fehlgeschlagen", FehlerText.kurz(ex));
        }
    }

    /**
     * Dateiauswahl für den Export. Der Vorschlag ist der Diagrammname,
     * der Ordner ist der Ordner der Projektdatei (falls vorhanden).
     */
    private FileChooser exportAuswahl(String titel, String beschreibung, String endung) {
        FileChooser auswahl = new FileChooser();
        auswahl.setTitle(titel);
        auswahl.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(beschreibung, "*" + endung));
        auswahl.setInitialFileName(controller.getDiagram().getName() + endung);
        zustand.getDatei()
                .map(p -> p.toAbsolutePath().getParent())
                .map(Path::toFile)
                .filter(File::isDirectory)
                .ifPresent(auswahl::setInitialDirectory);
        return auswahl;
    }

    /** Kurze Erfolgsmeldung mit dem Speicherort. */
    private void info(String kopf, String text) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, "Gespeichert unter:\n" + text);
        a.initOwner(stage);
        a.setTitle(TITEL);
        a.setHeaderText(kopf);
        a.showAndWait();
    }

    // ------------------------------------------------------------ Autosave

    /** Sichert nur, wenn es seit der letzten Sicherung Änderungen gab. */
    private void autoSichern() {
        long v = sitzung.gesamtVersion();
        if (v == autosaveVersion || !zustand.istGeaendert(v)) {
            return;
        }
        try {
            autosave.speichern(projekt);
            autosaveVersion = v;
            autosaveFehlerGemeldet = false;
        } catch (ProjektDateiException ex) {
            System.err.println("Autosave fehlgeschlagen: " + ex.getMessage());
            // NEU (Punkt 16): einmal als Dialog melden (nicht alle 30 Sekunden)
            if (!autosaveFehlerGemeldet) {
                autosaveFehlerGemeldet = true;
                Alert a = new Alert(Alert.AlertType.WARNING,
                        "Die automatische Sicherung hat nicht geklappt:\n" + ex.getMessage()
                                + "\n\nBitte speichere dein Projekt selbst (Strg+S).");
                if (stage != null && stage.isShowing()) {
                    a.initOwner(stage);
                }
                a.setTitle(TITEL);
                a.setHeaderText("Automatische Sicherung fehlgeschlagen");
                a.show(); // show statt showAndWait: läuft in einer Animation
            }
            if (statusLeiste != null) {
                statusMelden("Automatische Sicherung fehlgeschlagen – bitte selbst speichern.", true);
            }
        }
    }

    /** NEU (Punkt 16): einen älteren automatischen Stand auswählen und öffnen. */
    private void aeltereSicherungOeffnen() {
        java.util.List<Path> staende = autosave.staende();
        if (staende.isEmpty()) {
            info("Ältere Sicherung öffnen", "Es gibt noch keine automatische Sicherung.");
            return;
        }
        java.time.format.DateTimeFormatter fmt =
                java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
        java.util.Map<String, Path> nachText = new java.util.LinkedHashMap<>();
        for (Path p : staende) {
            String zeit;
            try {
                zeit = java.time.LocalDateTime.ofInstant(
                        java.nio.file.Files.getLastModifiedTime(p).toInstant(),
                        java.time.ZoneId.systemDefault()).format(fmt);
            } catch (java.io.IOException ex) {
                zeit = "?";
            }
            nachText.put(zeit + "  (" + p.getFileName() + ")", p);
        }
        ChoiceDialog<String> wahl = new ChoiceDialog<>(nachText.keySet().iterator().next(), nachText.keySet());
        if (stage != null && stage.isShowing()) {
            wahl.initOwner(stage);
        }
        wahl.setTitle(TITEL);
        wahl.setHeaderText("Welchen automatischen Stand öffnen?");
        wahl.setContentText("Stand:");
        var gewaehlt = wahl.showAndWait();
        if (gewaehlt.isEmpty() || !aenderungenKlaeren()) {
            return;
        }
        try {
            Project p = autosave.laden(nachText.get(gewaehlt.get()));
            projektAnzeigen(p, null); // als neues, ungespeichertes Projekt
        } catch (ProjektDateiException ex) {
            fehler("Sicherung öffnen fehlgeschlagen", ex.getMessage());
        }
    }

    private boolean wiederherstellenFragen() {
        ButtonType ja = new ButtonType("Wiederherstellen");
        ButtonType nein = new ButtonType("Verwerfen", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert frage = new Alert(Alert.AlertType.CONFIRMATION,
                "Beim letzten Mal wurde UMLStudio nicht normal beendet.\n"
                        + "Soll die automatische Sicherung wiederhergestellt werden?",
                ja, nein);
        frage.setTitle(TITEL);
        frage.setHeaderText("Automatische Sicherung gefunden");
        return frage.showAndWait().orElse(nein) == ja;
    }

    /** Normales Ende: Timer stoppen, Sicherung entfernen. */
    private void aufraeumen() {
        if (autosaveTimer != null) {
            autosaveTimer.stop();
        }
        autosave.loeschen();
    }

    // ------------------------------------------------------------ Hilfen

    private void titelAktualisieren() {
        if (stage != null && controller != null) {
            stage.setTitle(zustand.titel(TITEL, sitzung.gesamtVersion()));
        }
    }

    private FileChooser dateiauswahl(String titel) {
        FileChooser auswahl = new FileChooser();
        auswahl.setTitle(titel);
        auswahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "UMLStudio-Projekt (*" + ProjectStore.ENDUNG + ")", "*" + ProjectStore.ENDUNG));
        zustand.getDatei()
                .map(p -> p.toAbsolutePath().getParent())
                .map(Path::toFile)
                .filter(File::isDirectory)
                .ifPresent(auswahl::setInitialDirectory);
        return auswahl;
    }

    private void fehler(String kopf, String text) {
        Alert a = new Alert(Alert.AlertType.ERROR, text);
        if (stage != null && stage.isShowing()) {
            a.initOwner(stage);
        }
        a.setTitle(TITEL);
        a.setHeaderText(kopf);
        a.showAndWait();
    }

    /**
     * Bedient die Diagrammhistorie, auch wenn ein Textfeld aktiv ist.
     * GEÄNDERT Schritt 12: Die Rücktaste löscht ebenfalls die Auswahl,
     * aber nur, wenn kein Textfeld den Fokus hat.
     */
    private void tastenkuerzel(KeyEvent e) {
        // GEÄNDERT (Punkt 14): welche Taste was bedeutet, steht in TastenBelegung (getestet)
        Befehl b = TastenBelegung.befehl(e.getCode(), e.isControlDown(),
                e.isShiftDown(), e.isAltDown(), e.isMetaDown(), textfeldHatFokus());
        boolean erledigt = true;
        switch (b) {
            case VERSCHIEBEN_AN -> {
                if (ansicht != null) {
                    ansicht.setVerschiebenModus(true);
                } else {
                    erledigt = false;
                }
            }
            case LOESCHEN -> {
                if (controller.kannLoeschen()) {
                    controller.loeschen();
                } else {
                    erledigt = false;
                }
            }
            case WEITERSUCHEN -> {
                if (suchfeld != null) {
                    suchen(suchfeld.getText());
                } else {
                    erledigt = false;
                }
            }
            case SUCHEN -> {
                if (suchfeld != null) {
                    suchfeld.requestFocus();
                    suchfeld.selectAll();
                } else {
                    erledigt = false;
                }
            }
            case KOPIEREN -> kopieren();
            case AUSSCHNEIDEN -> ausschneiden();
            case EINFUEGEN -> einfuegen(Double.NaN, Double.NaN);
            case DUPLIZIEREN -> duplizieren();
            case ALLE_AUSWAEHLEN -> controller.alleAuswaehlen();
            case RUECKGAENGIG -> controller.rueckgaengig();
            case WIEDERHOLEN -> controller.wiederholen();
            case ZOOM_PLUS -> zoomVergroessern();
            case ZOOM_MINUS -> zoomVerkleinern();
            case ZOOM_EINPASSEN -> zoomEinpassen();
            case ZOOM_100 -> zoomHundert();
            case ABBRECHEN -> erledigt = abbrechen(); // NEU (Oberfläche 1A): Esc
            default -> erledigt = false;
        }
        if (erledigt) {
            e.consume();
        }
    }

    /** Beendet den Verschieben-Modus, wenn die Leertaste losgelassen wird. */
    private void tasteLosgelassen(KeyEvent e) {
        if (e.getCode() == KeyCode.SPACE && ansicht != null) {
            ansicht.setVerschiebenModus(false);
        }
    }

    private Project leeresProjekt() {
        Project p = new Project("Neues Projekt");
        p.addDiagram(Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Klassendiagramm"));
        return p;
    }

    private Project beispielProjekt() {
        Project p = new Project("Beispielprojekt");
        p.addDiagram(beispielDiagramm());
        return p;
    }

    /** Erstellt das bekannte Startbeispiel außerhalb der Undo-Historie. */
    private Diagram beispielDiagramm() {
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Beispiel");
        Node paket = Catalog.neuesElement("class", "package", "model", 40, 40);
        Node person = Catalog.neuesElement("class", "class", "Person", 70, 90);
        Node kunde = Catalog.neuesElement("class", "class", "Kunde", 450, 60);
        Node zahlbar = Catalog.neuesElement("class", "interface", "Zahlbar", 450, 300);
        Node status = Catalog.neuesElement("class", "enum", "Status", 750, 300);
        Node notiz = Catalog.neuesElement("class", "note", "Beispieldiagramm", 750, 60);
        person.setParentId(paket.getId());

        // NEU Schritt 11: Beispielinhalte für Attribute und Methoden
        inhalt(person, List.of("- name: String", "- alter: int"),
                List.of("+ getName(): String"));
        inhalt(kunde, List.of("- kundennummer: int"),
                List.of("+ bestellen(): void"));
        inhalt(zahlbar, List.of(), List.of("+ bezahlen(betrag: double): void"));
        inhalt(status, List.of("OFFEN", "BEZAHLT", "STORNIERT"), List.of());

        for (Node n : List.of(paket, person, kunde, zahlbar, status, notiz)) {
            d.addNode(n);
        }
        d.addEdge(new Edge("generalization", kunde.getId(), person.getId()));
        d.addEdge(new Edge("realization", kunde.getId(), zahlbar.getId()));
        d.addEdge(new Edge("dependency", zahlbar.getId(), status.getId()));
        d.addEdge(new Edge("note_link", notiz.getId(), kunde.getId()));
        return d;
    }

    /** NEU Schritt 11: setzt Beispielinhalte und vergrößert den Kasten bei Bedarf. */
    private static void inhalt(Node n, List<String> attribute, List<String> methoden) {
        KlassenInhalt.setzen(n, attribute, methoden);
        KlassenLayout.groesseAnpassen(n);
    }
}