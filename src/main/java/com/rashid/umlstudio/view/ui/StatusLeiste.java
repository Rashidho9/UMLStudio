package com.rashid.umlstudio.view.ui;

import javafx.animation.PauseTransition;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.geometry.Orientation;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.util.Duration;

/**
 * Oberfläche 1A: Statuszeile unten. Links ein Tipp passend zur Lage (oder kurz eine
 * Rückmeldung wie „Gespeichert“), rechts Anzahl der Elemente und Zoomstufe.
 */
public final class StatusLeiste extends HBox {

    private final Label tipp = new Label();
    private final Label zaehler = new Label();
    private final Label zoom = new Label();
    private final PauseTransition meldungEnde = new PauseTransition(Duration.seconds(5));
    private String letzterTipp = "";
    private boolean meldungAktiv;

    public StatusLeiste() {
        getStyleClass().add("statuszeile");
        tipp.getStyleClass().add("status-tipp");
        tipp.setMaxWidth(Double.MAX_VALUE);
        tipp.setMinWidth(0); // der Tipp darf als einziger gekürzt werden; der ganze Text steht im Tooltip
        HBox.setHgrow(tipp, Priority.ALWAYS);
        for (Label l : new Label[] { zaehler, zoom }) {
            l.getStyleClass().add("status-wert");
            l.setMinWidth(USE_PREF_SIZE);
        }
        zoom.setAccessibleText("Zoomstufe");
        getChildren().addAll(tipp, new Separator(Orientation.VERTICAL), zaehler,
                new Separator(Orientation.VERTICAL), zoom);
        meldungEnde.setOnFinished(e -> {
            meldungAktiv = false;
            tippZeigen(letzterTipp);
        });
    }

    /** Setzt den Tipp (wird nach einer Meldung wieder angezeigt). */
    public void setTipp(String text) {
        letzterTipp = text == null ? "" : text;
        if (!meldungAktiv) {
            tippZeigen(letzterTipp);
        }
    }

    public void setZaehler(String text) {
        zaehler.setText(text);
    }

    public void setZoom(String text) {
        zoom.setText("Zoom " + text);
    }

    /** Kurze Rückmeldung für 5 Sekunden, z. B. „Gespeichert: shop.umls“. */
    public void melden(String text, boolean fehler) {
        meldungAktiv = true;
        tipp.getStyleClass().removeAll("status-tipp", "status-meldung", "status-meldung-fehler");
        tipp.getStyleClass().add(fehler ? "status-meldung-fehler" : "status-meldung");
        tipp.setText((fehler ? "✗ " : "✓ ") + text);
        tipp.setTooltip(new javafx.scene.control.Tooltip(text));
        meldungEnde.playFromStart();
    }

    private void tippZeigen(String text) {
        tipp.getStyleClass().removeAll("status-tipp", "status-meldung", "status-meldung-fehler");
        tipp.getStyleClass().add("status-tipp");
        tipp.setText(text);
        tipp.setTooltip(text.isEmpty() ? null : new javafx.scene.control.Tooltip(text));
    }

    public String getTippText() {
        return tipp.getText();
    }
}