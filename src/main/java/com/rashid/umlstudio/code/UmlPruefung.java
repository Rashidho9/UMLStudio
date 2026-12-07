package com.rashid.umlstudio.code;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;

/**
 * Punkt 2: Prüft die UML-Zeilen VOR dem Erzeugen von Java-Code und liefert
 * verständliche deutsche Meldungen, z. B. bei Parametern ohne Typ oder zwei
 * Methoden in einer Zeile. Ohne JavaFX, daher gut testbar.
 */
public final class UmlPruefung {

    /** Einfache Java-Typen, die als Parameter auch ohne Namen erlaubt sind. */
    private static final Set<String> EINFACH = Set.of(
            "int", "long", "short", "byte", "double", "float", "char", "boolean");

    /** Typtext: Name, Punkte, Generics, Arrays, Varargs, z. B. Map<String, List<Kunde>>[]. */
    private static final Pattern TYP = Pattern.compile(
            "^[\\p{L}_$][\\p{L}\\p{N}_$.]*(<[\\p{L}\\p{N}_$.,?<>\\[\\] ]*>)?(\\[\\])*(\\.\\.\\.)?$");

    private UmlPruefung() {
    }

    /**
     * Prüft alle Klassen, Schnittstellen und Aufzählungen des Diagramms.
     *
     * @return Fehlermeldungen; leer, wenn alles passt
     */
    public static List<String> pruefen(Diagram diagram) {
        List<String> fehler = new ArrayList<>();
        for (Node n : diagram.getNodes()) {
            KlassenModell.Art art = DiagrammLeser.art(n.getKind());
            if (art == null) {
                continue;
            }
            String klasse = n.getName() == null ? "?" : n.getName().trim();
            for (String zeile : KlassenInhalt.attribute(n)) {
                if (art == KlassenModell.Art.AUFZAEHLUNG
                        && DiagrammLeser.istEnumWert(zeile.trim().replaceFirst("^[+\\-#~]\\s*", ""))) {
                    continue; // Aufzählungswert, z. B. OFFEN oder ROT("#f00") (Punkt 15)
                }
                String f = attributFehler(zeile);
                if (f != null) {
                    fehler.add(klasse + ", Attribut '" + zeile.trim() + "': " + f);
                }
            }
            for (String zeile : KlassenInhalt.methoden(n)) {
                String f = methodeFehler(zeile);
                if (f != null) {
                    fehler.add(klasse + ", Methode '" + zeile.trim() + "': " + f);
                }
            }
        }
        return fehler;
    }

    /** @return Meldung oder null, wenn die Attributzeile für Java passt */
    public static String attributFehler(String zeile) {
        if (zeile == null || zeile.isBlank()) {
            return null;
        }
        if (zeile.indexOf('(') >= 0 && zeile.indexOf(':') < 0) {
            return "Das sieht wie eine Methode aus. Bitte unter Methoden eintragen.";
        }
        UmlZeilen.Attribut a = UmlZeilen.attribut(zeile);
        if (a == null) {
            return "Nicht verstanden. Schreibe z. B.: - name: String";
        }
        if (a.typ() == null) {
            String rest = zeile.trim().replaceFirst("^[+\\-#~]\\s*", "");
            if (rest.matches("[\\p{L}_$][\\p{L}\\p{N}_$<>,\\[\\]]*\\s+[\\p{L}_$][\\p{L}\\p{N}_$]*")) {
                String[] teile = rest.split("\\s+");
                return "Java-Schreibweise erkannt. In UML heißt es: " + teile[1] + ": " + teile[0];
            }
            return "Der Typ fehlt. Schreibe z. B.: - " + a.name() + ": String";
        }
        if (!typOk(a.typ())) {
            return "Der Typ '" + a.typ() + "' ist ungültig. Beispiel: String, int, List<Kunde>";
        }
        return null;
    }

    /** @return Meldung oder null, wenn die Methodenzeile für Java passt */
    public static String methodeFehler(String zeile) {
        if (zeile == null || zeile.isBlank()) {
            return null;
        }
        if (zeile.chars().filter(c -> c == '(').count() > 1) {
            return "Hier stehen mehrere Methoden in einer Zeile. Schreibe jede Methode in eine eigene Zeile.";
        }
        if (zeile.indexOf('(') < 0 || zeile.indexOf(')') < zeile.indexOf('(')) {
            return "Die Klammern fehlen. Schreibe z. B.: + berechnen(betrag: double): double";
        }
        UmlZeilen.Methode m = UmlZeilen.methode(zeile);
        if (m == null) {
            return "Der Methodenname ist ungültig (keine Leerzeichen, nicht mit Ziffer beginnen).";
        }
        String innen = zeile.substring(zeile.indexOf('(') + 1, zeile.lastIndexOf(')')).trim();
        for (String teil : UmlZeilen.teilen(innen)) {
            String p = teil.trim().replaceFirst("^(in|out|inout)\\s+", "");
            if (p.isEmpty()) {
                return "Ein Parameter ist leer (doppeltes Komma?).";
            }
            int dp = p.indexOf(':');
            if (dp < 0) {
                if (p.matches("[\\p{L}_$][\\p{L}\\p{N}_$<>,\\[\\]]*\\s+[\\p{L}_$][\\p{L}\\p{N}_$]*")) {
                    String[] t = p.split("\\s+");
                    return "Parameter '" + p + "' in Java-Schreibweise. In UML heißt es: " + t[1] + ": " + t[0];
                }
                if (nurTyp(p)) {
                    continue; // nur Typ angegeben, z. B. "double" – erlaubt
                }
                return "Der Parameter '" + p + "' hat keinen Typ. Schreibe z. B.: " + p + ": String";
            }
            String name = p.substring(0, dp).trim();
            String typ = p.substring(dp + 1).trim();
            if (!Typen.istName(name)) {
                return "Der Parametername '" + name + "' ist ungültig.";
            }
            if (typ.isEmpty()) {
                return "Beim Parameter '" + name + "' fehlt der Typ nach dem Doppelpunkt.";
            }
            if (!typOk(typ)) {
                return "Der Typ '" + typ + "' beim Parameter '" + name + "' ist ungültig.";
            }
        }
        String nach = zeile.substring(zeile.lastIndexOf(')') + 1).trim();
        if (!nach.isEmpty() && !nach.startsWith(":")) {
            return "Nach ')' fehlt der Doppelpunkt vor dem Rückgabetyp, z. B. ): double";
        }
        if (m.rueckgabe() != null && !typOk(m.rueckgabe())) {
            return "Der Rückgabetyp '" + m.rueckgabe() + "' ist ungültig.";
        }
        return null;
    }

    /** true für einen gültigen Typtext wie String, int[], List<Kunde>. */
    static boolean typOk(String typ) {
        if (typ == null) {
            return false;
        }
        String t = typ.trim();
        if (!TYP.matcher(t).matches()) {
            return false;
        }
        int tiefe = 0;
        for (char c : t.toCharArray()) {
            if (c == '<') tiefe++;
            if (c == '>' && --tiefe < 0) return false;
        }
        String roh = Typen.rohTyp(t);
        return tiefe == 0 && (EINFACH.contains(roh) || "void".equals(roh) || Typen.istName(roh));
    }

    /** Ein Parameter ohne Doppelpunkt zählt nur als Typ, wenn er wie ein Typ aussieht. */
    private static boolean nurTyp(String p) {
        String roh = Typen.rohTyp(p);
        return EINFACH.contains(roh) || (!roh.isEmpty() && Character.isUpperCase(roh.charAt(0)) && typOk(p));
    }
}