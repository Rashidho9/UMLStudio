package com.rashid.umlstudio.view;

import com.rashid.umlstudio.controller.DocumentController;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.VerbindungsDaten;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

/**
 * NEU (UML-Code-Abgleich): Eigenschaften der ausgewählten Verbindung,
 * z. B. Multiplizität "*" und Rollenname "termine". Daraus entstehen im
 * Java-Code die Felder (z. B. {@code List<Termin> termine}).
 */
public class VerbindungPanel extends VBox {

    private final DocumentController controller;
    private final Label titel = new Label("Verbindung");
    private final Label start = new Label();
    private final Label ziel = new Label();
    private final TextField beschriftung = new TextField();
    private final TextField multQuelle = new TextField();
    private final TextField rolleQuelle = new TextField();
    private final TextField multZiel = new TextField();
    private final TextField rolleZiel = new TextField();
    private final ComboBox<String> richtung = new ComboBox<>();
    private final Label fehler = new Label();
    private Edge aktuell;

    public VerbindungPanel(DocumentController controller) {
        this.controller = controller;
        setSpacing(6);
        setPadding(new Insets(10));
        titel.setStyle("-fx-font-weight: bold;");
        titel.setWrapText(true);
        titel.setMinHeight(USE_PREF_SIZE);

        richtung.getItems().addAll("", VerbindungsDaten.RICHTUNG_ZIEL, VerbindungsDaten.RICHTUNG_QUELLE,
                VerbindungsDaten.RICHTUNG_BEIDE, VerbindungsDaten.RICHTUNG_KEINE);
        richtung.setConverter(new StringConverter<>() {
            @Override
            public String toString(String wert) {
                return richtungText(wert);
            }

            @Override
            public String fromString(String text) {
                return text;
            }
        });

        multQuelle.setPromptText("z. B. 1");
        multZiel.setPromptText("z. B. *");
        rolleQuelle.setPromptText("Feldname im Ziel");
        rolleZiel.setPromptText("Feldname im Start");

        GridPane g = new GridPane();
        g.setHgap(6);
        g.setVgap(6);
        // GEÄNDERT (Oberfläche 1A): Beschriftungen nie abkürzen, Felder bekommen den Rest
        javafx.scene.layout.ColumnConstraints c0 = new javafx.scene.layout.ColumnConstraints();
        c0.setMinWidth(USE_PREF_SIZE);
        javafx.scene.layout.ColumnConstraints c1 = new javafx.scene.layout.ColumnConstraints();
        c1.setHgrow(javafx.scene.layout.Priority.ALWAYS);
        c1.setFillWidth(true);
        g.getColumnConstraints().addAll(c0, c1);
        richtung.setMaxWidth(Double.MAX_VALUE);
        for (TextField t : new TextField[] { beschriftung, multQuelle, rolleQuelle, multZiel, rolleZiel }) {
            t.setPrefColumnCount(6);
            t.setOnAction(e -> uebernehmen()); // Enter übernimmt
        }
        start.setStyle("-fx-font-weight: bold; -fx-padding: 6 0 0 0;");
        ziel.setStyle("-fx-font-weight: bold; -fx-padding: 6 0 0 0;");
        int z = 0;
        g.add(new Label("Beschriftung:"), 0, z);
        g.add(beschriftung, 1, z++);
        g.add(start, 0, z++, 2, 1);
        g.add(new Label("Multiplizität:"), 0, z);
        g.add(multQuelle, 1, z++);
        g.add(new Label("Rolle:"), 0, z);
        g.add(rolleQuelle, 1, z++);
        g.add(ziel, 0, z++, 2, 1);
        g.add(new Label("Multiplizität:"), 0, z);
        g.add(multZiel, 1, z++);
        g.add(new Label("Rolle:"), 0, z);
        g.add(rolleZiel, 1, z++);
        g.add(new Label("Richtung:"), 0, z);
        g.add(richtung, 1, z);

        Button uebernehmen = new Button("Übernehmen");
        uebernehmen.setMaxWidth(Double.MAX_VALUE);
        uebernehmen.setMinWidth(USE_PREF_SIZE);
        uebernehmen.getStyleClass().add("haupt-knopf");
        uebernehmen.setOnAction(e -> uebernehmen());
        fehler.setTextFill(Color.web("#c62828"));
        fehler.setWrapText(true);

        Label hilfe = new Label("Tipp: Multiplizität * am Ziel ergibt im Code eine Liste. "
                + "Die Rolle wird zum Feldnamen.");
        hilfe.setWrapText(true);
        hilfe.setMinHeight(USE_PREF_SIZE);
        hilfe.getStyleClass().add("feld-hinweis");

        getChildren().addAll(titel, g, uebernehmen, fehler, hilfe);
        anzeigen(null);
    }

    /** Zeigt die Verbindung an; ohne Auswahl wird das Fenster ausgeblendet. */
    public void anzeigen(Edge kante) {
        aktuell = kante;
        boolean an = kante != null;
        setVisible(an);
        setManaged(an);
        if (!an) {
            return;
        }
        String q = controller.getDiagram().node(kante.getSourceId()).map(n -> n.getName()).orElse("?");
        String zz = controller.getDiagram().node(kante.getTargetId()).map(n -> n.getName()).orElse("?");
        titel.setText("Typ: " + com.rashid.umlstudio.view.ui.PalettenPlan.linienName(kante.getKind()));
        start.setText("Start: " + q);
        ziel.setText("Ziel: " + zz);
        beschriftung.setText(kante.getName());
        multQuelle.setText(VerbindungsDaten.multQuelle(kante));
        rolleQuelle.setText(VerbindungsDaten.rolleQuelle(kante));
        multZiel.setText(VerbindungsDaten.multZiel(kante));
        rolleZiel.setText(VerbindungsDaten.rolleZiel(kante));
        richtung.setValue(VerbindungsDaten.richtungGesetzt(kante));
        boolean beziehung = VerbindungsDaten.istBeziehung(kante.getKind());
        for (var feld : new javafx.scene.Node[] { multQuelle, rolleQuelle, multZiel, rolleZiel, richtung }) {
            feld.setDisable(!beziehung); // nur Assoziation, Aggregation, Komposition
        }
        fehler.setText("");
    }

    private void uebernehmen() {
        if (aktuell == null) {
            return;
        }
        String meldung = controller.verbindungUebernehmen(aktuell, beschriftung.getText(),
                multQuelle.getText(), multZiel.getText(), rolleQuelle.getText(), rolleZiel.getText(),
                richtung.getValue());
        fehler.setText(meldung == null ? "" : meldung);
    }

    /** Deutscher Text für die Richtung. */
    static String richtungText(String wert) {
        if (wert == null || wert.isEmpty()) {
            return "Standard (Start → Ziel)";
        }
        return switch (wert) {
            case VerbindungsDaten.RICHTUNG_ZIEL -> "Start → Ziel";
            case VerbindungsDaten.RICHTUNG_QUELLE -> "Ziel → Start";
            case VerbindungsDaten.RICHTUNG_BEIDE -> "beide Richtungen";
            case VerbindungsDaten.RICHTUNG_KEINE -> "keine (kein Feld)";
            default -> wert;
        };
    }
}