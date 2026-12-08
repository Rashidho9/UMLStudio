package com.rashid.umlstudio.view;

import com.rashid.umlstudio.controller.DocumentController;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Zeigt die Eigenschaften des ausgewählten Elements an.
 * Änderungen laufen über den Controller, damit Undo und Redo möglich sind.
 *
 * GEÄNDERT Schritt 11: Bei Klassen, Schnittstellen und Aufzählungen gibt es
 * zwei Textbereiche für Attribute und Methoden (eine Zeile pro Eintrag).
 */
public class EigenschaftenPanel extends VBox {

    private final DocumentController controller;

    private final TextField nameFeld = new TextField();
    private final TextField xFeld = new TextField();
    private final TextField yFeld = new TextField();
    private final TextField breiteFeld = new TextField();
    private final TextField hoeheFeld = new TextField();

    // NEU Schritt 11
    private final TextArea attributFeld = new TextArea();
    private final TextArea methodenFeld = new TextArea();

    /** NEU (UML-Code-Abgleich): abstrakte Klasse ja/nein. */
    private final CheckBox abstrakt = new CheckBox("Abstrakte Klasse");

    private final Label fehler = new Label();
    private final Label artText = new Label();
    private final Button uebernehmen = new Button("Übernehmen");

    private Node aktuell;

    /**
     * Erstellt das Eigenschaftsfenster.
     *
     * @param controller Controller des bearbeiteten Diagramms
     */
    public EigenschaftenPanel(DocumentController controller) {
        this.controller = controller;

        setSpacing(8);
        setPadding(new Insets(10));
        // GEÄNDERT (Oberfläche 1A): Titel steht im Klappbereich rechts; Art und Stereotyp oben
        artText.getStyleClass().add("feld-hinweis");
        artText.setWrapText(true);
        artText.setMinHeight(USE_PREF_SIZE);

        GridPane gitter = new GridPane();
        gitter.setHgap(6);
        gitter.setVgap(6);
        // Beschriftungen nie abkürzen, Felder bekommen den Rest
        javafx.scene.layout.ColumnConstraints c0 = new javafx.scene.layout.ColumnConstraints();
        c0.setMinWidth(USE_PREF_SIZE);
        javafx.scene.layout.ColumnConstraints c1 = new javafx.scene.layout.ColumnConstraints();
        c1.setHgrow(javafx.scene.layout.Priority.ALWAYS);
        c1.setFillWidth(true);
        gitter.getColumnConstraints().addAll(c0, c1, c0, c1);

        gitter.add(new Label("Name:"), 0, 0);
        nameFeld.setPromptText("z. B. Kunde");
        gitter.add(nameFeld, 1, 0, 3, 1);
        klein(gitter, 1, 0, "X:", xFeld);
        klein(gitter, 1, 2, "Y:", yFeld);
        klein(gitter, 2, 0, "Breite:", breiteFeld);
        klein(gitter, 2, 2, "Höhe:", hoeheFeld);
        // Enter in einem Feld übernimmt sofort (kein Extra-Klick nötig)
        for (TextField t : new TextField[] { nameFeld, xFeld, yFeld, breiteFeld, hoeheFeld }) {
            t.setOnAction(e -> uebernehmen());
        }
        Label titel = artText;

        textbereich(attributFeld, "- name: String");
        textbereich(methodenFeld, "+ getName(): String");

        fehler.setTextFill(Color.web("#c62828"));
        fehler.setWrapText(true);

        uebernehmen.setMaxWidth(Double.MAX_VALUE);
        uebernehmen.setMinWidth(USE_PREF_SIZE);
        uebernehmen.getStyleClass().add("haupt-knopf");
        uebernehmen.setTooltip(new javafx.scene.control.Tooltip(
                "Änderungen übernehmen (Enter in einem Feld; rückgängig mit Strg+Z)"));

        abstrakt.setOnAction(e -> controller.abstraktSetzen(aktuell, abstrakt.isSelected()));

        uebernehmen.setOnAction(e -> uebernehmen());
        Label attrTitel = new Label("Attribute – eine Zeile pro Eintrag");
        Label methTitel = new Label("Methoden – eine Zeile pro Eintrag");
        Label beispiel = new Label("Beispiel: - name: String   + bezahlen(betrag: double): boolean");
        beispiel.getStyleClass().add("feld-hinweis");
        beispiel.setWrapText(true);
        beispiel.setMinHeight(USE_PREF_SIZE);
        for (Label l : new Label[] { attrTitel, methTitel }) {
            l.setWrapText(true);
            l.setMinHeight(USE_PREF_SIZE);
        }
        getChildren().addAll(titel, gitter, abstrakt,
                attrTitel, attributFeld,
                methTitel, methodenFeld, beispiel,
                uebernehmen, fehler);

        // Zu Beginn ist noch kein Element ausgewählt.
        anzeigen(null);
    }

