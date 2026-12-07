package com.rashid.umlstudio.code;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.type.ClassOrInterfaceType;

import com.rashid.umlstudio.code.KlassenModell.Art;
import com.rashid.umlstudio.code.KlassenModell.Feld;
import com.rashid.umlstudio.code.UmlZeilen.Methode;
import com.rashid.umlstudio.model.Diagram;

/**
 * Sicherer Abgleich Diagramm -> vorhandener Code (V3).
 *
 * Regeln:
 * <ol>
 * <li>HINZUFÜGEN (neue Felder, Methoden, Konstruktoren, Enum-Werte, extends,
 *     implements, neue Klassen) wird direkt in die Originaldateien geschrieben.
 *     JavaParser findet die richtige Stelle, der neue Code wird dort als Text
 *     eingefügt (siehe {@link CodeEinfuegen}). Vorhandener Text, Formatierung,
 *     Kommentare und Methodenrümpfe bleiben Zeichen für Zeichen gleich.</li>
 * <li>ÄNDERN und LÖSCHEN (Umbenennen, anderer Typ, entfernte Elemente) wird NIE
 *     automatisch gemacht, sondern nur als Vorschlag gemeldet.</li>
 * <li>Vor dem Schreiben gibt es eine Vorschau und eine Sicherung.</li>
 * </ol>
 */
public final class CodeAbgleich {

    /**
     * Ein geplanter Schritt: entweder Einfügung in eine vorhandene Datei
     * (einfuegung + nötige Importe) oder eine neue Datei (neuerInhalt).
     */
    public record Schritt(Path datei, String text, CodeEinfuegen.Einfuegung einfuegung,
            Set<String> importe, String neuerInhalt) {

        public boolean istNeueDatei() {
            return neuerInhalt != null;
        }
    }

    /** Ergebnis des Planens (noch nichts geschrieben). */
    public static final class Plan {
        private final Path projekt;
        private final List<Schritt> hinzufuegen = new ArrayList<>();
        private final List<String> vorschlaege = new ArrayList<>();
        private final List<String> fehler = new ArrayList<>();
        private final List<String> hinweise = new ArrayList<>();
        private final Map<Path, CodeLeser.Datei> dateien = new LinkedHashMap<>();
        private final Map<Path, CodeEinfuegen> einfueger = new LinkedHashMap<>();
        /** Diagrammelement-ID -> voller Klassenname (für stabile Zuordnung). */
        private final Map<String, String> javaNamen = new LinkedHashMap<>();

        Plan(Path projekt) {
            this.projekt = projekt;
        }

        public Path getProjekt() { return projekt; }
        public List<Schritt> getHinzufuegen() { return hinzufuegen; }
        public List<String> getVorschlaege() { return vorschlaege; }
        public List<String> getFehler() { return fehler; }
        public List<String> getHinweise() { return hinweise; }
        public Map<String, String> getJavaNamen() { return javaNamen; }

        /** true, wenn etwas geschrieben würde. */
        public boolean hatAenderungen() {
            return !hinzufuegen.isEmpty();
        }

        /** Text für den Vorschau-Dialog. */
        public String vorschau() {
            StringBuilder sb = new StringBuilder();
            sb.append("Projekt: ").append(projekt).append("\n\n");
            sb.append("Wird automatisch HINZUGEFÜGT (").append(hinzufuegen.size()).append("):\n");
            if (hinzufuegen.isEmpty()) {
                sb.append("  (nichts)\n");
            }
            for (Schritt s : hinzufuegen) {
                sb.append("  + ").append(projekt.relativize(s.datei())).append(": ").append(s.text()).append('\n');
            }
            sb.append("\nNur VORSCHLÄGE – werden NICHT automatisch geändert (").append(vorschlaege.size())
              .append("):\n");
            if (vorschlaege.isEmpty()) {
                sb.append("  (keine)\n");
            }
            for (String v : vorschlaege) {
                sb.append("  ? ").append(v).append('\n');
            }
            Bericht.liste(sb, "Fehler", fehler);
            Bericht.liste(sb, "Hinweise", hinweise);
            if (!hinzufuegen.isEmpty()) {
                sb.append("\nVor dem Schreiben wird eine Sicherung in \"").append(Sicherung.ORDNER)
                  .append("\" angelegt (die letzten ").append(Sicherung.BEHALTEN).append(" bleiben).\n");
            }
            return sb.toString();
        }
    }

