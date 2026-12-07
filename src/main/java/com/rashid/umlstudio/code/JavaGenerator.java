package com.rashid.umlstudio.code;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.rashid.umlstudio.code.KlassenModell.Art;
import com.rashid.umlstudio.code.KlassenModell.Feld;
import com.rashid.umlstudio.code.UmlZeilen.Methode;
import com.rashid.umlstudio.code.UmlZeilen.Parameter;
import com.rashid.umlstudio.model.Diagram;

/**
 * Richtung UML -> Code, Teil 2: erzeugt Java-Quelltext aus {@link KlassenModell}.
 * Methoden bekommen einen leeren Rumpf mit "// TODO" und einem Standard-Rückgabewert,
 * damit der Code sofort kompiliert. Vorhandene Dateien werden NIE überschrieben.
 */
public final class JavaGenerator {

    /** Einrückung im erzeugten Code. */
    static final String EIN = "    ";

    /** Was beim Erzeugen passieren würde (für die Vorschau). */
    public record Plan(Path projekt, Path quellOrdner, Map<Path, String> neueDateien,
            List<Path> vorhanden, List<String> fehler, List<String> hinweise) {

        /** Kurzer Text für die Vorschau. */
        public String vorschau() {
            StringBuilder sb = new StringBuilder();
            sb.append("Zielordner: ").append(projekt).append('\n');
            sb.append("Quellordner: ").append(quellOrdner).append("\n\n");
            sb.append("Neue Dateien (").append(neueDateien.size()).append("):\n");
            for (Path p : neueDateien.keySet()) {
                sb.append("  + ").append(projekt.relativize(p)).append('\n');
            }
            if (!vorhanden.isEmpty()) {
                sb.append("\nSchon vorhanden, werden NICHT überschrieben (").append(vorhanden.size())
                  .append("):\n");
                for (Path p : vorhanden) {
                    sb.append("  = ").append(projekt.relativize(p)).append('\n');
                }
                sb.append("  Tipp: Für vorhandene Dateien \"Code > Mit Code abgleichen …\" verwenden.\n");
            }
            Bericht.liste(sb, "Fehler (übersprungen)", fehler);
            Bericht.liste(sb, "Hinweise", hinweise);
            return sb.toString();
        }
    }

    private JavaGenerator() {
    }

    // ------------------------------------------------------------ Plan und Schreiben

    /**
     * Plant das Erzeugen für ein Diagramm, ohne etwas zu schreiben.
     *
     * @param projekt    Zielordner (Java-Projekt)
     * @param basisPaket optionales Paket vor allen Paketen
     */
    public static Plan planen(Diagram diagram, Path projekt, String basisPaket) {
        DiagrammLeser.Ergebnis gelesen = DiagrammLeser.lesen(diagram, basisPaket);
        Path quelle = QuellOrdner.fuerNeuenCode(projekt);
        Map<Path, String> neu = new LinkedHashMap<>();
        List<Path> vorhanden = new ArrayList<>();
        for (KlassenModell k : gelesen.klassen()) {
            Path datei = dateiFuer(quelle, k);
            if (Files.exists(datei)) {
                vorhanden.add(datei);
            } else {
                neu.put(datei, quelltext(k, gelesen));
            }
        }
        // Leerer Ordner ohne Projektdateien? Dann Eclipse-Projektdateien mit anlegen.
        if (!Files.exists(projekt.resolve(".project")) && !Files.exists(projekt.resolve("pom.xml"))
                && !Files.exists(projekt.resolve("build.gradle"))
                && quelle.equals(projekt.resolve("src"))) {
            String name = projekt.getFileName() == null ? "JavaProjekt" : projekt.getFileName().toString();
            neu.put(projekt.resolve(".project"), eclipseProject(name));
            neu.put(projekt.resolve(".classpath"), eclipseClasspath());
            // Compiler fest auf Java 21, unabhängig von der Eclipse-Standard-Einstellung.
            Path prefs = jdtPrefsDatei(projekt);
            if (!Files.exists(prefs)) {
                neu.put(prefs, eclipseJdtPrefs());
            }
        }
        return new Plan(projekt, quelle, neu, vorhanden, gelesen.fehler(), gelesen.hinweise());
    }

