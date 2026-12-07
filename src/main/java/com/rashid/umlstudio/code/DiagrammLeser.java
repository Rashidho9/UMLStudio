package com.rashid.umlstudio.code;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.VerbindungsDaten;

/**
 * Richtung UML -> Code, Teil 1: liest das Klassendiagramm und baut daraus
 * {@link KlassenModell}-Objekte. Linien werden dabei zu Feldern übersetzt:
 * <ul>
 * <li>Vererbung: extends</li>
 * <li>Realisierung: implements</li>
 * <li>Assoziation/Aggregation/Komposition: Feld in der Klasse am navigierbaren Ende,
 *     bei Multiplizität * als {@code List<...>}</li>
 * </ul>
 */
public final class DiagrammLeser {

    /** Voller Klassenname beim letzten Import/Erzeugen (stabile Zuordnung). */
    public static final String JAVA_KLASSE = "javaKlasse";
    /** Oberklasse, die nicht im Diagramm liegt, z. B. "JFrame". */
    public static final String JAVA_EXTENDS = "javaExtends";
    /** NEU (Punkt 15): Merkmal "innere Klasse von ..." (wird nicht als eigene Datei erzeugt). */
    public static final String JAVA_INNERE = "javaInnere";
    /** NEU (Punkt 15): Annotationen am Typ, z. B. ["@Deprecated"]. */
    public static final String JAVA_ANNOTATIONEN = "javaAnnotationen";
    /** NEU (Punkt 15): Name mit Typparametern, z. B. "Box<T>" oder "Paar<K, V>". */
    private static final java.util.regex.Pattern GENERISCH =
            java.util.regex.Pattern.compile("^([A-Za-z_$][A-Za-z0-9_$]*)\\s*<(.+)>$");
    /** NEU (Punkt 15): Aufzählungswert, optional mit Argumenten, z. B. ROT("#f00"). */
    private static final java.util.regex.Pattern ENUM_WERT =
            java.util.regex.Pattern.compile("^([A-Za-z_$][A-Za-z0-9_$]*)\\s*(\\(.*\\))?$");
    /** Schnittstellen, die nicht im Diagramm liegen, z. B. ["Serializable"]. */
    public static final String JAVA_IMPLEMENTS = "javaImplements";

    /** Ergebnis: gelesene Klassen, Fehler (Klasse übersprungen) und Hinweise. */
    public record Ergebnis(List<KlassenModell> klassen, List<String> fehler, List<String> hinweise) {

        /** Klassenname -> Paket, für Importe. */
        public Map<String, String> paketeNachName() {
            Map<String, String> m = new LinkedHashMap<>();
            for (KlassenModell k : klassen) {
                m.putIfAbsent(k.getName(), k.getPaket());
            }
            return m;
        }

        /** Sucht eine Klasse über den einfachen Namen. */
        public KlassenModell klasse(String name) {
            return klassen.stream().filter(k -> k.getName().equals(name)).findFirst().orElse(null);
        }
    }

    private DiagrammLeser() {
    }