    /** Ergebnis nach dem Schreiben. */
    public record Ergebnis(List<Path> geaendert, List<Path> neu, Path sicherung,
            List<String> vorschlaege, List<String> probleme) {

        public String bericht() {
            StringBuilder sb = new StringBuilder();
            sb.append("Geänderte Dateien: ").append(geaendert.size()).append('\n');
            geaendert.forEach(p -> sb.append("  * ").append(p).append('\n'));
            sb.append("Neue Dateien: ").append(neu.size()).append('\n');
            neu.forEach(p -> sb.append("  + ").append(p).append('\n'));
            if (sicherung != null) {
                sb.append("Sicherung: ").append(sicherung).append('\n');
            }
            Bericht.liste(sb, "Probleme", probleme);
            Bericht.liste(sb, "Vorschläge (bitte selbst entscheiden)", vorschlaege);
            return sb.toString();
        }
    }

    /** Ein Typ im Code mit seiner Datei. */
    private record Treffer(CodeLeser.Datei datei, TypeDeclaration<?> typ) {
        String vollerName() {
            String paket = datei.einheit().getPackageDeclaration().map(p -> p.getNameAsString()).orElse("");
            return paket.isEmpty() ? typ.getNameAsString() : paket + "." + typ.getNameAsString();
        }
    }

    private CodeAbgleich() {
    }

    // ------------------------------------------------------------ Planen

    /** Vergleicht Diagramm und Code und plant die Schritte. Schreibt nichts. */
    public static Plan planen(Diagram diagram, Path projekt) throws IOException {
        Plan plan = new Plan(projekt);
        DiagrammLeser.Ergebnis gelesen = DiagrammLeser.lesen(diagram, "");
        plan.fehler.addAll(gelesen.fehler());
        plan.hinweise.addAll(gelesen.hinweise());

        List<CodeLeser.Datei> dateien = CodeLeser.dateienLesen(projekt, plan.fehler);
        Map<String, Treffer> nachVollName = new LinkedHashMap<>();
        Map<String, List<Treffer>> nachName = new LinkedHashMap<>();
        for (CodeLeser.Datei d : dateien) {
            plan.dateien.put(d.pfad(), d);
            plan.einfueger.put(d.pfad(), new CodeEinfuegen(d.text()));
            for (TypeDeclaration<?> t : d.einheit().getTypes()) {
                Treffer tr = new Treffer(d, t);
                nachVollName.put(tr.vollerName(), tr);
                nachName.computeIfAbsent(t.getNameAsString(), n -> new ArrayList<>()).add(tr);
            }
        }

        Set<Treffer> zugeordnet = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        Path neuerQuellOrdner = QuellOrdner.fuerNeuenCode(projekt);
        for (KlassenModell k : gelesen.klassen()) {
            Treffer t = nachVollName.get(k.vollerName());
            if (t == null && k.getAlterVollerName() != null) {
                t = nachVollName.get(k.getAlterVollerName());
                if (t != null && !t.typ().getNameAsString().equals(k.getName())) {
                    plan.vorschlaege.add("Klasse '" + t.typ().getNameAsString() + "' heißt im Diagramm '"
                            + k.getName() + "'. Bitte selbst umbenennen (Eclipse: Refactor > Rename).");
                } else if (t != null) {
                    plan.vorschlaege.add("Klasse '" + k.getName() + "' liegt im Code in '" + t.vollerName()
                            + "', im Diagramm in '" + k.vollerName() + "'. Verschieben bitte selbst (Refactor > Move).");
                }
            }
            if (t == null) {
                List<Treffer> gleich = nachName.getOrDefault(k.getName(), List.of());
                if (gleich.size() == 1) {
                    t = gleich.get(0);
                    plan.vorschlaege.add("Klasse '" + k.getName() + "' liegt im Code in '" + t.vollerName()
                            + "', im Diagramm in '" + k.vollerName() + "'. Verschieben bitte selbst (Refactor > Move).");
                }
            }
            if (t != null && zugeordnet.contains(t)) {
                t = null; // schon einer anderen Diagrammklasse zugeordnet
            }
            if (t == null) {
                Path datei = JavaGenerator.dateiFuer(neuerQuellOrdner, k);
                if (Files.exists(datei)) {
                    plan.fehler.add(projekt.relativize(datei) + " existiert, konnte aber nicht gelesen werden. "
                            + "Klasse '" + k.getName() + "' wird nicht angelegt.");
                } else {
                    plan.hinzufuegen.add(new Schritt(datei, "neue Datei für " + artText(k.getArt()) + " '"
                            + k.getName() + "'", null, Set.of(), JavaGenerator.quelltext(k, gelesen)));
                    plan.javaNamen.put(k.getKnotenId(), k.vollerName());
                }
                continue;
            }
            zugeordnet.add(t);
            plan.javaNamen.put(k.getKnotenId(), t.vollerName());
            vergleichen(plan, k, t, gelesen);
        }

        for (Treffer t : nachVollName.values()) {
            if (!zugeordnet.contains(t)) {
                plan.vorschlaege.add("Klasse '" + t.vollerName() + "' gibt es nur im Code, nicht im Diagramm. "
                        + "Gelöscht? Sie wird NICHT automatisch gelöscht.");
            }
        }
        return plan;
    }

