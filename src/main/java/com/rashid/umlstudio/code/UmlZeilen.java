package com.rashid.umlstudio.code;

import java.util.ArrayList;
import java.util.List;

/**
 * Liest und schreibt die UML-Zeilen für Attribute und Methoden.
 *
 * Beispiele:
 * <pre>
 * - name: String
 * + {static} zaehler: int = 0
 * + bezahlen(betrag: double): boolean
 * + {abstract} flaeche(): double
 * + Kunde(name: String)            (Konstruktor: Name = Klassenname, kein Rückgabetyp)
 * </pre>
 * Keine JavaFX-Abhängigkeit, daher gut testbar.
 */
public final class UmlZeilen {

    private UmlZeilen() {
    }

    /** Ein Attribut. sichtbarkeit ist "+", "-", "#", "~" oder "" (nicht angegeben). */
    public record Attribut(String sichtbarkeit, String name, String typ,
            String startwert, boolean statisch) {
    }

    /** Ein Parameter einer Methode, z. B. "betrag: double". */
    public record Parameter(String name, String typ) {
    }

    /** Eine Methode; rueckgabe ist null, wenn keiner angegeben ist. */
    public record Methode(String sichtbarkeit, String name, List<Parameter> parameter,
            String rueckgabe, boolean statisch, boolean abstrakt) {

        public Methode {
            parameter = List.copyOf(parameter);
        }

        /** Signatur wie in Java: Name und Parametertypen, z. B. "bezahlen(double)". */
        public String signatur() {
            List<String> typen = new ArrayList<>();
            for (Parameter p : parameter) {
                typen.add(Typen.normalisieren(p.typ()));
            }
            return name + "(" + String.join(",", typen) + ")";
        }
    }

    /**
     * Zerlegt eine Attributzeile.
     *
     * @return das Attribut oder null, wenn kein Name erkennbar ist
     */
    public static Attribut attribut(String zeile) {
        if (zeile == null || zeile.isBlank()) {
            return null;
        }
        String rest = zeile.trim();
        boolean statisch = enthaeltMarke(rest, "static");
        rest = ohneMarken(rest);

        String sicht = sichtbarkeit(rest);
        rest = rest.substring(sicht.length()).trim();
        if (rest.startsWith("/")) {
            rest = rest.substring(1).trim(); // abgeleitetes Attribut: "/" ignorieren
        }

        // Startwert: alles nach dem ersten "=" außerhalb von <...>
        String startwert = null;
        int gleich = ausserhalbKlammern(rest, '=');
        if (gleich >= 0) {
            startwert = rest.substring(gleich + 1).trim();
            rest = rest.substring(0, gleich).trim();
            if (startwert.isEmpty()) {
                startwert = null;
            }
        }

        String name;
        String typ = null;
        int doppelpunkt = rest.indexOf(':');
        if (doppelpunkt >= 0) {
            name = rest.substring(0, doppelpunkt).trim();
            typ = rest.substring(doppelpunkt + 1).trim();
            if (typ.isEmpty()) {
                typ = null;
            }
        } else {
            name = rest.trim();
        }
        if (name.isEmpty() || !Typen.istName(name)) {
            return null;
        }
        return new Attribut(sicht, name, typ, startwert, statisch);
    }

    /**
     * Zerlegt eine Methodenzeile.
     *
     * @return die Methode oder null, wenn die Zeile keine Methode ist
     */
    public static Methode methode(String zeile) {
        if (zeile == null || zeile.isBlank()) {
            return null;
        }
        String rest = zeile.trim();
        boolean statisch = enthaeltMarke(rest, "static");
        boolean abstrakt = enthaeltMarke(rest, "abstract");
        rest = ohneMarken(rest);

        String sicht = sichtbarkeit(rest);
        rest = rest.substring(sicht.length()).trim();

        int auf = rest.indexOf('(');
        int zu = rest.lastIndexOf(')');
        if (auf <= 0 || zu < auf) {
            return null;
        }
        String name = rest.substring(0, auf).trim();
        if (!Typen.istName(name)) {
            return null;
        }
        List<Parameter> parameter = new ArrayList<>();
        String innen = rest.substring(auf + 1, zu).trim();
        int nummer = 1;
        for (String teil : teilen(innen)) {
            String p = teil.trim();
            if (p.isEmpty()) {
                continue;
            }
            // UML-Richtung "in", "out", "inout" am Anfang weglassen
            p = p.replaceFirst("^(in|out|inout)\\s+", "");
            int dp = p.indexOf(':');
            if (dp >= 0) {
                String pName = p.substring(0, dp).trim();
                String pTyp = p.substring(dp + 1).trim();
                parameter.add(new Parameter(Typen.istName(pName) ? pName : "p" + nummer, pTyp));
            } else {
                parameter.add(new Parameter("p" + nummer, p)); // nur Typ angegeben
            }
            nummer++;
        }
        String rueckgabe = null;
        String nach = rest.substring(zu + 1).trim();
        if (nach.startsWith(":")) {
            rueckgabe = nach.substring(1).trim();
            if (rueckgabe.isEmpty()) {
                rueckgabe = null;
            }
        }
        return new Methode(sicht, name, parameter, rueckgabe, statisch, abstrakt);
    }

