package com.rashid.umlstudio.code;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import com.github.javaparser.Position;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.type.ClassOrInterfaceType;

/**
 * Fügt neuen Code als Text an genau berechneten Stellen in die Originaldatei ein.
 *
 * JavaParser liefert die Positionen (Zeile/Spalte) der Klassen, Felder und Methoden.
 * Der vorhandene Text wird NICHT neu formatiert: Jedes vorhandene Zeichen bleibt
 * gleich, es kommen nur neue Zeilen bzw. Wörter dazu. Nach dem Einfügen wird die
 * Datei noch einmal geparst; ist sie dann ungültig, wird sie nicht geschrieben.
 */
final class CodeEinfuegen {

    /** Ein Stück Text, das an der Stelle (Zeichenposition) eingefügt wird. */
    record Einfuegung(int stelle, String text) {
    }

    private final String text;
    private final List<Integer> zeilenAnfang = new ArrayList<>();
    private final String eol;
    private final String einheit;

    CodeEinfuegen(String text) {
        this.text = text;
        zeilenAnfang.add(0);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || (c == '\r' && (i + 1 >= text.length() || text.charAt(i + 1) != '\n'))) {
                zeilenAnfang.add(i + 1);
            }
        }
        eol = text.contains("\r\n") ? "\r\n" : "\n";
        // Einrückung der Datei übernehmen: Tabulator oder vier Leerzeichen
        einheit = text.lines().anyMatch(z -> z.startsWith("\t")) ? "\t" : "    ";
    }

    // ------------------------------------------------------------ Mitglieder

    /** Neues Feld direkt nach dem letzten Feld (sonst am Anfang des Klassenrumpfs). */
    Einfuegung feld(TypeDeclaration<?> typ, String code) {
        BodyDeclaration<?> letztes = letztes(typ, FieldDeclaration.class);
        if (letztes != null) {
            return new Einfuegung(naechsteZeile(ende(letztes)), block(code, einzug(typ), false));
        }
        return amRumpfAnfang(typ, code, false);
    }

    /** Neuer Konstruktor nach dem letzten Konstruktor, sonst nach dem letzten Feld. */
    Einfuegung konstruktor(TypeDeclaration<?> typ, String code) {
        BodyDeclaration<?> letztes = letztes(typ, ConstructorDeclaration.class);
        if (letztes == null) {
            letztes = letztes(typ, FieldDeclaration.class);
        }
        if (letztes != null) {
            return new Einfuegung(naechsteZeile(ende(letztes)), block(code, einzug(typ), true));
        }
        return amRumpfAnfang(typ, code, true);
    }

    /** Neue Methode am Ende des Klassenrumpfs, vor der schließenden Klammer. */
    Einfuegung methode(TypeDeclaration<?> typ, String code) {
        int klammer = ende(typ) - 1; // Position der "}"
        int zeile = zeileVon(klammer);
        int anfang = zeilenAnfang.get(zeile);
        if (text.substring(anfang, klammer).isBlank()) {
            // "}" steht allein in seiner Zeile: davor einfügen
            return new Einfuegung(anfang, eol + block(code, einzug(typ), false));
        }
        // z. B. "class A { }" in einer Zeile
        return new Einfuegung(klammer, eol + block(code, einzug(typ), false));
    }

    /** "extends Oberklasse" (Klasse) bzw. weitere Schnittstelle bei einer Schnittstelle. */
    Einfuegung extendsHinzufuegen(ClassOrInterfaceDeclaration c, String typ) {
        if (!c.getExtendedTypes().isEmpty()) {
            return new Einfuegung(ende(c.getExtendedTypes().getLast().get()), ", " + typ);
        }
        return new Einfuegung(nachNameUndTypParametern(c), " extends " + typ);
    }

    /** "implements Schnittstelle" bei Klasse oder Aufzählung. */
    Einfuegung implementsHinzufuegen(TypeDeclaration<?> t, String typ) {
        List<ClassOrInterfaceType> vorhanden = t instanceof ClassOrInterfaceDeclaration c
                ? c.getImplementedTypes()
                : t instanceof com.github.javaparser.ast.body.RecordDeclaration r ? r.getImplementedTypes()
                : ((EnumDeclaration) t).getImplementedTypes();
        if (!vorhanden.isEmpty()) {
            return new Einfuegung(ende(vorhanden.get(vorhanden.size() - 1)), ", " + typ);
        }
        int stelle = nachNameUndTypParametern(t);
        if (t instanceof ClassOrInterfaceDeclaration c && !c.getExtendedTypes().isEmpty()) {
            stelle = ende(c.getExtendedTypes().getLast().get());
        }
        if (t instanceof com.github.javaparser.ast.body.RecordDeclaration r) {
            // NEU (Punkt 5): bei Records hinter die Klammer der Komponenten
            int ab = r.getParameters().isEmpty() ? text.indexOf('(', ende(r.getName()))
                    : ende(r.getParameters().getLast().get());
            stelle = text.indexOf(')', ab) + 1;
        }
        return new Einfuegung(stelle, " implements " + typ);
    }

    /** Neuer Wert einer Aufzählung, z. B. ", STORNIERT". */
    Einfuegung enumWert(EnumDeclaration e, String wert) {
        if (!e.getEntries().isEmpty()) {
            return new Einfuegung(ende(e.getEntries().getLast().get()), ", " + wert);
        }
        int klammer = text.indexOf('{', nachNameUndTypParametern(e));
        return new Einfuegung(klammer + 1, eol + einzug(e) + wert);
    }

    /** Fehlende Importe nach dem letzten Import bzw. nach der package-Zeile. */
    List<Einfuegung> importe(CompilationUnit cu, Set<String> importe) {
        List<Einfuegung> ergebnis = new ArrayList<>();
        if (importe.isEmpty()) {
            return ergebnis;
        }
        StringBuilder sb = new StringBuilder();
        for (String imp : importe) {
            sb.append("import ").append(imp).append(';').append(eol);
        }
        if (!cu.getImports().isEmpty()) {
            ImportDeclaration letzter = cu.getImports().getLast().get();
            ergebnis.add(new Einfuegung(naechsteZeile(ende(letzter)), sb.toString()));
        } else if (cu.getPackageDeclaration().isPresent()) {
            ergebnis.add(new Einfuegung(naechsteZeile(ende(cu.getPackageDeclaration().get())),
                    eol + sb));
        } else {
            ergebnis.add(new Einfuegung(0, sb + eol));
        }
        return ergebnis;
    }

    // ------------------------------------------------------------ Anwenden

    /**
     * Wendet alle Einfügungen an. Hinten beginnen, damit die vorderen Positionen
     * gültig bleiben. Bei gleicher Stelle bleibt die geplante Reihenfolge erhalten.
     */
    String anwenden(List<Einfuegung> einfuegungen) {
        List<int[]> reihenfolge = new ArrayList<>();
        for (int i = 0; i < einfuegungen.size(); i++) {
            reihenfolge.add(new int[] { einfuegungen.get(i).stelle(), i });
        }
        reihenfolge.sort(Comparator.<int[]>comparingInt(a -> a[0]).thenComparingInt(a -> a[1]).reversed());
        StringBuilder sb = new StringBuilder(text);
        for (int[] r : reihenfolge) {
            sb.insert(r[0], einfuegungen.get(r[1]).text());
        }
        return sb.toString();
    }

    // ------------------------------------------------------------ Hilfen

    private Einfuegung amRumpfAnfang(TypeDeclaration<?> typ, String code, boolean leerzeileDavor) {
        int klammer = text.indexOf('{', nachNameUndTypParametern(typ));
        if (typ instanceof ClassOrInterfaceDeclaration c) {
            int nach = c.getImplementedTypes().isEmpty() ? (c.getExtendedTypes().isEmpty() ? -1
                    : ende(c.getExtendedTypes().getLast().get()))
                    : ende(c.getImplementedTypes().getLast().get());
            if (nach > 0) {
                klammer = text.indexOf('{', nach);
            }
        }
        if (typ instanceof EnumDeclaration e) {
            // Felder einer Aufzählung stehen nach den Werten und einem ";"
            int ab = e.getEntries().isEmpty() ? klammer : ende(e.getEntries().getLast().get());
            int semikolon = text.indexOf(';', ab);
            int schluss = ende(e) - 1;
            if (semikolon < 0 || semikolon > schluss) {
                return new Einfuegung(ab == klammer ? klammer + 1 : ab,
                        (ab == klammer ? eol + einzug(typ) : "") + ";" + eol + block(code, einzug(typ), leerzeileDavor));
            }
            return new Einfuegung(naechsteZeile(semikolon + 1), block(code, einzug(typ), leerzeileDavor));
        }
        int zeileEnde = naechsteZeile(klammer + 1);
        // Steht nach "{" noch etwas in derselben Zeile (z. B. "{ }"), direkt danach einfügen
        if (zeileEnde > ende(typ) - 1 || !text.substring(klammer + 1, zeileEnde).isBlank()) {
            return new Einfuegung(klammer + 1, eol + block(code, einzug(typ), false));
        }
        return new Einfuegung(zeileEnde, block(code, einzug(typ), leerzeileDavor));
    }

    /** Rückt den Code ein und verwendet das Zeilenende der Datei. */
    private String block(String code, String einzug, boolean leerzeileDavor) {
        StringBuilder sb = new StringBuilder();
        if (leerzeileDavor) {
            sb.append(eol);
        }
        for (String zeile : code.split("\n")) {
            if (!zeile.isBlank()) {
                // Generator rückt mit 4 Leerzeichen ein; in Tab-Dateien als Tab schreiben
                String z = zeile;
                StringBuilder vorne = new StringBuilder();
                while (z.startsWith(JavaGenerator.EIN)) {
                    vorne.append(einheit);
                    z = z.substring(JavaGenerator.EIN.length());
                }
                sb.append(einzug).append(vorne).append(z);
            }
            sb.append(eol);
        }
        return sb.toString();
    }

    /** Einrückung der Mitglieder: wie das erste vorhandene Mitglied, sonst Typ + eine Stufe. */
    String einzug(TypeDeclaration<?> typ) {
        for (BodyDeclaration<?> m : typ.getMembers()) {
            if (m.getRange().isPresent()) {
                return einzugDerZeile(m.getRange().get().begin.line - 1);
            }
        }
        if (typ instanceof EnumDeclaration e && !e.getEntries().isEmpty()
                && e.getEntries().get(0).getRange().isPresent()) {
            return einzugDerZeile(e.getEntries().get(0).getRange().get().begin.line - 1);
        }
        return einzugDerZeile(typ.getName().getRange().get().begin.line - 1) + einheit;
    }

    private String einzugDerZeile(int zeile) {
        int i = zeilenAnfang.get(zeile);
        int j = i;
        while (j < text.length() && (text.charAt(j) == ' ' || text.charAt(j) == '\t')) {
            j++;
        }
        return text.substring(i, j);
    }

    /** Stelle direkt nach dem Namen bzw. nach "&lt;T&gt;". */
    private int nachNameUndTypParametern(TypeDeclaration<?> t) {
        int stelle = ende(t.getName());
        if (t instanceof ClassOrInterfaceDeclaration c && !c.getTypeParameters().isEmpty()) {
            stelle = text.indexOf('>', ende(c.getTypeParameters().getLast().get())) + 1;
        }
        return stelle;
    }

    private static BodyDeclaration<?> letztes(TypeDeclaration<?> typ, Class<?> art) {
        BodyDeclaration<?> letztes = null;
        for (BodyDeclaration<?> m : typ.getMembers()) {
            if (art.isInstance(m)) {
                letztes = m;
            }
        }
        return letztes;
    }

    /** Zeichenposition direkt hinter dem Knoten. */
    int ende(Node n) {
        Position p = n.getRange().orElseThrow(() -> new IllegalStateException("Keine Position")).end;
        return zeilenAnfang.get(p.line - 1) + p.column;
    }

    /** Anfang der Zeile nach der Stelle (bzw. Textende). */
    private int naechsteZeile(int stelle) {
        int z = zeileVon(Math.max(0, stelle - 1));
        return z + 1 < zeilenAnfang.size() ? zeilenAnfang.get(z + 1) : text.length();
    }

    private int zeileVon(int stelle) {
        int z = 0;
        while (z + 1 < zeilenAnfang.size() && zeilenAnfang.get(z + 1) <= stelle) {
            z++;
        }
        return z;
    }
}