    /** Vergleicht eine Diagrammklasse mit dem passenden Typ im Code. */
    private static void vergleichen(Plan plan, KlassenModell k, Treffer t, DiagrammLeser.Ergebnis alle) {
        TypeDeclaration<?> typ = t.typ();
        Path datei = t.datei().pfad();
        String name = k.getName();
        Art codeArt = codeArt(typ);
        if (codeArt == null) {
            plan.hinweise.add(name + ": Diese Art von Typ (z. B. Record) wird beim Abgleich nicht unterstützt.");
            return;
        }
        if (codeArt != k.getArt()) {
            plan.vorschlaege.add(name + " ist im Code " + artText(codeArt) + ", im Diagramm "
                    + artText(k.getArt()) + ". Bitte selbst anpassen.");
            return;
        }
        Map<String, String> bekannte = new LinkedHashMap<>(alle.paketeNachName());
        bekannte.remove(name);
        String paket = t.datei().einheit().getPackageDeclaration().map(p -> p.getNameAsString()).orElse("");
        CodeEinfuegen ein = plan.einfueger.get(datei);
        CompilationUnit cu = t.datei().einheit();

        // --- abstrakt, extends, implements
        if (typ instanceof ClassOrInterfaceDeclaration c && !c.isInterface()) {
            if (c.isAbstract() != k.isAbstrakt()) {
                plan.vorschlaege.add(name + ": im Diagramm " + (k.isAbstrakt() ? "abstrakt" : "nicht abstrakt")
                        + ", im Code " + (c.isAbstract() ? "abstrakt" : "nicht abstrakt") + ".");
            }
            NodeList<ClassOrInterfaceType> ext = c.getExtendedTypes();
            if (k.getOberklasse() != null) {
                if (ext.isEmpty()) {
                    String ober = k.getOberklasse();
                    plan.hinzufuegen.add(new Schritt(datei, name + " extends " + ober,
                            ein.extendsHinzufuegen(c, ober), importe(cu, List.of(ober), paket, bekannte), null));
                } else if (!gleicherTyp(ext.get(0).toString(), k.getOberklasse())) {
                    plan.vorschlaege.add(name + ": Oberklasse im Code '" + ext.get(0) + "', im Diagramm '"
                            + k.getOberklasse() + "'. Bitte selbst ändern.");
                }
            } else if (!ext.isEmpty()) {
                plan.vorschlaege.add(name + ": erbt im Code von '" + ext.get(0)
                        + "', im Diagramm ohne Oberklasse. Nicht automatisch entfernt.");
            }
        }
        NodeList<ClassOrInterfaceType> codeSchnittstellen = schnittstellenImCode(typ);
        for (String s : k.getSchnittstellen()) {
            boolean da = codeSchnittstellen.stream().anyMatch(x -> gleicherTyp(x.toString(), s));
            if (!da) {
                String wort = codeArt == Art.SCHNITTSTELLE ? " extends " : " implements ";
                CodeEinfuegen.Einfuegung einf = codeArt == Art.SCHNITTSTELLE
                        ? ein.extendsHinzufuegen((ClassOrInterfaceDeclaration) typ, s)
                        : ein.implementsHinzufuegen(typ, s);
                plan.hinzufuegen.add(new Schritt(datei, name + wort + s, einf,
                        importe(cu, List.of(s), paket, bekannte), null));
            }
        }
        for (ClassOrInterfaceType x : codeSchnittstellen) {
            if (k.getSchnittstellen().stream().noneMatch(s -> gleicherTyp(x.toString(), s))) {
                plan.vorschlaege.add(name + ": '" + x + "' steht nur im Code (im Diagramm entfernt?). "
                        + "Nicht automatisch entfernt.");
            }
        }

        // --- Enum-Werte
        if (typ instanceof EnumDeclaration e) {
            Set<String> code = new LinkedHashSet<>();
            e.getEntries().forEach(w -> code.add(w.getNameAsString()));
            for (String w : k.getEnumWerte()) {
                if (!code.contains(DiagrammLeser.enumName(w))) { // GEÄNDERT (Punkt 15)
                    plan.hinzufuegen.add(new Schritt(datei, name + ": Wert " + w,
                            ein.enumWert(e, w), Set.of(), null));
                }
            }
            for (String w : code) {
                if (k.getEnumWerte().stream().noneMatch(x -> DiagrammLeser.enumName(x).equals(w))) {
                    plan.vorschlaege.add(name + ": Wert '" + w + "' steht nur im Code. Nicht automatisch gelöscht.");
                }
            }
        }

        if (typ instanceof com.github.javaparser.ast.body.RecordDeclaration r) {
            komponentenVergleichen(plan, k, r); // NEU (Punkt 5): nur Vorschläge
        } else {
            felderVergleichen(plan, k, typ, datei, paket, bekannte, ein, cu);
        }
        methodenVergleichen(plan, k, typ, datei, paket, bekannte, alle, ein, cu);
    }