    /** Schreibt ein Attribut als UML-Zeile, z. B. "- name: String". */
    public static String alsZeile(Attribut a) {
        StringBuilder sb = new StringBuilder();
        sb.append(a.sichtbarkeit().isEmpty() ? "~" : a.sichtbarkeit()).append(' ');
        if (a.statisch()) {
            sb.append("{static} ");
        }
        sb.append(a.name());
        if (a.typ() != null) {
            sb.append(": ").append(a.typ());
        }
        if (a.startwert() != null) {
            sb.append(" = ").append(a.startwert());
        }
        return sb.toString();
    }

    /** Schreibt eine Methode als UML-Zeile, z. B. "+ bezahlen(betrag: double): void". */
    public static String alsZeile(Methode m) {
        StringBuilder sb = new StringBuilder();
        sb.append(m.sichtbarkeit().isEmpty() ? "~" : m.sichtbarkeit()).append(' ');
        if (m.statisch()) {
            sb.append("{static} ");
        }
        if (m.abstrakt()) {
            sb.append("{abstract} ");
        }
        sb.append(m.name()).append('(');
        List<String> teile = new ArrayList<>();
        for (Parameter p : m.parameter()) {
            teile.add(p.name() + ": " + p.typ());
        }
        sb.append(String.join(", ", teile)).append(')');
        if (m.rueckgabe() != null) {
            sb.append(": ").append(m.rueckgabe());
        }
        return sb.toString();
    }

    /** Übersetzt "+", "-", "#" in public, private, protected; "~" = Paket (leer). */
    public static String javaSichtbarkeit(String uml, String standard) {
        return switch (uml == null ? "" : uml) {
            case "+" -> "public";
            case "-" -> "private";
            case "#" -> "protected";
            case "~" -> "";
            default -> standard;
        };
    }

    /** Übersetzt Java-Modifizierer zurück in das UML-Zeichen. */
    public static String umlSichtbarkeit(boolean oeffentlich, boolean privat, boolean geschuetzt) {
        if (oeffentlich) return "+";
        if (privat) return "-";
        if (geschuetzt) return "#";
        return "~";
    }

    // ------------------------------------------------------------ intern

    private static String sichtbarkeit(String text) {
        if (!text.isEmpty() && "+-#~".indexOf(text.charAt(0)) >= 0) {
            return text.substring(0, 1);
        }
        return "";
    }

    /** Erkennt "{static}", "{abstract}" oder die Wörter "static"/"abstract" am Anfang. */
    private static boolean enthaeltMarke(String text, String marke) {
        return text.contains("{" + marke + "}")
                || text.matches("^[+\\-#~]?\\s*((static|abstract)\\s+)*" + marke + "\\s+.*");
    }

    /** Entfernt die Marken, die Sichtbarkeit bleibt vorne stehen. */
    private static String ohneMarken(String text) {
        String t = text.replaceAll("\\{(static|abstract)\\}", " ").trim().replaceAll("\\s+", " ");
        String sicht = sichtbarkeit(t);
        String rest = t.substring(sicht.length()).trim();
        while (rest.matches("^(static|abstract)\\s+.*")) {
            rest = rest.substring(rest.indexOf(' ') + 1).trim();
        }
        return (sicht + " " + rest).trim();
    }

    /** Position eines Zeichens außerhalb von spitzen Klammern, sonst -1. */
    private static int ausserhalbKlammern(String text, char zeichen) {
        int tiefe = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '<') tiefe++;
            else if (c == '>') tiefe--;
            else if (c == zeichen && tiefe == 0) return i;
        }
        return -1;
    }

    /** Teilt bei Kommas, aber nicht innerhalb von "Map<String, Integer>". */
    static List<String> teilen(String text) {
        List<String> teile = new ArrayList<>();
        int tiefe = 0;
        StringBuilder aktuell = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '<') tiefe++;
            if (c == '>') tiefe--;
            if (c == ',' && tiefe == 0) {
                teile.add(aktuell.toString());
                aktuell.setLength(0);
            } else {
                aktuell.append(c);
            }
        }
        if (!aktuell.toString().isBlank()) {
            teile.add(aktuell.toString());
        }
        return teile;
    }
}