    /**
     * Liest alle Klassen, Schnittstellen und Aufzählungen des Diagramms.
     *
     * @param basisPaket optionales Paket vor allen Paketen, z. B. "com.rashid" ("" = keins)
     */
    public static Ergebnis lesen(Diagram diagram, String basisPaket) {
        List<String> fehler = new ArrayList<>();
        List<String> hinweise = new ArrayList<>();
        Map<String, KlassenModell> nachKnoten = new LinkedHashMap<>();
        Set<String> vergeben = new HashSet<>();
        String basis = basisPaket == null ? "" : basisPaket.trim();
        if (!Typen.istPaketName(basis)) {
            fehler.add("Basispaket '" + basis + "' ist kein gültiger Paketname.");
            return new Ergebnis(List.of(), fehler, hinweise);
        }

        // 1. Elemente -> Klassen
        for (Node n : diagram.getNodes()) {
            KlassenModell.Art art = art(n.getKind());
            if (art == null) {
                continue; // Pakete und Notizen werden nicht zu Klassen
            }
            String name = n.getName().trim();
            if (n.getProps().get(JAVA_INNERE) != null) {
                // NEU (Punkt 15): innere Klasse – steht im Code der äußeren Klasse
                hinweise.add("'" + name + "' ist eine innere Klasse und wird nicht als eigene Datei "
                        + "erzeugt oder abgeglichen.");
                continue;
            }
            String typParameter = null;
            java.util.regex.Matcher gm = GENERISCH.matcher(name);
            if (gm.matches()) { // NEU (Punkt 15): Box<T>
                name = gm.group(1);
                typParameter = gm.group(2).trim();
            }
            if (!Typen.istName(name)) {
                fehler.add("'" + name + "' ist kein gültiger Java-Klassenname (keine Leerzeichen, "
                        + "nicht mit Ziffer beginnen). Wurde übersprungen.");
                continue;
            }
            String paket = paket(diagram, n, basis);
            if (!Typen.istPaketName(paket)) {
                fehler.add("Paket '" + paket + "' von '" + name + "' ist ungültig. Wurde übersprungen.");
                continue;
            }
            KlassenModell k = new KlassenModell(n.getId(), paket, name, art);
            if (!vergeben.add(k.vollerName())) {
                fehler.add("Die Klasse '" + k.vollerName() + "' gibt es zweimal. Die zweite wurde übersprungen.");
                continue;
            }
            k.setAbstrakt(KlassenInhalt.istAbstrakt(n));
            if (typParameter != null && art == KlassenModell.Art.AUFZAEHLUNG) {
                hinweise.add(name + ": Aufzählungen können keine Typparameter haben, <" + typParameter
                        + "> wird ignoriert.");
            } else {
                k.setTypParameter(typParameter);
            }
            if (n.getProps().get(JAVA_ANNOTATIONEN) instanceof List<?> annos) {
                annos.forEach(a -> k.getAnnotationen().add(String.valueOf(a)));
            }
            Object alt = n.getProps().get(JAVA_KLASSE);
            k.setAlterVollerName(alt == null ? null : String.valueOf(alt));
            inhaltLesen(n, k, hinweise);
            nachKnoten.put(n.getId(), k);
        }

        // 2. Verbindungen -> extends, implements, Felder
        for (Edge e : diagram.getEdges()) {
            KlassenModell quelle = nachKnoten.get(e.getSourceId());
            KlassenModell ziel = nachKnoten.get(e.getTargetId());
            if (quelle == null || ziel == null) {
                continue;
            }
            switch (e.getKind()) {
                case "generalization" -> vererbung(quelle, ziel, hinweise);
                case "realization" -> realisierung(quelle, ziel, hinweise);
                case "association", "aggregation", "composition" -> beziehung(e, quelle, ziel, hinweise);
                default -> {
                    // Abhängigkeit und Notizverbindung erzeugen keinen Code.
                }
            }
        }

        // 3. Oberklassen und Schnittstellen außerhalb des Diagramms (aus dem Import)
        for (Node n : diagram.getNodes()) {
            KlassenModell k = nachKnoten.get(n.getId());
            if (k == null) {
                continue;
            }
            Object ext = n.getProps().get(JAVA_EXTENDS);
            if (ext != null && k.getOberklasse() == null && k.getArt() == KlassenModell.Art.KLASSE) {
                k.setOberklasse(String.valueOf(ext));
            }
            if (n.getProps().get(JAVA_IMPLEMENTS) instanceof List<?> liste) {
                for (Object s : liste) {
                    String typ = String.valueOf(s);
                    if (!k.getSchnittstellen().contains(typ)) {
                        k.getSchnittstellen().add(typ);
                    }
                }
            }
        }
        return new Ergebnis(List.copyOf(nachKnoten.values()), fehler, hinweise);
    }

    /** NEU (Punkt 15): "OFFEN" oder "ROT(\"#f00\")" ist ein Wert, "farbe: String" nicht. */
    static boolean istEnumWert(String zeile) {
        java.util.regex.Matcher m = ENUM_WERT.matcher(zeile);
        if (!m.matches() || !Typen.istName(m.group(1))) {
            return false;
        }
        return m.group(2) != null || !zeile.contains(":");
    }