    private static void felderVergleichen(Plan plan, KlassenModell k, TypeDeclaration<?> typ, Path datei,
            String paket, Map<String, String> bekannte, CodeEinfuegen ein, CompilationUnit cu) {
        String name = k.getName();
        Map<String, VariableDeclarator> code = new LinkedHashMap<>();
        for (FieldDeclaration f : typ.getFields()) {
            for (VariableDeclarator v : f.getVariables()) {
                code.put(v.getNameAsString(), v);
            }
        }
        List<Feld> fehlend = new ArrayList<>();
        for (Feld f : k.getFelder()) {
            VariableDeclarator v = code.get(f.name());
            if (v == null) {
                fehlend.add(f);
            } else if (!feldTypPasst(f, v)) {
                plan.vorschlaege.add(name + ": Attribut '" + f.name() + "' hat im Code den Typ '"
                        + v.getTypeAsString() + "', im Diagramm '" + f.typ() + "'. Bitte selbst ändern.");
            }
        }
        Set<String> nurCode = new LinkedHashSet<>(code.keySet());
        k.getFelder().forEach(f -> nurCode.remove(f.name()));

        // Umbenennung erkennen: Feld nur im Code + Feld nur im Diagramm mit gleichem Typ.
        // Gibt es mehrere passende, entscheidet die gleiche Position in der Liste.
        List<String> codeReihenfolge = new ArrayList<>(code.keySet());
        for (String alt : new ArrayList<>(nurCode)) {
            List<Feld> kandidaten = fehlend.stream().filter(f -> feldTypPasst(f, code.get(alt))).toList();
            Feld neu = null;
            if (kandidaten.size() == 1) {
                neu = kandidaten.get(0);
            } else if (kandidaten.size() > 1) {
                int stelle = codeReihenfolge.indexOf(alt);
                List<Feld> gleicheStelle = kandidaten.stream()
                        .filter(f -> k.getFelder().indexOf(f) == stelle).toList();
                neu = gleicheStelle.size() == 1 ? gleicheStelle.get(0) : null;
            }
            if (neu != null) {
                plan.vorschlaege.add(name + ": Attribut '" + alt + "' heißt im Diagramm '"
                        + neu.name() + "' (Umbenennung?). Bitte selbst umbenennen (Refactor > Rename).");
                fehlend.remove(neu);
                nurCode.remove(alt);
            }
        }
        for (Feld f : fehlend) {
            String code1 = JavaGenerator.feldCode(f, k.getArt(), k.mult(f.name()), k.gegenMult(f.name()));
            plan.hinzufuegen.add(new Schritt(datei, name + ": Feld '" + f.name() + "' (" + f.typ() + ")"
                    + (f.istBeziehung() ? " aus Linie zu " + f.zielKlasse() : ""),
                    ein.feld(typ, code1), importe(cu, feldTypen(f, code1), paket, bekannte), null));
        }
        for (String n : nurCode) {
            plan.vorschlaege.add(name + ": Attribut '" + n + "' steht nur im Code (im Diagramm gelöscht?). "
                    + "Nicht automatisch gelöscht.");
        }
    }

