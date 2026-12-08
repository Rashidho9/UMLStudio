package com.rashid.umlstudio.view.ui;

import java.util.List;

/**
 * Oberfläche 1A: Inhalt der Werkzeugpalette links (wie in draw.io):
 * Auswahl-Werkzeug, Elemente und Linienarten, jeweils mit Symbol und Text.
 */
public final class PalettenPlan {

    /** Art des Eintrags. */
    public enum Typ { WERKZEUG, ELEMENT, LINIE }

    /**
     * @param art      Element- oder Linienart aus dem Katalog (z. B. "class", "generalization")
     * @param abstrakt nur bei "Abstrakte Klasse": neue Klasse gleich abstrakt
     */
    public record Eintrag(String text, String tooltip, Symbol symbol, Typ typ, String art, boolean abstrakt) {
    }

    public static final Eintrag AUSWAHL = new Eintrag("Auswählen",
            "Auswählen und verschieben (Esc)", Symbol.AUSWAHL, Typ.WERKZEUG, null, false);

    public static final List<Eintrag> ELEMENTE = List.of(
            new Eintrag("Klasse", "Neue Klasse einfügen", Symbol.KLASSE, Typ.ELEMENT, "class", false),
            new Eintrag("Abstrakte Klasse", "Neue abstrakte Klasse einfügen (wird als «abstract» angezeigt)",
                    Symbol.ABSTRAKTE_KLASSE, Typ.ELEMENT, "class", true),
            new Eintrag("Interface", "Neue Schnittstelle (interface) einfügen", Symbol.INTERFACE,
                    Typ.ELEMENT, "interface", false),
            new Eintrag("Enum", "Neue Aufzählung (enum) einfügen, Werte als Attribute", Symbol.ENUM,
                    Typ.ELEMENT, "enum", false),
            new Eintrag("Record", "Neuen Record einfügen (Java 16+)", Symbol.RECORD, Typ.ELEMENT, "record", false),
            new Eintrag("Paket", "Neues Paket (package) als Rahmen einfügen", Symbol.PAKET,
                    Typ.ELEMENT, "package", false),
            new Eintrag("Notiz", "Neue Notiz einfügen", Symbol.NOTIZ, Typ.ELEMENT, "note", false));

    public static final List<Eintrag> LINIEN = List.of(
            new Eintrag("Assoziation", "Linie: kennt / hat (Feld im Code)", Symbol.ASSOZIATION,
                    Typ.LINIE, "association", false),
            new Eintrag("Vererbung", "Linie: erbt von (extends)", Symbol.VERERBUNG,
                    Typ.LINIE, "generalization", false),
            new Eintrag("Realisierung", "Linie: implementiert (implements)", Symbol.REALISIERUNG,
                    Typ.LINIE, "realization", false),
            new Eintrag("Aggregation", "Linie: hat Teile, die auch allein leben", Symbol.AGGREGATION,
                    Typ.LINIE, "aggregation", false),
            new Eintrag("Komposition", "Linie: besteht aus Teilen, die nur mit dem Ganzen leben",
                    Symbol.KOMPOSITION, Typ.LINIE, "composition", false),
            new Eintrag("Abhängigkeit", "Linie: benutzt («use»)", Symbol.ABHAENGIGKEIT,
                    Typ.LINIE, "dependency", false),
            new Eintrag("Notiz-Linie", "Linie von einer Notiz zu einem Element", Symbol.NOTIZLINIE,
                    Typ.LINIE, "note_link", false));

    private PalettenPlan() {
    }

    /** Deutscher Name einer Linienart, z. B. "generalization" -> "Vererbung". */
    public static String linienName(String art) {
        return LINIEN.stream().filter(e -> e.art().equals(art)).map(Eintrag::text)
                .findFirst().orElse(art);
    }
}