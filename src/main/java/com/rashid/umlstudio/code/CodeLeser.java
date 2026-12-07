package com.rashid.umlstudio.code;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.Type;

/**
 * Richtung Code -> UML: liest Java-Quelltext mit JavaParser und baut
 * daraus {@link KlassenModell}-Objekte.
 *
 * Regeln:
 * <ul>
 * <li>Feld vom Typ einer bekannten Klasse: Linie mit Multiplizität 1</li>
 * <li>List/Set/Collection/Array einer bekannten Klasse: Linie mit *</li>
 * <li>Optional einer bekannten Klasse: Linie mit 0..1</li>
 * <li>Komposition, wenn das Objekt im Feld oder Konstruktor mit "new" erzeugt wird,
 *     oder wenn ein Kommentar "// UML: Komposition" davor steht</li>
 * <li>Alle anderen Felder werden zu Attributen, Methoden zu Operationen</li>
 * </ul>
 */
public final class CodeLeser {

    /** Merk-Kommentar, z. B. "// UML: Komposition". */
    private static final Pattern MARKE = Pattern.compile(
            "(?i)UML:\\s*(Komposition|Aggregation|Assoziation)"
            + "(?:\\s+([0-9]+\\.\\.[0-9*]+|\\*|[0-9]+))?"           // NEU (Punkt 4): z. B. 1..*
            + "(?:\\s*\\(andere Seite:\\s*([0-9]+\\.\\.[0-9*]+|\\*|[0-9]+)\\s*\\))?");

    /** Gelesene Klassen, nicht lesbare Dateien (fehler) und Hinweise. */
    public record Ergebnis(List<KlassenModell> klassen, List<String> fehler, List<String> hinweise) {
    }

    /** Eine gelesene Datei: Text, Zeichensatz und Syntaxbaum. */
    public record Datei(Path pfad, String text, Charset zeichensatz, CompilationUnit einheit, boolean bom) {
    }

    private CodeLeser() {
    }