    private static void methodenVergleichen(Plan plan, KlassenModell k, TypeDeclaration<?> typ, Path datei,
            String paket, Map<String, String> bekannte, DiagrammLeser.Ergebnis alle,
            CodeEinfuegen ein, CompilationUnit cu) {
        String name = k.getName();
        Map<String, CallableDeclaration<?>> code = new LinkedHashMap<>();
        for (ConstructorDeclaration c : typ.getConstructors()) {
            code.put(signatur(c), c);
        }
        for (MethodDeclaration m : typ.getMethods()) {
            code.put(signatur(m), m);
        }
        Set<String> geerbt = JavaGenerator.geerbteSignaturen(k, alle);
        List<Methode> fehlend = new ArrayList<>();
        Set<String> erwartet = new HashSet<>();
        for (Methode m : JavaGenerator.erwarteteMethoden(k, alle)) {
            erwartet.add(m.signatur());
            CallableDeclaration<?> c = code.get(m.signatur());
            if (c == null) {
                fehlend.add(m);
            } else if (c instanceof MethodDeclaration md && m.rueckgabe() != null
                    && !gleicherTyp(md.getType().asString(), m.rueckgabe())) {
                plan.vorschlaege.add(name + ": Methode '" + m.signatur() + "' gibt im Code '"
                        + md.getType() + "' zurück, im Diagramm '" + m.rueckgabe() + "'. Bitte selbst ändern.");
            }
        }
        Set<String> nurCode = new LinkedHashSet<>(code.keySet());
        nurCode.removeAll(erwartet);

        // Gleicher Name, andere Parameter (genau eins zu eins) -> nur Vorschlag
        for (Methode m : new ArrayList<>(fehlend)) {
            List<String> gleicherName = nurCode.stream()
                    .filter(s -> s.startsWith(m.name() + "(")).toList();
            long fehlendGleich = fehlend.stream().filter(x -> x.name().equals(m.name())).count();
            if (gleicherName.size() == 1 && fehlendGleich == 1) {
                plan.vorschlaege.add(name + ": Methode '" + gleicherName.get(0) + "' hat im Diagramm andere "
                        + "Parameter: '" + m.signatur() + "'. Bitte selbst ändern.");
                fehlend.remove(m);
                nurCode.remove(gleicherName.get(0));
            }
        }
        // Gleiche Parameter, anderer Name (genau eins zu eins) -> Umbenennung vorschlagen
        for (Methode m : new ArrayList<>(fehlend)) {
            String params = m.signatur().substring(m.signatur().indexOf('('));
            List<String> kandidaten = nurCode.stream().filter(s -> s.endsWith(params)
                    && !s.startsWith(name + "(")).toList();
            long fehlendGleich = fehlend.stream().filter(x -> x.signatur().endsWith(params)).count();
            if (!JavaGenerator.istKonstruktor(m, k) && kandidaten.size() == 1 && fehlendGleich == 1) {
                plan.vorschlaege.add(name + ": Methode '" + kandidaten.get(0) + "' heißt im Diagramm '"
                        + m.signatur() + "' (Umbenennung?). Bitte selbst umbenennen.");
                fehlend.remove(m);
                nurCode.remove(kandidaten.get(0));
            }
        }
        for (Methode m : fehlend) {
            boolean konstruktor = JavaGenerator.istKonstruktor(m, k);
            String code1 = JavaGenerator.methodeCode(m, k, geerbt.contains(m.signatur()));
            plan.hinzufuegen.add(new Schritt(datei, name + ": " + (konstruktor ? "Konstruktor " : "Methode ")
                    + m.signatur() + (geerbt.contains(m.signatur()) ? " (aus Schnittstelle/Oberklasse)" : ""),
                    konstruktor ? ein.konstruktor(typ, code1) : ein.methode(typ, code1),
                    importe(cu, methodenTypen(m), paket, bekannte), null));
        }
        for (String s : nurCode) {
            plan.vorschlaege.add(name + ": " + (code.get(s) instanceof ConstructorDeclaration ? "Konstruktor '" : "Methode '")
                    + s + "' steht nur im Code (im Diagramm gelöscht?). Nicht automatisch gelöscht.");
        }
    }