    /** Name eines Aufzählungswerts ohne Argumente: ROT("#f00") -> ROT. */
    public static String enumName(String wert) {
        int i = wert.indexOf('(');
        return (i < 0 ? wert : wert.substring(0, i)).trim();
    }

    /** Elementart -> Art im Code, null bei Paket oder Notiz. */
    static KlassenModell.Art art(String kind) {
        if (kind == null) {
            return null;
        }
        return switch (kind) {
            case "class" -> KlassenModell.Art.KLASSE;
            case "interface" -> KlassenModell.Art.SCHNITTSTELLE;
            case "enum" -> KlassenModell.Art.AUFZAEHLUNG;
            case "record" -> KlassenModell.Art.RECORD; // NEU (Punkt 5)
            default -> null;
        };
    }

    /** Paket aus den umgebenden Paket-Elementen, z. B. model in shop ergibt "shop.model". */
    static String paket(Diagram d, Node n, String basis) {
        List<String> teile = new ArrayList<>();
        String parentId = n.getParentId();
        Set<String> gesehen = new HashSet<>(); // Schutz vor kaputten Zyklen
        while (parentId != null && gesehen.add(parentId)) {
            Node eltern = d.node(parentId).orElse(null);
            if (eltern == null) {
                break;
            }
            if ("package".equals(eltern.getKind()) && !eltern.getName().isBlank()) {
                teile.add(0, eltern.getName().trim());
            }
            parentId = eltern.getParentId();
        }
        if (!basis.isEmpty()) {
            teile.add(0, basis);
        }
        return String.join(".", teile);
    }

    private static void inhaltLesen(Node n, KlassenModell k, List<String> hinweise) {
        for (String zeile : KlassenInhalt.attribute(n)) {
            // Bei Aufzählungen ist eine Zeile ohne ":" ein Wert, z. B. "OFFEN".
            String ohneZeichen = zeile.replaceFirst("^[+\\-#~]\\s*", "").trim();
            // GEÄNDERT (Punkt 15): auch Werte mit Argumenten, z. B. ROT("#f00")
            if (k.getArt() == KlassenModell.Art.AUFZAEHLUNG && istEnumWert(ohneZeichen)) {
                k.getEnumWerte().add(ohneZeichen);
                continue;
            }
            UmlZeilen.Attribut a = UmlZeilen.attribut(zeile);
            if (a == null) {
                hinweise.add(k.getName() + ": Attribut '" + zeile + "' nicht verstanden, übersprungen.");
                continue;
            }
            String typ = a.typ();
            if (typ == null) {
                typ = "Object";
                hinweise.add(k.getName() + ": Attribut '" + a.name() + "' hat keinen Typ, Object wird verwendet.");
            }
            if (k.feld(a.name()) != null) {
                hinweise.add(k.getName() + ": Attribut '" + a.name() + "' doppelt, nur das erste zählt.");
                continue;
            }
            k.getFelder().add(new KlassenModell.Feld(a.sichtbarkeit(), a.name(), typ,
                    a.startwert(), a.statisch(), null, null, false, false));
        }
        for (String zeile : KlassenInhalt.methoden(n)) {
            String falsch = UmlPruefung.methodeFehler(zeile); // NEU (Punkt 2)
            if (falsch != null) {
                hinweise.add(k.getName() + ": Methode '" + zeile.trim() + "' übersprungen – " + falsch);
                continue;
            }
            UmlZeilen.Methode m = UmlZeilen.methode(zeile);
            if (m == null) {
                hinweise.add(k.getName() + ": Methode '" + zeile + "' nicht verstanden, übersprungen.");
                continue;
            }
            if (k.hatMethode(m.signatur())) {
                hinweise.add(k.getName() + ": Methode '" + m.signatur() + "' doppelt, nur die erste zählt.");
                continue;
            }
            if (k.getArt() == KlassenModell.Art.RECORD && m.parameter().isEmpty()
                    && k.feld(m.name()) != null && !k.feld(m.name()).statisch()) {
                // NEU (Punkt 5): betrag() gibt es im Record automatisch
                hinweise.add(k.getName() + ": '" + m.name() + "()' erzeugt Java bei Records automatisch.");
                continue;
            }
            k.getMethoden().add(m);
        }
    }