    /** Kleines Zahlenfeld mit Beschriftung (zwei pro Zeile). */
    private static void klein(GridPane gitter, int zeile, int spalte, String text, TextField feld) {
        gitter.add(new Label(text), spalte, zeile);
        feld.setPrefColumnCount(4);
        gitter.add(feld, spalte + 1, zeile);
    }

    /** NEU (Oberfläche 1A): Art des Elements, z. B. "Art: Schnittstelle «interface»". */
    static String artBeschreibung(Node n) {
        if (n == null) {
            return "Kein Element ausgewählt. Klicke ein Element an, um es hier zu bearbeiten.";
        }
        String art = switch (n.getKind()) {
            case "class" -> KlassenInhalt.istAbstrakt(n) ? "Abstrakte Klasse" : "Klasse";
            case "interface" -> "Schnittstelle (interface)";
            case "enum" -> "Aufzählung (enum)";
            case "record" -> "Record";
            case "package" -> "Paket (package)";
            case "note" -> "Notiz";
            default -> n.getKind();
        };
        String st = com.rashid.umlstudio.model.KlassenLayout.stereotypVon(n);
        return "Art: " + art + (st == null || st.isBlank() ? "" : "   Stereotyp: " + st);
    }

    /** NEU Schritt 11: richtet einen mehrzeiligen Eingabebereich ein. */
    private static void textbereich(TextArea feld, String beispiel) {
        feld.setPrefRowCount(4);
        feld.setWrapText(false);
        feld.setPromptText(beispiel);
    }

    /**
     * Zeigt die aktuellen Eigenschaften an, ohne das Modell zu verändern.
     * Ohne Auswahl werden die Felder geleert und deaktiviert.
     * Attribute und Methoden sind nur bei Klassenarten bearbeitbar.
     *
     * @param n ausgewähltes Element oder null
     */
    /** NEU (Oberfläche 1A): setzt den Cursor ins Namensfeld, z. B. nach dem Einfügen. */
    public void nameBearbeiten() {
        if (aktuell != null) {
            javafx.application.Platform.runLater(() -> {
                nameFeld.requestFocus();
                nameFeld.selectAll();
            });
        }
    }

    public void anzeigen(Node n) {
        aktuell = n;
        boolean an = n != null;
        boolean klasse = KlassenInhalt.unterstuetzt(n);

        nameFeld.setDisable(!an);
        xFeld.setDisable(!an);
        yFeld.setDisable(!an);
        breiteFeld.setDisable(!an);
        hoeheFeld.setDisable(!an);
        attributFeld.setDisable(!klasse);
        methodenFeld.setDisable(!klasse);
        uebernehmen.setDisable(!an);
        // NEU: nur echte Klassen können abstrakt sein
        abstrakt.setDisable(n == null || !"class".equals(n.getKind()));
        abstrakt.setSelected(KlassenInhalt.istAbstrakt(n));

        if (n == null) {
            nameFeld.clear();
            xFeld.clear();
            yFeld.clear();
            breiteFeld.clear();
            hoeheFeld.clear();
        } else {
            nameFeld.setText(n.getName());
            xFeld.setText(Double.toString(n.getX()));
            yFeld.setText(Double.toString(n.getY()));
            breiteFeld.setText(Double.toString(n.getW()));
            hoeheFeld.setText(Double.toString(n.getH()));
        }

        if (klasse) {
            attributFeld.setText(KlassenInhalt.alsText(KlassenInhalt.attribute(n)));
            methodenFeld.setText(KlassenInhalt.alsText(KlassenInhalt.methoden(n)));
        } else {
            attributFeld.clear();
            methodenFeld.clear();
        }

        fehler.setText("");
        artText.setText(artBeschreibung(n));
    }

    /** Übergibt die Eingaben zur Prüfung und Bearbeitung an den Controller. */
    private void uebernehmen() {
        if (aktuell == null) {
            return;
        }

        // Bei Paketen und Notizen bleiben Attribute und Methoden unberührt (null).
        boolean klasse = KlassenInhalt.unterstuetzt(aktuell);
        String meldung = controller.eigenschaftenUebernehmen(
                aktuell,
                nameFeld.getText(),
                xFeld.getText(),
                yFeld.getText(),
                breiteFeld.getText(),
                hoeheFeld.getText(),
                klasse ? attributFeld.getText() : null,
                klasse ? methodenFeld.getText() : null);

        if (meldung != null) {
            fehler.setText(meldung);
        }
    }
}