    // ------------------------------------------------------------ Ausführen

    /**
     * Führt den Plan aus: Sicherung anlegen, Ergänzungen schreiben, neue Dateien anlegen.
     *
     * @throws IOException wenn eine Datei seit dem Planen geändert wurde oder nicht schreibbar ist
     */
    public static Ergebnis ausfuehren(Plan plan) throws IOException {
        // 1. Wurde eine Datei inzwischen (z. B. in Eclipse) geändert? Dann lieber abbrechen.
        Map<Path, List<Schritt>> nachDatei = new LinkedHashMap<>();
        List<Schritt> neueDateien = new ArrayList<>();
        for (Schritt s : plan.hinzufuegen) {
            if (s.istNeueDatei()) {
                neueDateien.add(s);
            } else {
                nachDatei.computeIfAbsent(s.datei(), p -> new ArrayList<>()).add(s);
            }
        }
        for (Path p : nachDatei.keySet()) {
            CodeLeser.Datei d = plan.dateien.get(p);
            String jetzt = Files.readString(p, d.zeichensatz());
            if (!jetzt.replace("\uFEFF", "").equals(d.text())) {
                throw new IOException("Die Datei " + p.getFileName() + " wurde seit der Vorschau geändert. "
                        + "Bitte den Abgleich neu starten. Es wurde nichts geschrieben.");
            }
        }

        // 2. Sicherung (Kopie aller Dateien, die gleich geändert werden) + Bericht
        Path sicherung = null;
        if (!plan.hinzufuegen.isEmpty()) {
            sicherung = Sicherung.anlegen(plan.projekt, nachDatei.keySet(), plan.vorschau());
        }

        // 3. Ergänzungen schreiben
        List<Path> geaendert = new ArrayList<>();
        List<String> probleme = new ArrayList<>();
        for (Map.Entry<Path, List<Schritt>> e : nachDatei.entrySet()) {
            CodeLeser.Datei d = plan.dateien.get(e.getKey());
            CodeEinfuegen ein = plan.einfueger.get(e.getKey());
            try {
                List<CodeEinfuegen.Einfuegung> liste = new ArrayList<>();
                Set<String> importe = new LinkedHashSet<>();
                for (Schritt s : e.getValue()) {
                    liste.add(s.einfuegung());
                    importe.addAll(s.importe());
                }
                liste.addAll(ein.importe(d.einheit(), importe));
                String neu = ein.anwenden(liste);
                // Sicherheitsnetz: Ist die Datei danach noch gültiges Java? Sonst nicht schreiben.
                var probe = CodeLeser.parser().parse(neu);
                if (!probe.isSuccessful()) {
                    probleme.add(e.getKey().getFileName() + " wurde NICHT geändert: Das Ergebnis wäre kein "
                            + "gültiges Java.");
                    continue;
                }
                Files.writeString(e.getKey(), (d.bom() ? "\uFEFF" : "") + neu, d.zeichensatz());
                geaendert.add(e.getKey());
            } catch (RuntimeException ex) {
                probleme.add(e.getKey().getFileName() + " wurde NICHT geändert: " + ex.getMessage());
            }
        }
        // 4. Neue Dateien (nie überschreiben)
        List<Path> neu = new ArrayList<>();
        for (Schritt s : neueDateien) {
            if (JavaGenerator.neueDateiSchreiben(s.datei(), s.neuerInhalt())) {
                neu.add(s.datei());
            } else {
                probleme.add(s.datei().getFileName() + " existiert inzwischen und wurde nicht überschrieben.");
            }
        }
        return new Ergebnis(geaendert, neu, sicherung, List.copyOf(plan.vorschlaege), probleme);
    }