    private static void vererbung(KlassenModell kind, KlassenModell eltern, List<String> hinweise) {
        if (kind.getArt() == KlassenModell.Art.KLASSE && eltern.getArt() == KlassenModell.Art.KLASSE) {
            if (kind.getOberklasse() != null) {
                hinweise.add(kind.getName() + ": Java erlaubt nur eine Oberklasse. '"
                        + eltern.getName() + "' wird ignoriert.");
            } else {
                kind.setOberklasse(eltern.getName());
            }
        } else if (kind.getArt() == KlassenModell.Art.SCHNITTSTELLE
                && eltern.getArt() == KlassenModell.Art.SCHNITTSTELLE) {
            kind.getSchnittstellen().add(eltern.getName()); // interface A extends B
        } else if (kind.getArt() == KlassenModell.Art.RECORD) {
            hinweise.add(kind.getName() + ": Records können nicht erben. Die Vererbung nach '"
                    + eltern.getName() + "' wird ignoriert (Realisierung einer Schnittstelle geht).");
        } else {
            hinweise.add("Vererbung von '" + kind.getName() + "' nach '" + eltern.getName()
                    + "' passt nicht zusammen (z. B. Klasse erbt von Schnittstelle). Bitte Realisierung verwenden.");
        }
    }

    private static void realisierung(KlassenModell klasse, KlassenModell schnittstelle, List<String> hinweise) {
        if (klasse.getArt() != KlassenModell.Art.SCHNITTSTELLE
                && schnittstelle.getArt() == KlassenModell.Art.SCHNITTSTELLE) {
            klasse.getSchnittstellen().add(schnittstelle.getName());
        } else {
            hinweise.add("Realisierung von '" + klasse.getName() + "' nach '" + schnittstelle.getName()
                    + "': Das Ziel muss eine Schnittstelle sein.");
        }
    }

    private static void beziehung(Edge e, KlassenModell quelle, KlassenModell ziel, List<String> hinweise) {
        String art = switch (e.getKind()) {
            case "composition" -> "Komposition";
            case "aggregation" -> "Aggregation";
            default -> "Assoziation";
        };
        boolean hin = VerbindungsDaten.zumZielNavigierbar(e);
        boolean zurueck = VerbindungsDaten.zurQuelleNavigierbar(e);
        if (hin) {
            feldHinzufuegen(quelle, ziel, VerbindungsDaten.multZiel(e),
                    VerbindungsDaten.rolleZiel(e), art, zurueck ? null : VerbindungsDaten.multQuelle(e), hinweise);
        }
        if (zurueck) {
            // Die Rückrichtung ist nie das "Ganze", daher immer Assoziation.
            feldHinzufuegen(ziel, quelle, VerbindungsDaten.multQuelle(e),
                    VerbindungsDaten.rolleQuelle(e), "Assoziation", hin ? null : VerbindungsDaten.multZiel(e),
                    hinweise);
        }
    }

    /** Legt das Feld für ein navigierbares Ende an. */
    private static void feldHinzufuegen(KlassenModell besitzer, KlassenModell ziel, String mult,
            String rolle, String art, String gegen, List<String> hinweise) {
        java.util.Set<String> namenVorher = new HashSet<>();
        besitzer.getFelder().forEach(f -> { if (f.istBeziehung()) namenVorher.add(f.name()); });
        feldAnlegen(besitzer, ziel, mult, rolle, art, hinweise);
        // NEU (Punkt 4): Multiplizitäten merken, damit "1..*" im Code erhalten bleibt
        for (KlassenModell.Feld f : besitzer.getFelder()) {
            if (f.istBeziehung() && f.zielKlasse().equals(ziel.getName()) && !namenVorher.contains(f.name())) {
                besitzer.setMult(f.name(), mult);
                besitzer.setGegenMult(f.name(), gegen);
            }
        }
    }

