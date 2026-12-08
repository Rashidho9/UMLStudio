package com.rashid.umlstudio.view.ui;

import java.util.List;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Oberfläche 1A: Startkarte im leeren Diagramm und Ersteinführung (3–4 Schritte).
 * Die Karte liegt mittig über der Zeichenfläche; daneben bleibt die Fläche bedienbar.
 */
public final class Startkarte extends VBox {

    /** Aktionen der vier großen Knöpfe. */
    public record Aktionen(Runnable neueKlasse, Runnable beispiel, Runnable importieren, Runnable hilfe) {
    }

    /** Die Schritte der Ersteinführung. */
    public static final List<String> SCHRITTE = List.of(
            "Element einfügen: links in der Palette auf „Klasse“ klicken.",
            "Bearbeiten: Klasse anklicken und rechts Name, Attribute und Methoden eintragen.",
            "Verbinden: links eine Linie wählen (z. B. Vererbung) und von Klasse zu Klasse ziehen.",
            "Speichern mit Strg+S. Java-Code gibt es im Menü „Code“.");

    private final CheckBox einfuehrungZeigen = new CheckBox("Einführung beim Start zeigen");

    /**
     * @param mitEinfuehrung true = Ersteinführung mit den Schritten und Schalter
     * @param schliessen     null = kein Schließen-Knopf (z. B. im leeren Diagramm)
     */
    public Startkarte(Aktionen a, boolean mitEinfuehrung, boolean einfuehrungAn, Runnable schliessen) {
        getStyleClass().add("startkarte");
        setMaxWidth(Region.USE_PREF_SIZE);
        setMaxHeight(Region.USE_PREF_SIZE);
        setFillWidth(true);

        Label titel = new Label(mitEinfuehrung ? "Willkommen bei UMLStudio" : "Leeres Diagramm – womit beginnen?");
        titel.getStyleClass().add("startkarte-titel");
        Label unter = new Label("UML-Klassendiagramme zeichnen und mit Java-Code abgleichen.");
        unter.getStyleClass().add("feld-hinweis");
        getChildren().addAll(titel, unter);

        GridPane knoepfe = new GridPane();
        knoepfe.setHgap(10);
        knoepfe.setVgap(10);
        knoepfe.add(knopf("Neue Klasse", "Klasse in die Mitte setzen", Symbol.KLASSE, a.neueKlasse()), 0, 0);
        knoepfe.add(knopf("Beispiel öffnen", "Webshop-Beispiel ansehen", Symbol.OEFFNEN, a.beispiel()), 1, 0);
        knoepfe.add(knopf("Java-Code importieren", "Diagramm aus einem Projekt", Symbol.IMPORT,
                a.importieren()), 0, 1);
        knoepfe.add(knopf("Hilfe", "Handbuch und Tastenkürzel (F1)", Symbol.HILFE, a.hilfe()), 1, 1);
        getChildren().add(knoepfe);

        if (mitEinfuehrung) {
            Label so = new Label("So geht's in 4 Schritten");
            so.getStyleClass().add("bereich-titel");
            getChildren().add(so);
            int nr = 1;
            for (String s : SCHRITTE) {
                Label zahl = new Label(Integer.toString(nr++));
                zahl.getStyleClass().add("schritt-nummer");
                Label text = new Label(s);
                text.setWrapText(true);
                text.setMaxWidth(420);
                text.setMinHeight(Region.USE_PREF_SIZE);
                HBox zeile = new HBox(10, zahl, text);
                zeile.setAlignment(Pos.TOP_LEFT);
                getChildren().add(zeile);
            }
            einfuehrungZeigen.setSelected(einfuehrungAn);
        }
        if (schliessen != null) {
            Region luecke = new Region();
            HBox.setHgrow(luecke, Priority.ALWAYS);
            Button los = new Button("Los geht's");
            los.getStyleClass().add("haupt-knopf");
            los.setDefaultButton(false);
            los.setOnAction(e -> schliessen.run());
            HBox unten = mitEinfuehrung ? new HBox(10, einfuehrungZeigen, luecke, los) : new HBox(10, luecke, los);
            unten.setAlignment(Pos.CENTER_LEFT);
            getChildren().add(unten);
        }
    }

    private static Button knopf(String text, String hinweis, Symbol s, Runnable aktion) {
        Label t = new Label(text);
        t.setStyle("-fx-font-weight: bold;");
        Label h = new Label(hinweis);
        h.getStyleClass().add("feld-hinweis");
        VBox inhalt = new VBox(2, t, h);
        Button b = new Button(null, new HBox(10, SymbolGrafik.erzeugen(s, 22), inhalt));
        ((HBox) b.getGraphic()).setAlignment(Pos.CENTER_LEFT);
        b.getStyleClass().add("startkarte-knopf");
        b.setAccessibleText(text);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setPrefWidth(230);
        b.setOnAction(e -> aktion.run());
        return b;
    }

    /** Schalter „Einführung beim Start zeigen“. */
    public CheckBox getEinfuehrungZeigen() {
        return einfuehrungZeigen;
    }
}