    // ------------------------------------------------------------ Hilfen

    /** Typen eines Feldes (auch aus dem Startwert, z. B. "new ArrayList<>()"). */
    private static List<String> feldTypen(KlassenModell.Feld f, String code) {
        List<String> typen = new ArrayList<>(List.of(f.typ()));
        if (code.contains("= ")) {
            typen.add(code.substring(code.indexOf("= ")));
        }
        return typen;
    }

    /** Rückgabetyp und Parametertypen einer Methode. */
    private static List<String> methodenTypen(UmlZeilen.Methode m) {
        List<String> typen = new ArrayList<>();
        typen.add(m.rueckgabe());
        m.parameter().forEach(p -> typen.add(p.typ()));
        return typen;
    }

    /** Ermittelt die Importe, die noch fehlen (nur hinzufügen, nie entfernen). */
    private static Set<String> importe(CompilationUnit cu, List<String> typen, String paket,
            Map<String, String> bekannte) {
        Set<String> fehlend = new LinkedHashSet<>();
        for (String imp : Typen.importe(typen, paket, bekannte)) {
            String paketTeil = imp.substring(0, imp.lastIndexOf('.'));
            boolean da = false;
            for (ImportDeclaration i : cu.getImports()) {
                if (i.getNameAsString().equals(imp) || (i.isAsterisk() && i.getNameAsString().equals(paketTeil))
                        || (!i.isAsterisk() && Typen.rohTyp(i.getNameAsString()).equals(Typen.rohTyp(imp)))) {
                    da = true;
                }
            }
            if (!da) {
                fehlend.add(imp);
            }
        }
        return fehlend;
    }