    /**
     * Prüft, ob der Zielordner wahrscheinlich falsch gewählt ist
     * (Unterordner src/bin oder innerhalb eines anderen Eclipse-Projekts).
     *
     * @return Warntext, oder leer wenn der Ordner in Ordnung wirkt
     */
    public static Optional<String> zielWarnung(Path projekt) {
        if (projekt == null) {
            return Optional.empty();
        }
        StringBuilder sb = new StringBuilder();
        Path name = projekt.getFileName();
        if (name != null) {
            String n = name.toString();
            if (n.equalsIgnoreCase("src") || n.equalsIgnoreCase("bin")) {
                sb.append("Der gewählte Ordner heißt \"").append(n).append("\". ")
                  .append("Bitte den Projektordner wählen, nicht den Unterordner src oder bin. ")
                  .append("Sonst landen die Java-Dateien im falschen Ordner (zum Beispiel src\\src) ")
                  .append("und das Paket stimmt nicht.");
            }
        }
        Path parent = projekt.toAbsolutePath().normalize().getParent();
        while (parent != null) {
            if (Files.isRegularFile(parent.resolve(".project"))) {
                String pname = parent.getFileName() == null ? parent.toString() : parent.getFileName().toString();
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append("Über dem gewählten Ordner liegt schon ein Eclipse-Projekt (\"")
                  .append(pname).append("\"). ")
                  .append("Vermutlich solltest du diesen Projektordner wählen, nicht einen Unterordner.");
                break;
            }
            parent = parent.getParent();
        }
        if (sb.length() == 0) {
            return Optional.empty();
        }
        sb.append("\n\nTrotzdem diesen Ordner verwenden?");
        return Optional.of(sb.toString());
    }

    /**
     * Schreibt alle neuen Dateien. Existiert eine Datei inzwischen, bleibt sie unberührt.
     *
     * @return die wirklich geschriebenen Dateien
     */
    public static List<Path> schreiben(Plan plan) throws IOException {
        List<Path> geschrieben = new ArrayList<>();
        for (Map.Entry<Path, String> e : plan.neueDateien().entrySet()) {
            if (neueDateiSchreiben(e.getKey(), e.getValue())) {
                geschrieben.add(e.getKey());
            }
        }
        return geschrieben;
    }