    private static void feldAnlegen(KlassenModell besitzer, KlassenModell ziel, String mult,
            String rolle, String art, List<String> hinweise) {
        boolean viele = VerbindungsDaten.istViele(mult);
        boolean optional = mult != null && mult.trim().startsWith("0") && !viele;

        // NEU (Punkt 1): Steht dieselbe Beziehung schon als Attribut im Kasten
        // (z. B. "- kunde: Kunde"), wird daraus EIN Feld statt "kunde" und "kunde2".
        int doppelt = doppeltesAttribut(besitzer, ziel.getName(), rolle, viele);
        if (doppelt >= 0) {
            KlassenModell.Feld alt = besitzer.getFelder().get(doppelt);
            boolean vieleAlt = Typen.istSammlung(alt.typ()) || alt.typ().trim().endsWith("[]");
            String start = alt.startwert();
            if (start == null && vieleAlt) {
                start = Typen.sammlungStartwert(alt.typ());
            }
            besitzer.getFelder().set(doppelt, new KlassenModell.Feld(alt.sichtbarkeit(), alt.name(), alt.typ(),
                    start, false, art, ziel.getName(), vieleAlt, optional));
            hinweise.add(besitzer.getName() + ": Das Attribut '" + alt.name() + "' und die Linie zu '"
                    + ziel.getName() + "' beschreiben dasselbe. Es wird nur EIN Feld erzeugt. "
                    + "Tipp: Lösche das Attribut im Kasten, die Linie reicht.");
            return;
        }
        String name = rolle;
        if (name == null || name.isBlank()) {
            name = viele ? Typen.kleinAnfang(ziel.getName()) + "Liste" : Typen.kleinAnfang(ziel.getName());
            String basis = name;
            int nr = 2;
            while (besitzer.feld(name) != null) {
                name = basis + nr++;
            }
        } else if (besitzer.feld(name) != null) {
            hinweise.add(besitzer.getName() + ": Feld '" + name
                    + "' gibt es schon. Die Linie zu '" + ziel.getName() + "' wird nicht als Feld erzeugt.");
            return;
        }
        String typ = viele ? "List<" + ziel.getName() + ">" : ziel.getName();
        String start = viele ? "new ArrayList<>()" : null;
        besitzer.getFelder().add(new KlassenModell.Feld("-", name, typ, start, false,
                art, ziel.getName(), viele, optional));
    }

    /**
     * NEU (Punkt 1): Sucht ein normales Attribut, das dieselbe Beziehung beschreibt.
     * Mit Rolle zählt nur ein Attribut mit genau diesem Namen; ohne Rolle eines,
     * dessen Typ die Zielklasse ist (bei "viele" auch List/Set/Array davon).
     *
     * @return Position in der Feldliste oder -1
     */
    static int doppeltesAttribut(KlassenModell besitzer, String zielName, String rolle, boolean viele) {
        List<KlassenModell.Feld> felder = besitzer.getFelder();
        for (int i = 0; i < felder.size(); i++) {
            KlassenModell.Feld f = felder.get(i);
            if (f.istBeziehung() || f.statisch()) {
                continue;
            }
            boolean namePasst = rolle == null || rolle.isBlank() || rolle.trim().equals(f.name());
            if (namePasst && typBeschreibt(f.typ(), zielName)) {
                return i;
            }
        }
        return -1;
    }

    /** true, wenn der Typ die Klasse selbst oder eine Sammlung/ein Array davon ist. */
    static boolean typBeschreibt(String typ, String zielName) {
        if (typ == null) {
            return false;
        }
        String t = Typen.normalisieren(typ);
        if (t.equals(zielName) || t.equals(zielName + "[]") || t.equals("Optional<" + zielName + ">")) {
            return true;
        }
        return Typen.istSammlung(t) && t.endsWith("<" + zielName + ">");
    }
}