    /** Signatur eines Konstruktors oder einer Methode im Code, z. B. "bezahlen(double)". */
    static String signatur(CallableDeclaration<?> c) {
        List<String> typen = new ArrayList<>();
        c.getParameters().forEach(p -> typen.add(Typen.normalisieren(
                p.getType().asString() + (p.isVarArgs() ? "..." : ""))));
        return c.getNameAsString() + "(" + String.join(",", typen) + ")";
    }

    /** Vergleicht zwei Typen ohne Leerzeichen und Paketangaben. */
    static boolean gleicherTyp(String a, String b) {
        return Typen.normalisieren(a).equals(Typen.normalisieren(b));
    }

    /**
     * Passt der Feldtyp im Code zum Diagramm? Bei Linien zählt nur: gleiche
     * Zielklasse und gleich "viele" (List, Set oder Array sind dann gleichwertig).
     */
    static boolean feldTypPasst(Feld f, VariableDeclarator v) {
        if (v == null) {
            return false;
        }
        if (gleicherTyp(v.getTypeAsString(), f.typ())) {
            return true;
        }
        if (f.istBeziehung()) {
            var ziel = CodeLeser.ziel(v.getType());
            return ziel != null && ziel.name().equals(f.zielKlasse()) && ziel.viele() == f.viele();
        }
        return false;
    }

    /**
     * NEU (Punkt 5): Record-Komponenten stehen im Kopf. Änderungen dort ändern
     * alle Aufrufer, daher gibt es hier nur Vorschläge, keine automatische Änderung.
     */
    private static void komponentenVergleichen(Plan plan, KlassenModell k,
            com.github.javaparser.ast.body.RecordDeclaration r) {
        Map<String, String> code = new LinkedHashMap<>();
        r.getParameters().forEach(p -> code.put(p.getNameAsString(), p.getType().asString()));
        for (Feld f : k.komponenten()) {
            String typ = code.remove(f.name());
            if (typ == null) {
                plan.vorschlaege.add(k.getName() + ": Komponente '" + f.name() + ": " + f.typ()
                        + "' fehlt im Record-Kopf. Bitte selbst ergänzen.");
            } else if (!gleicherTyp(typ, f.typ())) {
                plan.vorschlaege.add(k.getName() + ": Komponente '" + f.name() + "' hat im Code den Typ '"
                        + typ + "', im Diagramm '" + f.typ() + "'. Bitte selbst ändern.");
            }
        }
        code.keySet().forEach(n -> plan.vorschlaege.add(k.getName() + ": Komponente '" + n
                + "' steht nur im Code. Nicht automatisch entfernt."));
    }

    private static NodeList<ClassOrInterfaceType> schnittstellenImCode(TypeDeclaration<?> typ) {
        if (typ instanceof ClassOrInterfaceDeclaration c) {
            return c.isInterface() ? c.getExtendedTypes() : c.getImplementedTypes();
        }
        if (typ instanceof EnumDeclaration e) {
            return e.getImplementedTypes();
        }
        if (typ instanceof com.github.javaparser.ast.body.RecordDeclaration r) {
            return r.getImplementedTypes();
        }
        return new NodeList<>();
    }

    private static Art codeArt(TypeDeclaration<?> typ) {
        if (typ instanceof ClassOrInterfaceDeclaration c) {
            return c.isInterface() ? Art.SCHNITTSTELLE : Art.KLASSE;
        }
        if (typ instanceof EnumDeclaration) {
            return Art.AUFZAEHLUNG;
        }
        if (typ instanceof com.github.javaparser.ast.body.RecordDeclaration) {
            return Art.RECORD; // NEU (Punkt 5)
        }
        return null;
    }

    private static String artText(Art art) {
        return switch (art) {
            case SCHNITTSTELLE -> "Schnittstelle";
            case AUFZAEHLUNG -> "Aufzählung";
            case RECORD -> "Record";
            default -> "Klasse";
        };
    }

}