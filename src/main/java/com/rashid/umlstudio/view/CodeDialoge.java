package com.rashid.umlstudio.view;

import java.util.Optional;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Window;

/** NEU (UML-Code-Abgleich): einfache Dialoge für Vorschau, Bericht und Basispaket. */
public final class CodeDialoge {

    /** Kurzanleitung für das Menü "Code". */
    public static final String ANLEITUNG = """
            UML zu Code (Java-Code erzeugen):
              1. Klassen zeichnen, Attribute und Methoden eintragen.
              2. Linie anklicken, rechts Multiplizität (z. B. *) und Rolle eintragen.
              3. Code > Java-Code erzeugen …, den Projektordner wählen
                 (nicht den Unterordner src oder bin). Der Code ist für Java 21.
              4. Vorschau lesen, "Übernehmen" klicken.
              5. In Eclipse: Datei > Importieren > Vorhandene Projekte (bei neuem Ordner)
                 oder F5 im Projekt drücken.

            Code zu UML (Aus Java-Code importieren):
              1. Code > Aus Java-Code importieren …, Projektordner wählen.
              2. UMLStudio zeichnet Klassen, Attribute, Methoden und Linien.

            Mit Code abgleichen:
              1. Diagramm ändern (neues Attribut, neue Methode, neue Klasse, neue Linie).
              2. Code > Mit Code abgleichen …, denselben Projektordner wählen.
              3. Neues wird in die Originaldateien GESCHRIEBEN (Methodenrümpfe bleiben).
              4. Umbenennen, Typ ändern und Löschen sind NUR VORSCHLÄGE – das machst du selbst.
              5. Vorher wird immer eine Sicherung in .uml-sicherungen angelegt.

            Merkzettel:
              *, 1..*, 0..5  -> List<Klasse>      1, 0..1 -> einfaches Feld
              Komposition   -> Kommentar "// UML: Komposition" über dem Feld
            """;

    private CodeDialoge() {
    }

    /**
     * Warnfrage mit "Trotzdem fortfahren" und "Abbrechen".
     *
     * @return true, wenn weitergemacht werden soll
     */
    public static boolean nachfragen(Window eigentuemer, String titel, String kopf, String text) {
        ButtonType ja = new ButtonType("Trotzdem fortfahren", ButtonBar.ButtonData.OK_DONE);
        ButtonType nein = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = new Alert(Alert.AlertType.WARNING, "", ja, nein);
        einrichten(a, eigentuemer, titel, kopf, text);
        return a.showAndWait().orElse(nein) == ja;
    }

    /**
     * Zeigt die Vorschau mit "Übernehmen" und "Abbrechen".
     *
     * @return true, wenn "Übernehmen" gedrückt wurde
     */
    public static boolean vorschau(Window eigentuemer, String titel, String kopf, String text) {
        ButtonType ja = new ButtonType("Übernehmen", ButtonBar.ButtonData.OK_DONE);
        ButtonType nein = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, "", ja, nein);
        einrichten(a, eigentuemer, titel, kopf, text);
        return a.showAndWait().orElse(nein) == ja;
    }

    /** Zeigt einen Bericht nur zum Lesen. */
    public static void bericht(Window eigentuemer, String titel, String kopf, String text) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        einrichten(a, eigentuemer, titel, kopf, text);
        a.showAndWait();
    }

    /** Fragt nach einem optionalen Basispaket, z. B. "com.rashid.shop". */
    public static Optional<String> basisPaket(Window eigentuemer) {
        TextInputDialog d = new TextInputDialog("");
        if (eigentuemer != null) {
            d.initOwner(eigentuemer);
        }
        d.setTitle("Java-Code erzeugen");
        d.setHeaderText("Basispaket (optional)");
        d.setContentText("z. B. com.rashid.shop – leer lassen für kein Basispaket:");
        return d.showAndWait().map(String::trim);
    }

    private static void einrichten(Alert a, Window eigentuemer, String titel, String kopf, String text) {
        if (eigentuemer != null) {
            a.initOwner(eigentuemer);
        }
        a.setTitle(titel);
        a.setHeaderText(kopf);
        TextArea bereich = new TextArea(text);
        bereich.setEditable(false);
        bereich.setWrapText(false);
        bereich.setPrefColumnCount(90);
        bereich.setPrefRowCount(22);
        bereich.setStyle("-fx-font-family: 'Consolas', monospace;");
        a.getDialogPane().setContent(bereich);
        a.setResizable(true);
    }
}