    /** Parser für Java 21 (Records, switch-Ausdrücke, Textblöcke usw.). */
    public static JavaParser parser() {
        return new JavaParser(new ParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));
    }

    /** Liest alle Klassen aus dem Quellordner des Projekts. */
    public static Ergebnis lesen(Path projekt) throws IOException {
        List<String> fehler = new ArrayList<>();
        List<String> hinweise = new ArrayList<>();
        List<Datei> dateien = dateienLesen(projekt, fehler);
        return new Ergebnis(modelle(dateien, hinweise), fehler, hinweise);
    }

    /**
     * Liest und parst alle .java-Dateien. Dateien mit Syntaxfehlern werden
     * gemeldet und übersprungen.
     */
    public static List<Datei> dateienLesen(Path projekt, List<String> fehler) throws IOException {
        Path wurzel = QuellOrdner.finden(projekt);
        JavaParser parser = parser();
        List<Datei> ergebnis = new ArrayList<>();
        for (Path p : QuellOrdner.javaDateien(wurzel)) {
            Charset zs = StandardCharsets.UTF_8;
            String text;
            try {
                text = lesenStreng(p, zs);
            } catch (CharacterCodingException ex) {
                // Ältere Eclipse-Projekte unter Windows speichern oft in windows-1252.
                zs = Charset.forName("windows-1252");
                text = Files.readString(p, zs);
            }
            ParseResult<CompilationUnit> r = parser.parse(text);
            if (!r.isSuccessful() || r.getResult().isEmpty()) {
                String grund = r.getProblems().isEmpty() ? "unbekannter Fehler"
                        : r.getProblems().get(0).getMessage().lines().findFirst().orElse("");
                fehler.add(wurzel.relativize(p) + " konnte nicht gelesen werden (" + grund
                        + "). Die Datei wird nicht verändert.");
                continue;
            }
            ergebnis.add(new Datei(p, text, zs, r.getResult().get(), bom(p)));
        }
        return ergebnis;
    }

    /** true, wenn die Datei mit einer UTF-8-BOM beginnt (wird beim Schreiben beibehalten). */
    private static boolean bom(Path p) throws IOException {
        byte[] b = Files.readAllBytes(p);
        return b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF;
    }

    private static String lesenStreng(Path p, Charset zs) throws IOException {
        byte[] bytes = Files.readAllBytes(p);
        String text = zs.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1); // BOM entfernen
        }
        return text;
    }

    /** Baut aus den Syntaxbäumen die Klassenmodelle. */
    public static List<KlassenModell> modelle(List<Datei> dateien, List<String> hinweise) {
        // 1. Alle bekannten Klassennamen sammeln
        Set<String> bekannt = new HashSet<>();
        for (Datei d : dateien) {
            for (TypeDeclaration<?> t : alleTypen(d.einheit())) { // GEÄNDERT (Punkt 15): auch innere
                if (t instanceof ClassOrInterfaceDeclaration || t instanceof EnumDeclaration
                        || t instanceof RecordDeclaration) {
                    bekannt.add(t.getNameAsString());
                }
            }
        }
        // 2. Klassen lesen
        List<KlassenModell> klassen = new ArrayList<>();
        for (Datei d : dateien) {
            String paket = d.einheit().getPackageDeclaration().map(pd -> pd.getNameAsString()).orElse("");
            for (TypeDeclaration<?> t : alleTypen(d.einheit())) {
                KlassenModell k = klasse(t, paket, bekannt, hinweise);
                if (k != null) {
                    k.setAeussere(aeussererName(t)); // NEU (Punkt 15)
                    klassen.add(k);
                }
            }
        }
        return klassen;
    }

    /** NEU (Punkt 15): alle Typen einer Datei, auch innere (verschachtelte) Klassen. */
    static List<TypeDeclaration<?>> alleTypen(CompilationUnit cu) {
        List<TypeDeclaration<?>> liste = new ArrayList<>();
        for (TypeDeclaration<?> t : cu.getTypes()) {
            sammeln(t, liste);
        }
        return liste;
    }

    private static void sammeln(TypeDeclaration<?> t, List<TypeDeclaration<?>> liste) {
        liste.add(t);
        for (BodyDeclaration<?> b : t.getMembers()) {
            if (b instanceof TypeDeclaration<?> innen) {
                sammeln(innen, liste);
            }
        }
    }

    /** NEU (Punkt 15): "Aussen" oder "A.B" bei inneren Klassen, sonst null. */
    static String aeussererName(TypeDeclaration<?> t) {
        List<String> teile = new ArrayList<>();
        var p = t.getParentNode().orElse(null);
        while (p instanceof TypeDeclaration<?> td) {
            teile.add(0, td.getNameAsString());
            p = td.getParentNode().orElse(null);
        }
        return teile.isEmpty() ? null : String.join(".", teile);
    }

    /** NEU (Punkt 15): "<T, K extends Comparable<K>>" -> "T, K extends Comparable<K>" oder null. */
    private static String typParameter(NodeList<com.github.javaparser.ast.type.TypeParameter> tps) {
        if (tps == null || tps.isEmpty()) {
            return null;
        }
        List<String> teile = new ArrayList<>();
        tps.forEach(tp -> teile.add(tp.toString()));
        return String.join(", ", teile);
    }

    /** Liest einen Typ; Annotations-Typen (@interface) werden übersprungen. */
    static KlassenModell klasse(TypeDeclaration<?> t, String paket, Set<String> bekannt, List<String> hinweise) {
        KlassenModell k;
        if (t instanceof ClassOrInterfaceDeclaration c) {
            k = new KlassenModell(null, paket, c.getNameAsString(),
                    c.isInterface() ? KlassenModell.Art.SCHNITTSTELLE : KlassenModell.Art.KLASSE);
            k.setAbstrakt(!c.isInterface() && c.isAbstract());
            k.setTypParameter(typParameter(c.getTypeParameters())); // NEU (Punkt 15)
            if (c.isInterface()) {
                for (ClassOrInterfaceType s : c.getExtendedTypes()) {
                    k.getSchnittstellen().add(s.toString());
                }
            } else {
                if (!c.getExtendedTypes().isEmpty()) {
                    k.setOberklasse(c.getExtendedTypes().get(0).toString());
                }
                for (ClassOrInterfaceType s : c.getImplementedTypes()) {
                    k.getSchnittstellen().add(s.toString());
                }
            }
        } else if (t instanceof EnumDeclaration e) {
            k = new KlassenModell(null, paket, e.getNameAsString(), KlassenModell.Art.AUFZAEHLUNG);
            for (EnumConstantDeclaration w : e.getEntries()) {
                // GEÄNDERT (Punkt 15): Werte mit Argumenten behalten, z. B. ROT("#f00")
                String wert = w.getNameAsString();
                if (!w.getArguments().isEmpty()) {
                    List<String> args = new ArrayList<>();
                    w.getArguments().forEach(a -> args.add(a.toString()));
                    wert += "(" + String.join(", ", args) + ")";
                }
                k.getEnumWerte().add(wert);
            }
            for (ClassOrInterfaceType s : e.getImplementedTypes()) {
                k.getSchnittstellen().add(s.toString());
            }
        } else if (t instanceof RecordDeclaration r) {
            // NEU (Punkt 5): Records – Komponenten werden Attribute bzw. Linien
            k = new KlassenModell(null, paket, r.getNameAsString(), KlassenModell.Art.RECORD);
            k.setTypParameter(typParameter(r.getTypeParameters())); // NEU (Punkt 15)
            for (ClassOrInterfaceType s : r.getImplementedTypes()) {
                k.getSchnittstellen().add(s.toString());
            }
            for (com.github.javaparser.ast.body.Parameter p : r.getParameters()) {
                String typ = p.getType().asString();
                Ziel ziel = ziel(p.getType());
                if (ziel != null && bekannt.contains(ziel.name)) {
                    k.getFelder().add(new KlassenModell.Feld("-", p.getNameAsString(), typ, null, false,
                            "Assoziation", ziel.name, ziel.viele, ziel.optional));
                } else {
                    k.getFelder().add(new KlassenModell.Feld("-", p.getNameAsString(), typ, null, false,
                            null, null, false, false));
                }
            }
        } else {
            hinweise.add(t.getNameAsString() + " (Annotation) wird nicht unterstützt und übersprungen.");
            return null;
        }
        k.setAlterVollerName(k.vollerName());
        t.getAnnotations().forEach(a -> k.getAnnotationen().add(a.toString())); // NEU (Punkt 15)
        boolean schnittstelle = k.getArt() == KlassenModell.Art.SCHNITTSTELLE;

        // Felder
        for (FieldDeclaration f : t.getFields()) {
            String sicht = schnittstelle ? "+" : UmlZeilen.umlSichtbarkeit(f.isPublic(), f.isPrivate(), f.isProtected());
            for (VariableDeclarator v : f.getVariables()) {
                KlassenModell.Feld neu = feld(t, f, v, sicht, bekannt, schnittstelle);
                k.getFelder().add(neu);
                if (neu.istBeziehung()) {
                    // NEU (Punkt 4): Multiplizitäten aus dem Merk-Kommentar
                    Matcher m = merkKommentar(f);
                    if (m != null) {
                        k.setMult(neu.name(), m.group(2));
                        k.setGegenMult(neu.name(), m.group(3));
                    }
                }
            }
        }
        // Konstruktoren
        for (ConstructorDeclaration c : t.getConstructors()) {
            List<UmlZeilen.Parameter> ps = new ArrayList<>();
            c.getParameters().forEach(p -> ps.add(new UmlZeilen.Parameter(p.getNameAsString(),
                    p.getType().asString() + (p.isVarArgs() ? "..." : ""))));
            k.getMethoden().add(new UmlZeilen.Methode(
                    UmlZeilen.umlSichtbarkeit(c.isPublic(), c.isPrivate(), c.isProtected()),
                    c.getNameAsString(), ps, null, false, false));
        }
        // Methoden
        for (MethodDeclaration m : t.getMethods()) {
            List<UmlZeilen.Parameter> ps = new ArrayList<>();
            m.getParameters().forEach(p -> ps.add(new UmlZeilen.Parameter(p.getNameAsString(),
                    p.getType().asString() + (p.isVarArgs() ? "..." : ""))));
            String sicht = schnittstelle && !m.isPrivate() ? "+"
                    : UmlZeilen.umlSichtbarkeit(m.isPublic(), m.isPrivate(), m.isProtected());
            boolean abstrakt = !schnittstelle && m.isAbstract();
            k.getMethoden().add(new UmlZeilen.Methode(sicht, m.getNameAsString(), ps,
                    m.getType().asString(), m.isStatic(), abstrakt));
        }
        abhaengigkeitenLesen(t, k, bekannt);
        return k;
    }

    /** Liest ein Feld und entscheidet: Attribut oder Linie zu einer bekannten Klasse? */
    private static KlassenModell.Feld feld(TypeDeclaration<?> t, FieldDeclaration f, VariableDeclarator v,
            String sicht, Set<String> bekannt, boolean schnittstelle) {
        String typ = v.getType().asString();
        String start = v.getInitializer().map(Object::toString).orElse(null);
        if (start != null && (start.length() > 40 || start.contains("\n"))) {
            start = null; // lange Startwerte nicht ins Diagramm übernehmen
        }
        boolean statisch = f.isStatic() || schnittstelle;
        Ziel ziel = ziel(v.getType());
        if (ziel == null || !bekannt.contains(ziel.name) || statisch) {
            return new KlassenModell.Feld(sicht, v.getNameAsString(), typ, start, statisch,
                    null, null, false, false);
        }
        String art = marke(f).orElseGet(() -> wirdErzeugt(t, v, ziel.name) ? "Komposition" : "Assoziation");
        return new KlassenModell.Feld(sicht, v.getNameAsString(), typ, start, false,
                art, ziel.name, ziel.viele, ziel.optional);
    }

    /** Verbundene Klasse eines Feldtyps. */
    record Ziel(String name, boolean viele, boolean optional) {
    }

    /** List<Termin> -> Termin (viele), Termin[] -> Termin (viele), Optional<Termin> -> Termin (0..1). */
    static Ziel ziel(Type typ) {
        if (typ.isArrayType()) {
            Type innen = typ.asArrayType().getElementType();
            return innen.isClassOrInterfaceType()
                    ? new Ziel(innen.asClassOrInterfaceType().getNameAsString(), true, false) : null;
        }
        if (!typ.isClassOrInterfaceType()) {
            return null; // int, double, ...
        }
        ClassOrInterfaceType c = typ.asClassOrInterfaceType();
        String name = c.getNameAsString();
        Optional<NodeList<Type>> args = c.getTypeArguments();
        if (args.isPresent() && !args.get().isEmpty()) {
            Type letztes = args.get().get(args.get().size() - 1);
            if (!letztes.isClassOrInterfaceType()) {
                return null;
            }
            String innen = letztes.asClassOrInterfaceType().getNameAsString();
            if (Typen.istSammlung(name) || name.endsWith("Map")) {
                return new Ziel(innen, true, false);
            }
            if (name.equals("Optional")) {
                return new Ziel(innen, false, true);
            }
            return null;
        }
        return new Ziel(name, false, false);
    }

    /**
     * NEU (Punkt 4): «use»-Abhängigkeiten: bekannte Klassen, die in Parametern,
     * Rückgabetypen, lokalen Variablen oder mit "new" benutzt werden, aber kein Feld,
     * keine Oberklasse und keine Schnittstelle sind.
     */
    static void abhaengigkeitenLesen(TypeDeclaration<?> t, KlassenModell k, Set<String> bekannt) {
        Set<String> benutzt = new java.util.LinkedHashSet<>();
        for (CallableDeclaration<?> c : t.findAll(CallableDeclaration.class)) {
            if (c.getParentNode().orElse(null) != t) {
                continue; // gehört zu einer inneren Klasse
            }
            c.getParameters().forEach(p -> typNamen(p.getType(), benutzt));
            if (c instanceof MethodDeclaration md) {
                typNamen(md.getType(), benutzt);
            }
            c.findAll(ObjectCreationExpr.class).forEach(o -> benutzt.add(o.getType().getNameAsString()));
            c.findAll(com.github.javaparser.ast.body.VariableDeclarator.class)
                    .forEach(v -> typNamen(v.getType(), benutzt));
        }
        Set<String> schonVerbunden = new HashSet<>();
        k.getFelder().forEach(f -> {
            if (f.zielKlasse() != null) schonVerbunden.add(f.zielKlasse());
            schonVerbunden.add(Typen.rohTyp(f.typ()));
        });
        if (k.getOberklasse() != null) schonVerbunden.add(Typen.rohTyp(k.getOberklasse()));
        k.getSchnittstellen().forEach(s -> schonVerbunden.add(Typen.rohTyp(s)));
        for (String name : benutzt) {
            if (bekannt.contains(name) && !name.equals(k.getName()) && !schonVerbunden.contains(name)) {
                k.getAbhaengigkeiten().add(name);
            }
        }
    }

    /** Sammelt alle Klassennamen in einem Typ, z. B. Map<String, Kunde> ergibt String und Kunde. */
    private static void typNamen(Type typ, Set<String> namen) {
        typ.findAll(ClassOrInterfaceType.class).forEach(c -> namen.add(c.getNameAsString()));
    }

    /** NEU (Punkt 4): Treffer des Merk-Kommentars über dem Feld oder null. */
    private static Matcher merkKommentar(FieldDeclaration f) {
        Optional<Comment> c = f.getComment();
        if (c.isEmpty()) {
            return null;
        }
        Matcher m = MARKE.matcher(c.get().getContent());
        return m.find() ? m : null;
    }

    /** Liest "// UML: Komposition" aus dem Kommentar über dem Feld. */
    private static Optional<String> marke(FieldDeclaration f) {
        Optional<Comment> c = f.getComment();
        if (c.isEmpty()) {
            return Optional.empty();
        }
        Matcher m = MARKE.matcher(c.get().getContent());
        if (!m.find()) {
            return Optional.empty();
        }
        String w = m.group(1).toLowerCase();
        return Optional.of(Character.toUpperCase(w.charAt(0)) + w.substring(1));
    }

    /**
     * Faustregel für Komposition: Das Objekt wird im Feld selbst oder im
     * Konstruktor mit "new" erzeugt und im Feld gespeichert (oder per add() eingefügt).
     */
    static boolean wirdErzeugt(TypeDeclaration<?> t, VariableDeclarator v, String zielName) {
        String feld = v.getNameAsString();
        if (v.getInitializer().isPresent() && v.getInitializer().get() instanceof ObjectCreationExpr o
                && o.getType().getNameAsString().equals(zielName)) {
            return true;
        }
        for (ConstructorDeclaration c : t.getConstructors()) {
            for (ObjectCreationExpr o : c.findAll(ObjectCreationExpr.class)) {
                if (!o.getType().getNameAsString().equals(zielName)) {
                    continue;
                }
                var eltern = o.getParentNode().orElse(null);
                if (eltern instanceof AssignExpr a && zielIst(a.getTarget().toString(), feld)) {
                    return true;
                }
                if (eltern instanceof MethodCallExpr mc && mc.getScope().isPresent()
                        && zielIst(mc.getScope().get().toString(), feld)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean zielIst(String ausdruck, String feld) {
        return ausdruck.equals(feld) || ausdruck.equals("this." + feld);
    }
}