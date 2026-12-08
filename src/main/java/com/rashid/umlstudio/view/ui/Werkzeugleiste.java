package com.rashid.umlstudio.view.ui;

import java.util.HashMap;
import java.util.Map;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.util.Duration;

/**
 * Oberfläche 1A: schlanke Werkzeugleiste mit Symbol-Knöpfen (Tooltip mit Tastenkürzel).
 * Rechts stehen feste Teile (Diagramm-Auswahl, Suche), die nie abgeschnitten werden.
 */
public final class Werkzeugleiste extends HBox {

    private final Map<String, Button> knoepfe = new HashMap<>();
    private final UeberlaufLeiste leiste = new UeberlaufLeiste();

    /**
     * @param aktionen id aus {@link LeistenPlan} -> auszuführende Aktion
     * @param rechts   Teile am rechten Rand (behalten immer ihre Breite)
     */
    public Werkzeugleiste(Map<String, Runnable> aktionen, Node... rechts) {
        getStyleClass().add("werkzeugleiste");
        int gruppe = -1;
        for (LeistenPlan.Knopf k : LeistenPlan.KNOEPFE) {
            if (gruppe >= 0 && k.gruppe() != gruppe) {
                leiste.trenner();
            }
            gruppe = k.gruppe();
            Button b = new Button();
            b.setGraphic(SymbolGrafik.erzeugen(k.symbol(), 18));
            b.getStyleClass().add("leisten-knopf");
            Tooltip t = new Tooltip(k.tooltip());
            t.setShowDelay(Duration.millis(300));
            b.setTooltip(t);
            b.setAccessibleText(k.text()); // für Bildschirmleser und das Überlauf-Menü
            Runnable a = aktionen.get(k.id());
            b.setOnAction(e -> {
                if (a != null) {
                    a.run();
                }
            });
            leiste.knopf(b);
            knoepfe.put(k.id(), b);
        }
        HBox.setHgrow(leiste, Priority.ALWAYS);
        leiste.setMaxWidth(Double.MAX_VALUE);
        getChildren().add(leiste);
        for (Node n : rechts) {
            if (n instanceof javafx.scene.layout.Region r) {
                r.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            }
            getChildren().add(n);
        }
    }

    /** Sperrt oder entsperrt einen Knopf, z. B. „Rückgängig“. */
    public void sperren(String id, boolean gesperrt) {
        Button b = knoepfe.get(id);
        if (b != null) {
            b.setDisable(gesperrt);
        }
    }

    public Button knopf(String id) {
        return knoepfe.get(id);
    }

    public UeberlaufLeiste getLeiste() {
        return leiste;
    }
}