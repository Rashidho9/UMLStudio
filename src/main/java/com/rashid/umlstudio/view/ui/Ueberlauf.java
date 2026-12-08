package com.rashid.umlstudio.view.ui;

import java.util.List;

/**
 * Oberfläche 1A: berechnet, wie viele Knöpfe in eine Leiste passen.
 * Was nicht passt, kommt in das Überlauf-Menü „»“. So wird nie ein Text abgeschnitten.
 */
public final class Ueberlauf {

    private Ueberlauf() {
    }

    /**
     * @param breiten        Breite jedes Teils (Knopf oder Trennstrich) von links nach rechts
     * @param abstand        Abstand zwischen zwei Teilen
     * @param verfuegbar     Platz in der Leiste
     * @param ueberlaufBreite Breite des „»“-Knopfs (wird nur gebraucht, wenn nicht alles passt)
     * @return Anzahl der Teile, die sichtbar bleiben (von links gezählt)
     */
    public static int sichtbar(List<Double> breiten, double abstand, double verfuegbar, double ueberlaufBreite) {
        if (breiten.isEmpty()) {
            return 0;
        }
        if (summe(breiten, breiten.size(), abstand) <= verfuegbar) {
            return breiten.size(); // alles passt, kein „»“ nötig
        }
        double platz = verfuegbar - ueberlaufBreite - abstand;
        int n = 0;
        while (n < breiten.size() && summe(breiten, n + 1, abstand) <= platz) {
            n++;
        }
        return n;
    }

    /** Gesamtbreite der ersten n Teile mit Abständen. */
    static double summe(List<Double> breiten, int n, double abstand) {
        double s = 0;
        for (int i = 0; i < n; i++) {
            s += breiten.get(i);
        }
        return s + Math.max(0, n - 1) * abstand;
    }
}