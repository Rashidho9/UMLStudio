package com.rashid.umlstudio.code;

import java.util.ArrayList;
import java.util.List;

/**
 * Zwischenmodell einer Java-Klasse. Es liegt zwischen Diagramm und Code:
 * Diagramm -> KlassenModell -> Java-Code und Java-Code -> KlassenModell -> Diagramm.
 */
public final class KlassenModell {

    /** Art des Typs. */
    public enum Art { KLASSE, SCHNITTSTELLE, AUFZAEHLUNG, RECORD }

    /** NEU (Punkt 5): Komponenten eines Records = alle nicht statischen Felder. */
    public List<Feld> komponenten() {
        return felder.stream().filter(f -> !f.statisch()).toList();
    }

    /**
     * Ein Feld (field) der Klasse. Ist zielKlasse gesetzt, ist das Feld eine
     * Beziehung (Linie im Diagramm) zu dieser Klasse.
     *
     * @param umlArt     "Komposition", "Aggregation", "Assoziation" oder null (normales Attribut)
     * @param zielKlasse einfacher Name der verbundenen Klasse oder null
     * @param viele      true bei Multiplizität * (Liste), false bei 1 / 0..1
     * @param optional   true bei 0..1 (z. B. Optional im Code)
     */
    public record Feld(String sichtbarkeit, String name, String typ, String startwert,
            boolean statisch, String umlArt, String zielKlasse, boolean viele, boolean optional) {

        /** true, wenn das Feld im Diagramm eine Linie ist. */
        public boolean istBeziehung() {
            return zielKlasse != null;
        }
    }

    private final String knotenId;
    private final String paket;
    private final String name;
    private final Art art;
    private boolean abstrakt;
    private String oberklasse;
    private final List<String> schnittstellen = new ArrayList<>();
    private final List<Feld> felder = new ArrayList<>();
    private final List<UmlZeilen.Methode> methoden = new ArrayList<>();
    private final List<String> enumWerte = new ArrayList<>();
    private String alterVollerName;
    /** NEU (Punkt 4): Feldname -> Multiplizität wie im Diagramm, z. B. "1..*". */
    private final java.util.Map<String, String> multiplizitaeten = new java.util.LinkedHashMap<>();
    /** NEU (Punkt 4): Feldname -> Multiplizität der anderen Seite (nur bei einseitigen Linien). */
    private final java.util.Map<String, String> gegenseite = new java.util.LinkedHashMap<>();
    /** NEU (Punkt 4): benutzte Klassen («use»), z. B. aus Parametern oder new. */
    private final java.util.Set<String> abhaengigkeiten = new java.util.LinkedHashSet<>();

    /**
     * @param knotenId ID des Diagrammelements (oder null beim Lesen aus Code)
     * @param paket    Java-Paket, "" = Standardpaket
     * @param name     Klassenname
     * @param art      Klasse, Schnittstelle oder Aufzählung
     */
    public KlassenModell(String knotenId, String paket, String name, Art art) {
        this.knotenId = knotenId;
        this.paket = paket == null ? "" : paket;
        this.name = name;
        this.art = art;
    }

    /** Voller Name mit Paket, z. B. "com.firma.Kunde". */
    public String vollerName() {
        return paket.isEmpty() ? name : paket + "." + name;
    }

    /** Sucht ein Feld über seinen Namen. */
    public Feld feld(String feldName) {
        return felder.stream().filter(f -> f.name().equals(feldName)).findFirst().orElse(null);
    }

    /** true, wenn eine Methode mit derselben Signatur existiert. */
    public boolean hatMethode(String signatur) {
        return methoden.stream().anyMatch(m -> m.signatur().equals(signatur));
    }

    public String getKnotenId() { return knotenId; }
    public String getPaket() { return paket; }
    public String getName() { return name; }
    public Art getArt() { return art; }
    public boolean isAbstrakt() { return abstrakt; }
    public void setAbstrakt(boolean abstrakt) { this.abstrakt = abstrakt; }
    public String getOberklasse() { return oberklasse; }
    public void setOberklasse(String oberklasse) { this.oberklasse = oberklasse; }
    /** Bei Klassen: implements-Liste; bei Schnittstellen: extends-Liste. */
    public List<String> getSchnittstellen() { return schnittstellen; }
    public List<Feld> getFelder() { return felder; }
    public List<UmlZeilen.Methode> getMethoden() { return methoden; }
    public List<String> getEnumWerte() { return enumWerte; }
    /** Voller Name beim letzten Import/Erzeugen (zum Erkennen von Umbenennungen) oder null. */
    public String getAlterVollerName() { return alterVollerName; }
    /** NEU (Punkt 4): Multiplizität eines Beziehungsfelds oder null. */
    public String mult(String feldName) { return multiplizitaeten.get(feldName); }
    public void setMult(String feldName, String mult) { setzeOderEntferne(multiplizitaeten, feldName, mult); }
    /** NEU (Punkt 4): Multiplizität der anderen Seite oder null. */
    public String gegenMult(String feldName) { return gegenseite.get(feldName); }
    public void setGegenMult(String feldName, String mult) { setzeOderEntferne(gegenseite, feldName, mult); }
    public java.util.Set<String> getAbhaengigkeiten() { return abhaengigkeiten; }

    private static void setzeOderEntferne(java.util.Map<String, String> m, String k, String v) {
        if (v == null || v.isBlank()) {
            m.remove(k);
        } else {
            m.put(k, v.trim());
        }
    }
    public void setAlterVollerName(String alterVollerName) { this.alterVollerName = alterVollerName; }

    // NEU (Punkt 15): Generics, innere Klassen, Annotationen
    private String typParameter;
    private String aeussere;
    private final List<String> annotationen = new ArrayList<>();

    /** Typparameter ohne spitze Klammern, z. B. "T" oder "K, V extends Comparable<V>", sonst null. */
    public String getTypParameter() { return typParameter; }
    public void setTypParameter(String tp) { this.typParameter = tp == null || tp.isBlank() ? null : tp.trim(); }
    /** Name der äußeren Klasse bei inneren (verschachtelten) Klassen, sonst null. */
    public String getAeussere() { return aeussere; }
    public void setAeussere(String aeussere) { this.aeussere = aeussere; }
    /** Annotationen am Typ, z. B. "@Deprecated" oder "@SuppressWarnings(\"unused\")". */
    public List<String> getAnnotationen() { return annotationen; }
    /** Name mit Typparametern, z. B. "Box<T>" (so steht er im Diagramm). */
    public String anzeigeName() { return typParameter == null ? name : name + "<" + typParameter + ">"; }

    @Override
    public String toString() {
        return art + " " + vollerName();
    }
}