    /** Schreibt eine Datei nur, wenn sie noch nicht existiert. @return true, wenn geschrieben */
    static boolean neueDateiSchreiben(Path datei, String inhalt) throws IOException {
        if (Files.exists(datei)) {
            return false;
        }
        if (datei.getParent() != null) {
            Files.createDirectories(datei.getParent());
        }
        String text = inhalt.replace("\n", System.lineSeparator());
        // CREATE_NEW: bricht ab, statt eine vorhandene Datei zu überschreiben.
        Files.writeString(datei, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        return true;
    }

    /** Pfad der Java-Datei, z. B. src/shop/model/Kunde.java. */
    public static Path dateiFuer(Path quellOrdner, KlassenModell k) {
        Path ordner = quellOrdner;
        if (!k.getPaket().isEmpty()) {
            for (String teil : k.getPaket().split("\\.")) {
                ordner = ordner.resolve(teil);
            }
        }
        return ordner.resolve(k.getName() + ".java");
    }

    // ------------------------------------------------------------ Quelltext

    /** Erzeugt den kompletten Quelltext einer Klasse (Zeilenende "\n"). */
    public static String quelltext(KlassenModell k, DiagrammLeser.Ergebnis alle) {
        StringBuilder sb = new StringBuilder();
        if (!k.getPaket().isEmpty()) {
            sb.append("package ").append(k.getPaket()).append(";\n\n");
        }
        Set<String> importe = importe(k, alle);
        for (String imp : importe) {
            sb.append("import ").append(imp).append(";\n");
        }
        if (!importe.isEmpty()) {
            sb.append('\n');
        }
        sb.append("/**\n * ").append(artText(k)).append(' ').append(k.getName()).append(".\n")
          .append(" * Erzeugt von UMLStudio aus dem Klassendiagramm.\n")
          .append(" * Methoden mit \"TODO\" bitte selbst ausfüllen.\n */\n");
        for (String anno : k.getAnnotationen()) { // NEU (Punkt 15)
            sb.append(anno).append('\n');
        }
        sb.append(kopf(k)).append(" {\n");

        boolean etwas = false;
        if (k.getArt() == Art.AUFZAEHLUNG) {
            sb.append('\n');
            List<String> werte = k.getEnumWerte();
            for (int i = 0; i < werte.size(); i++) {
                sb.append(EIN).append(werte.get(i)).append(i < werte.size() - 1 ? ",\n" : ";\n");
            }
            if (werte.isEmpty()) {
                sb.append(EIN).append(";\n");
            }
            etwas = true;
        }
        List<Feld> felderImRumpf = k.getArt() == Art.RECORD
                ? k.getFelder().stream().filter(Feld::statisch).toList() // Komponenten stehen im Kopf
                : k.getFelder();
        if (!felderImRumpf.isEmpty()) {
            sb.append('\n');
            for (Feld f : felderImRumpf) {
                sb.append(einruecken(feldCode(f, k.getArt(), k.mult(f.name()), k.gegenMult(f.name())), 1));
            }
            etwas = true;
        }
        Set<String> geerbt = geerbteSignaturen(k, alle);
        List<Methode> alleMethoden = erwarteteMethoden(k, alle);
        // Konstruktoren zuerst, dann die übrigen Methoden
        for (boolean konstruktoren : new boolean[] { true, false }) {
            for (Methode m : alleMethoden) {
                if (istKonstruktor(m, k) == konstruktoren) {
                    sb.append('\n');
                    sb.append(einruecken(methodeCode(m, k, geerbt.contains(m.signatur())), 1));
                    etwas = true;
                }
            }
        }
        if (!etwas) {
            sb.append(EIN).append("// TODO Attribute und Methoden ergänzen\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    /** Kopfzeile, z. B. "public abstract class Kunde extends Person implements Zahlbar". */
    static String kopf(KlassenModell k) {
        StringBuilder sb = new StringBuilder("public ");
        switch (k.getArt()) {
            case SCHNITTSTELLE -> {
                sb.append("interface ").append(k.anzeigeName());
                if (!k.getSchnittstellen().isEmpty()) {
                    sb.append(" extends ").append(String.join(", ", k.getSchnittstellen()));
                }
            }
            case AUFZAEHLUNG -> {
                sb.append("enum ").append(k.getName());
                if (!k.getSchnittstellen().isEmpty()) {
                    sb.append(" implements ").append(String.join(", ", k.getSchnittstellen()));
                }
            }
            case RECORD -> { // NEU (Punkt 5): public record Geld(double betrag, String waehrung)
                List<String> teile = new ArrayList<>();
                for (Feld f : k.komponenten()) {
                    teile.add(f.typ() + " " + f.name());
                }
                sb.append("record ").append(k.anzeigeName()).append('(').append(String.join(", ", teile)).append(')');
                if (!k.getSchnittstellen().isEmpty()) {
                    sb.append(" implements ").append(String.join(", ", k.getSchnittstellen()));
                }
            }
            default -> {
                if (k.isAbstrakt()) {
                    sb.append("abstract ");
                }
                sb.append("class ").append(k.anzeigeName()); // GEÄNDERT (Punkt 15): Generics
                if (k.getOberklasse() != null) {
                    sb.append(" extends ").append(k.getOberklasse());
                }
                if (!k.getSchnittstellen().isEmpty()) {
                    sb.append(" implements ").append(String.join(", ", k.getSchnittstellen()));
                }
            }
        }
        return sb.toString();
    }

    /**
     * Code für ein Feld, ohne Einrückung, mit "\n" am Ende.
     * Bei Aggregation/Komposition steht davor ein Merk-Kommentar, damit der
     * Import die Art später wieder erkennt.
     */
    public static String feldCode(Feld f, Art art) {
        return feldCode(f, art, null, null);
    }

    /**
     * NEU (Punkt 4): wie {@link #feldCode(Feld, Art)}, schreibt aber eine besondere
     * Multiplizität (z. B. "1..*") und die andere Seite in den Merk-Kommentar,
     * z. B. "// UML: Assoziation 1..* (andere Seite: *)".
     */
    public static String feldCode(Feld f, Art art, String mult, String gegen) {
        StringBuilder sb = new StringBuilder();
        String besondere = besondereMult(f, mult);
        boolean gegenDa = f.istBeziehung() && gegen != null && !gegen.isBlank();
        if ("Komposition".equals(f.umlArt()) || "Aggregation".equals(f.umlArt())
                || (f.istBeziehung() && (besondere != null || gegenDa))) {
            sb.append("// UML: ").append(f.umlArt());
            if (besondere != null) {
                sb.append(' ').append(besondere);
            }
            if (gegenDa) {
                sb.append(" (andere Seite: ").append(gegen.trim()).append(')');
            }
            sb.append('\n');
        }
        if (art == Art.SCHNITTSTELLE) {
            // In Schnittstellen sind Felder Konstanten und brauchen einen Wert.
            String wert = f.startwert() != null ? f.startwert() : Typen.standardwert(f.typ());
            sb.append(f.typ()).append(' ').append(f.name()).append(" = ").append(wert).append(";\n");
            return sb.toString();
        }
        String sicht = UmlZeilen.javaSichtbarkeit(f.sichtbarkeit(), "private");
        if (!sicht.isEmpty()) {
            sb.append(sicht).append(' ');
        }
        if (f.statisch()) {
            sb.append("static ");
        }
        sb.append(f.typ()).append(' ').append(f.name());
        String start = f.startwert();
        if (start == null && f.istBeziehung() && f.viele()) {
            start = Typen.sammlungStartwert(f.typ());
        }
        if (start != null) {
            sb.append(" = ").append(start);
        }
        sb.append(";\n");
        return sb.toString();
    }

    /** Multiplizität, wenn sie mehr sagt als der Java-Typ (z. B. "1..*" statt "*"), sonst null. */
    static String besondereMult(Feld f, String mult) {
        if (!f.istBeziehung() || mult == null || mult.isBlank()) {
            return null;
        }
        String m = mult.replaceAll("\\s+", "");
        String standard = f.viele() ? "*" : f.optional() ? "0..1" : "1";
        if (m.equals(standard) || (f.viele() && m.equals("0..*"))) {
            return null;
        }
        return m;
    }

    /** Code für eine Methode oder einen Konstruktor, ohne Einrückung, mit "\n" am Ende. */
    public static String methodeCode(Methode m, KlassenModell k, boolean ueberschreiben) {
        StringBuilder sb = new StringBuilder();
        boolean konstruktor = istKonstruktor(m, k);
        boolean schnittstelle = k.getArt() == Art.SCHNITTSTELLE;
        boolean abstrakt = !konstruktor && ((schnittstelle && !m.statisch())
                || (m.abstrakt() && k.isAbstrakt() && k.getArt() == Art.KLASSE));
        if (ueberschreiben && !konstruktor) {
            sb.append("@Override\n");
        }
        if (konstruktor && k.getArt() == Art.RECORD) {
            return recordKonstruktor(m, k);
        }
        String sicht;
        if (schnittstelle) {
            sicht = ""; // in Schnittstellen automatisch public
        } else if (konstruktor && k.getArt() == Art.AUFZAEHLUNG) {
            sicht = ""; // Enum-Konstruktoren sind automatisch private
        } else {
            sicht = UmlZeilen.javaSichtbarkeit(m.sichtbarkeit(), "public");
        }
        if (!sicht.isEmpty()) {
            sb.append(sicht).append(' ');
        }
        if (m.statisch() && !konstruktor) {
            sb.append("static ");
        }
        if (abstrakt && !schnittstelle) {
            sb.append("abstract ");
        }
        String rueckgabe = m.rueckgabe() == null ? "void" : m.rueckgabe();
        if (!konstruktor) {
            sb.append(rueckgabe).append(' ');
        }
        sb.append(m.name()).append('(');
        List<String> teile = new ArrayList<>();
        for (Parameter p : m.parameter()) {
            teile.add(p.typ() + " " + p.name());
        }
        sb.append(String.join(", ", teile)).append(')');
        if (abstrakt) {
            sb.append(";\n");
            return sb.toString();
        }
        sb.append(" {\n");
        if (konstruktor) {
            // Parameter mit gleichem Namen und Typ wie ein Feld direkt zuweisen
            boolean offen = m.parameter().isEmpty();
            for (Parameter p : m.parameter()) {
                Feld f = k.feld(p.name());
                if (f != null && !f.statisch()
                        && Typen.normalisieren(f.typ()).equals(Typen.normalisieren(p.typ()))) {
                    sb.append(EIN).append("this.").append(p.name()).append(" = ").append(p.name()).append(";\n");
                } else {
                    offen = true;
                }
            }
            if (offen) {
                sb.append(EIN).append("// TODO Implementieren\n");
            }
        } else {
            sb.append(EIN).append("// TODO Implementieren\n");
            if (!"void".equals(rueckgabe)) {
                sb.append(EIN).append("return ").append(Typen.standardwert(rueckgabe)).append(";\n");
            }
        }
        sb.append("}\n");
        return sb.toString();
    }

    /**
     * NEU (Punkt 5): Konstruktor eines Records. Mit denselben Typen wie die
     * Komponenten wird er kompakt ("public Geld { ... }"), sonst ruft er this(...) auf.
     */
    private static String recordKonstruktor(Methode m, KlassenModell k) {
        List<Feld> komp = k.komponenten();
        List<String> kompTypen = komp.stream().map(f -> Typen.normalisieren(f.typ())).toList();
        List<String> parTypen = m.parameter().stream().map(p -> Typen.normalisieren(p.typ())).toList();
        String sicht = UmlZeilen.javaSichtbarkeit(m.sichtbarkeit(), "public");
        StringBuilder sb = new StringBuilder();
        if (!sicht.isEmpty()) {
            sb.append(sicht).append(' ');
        }
        if (kompTypen.equals(parTypen)) {
            sb.append(k.getName()).append(" {\n");
            sb.append(EIN).append("// TODO Werte prüfen (kompakter Konstruktor)\n");
            sb.append("}\n");
            return sb.toString();
        }
        List<String> teile = new ArrayList<>();
        for (Parameter p : m.parameter()) {
            teile.add(p.typ() + " " + p.name());
        }
        sb.append(k.getName()).append('(').append(String.join(", ", teile)).append(") {\n");
        List<String> werte = new ArrayList<>();
        for (Feld f : komp) {
            Parameter passend = m.parameter().stream().filter(p -> p.name().equals(f.name())
                    && Typen.normalisieren(p.typ()).equals(Typen.normalisieren(f.typ()))).findFirst().orElse(null);
            werte.add(passend != null ? passend.name() : Typen.standardwert(f.typ()));
        }
        sb.append(EIN).append("this(").append(String.join(", ", werte)).append("); // TODO Werte prüfen\n");
        sb.append("}\n");
        return sb.toString();
    }

    /** true, wenn die Methode ein Konstruktor ist (Name = Klassenname, kein Rückgabetyp). */
    public static boolean istKonstruktor(Methode m, KlassenModell k) {
        return m.name().equals(k.getName()) && m.rueckgabe() == null;
    }

    /**
     * Eigene Methoden plus Pflicht-Methoden aus Schnittstellen und abstrakten
     * Oberklassen, die im Diagramm liegen (nur bei nicht abstrakten Klassen).
     */
    public static List<Methode> erwarteteMethoden(KlassenModell k, DiagrammLeser.Ergebnis alle) {
        List<Methode> ergebnis = new ArrayList<>(k.getMethoden());
        if (k.getArt() == Art.SCHNITTSTELLE || k.isAbstrakt()) {
            return ergebnis;
        }
        for (Methode m : pflichtMethoden(k, alle)) {
            boolean schonDa = ergebnis.stream().anyMatch(x -> x.signatur().equals(m.signatur()));
            if (!schonDa) {
                // Umgesetzte Methoden sind immer public
                ergebnis.add(new Methode("+", m.name(), m.parameter(), m.rueckgabe(), false, false));
            }
        }
        return ergebnis;
    }

    /** Signaturen, die aus Schnittstellen oder der Oberklasse stammen (für @Override). */
    static Set<String> geerbteSignaturen(KlassenModell k, DiagrammLeser.Ergebnis alle) {
        Set<String> s = new LinkedHashSet<>();
        if (k.getArt() == Art.SCHNITTSTELLE) {
            return s;
        }
        for (Methode m : pflichtMethoden(k, alle)) {
            s.add(m.signatur());
        }
        // NEU (Punkt 4): Methoden der Oberklassen im Diagramm (auch nicht abstrakte)
        Set<String> besucht = new LinkedHashSet<>();
        KlassenModell ober = k.getOberklasse() == null ? null : alle.klasse(k.getOberklasse());
        while (ober != null && besucht.add(ober.getName())) {
            for (Methode m : ober.getMethoden()) {
                if (!m.statisch() && !"-".equals(m.sichtbarkeit()) && !istKonstruktor(m, ober)) {
                    s.add(m.signatur());
                }
            }
            ober = ober.getOberklasse() == null ? null : alle.klasse(ober.getOberklasse());
        }
        // ... und die bekannten Methoden von Object
        s.add("toString()");
        s.add("equals(Object)");
        s.add("hashCode()");
        return s;
    }

    /** Abstrakte Methoden aus bekannten Schnittstellen (auch geerbten) und abstrakten Oberklassen. */
    private static List<Methode> pflichtMethoden(KlassenModell k, DiagrammLeser.Ergebnis alle) {
        List<Methode> pflicht = new ArrayList<>();
        Set<String> besucht = new LinkedHashSet<>();
        List<String> offen = new ArrayList<>(k.getSchnittstellen());
        while (!offen.isEmpty()) {
            String name = offen.remove(0);
            if (!besucht.add(name)) {
                continue;
            }
            KlassenModell s = alle.klasse(name);
            if (s == null || s.getArt() != Art.SCHNITTSTELLE) {
                continue;
            }
            for (Methode m : s.getMethoden()) {
                if (!m.statisch()) {
                    pflicht.add(m);
                }
            }
            offen.addAll(s.getSchnittstellen());
        }
        KlassenModell ober = k.getOberklasse() == null ? null : alle.klasse(k.getOberklasse());
        if (ober != null && ober.isAbstrakt()) {
            for (Methode m : ober.getMethoden()) {
                if (m.abstrakt()) {
                    pflicht.add(m);
                }
            }
        }
        return pflicht;
    }

    /** Alle nötigen Importe einer Klasse. */
    public static Set<String> importe(KlassenModell k, DiagrammLeser.Ergebnis alle) {
        List<String> texte = new ArrayList<>();
        for (Feld f : k.getFelder()) {
            texte.add(f.typ());
            texte.add(f.startwert());
            if (f.istBeziehung() && f.viele() && f.startwert() == null) {
                texte.add(Typen.sammlungStartwert(f.typ()));
            }
        }
        for (Methode m : erwarteteMethoden(k, alle)) {
            texte.add(m.rueckgabe());
            for (Parameter p : m.parameter()) {
                texte.add(p.typ());
            }
        }
        texte.add(k.getOberklasse());
        texte.addAll(k.getSchnittstellen());
        texte.add(k.getTypParameter()); // NEU (Punkt 15): z. B. T extends Comparable<T>
        Map<String, String> bekannte = new LinkedHashMap<>(alle.paketeNachName());
        bekannte.remove(k.getName());
        return Typen.importe(texte, k.getPaket(), bekannte);
    }

    /** Rückt jede nicht leere Zeile um die angegebene Stufe ein. */
    static String einruecken(String text, int stufe) {
        String vorne = EIN.repeat(stufe);
        StringBuilder sb = new StringBuilder();
        String[] zeilen = text.split("\n", -1);
        for (int i = 0; i < zeilen.length; i++) {
            if (!zeilen[i].isEmpty()) {
                sb.append(vorne).append(zeilen[i]);
            }
            if (i < zeilen.length - 1) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private static String artText(KlassenModell k) {
        return switch (k.getArt()) {
            case SCHNITTSTELLE -> "Schnittstelle";
            case AUFZAEHLUNG -> "Aufzählung";
            case RECORD -> "Record";
            default -> k.isAbstrakt() ? "Abstrakte Klasse" : "Klasse";
        };
    }

    private static String eclipseProject(String name) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<projectDescription>\n"
                + "\t<name>" + name.replace("&", "&amp;").replace("<", "&lt;") + "</name>\n"
                + "\t<comment>Erzeugt von UMLStudio</comment>\n"
                + "\t<projects>\n\t</projects>\n"
                + "\t<buildSpec>\n\t\t<buildCommand>\n"
                + "\t\t\t<name>org.eclipse.jdt.core.javabuilder</name>\n"
                + "\t\t\t<arguments>\n\t\t\t</arguments>\n"
                + "\t\t</buildCommand>\n\t</buildSpec>\n"
                + "\t<natures>\n\t\t<nature>org.eclipse.jdt.core.javanature</nature>\n\t</natures>\n"
                + "</projectDescription>\n";
    }

    private static String eclipseClasspath() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<classpath>\n"
                + "\t<classpathentry kind=\"src\" path=\"src\"/>\n"
                + "\t<classpathentry kind=\"con\" path=\"org.eclipse.jdt.launching.JRE_CONTAINER/"
                + "org.eclipse.jdt.internal.debug.ui.launcher.StandardVMType/JavaSE-21\"/>\n"
                + "\t<classpathentry kind=\"output\" path=\"bin\"/>\n"
                + "</classpath>\n";
    }

    /** Pfad der Eclipse-Compiler-Einstellungen. */
    static Path jdtPrefsDatei(Path projekt) {
        return projekt.resolve(".settings").resolve("org.eclipse.jdt.core.prefs");
    }

    /**
     * Hält den Compiler auf Java 21, auch wenn der Eclipse-Arbeitsbereich
     * eine neuere Version als Standard hat.
     */
    static String eclipseJdtPrefs() {
        return "eclipse.preferences.version=1\n"
                + "org.eclipse.jdt.core.compiler.codegen.targetPlatform=21\n"
                + "org.eclipse.jdt.core.compiler.compliance=21\n"
                + "org.eclipse.jdt.core.compiler.release=enabled\n"
                + "org.eclipse.jdt.core.compiler.source=21\n";
    }
}