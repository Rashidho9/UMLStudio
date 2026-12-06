package com.rashid.umlstudio.model;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * NEU (UML-Code-Abgleich): Zusatzangaben einer Verbindung, z. B.
 * Multiplizität ("1", "0..1", "*") und Rollenname an beiden Enden.
 *
 * Die Werte liegen in {@link Edge#getProps()}. Alte Dateien ohne diese
 * Einträge funktionieren weiter: dann gelten die Standardwerte.
 * Die Klasse kennt kein JavaFX und ist daher gut testbar.
 */
public final class VerbindungsDaten {

    /** Multiplizität am Startelement (Quelle). */
    public static final String MULT_QUELLE = "multQuelle";
    /** Multiplizität am Zielelement. */
    public static final String MULT_ZIEL = "multZiel";
    /** Rollenname am Startelement, wird im Code zum Feldnamen in der Zielklasse. */
    public static final String ROLLE_QUELLE = "rolleQuelle";
    /** Rollenname am Zielelement, wird im Code zum Feldnamen in der Startklasse. */
    public static final String ROLLE_ZIEL = "rolleZiel";
    /** Navigierbarkeit (navigability): "ziel", "quelle", "beide" oder "keine". */
    public static final String RICHTUNG = "richtung";

    public static final String RICHTUNG_ZIEL = "ziel";
    public static final String RICHTUNG_QUELLE = "quelle";
    public static final String RICHTUNG_BEIDE = "beide";
    public static final String RICHTUNG_KEINE = "keine";

    /** Erlaubt: leer, "*", "3", "0..1", "1..*", "2..5". */
    private static final Pattern MULTIPLIZITAET = Pattern.compile(
            "^(\\*|\\d+|\\d+\\.\\.(\\d+|\\*))$");

    /** Java-Name: Buchstabe oder _ am Anfang, dann Buchstaben, Ziffern, _ oder $. */
    private static final Pattern JAVA_NAME = Pattern.compile(
            "^[\\p{L}_$][\\p{L}\\p{N}_$]*$");

    private VerbindungsDaten() {
    }

    /** true für Assoziation, Aggregation und Komposition (werden im Code zu Feldern). */
    public static boolean istBeziehung(String kind) {
        return "association".equals(kind) || "aggregation".equals(kind)
                || "composition".equals(kind);
    }

    public static String multQuelle(Edge e) { return text(e, MULT_QUELLE); }
    public static String multZiel(Edge e) { return text(e, MULT_ZIEL); }
    public static String rolleQuelle(Edge e) { return text(e, ROLLE_QUELLE); }
    public static String rolleZiel(Edge e) { return text(e, ROLLE_ZIEL); }

    /** Liefert die gesetzte Richtung oder "" (nicht festgelegt). */
    public static String richtungGesetzt(Edge e) {
        return text(e, RICHTUNG);
    }

    /**
     * Liefert die Richtung für den Code. Nicht festgelegt bedeutet "ziel":
     * die Startklasse bekommt ein Feld vom Typ der Zielklasse.
     */
    public static String richtung(Edge e) {
        String r = richtungGesetzt(e);
        return r.isEmpty() ? RICHTUNG_ZIEL : r;
    }

    /** true, wenn die Startklasse ein Feld zur Zielklasse bekommt. */
    public static boolean zumZielNavigierbar(Edge e) {
        String r = richtung(e);
        return r.equals(RICHTUNG_ZIEL) || r.equals(RICHTUNG_BEIDE);
    }

    /** true, wenn die Zielklasse ein Feld zur Startklasse bekommt. */
    public static boolean zurQuelleNavigierbar(Edge e) {
        String r = richtung(e);
        return r.equals(RICHTUNG_QUELLE) || r.equals(RICHTUNG_BEIDE);
    }

    /**
     * true, wenn die Multiplizität mehr als ein Objekt erlaubt,
     * z. B. "*", "1..*", "0..5" oder "3". Dann wird im Code eine Liste erzeugt.
     */
    public static boolean istViele(String mult) {
        if (mult == null || mult.isBlank()) {
            return false;
        }
        String m = mult.trim();
        if (m.contains("*") || m.equalsIgnoreCase("n")) {
            return true;
        }
        String obergrenze = m.contains("..") ? m.substring(m.indexOf("..") + 2) : m;
        try {
            return Integer.parseInt(obergrenze.trim()) > 1;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /** Prüft eine Multiplizität; leer ist erlaubt. @return Fehlermeldung oder null */
    public static String pruefeMultiplizitaet(String mult) {
        if (mult == null || mult.isBlank()) {
            return null;
        }
        return MULTIPLIZITAET.matcher(mult.trim()).matches() ? null
                : "Multiplizität '" + mult.trim() + "' ist ungültig. Beispiele: 1, 0..1, *, 1..*";
    }

    /** Prüft einen Rollennamen; leer ist erlaubt. @return Fehlermeldung oder null */
    public static String pruefeRolle(String rolle) {
        if (rolle == null || rolle.isBlank()) {
            return null;
        }
        return istJavaName(rolle.trim()) ? null
                : "Rollenname '" + rolle.trim() + "' ist kein gültiger Java-Name (z. B. termine).";
    }

    /** Prüft die Richtung; leer ist erlaubt. @return Fehlermeldung oder null */
    public static String pruefeRichtung(String richtung) {
        if (richtung == null || richtung.isBlank()) {
            return null;
        }
        return switch (richtung.trim()) {
            case RICHTUNG_ZIEL, RICHTUNG_QUELLE, RICHTUNG_BEIDE, RICHTUNG_KEINE -> null;
            default -> "Unbekannte Richtung: " + richtung;
        };
    }

    /** true, wenn der Text ein gültiger Java-Name ist (ohne Schlüsselwort-Prüfung). */
    public static boolean istJavaName(String text) {
        return text != null && JAVA_NAME.matcher(text).matches();
    }

    /** Setzt einen Wert; leere Werte entfernen den Eintrag, damit die Datei schlank bleibt. */
    public static void setzen(Edge e, String schluessel, String wert) {
        Map<String, Object> props = e.getProps();
        if (wert == null || wert.isBlank()) {
            props.remove(schluessel);
        } else {
            props.put(schluessel, wert.trim());
        }
    }

    private static String text(Edge e, String schluessel) {
        if (e == null) {
            return "";
        }
        Object wert = e.getProps().get(schluessel);
        return wert == null ? "" : String.valueOf(wert).trim();
    }
}