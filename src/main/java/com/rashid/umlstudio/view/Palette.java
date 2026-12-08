package com.rashid.umlstudio.view;

import java.util.function.Consumer;

import com.rashid.umlstudio.view.ui.PalettenPlan;
import com.rashid.umlstudio.view.ui.SymbolGrafik;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Werkzeugpalette links (GEÄNDERT in Oberfläche 1A, wie in draw.io):
 * Auswahl-Werkzeug, Elemente zum Einfügen und Linienarten zum Zeichnen,
 * jeweils mit Symbol und Text.
 */
public class Palette extends VBox {

    private final ToggleGroup werkzeuge = new ToggleGroup();
    private final ToggleButton auswahl;
    private boolean intern;

    /**
     * @param element      wird aufgerufen, wenn ein Element eingefügt werden soll
     * @param linienWerkzeug Linienart (z. B. "generalization") oder null für „Auswählen“
     */
    public Palette(Consumer<PalettenPlan.Eintrag> element, Consumer<String> linienWerkzeug) {
        getStyleClass().add("palette");
        setMinWidth(USE_PREF_SIZE);

        auswahl = werkzeugKnopf(PalettenPlan.AUSWAHL, linienWerkzeug);
        auswahl.setSelected(true);
        getChildren().addAll(titel("WERKZEUG"), auswahl, titel("ELEMENTE"));

        for (PalettenPlan.Eintrag e : PalettenPlan.ELEMENTE) {
            Button b = new Button(e.text(), SymbolGrafik.erzeugen(e.symbol(), 18));
            b.getStyleClass().add("paletten-knopf");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setMinWidth(USE_PREF_SIZE);
            b.setTooltip(tipp(e.tooltip() + " – oder Rechtsklick auf die Fläche"));
            b.setOnAction(ev -> element.accept(e));
            getChildren().add(b);
        }
        getChildren().add(titel("LINIEN"));
        for (PalettenPlan.Eintrag e : PalettenPlan.LINIEN) {
            getChildren().add(werkzeugKnopf(e, linienWerkzeug));
        }
        Label hinweis = new Label("Linie: Werkzeug wählen,\ndann von Klasse zu Klasse\nziehen. Esc = fertig.");
        hinweis.getStyleClass().add("feld-hinweis");
        hinweis.setMinHeight(USE_PREF_SIZE);
        hinweis.setStyle("-fx-padding: 8 4 4 4;");
        getChildren().add(hinweis);
    }

    private ToggleButton werkzeugKnopf(PalettenPlan.Eintrag e, Consumer<String> linienWerkzeug) {
        ToggleButton t = new ToggleButton(e.text(), SymbolGrafik.erzeugen(e.symbol(), 18));
        t.getStyleClass().add("paletten-knopf");
        t.setToggleGroup(werkzeuge);
        t.setMaxWidth(Double.MAX_VALUE);
        t.setMinWidth(USE_PREF_SIZE);
        t.setTooltip(tipp(e.tooltip()));
        t.setOnAction(ev -> {
            if (!t.isSelected()) {
                t.setSelected(true); // immer genau ein Werkzeug aktiv
            }
            if (!intern) {
                linienWerkzeug.accept(e.art());
            }
        });
        t.setUserData(e.art());
        return t;
    }

    /** Wählt das Werkzeug passend zur Linienart aus (null = Auswählen), ohne Rückruf. */
    public void setLinienWerkzeug(String art) {
        intern = true;
        try {
            for (var t : werkzeuge.getToggles()) {
                Object a = t.getUserData();
                if (art == null ? a == null : art.equals(a)) {
                    t.setSelected(true);
                    return;
                }
            }
            auswahl.setSelected(true);
        } finally {
            intern = false;
        }
    }

    private static Label titel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("paletten-titel");
        return l;
    }

    private static Tooltip tipp(String text) {
        Tooltip t = new Tooltip(text);
        t.setShowDelay(Duration.millis(300));
        return t;
    }
}