package com.rashid.umlstudio.view.ui;

import java.util.List;

/**
 * Oberfläche 1A: welche Knöpfe in der schlanken Werkzeugleiste stehen.
 * Nur die häufigsten Aktionen; alles andere steht in den Menüs.
 */
public final class LeistenPlan {

    /** Ein Knopf: id für die Aktion, Text (auch im Überlauf-Menü), Tooltip mit Kürzel, Gruppe. */
    public record Knopf(String id, String text, String kuerzel, Symbol symbol, int gruppe) {

        /** Tooltip, z. B. "Speichern (Strg+S)". */
        public String tooltip() {
            return kuerzel == null || kuerzel.isBlank() ? text : text + " (" + kuerzel + ")";
        }
    }

    public static final String NEU = "neu";
    public static final String OEFFNEN = "oeffnen";
    public static final String SPEICHERN = "speichern";
    public static final String RUECKGAENGIG = "rueckgaengig";
    public static final String WIEDERHOLEN = "wiederholen";
    public static final String ZOOM_MINUS = "zoomMinus";
    public static final String ZOOM_PLUS = "zoomPlus";
    public static final String EINPASSEN = "einpassen";
    public static final String ANORDNEN = "anordnen";
    public static final String PRUEFEN = "pruefen";
    public static final String HILFE = "hilfe";

    /** Reihenfolge von links nach rechts; Gruppen werden durch Trennstriche getrennt. */
    public static final List<Knopf> KNOEPFE = List.of(
            new Knopf(NEU, "Neues Projekt", "Strg+N", Symbol.NEU, 0),
            new Knopf(OEFFNEN, "Öffnen …", "Strg+O", Symbol.OEFFNEN, 0),
            new Knopf(SPEICHERN, "Speichern", "Strg+S", Symbol.SPEICHERN, 0),
            new Knopf(RUECKGAENGIG, "Rückgängig", "Strg+Z", Symbol.RUECKGAENGIG, 1),
            new Knopf(WIEDERHOLEN, "Wiederholen", "Strg+Y", Symbol.WIEDERHOLEN, 1),
            new Knopf(ZOOM_MINUS, "Verkleinern", "Strg+−", Symbol.ZOOM_MINUS, 2),
            new Knopf(ZOOM_PLUS, "Vergrößern", "Strg++", Symbol.ZOOM_PLUS, 2),
            new Knopf(EINPASSEN, "Ganzes Diagramm einpassen", "Strg+0", Symbol.EINPASSEN, 2),
            new Knopf(ANORDNEN, "Automatisch anordnen", "Strg+L", Symbol.ANORDNEN, 3),
            new Knopf(PRUEFEN, "Diagramm prüfen", null, Symbol.PRUEFEN, 3),
            new Knopf(HILFE, "Hilfe", "F1", Symbol.HILFE, 4));

    private LeistenPlan() {
    }
}