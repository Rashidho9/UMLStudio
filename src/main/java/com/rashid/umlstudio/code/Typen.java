package com.rashid.umlstudio.code;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Hilfen rund um Java-Typen: Standardwerte, Importe, Vergleich. */
public final class Typen {

    /** Bekannte JDK-Typen und ihr Paket, damit passende Importe entstehen. */
    private static final Map<String, String> JDK = Map.ofEntries(
            Map.entry("List", "java.util"), Map.entry("ArrayList", "java.util"),
            Map.entry("LinkedList", "java.util"), Map.entry("Set", "java.util"),
            Map.entry("HashSet", "java.util"), Map.entry("LinkedHashSet", "java.util"),
            Map.entry("TreeSet", "java.util"), Map.entry("Map", "java.util"),
            Map.entry("HashMap", "java.util"), Map.entry("LinkedHashMap", "java.util"),
            Map.entry("TreeMap", "java.util"), Map.entry("Collection", "java.util"),
            Map.entry("Optional", "java.util"), Map.entry("Queue", "java.util"),
            Map.entry("Deque", "java.util"), Map.entry("ArrayDeque", "java.util"),
            Map.entry("Iterator", "java.util"), Map.entry("UUID", "java.util"),
            Map.entry("LocalDate", "java.time"), Map.entry("LocalDateTime", "java.time"),
            Map.entry("LocalTime", "java.time"), Map.entry("Duration", "java.time"),
            Map.entry("BigDecimal", "java.math"), Map.entry("BigInteger", "java.math"));

    /** Typen, die im Code für "viele Objekte" stehen (Multiplizität *). */
    private static final Set<String> SAMMLUNGEN = Set.of("List", "ArrayList", "LinkedList",
            "Set", "HashSet", "LinkedHashSet", "TreeSet", "Collection", "Queue", "Deque",
            "ArrayDeque", "Iterable");

    private static final Set<String> SCHLUESSELWOERTER = Set.of("abstract", "assert",
            "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue",
            "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface",
            "long", "native", "new", "package", "private", "protected", "public", "return",
            "short", "static", "strictfp", "super", "switch", "synchronized", "this", "throw",
            "throws", "transient", "try", "void", "volatile", "while", "true", "false", "null");

    private static final Pattern BEZEICHNER = Pattern.compile("[\\p{L}_$][\\p{L}\\p{N}_$]*");
    private static final Pattern NAME = Pattern.compile("^[\\p{L}_$][\\p{L}\\p{N}_$]*$");

    private Typen() {
    }

    /** true, wenn der Text ein gültiger Java-Name und kein Schlüsselwort ist. */
    public static boolean istName(String text) {
        return text != null && NAME.matcher(text).matches() && !SCHLUESSELWOERTER.contains(text);
    }

    /** true für einen gültigen Paketnamen wie "com.firma.model" (leer ist erlaubt). */
    public static boolean istPaketName(String text) {
        if (text == null || text.isEmpty()) {
            return true;
        }
        for (String teil : text.split("\\.", -1)) {
            if (!istName(teil)) {
                return false;
            }
        }
        return true;
    }

    /** Standard-Rückgabewert für einen Typ, z. B. 0 für int, null für Objekte. */
    public static String standardwert(String typ) {
        if (typ == null) {
            return "null";
        }
        return switch (typ.trim()) {
            case "boolean" -> "false";
            case "int", "long", "short", "byte" -> "0";
            case "double" -> "0.0";
            case "float" -> "0.0f";
            case "char" -> "'\\0'";
            default -> "null";
        };
    }

    /**
     * Startwert für eine Sammlung, z. B. "new ArrayList<>()" für List.
     *
     * @return der Startwert oder null, wenn der Typ keine bekannte Sammlung ist
     */
    public static String sammlungStartwert(String typ) {
        String roh = rohTyp(typ);
        return switch (roh) {
            case "List", "Collection", "ArrayList" -> "new ArrayList<>()";
            case "Set", "HashSet" -> "new HashSet<>()";
            case "LinkedHashSet" -> "new LinkedHashSet<>()";
            case "Map", "HashMap" -> "new HashMap<>()";
            default -> null;
        };
    }

    /** "List<Termin>" ergibt "List", "a.b.Kunde" ergibt "Kunde". */
    public static String rohTyp(String typ) {
        if (typ == null) {
            return "";
        }
        String t = typ.trim();
        int spitz = t.indexOf('<');
        if (spitz >= 0) {
            t = t.substring(0, spitz);
        }
        t = t.replace("[]", "").replace("...", "").trim();
        int punkt = t.lastIndexOf('.');
        return punkt >= 0 ? t.substring(punkt + 1) : t;
    }

    /** true, wenn der Typ eine Sammlung wie List oder Set ist. */
    public static boolean istSammlung(String typ) {
        return SAMMLUNGEN.contains(rohTyp(typ));
    }

    /**
     * Vereinheitlicht einen Typ für Vergleiche: ohne Leerzeichen und ohne
     * Paketangaben. "java.util.List< a.Kunde >" ergibt "List<Kunde>".
     */
    public static String normalisieren(String typ) {
        if (typ == null) {
            return "";
        }
        String t = typ.replaceAll("\\s+", "");
        t = t.replaceAll("\\b([a-z_][\\w$]*\\.)+(?=[A-Za-z_$])", "");
        return t.replace("...", "[]");
    }

    /**
     * Ermittelt die nötigen Importe für die angegebenen Typtexte.
     *
     * @param typTexte     alle Typen und Startwerte einer Klasse
     * @param eigenesPaket Paket der Klasse (gleiche Pakete brauchen keinen Import)
     * @param bekannte     Klassenname -> Paket aller Klassen aus dem Diagramm
     */
    public static Set<String> importe(Iterable<String> typTexte, String eigenesPaket,
            Map<String, String> bekannte) {
        Set<String> ergebnis = new LinkedHashSet<>();
        for (String text : typTexte) {
            if (text == null) {
                continue;
            }
            Matcher m = BEZEICHNER.matcher(text);
            while (m.find()) {
                // "java.util.List" schon voll angegeben? Dann keinen Import.
                if (m.start() > 0 && text.charAt(m.start() - 1) == '.') {
                    continue;
                }
                String name = m.group();
                String paket = bekannte.containsKey(name) ? bekannte.get(name) : JDK.get(name);
                if (paket != null && !paket.isEmpty() && !paket.equals(eigenesPaket)) {
                    ergebnis.add(paket + "." + name);
                }
            }
        }
        return ergebnis;
    }

    /** Kleiner Anfangsbuchstabe: "Termin" ergibt "termin". */
    public static String kleinAnfang(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }
}