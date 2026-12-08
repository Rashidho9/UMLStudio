package com.rashid.umlstudio.view.ui;

import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;

/**
 * Oberfläche 1A: Knopfleiste, die nie Text abschneidet. Passt nicht alles hinein,
 * wandern die letzten Knöpfe in das Menü „»“ (Überlauf, overflow).
 */
public final class UeberlaufLeiste extends Region {

    private static final double ABSTAND = 2;

    private final List<Node> teile = new ArrayList<>();
    private final MenuButton ueberlauf = new MenuButton("»");
    private int zuletztSichtbar = -1;

    public UeberlaufLeiste() {
        ueberlauf.getStyleClass().add("ueberlauf-knopf");
        ueberlauf.setTooltip(new Tooltip("Weitere Aktionen"));
        ueberlauf.setAccessibleText("Weitere Aktionen");
        ueberlauf.setMinWidth(USE_PREF_SIZE);
        getChildren().add(ueberlauf);
        setPadding(Insets.EMPTY);
    }

    /** Fügt einen Knopf hinzu. */
    public void knopf(Button b) {
        b.setMinWidth(USE_PREF_SIZE);
        b.setMaxWidth(USE_PREF_SIZE);
        teile.add(b);
        getChildren().add(b);
        requestLayout();
    }

    /** Fügt einen senkrechten Trennstrich hinzu. */
    public void trenner() {
        Separator s = new Separator(Orientation.VERTICAL);
        s.getStyleClass().add("leisten-trenner");
        teile.add(s);
        getChildren().add(s);
        requestLayout();
    }

    @Override
    protected double computePrefWidth(double hoehe) {
        double s = 0;
        for (Node n : teile) {
            s += n.prefWidth(-1);
        }
        return s + Math.max(0, teile.size() - 1) * ABSTAND + snappedLeftInset() + snappedRightInset();
    }

    @Override
    protected double computeMinWidth(double hoehe) {
        return ueberlauf.prefWidth(-1) + snappedLeftInset() + snappedRightInset();
    }

    @Override
    protected double computePrefHeight(double breite) {
        double h = ueberlauf.prefHeight(-1);
        for (Node n : teile) {
            h = Math.max(h, n.prefHeight(-1));
        }
        return h + snappedTopInset() + snappedBottomInset();
    }

    @Override
    protected double computeMinHeight(double breite) {
        return computePrefHeight(breite);
    }

    @Override
    protected void layoutChildren() {
        List<Double> breiten = new ArrayList<>();
        for (Node n : teile) {
            breiten.add(n.prefWidth(-1));
        }
        double platz = getWidth() - snappedLeftInset() - snappedRightInset();
        int sichtbar = Ueberlauf.sichtbar(breiten, ABSTAND, platz, ueberlauf.prefWidth(-1));
        // Ein Trennstrich ganz am Ende sieht komisch aus: weglassen
        while (sichtbar > 0 && sichtbar < teile.size() && teile.get(sichtbar - 1) instanceof Separator) {
            sichtbar--;
        }
        double x = snappedLeftInset();
        double y = snappedTopInset();
        double h = getHeight() - snappedTopInset() - snappedBottomInset();
        for (int i = 0; i < teile.size(); i++) {
            Node n = teile.get(i);
            boolean an = i < sichtbar;
            n.setVisible(an);
            if (an) {
                double w = breiten.get(i);
                double nh = Math.min(h, n.prefHeight(-1));
                n.resizeRelocate(x, y + (h - nh) / 2, w, nh);
                x += w + ABSTAND;
            }
        }
        boolean mitUeberlauf = sichtbar < teile.size();
        ueberlauf.setVisible(mitUeberlauf);
        if (mitUeberlauf) {
            double w = ueberlauf.prefWidth(-1);
            double nh = Math.min(h, ueberlauf.prefHeight(-1));
            ueberlauf.resizeRelocate(x, y + (h - nh) / 2, w, nh);
        }
        if (sichtbar != zuletztSichtbar) {
            zuletztSichtbar = sichtbar;
            ueberlaufFuellen(sichtbar);
        }
    }

    /** Baut das Menü „»“ mit den Knöpfen, die nicht mehr passen. */
    private void ueberlaufFuellen(int ab) {
        ueberlauf.getItems().clear();
        for (int i = ab; i < teile.size(); i++) {
            Node n = teile.get(i);
            if (n instanceof Separator) {
                if (!ueberlauf.getItems().isEmpty()) {
                    ueberlauf.getItems().add(new SeparatorMenuItem());
                }
                continue;
            }
            Button b = (Button) n;
            MenuItem item = new MenuItem(b.getAccessibleText());
            item.setDisable(b.isDisable());
            item.setOnAction(e -> b.fire());
            ueberlauf.getItems().add(item);
        }
        ueberlauf.setOnShowing(e -> {
            // Sperren (z. B. „Rückgängig“) aktuell halten
            int j = 0;
            for (int i = ab; i < teile.size(); i++) {
                if (teile.get(i) instanceof Button b) {
                    while (j < ueberlauf.getItems().size()
                            && ueberlauf.getItems().get(j) instanceof SeparatorMenuItem) {
                        j++;
                    }
                    if (j < ueberlauf.getItems().size()) {
                        ueberlauf.getItems().get(j).setDisable(b.isDisable());
                    }
                    j++;
                }
            }
        });
    }

    /** Anzahl der sichtbaren Teile (für Tests der Oberfläche). */
    public int getSichtbar() {
        return zuletztSichtbar;
    }
}