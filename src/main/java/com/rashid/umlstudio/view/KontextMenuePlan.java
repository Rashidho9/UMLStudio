package com.rashid.umlstudio.view;

import java.util.ArrayList;
import java.util.List;

import com.rashid.umlstudio.model.Edge;
import com.rashid.umlstudio.model.KlassenInhalt;
import com.rashid.umlstudio.model.Node;
import com.rashid.umlstudio.model.catalog.NodeKind;

/**
 * Punkt 3: Welche Einträge das Kontextmenü (Rechtsklick) zeigt. Reine Logik
 * ohne JavaFX; DiagramView baut daraus die MenuItems.
 */
public final class KontextMenuePlan {

    /** Was ein Eintrag auslöst. */
    public enum Aktion { NEU_ELEMENT, LOESCHEN, ABSTRAKT, EINPASSEN, NEU_ANORDNEN, HILFE, TRENNER,
        KOPIEREN, DUPLIZIEREN, EINFUEGEN, LINKS, OBEN, MITTE_SENKRECHT, MITTE_WAAGRECHT }

    /**
     * Ein Menüeintrag.
     *
     * @param art bei NEU_ELEMENT die Elementart (z. B. "class"), sonst null
     */
    public record Eintrag(String text, Aktion aktion, String art) {
    }

    private KontextMenuePlan() {
    }

    /**
     * @param arten     Elementarten des Diagrammtyps (für „Neue … hier“)
     * @param element   angeklicktes Element oder null
     * @param kante     angeklickte Linie oder null
     */
    public static List<Eintrag> eintraege(List<NodeKind> arten, Node element, Edge kante) {
        return eintraege(arten, element, kante, element == null ? 0 : 1);
    }

    /**
     * NEU (Punkt 8): wie oben, mit der Anzahl ausgewählter Elemente
     * (ab 2 gibt es „Ausrichten“).
     */
    public static List<Eintrag> eintraege(List<NodeKind> arten, Node element, Edge kante, int auswahl) {
        List<Eintrag> liste = new ArrayList<>();
        if (element != null && auswahl > 1) {
            liste.add(new Eintrag(auswahl + " Elemente löschen (Entf)", Aktion.LOESCHEN, null));
            liste.add(new Eintrag("Kopieren (Strg+C)", Aktion.KOPIEREN, null));
            liste.add(new Eintrag("Duplizieren (Strg+D)", Aktion.DUPLIZIEREN, null));
            liste.add(new Eintrag("", Aktion.TRENNER, null));
            liste.add(new Eintrag("Links ausrichten", Aktion.LINKS, null));
            liste.add(new Eintrag("Oben ausrichten", Aktion.OBEN, null));
            liste.add(new Eintrag("Senkrecht mittig", Aktion.MITTE_SENKRECHT, null));
            liste.add(new Eintrag("Waagrecht mittig", Aktion.MITTE_WAAGRECHT, null));
        } else if (element != null) {
            liste.add(new Eintrag("„" + element.getName() + "“ löschen (Entf)", Aktion.LOESCHEN, null));
            liste.add(new Eintrag("Kopieren (Strg+C)", Aktion.KOPIEREN, null));
            liste.add(new Eintrag("Duplizieren (Strg+D)", Aktion.DUPLIZIEREN, null));
            if (KlassenInhalt.unterstuetzt(element) && "class".equals(element.getKind())) {
                liste.add(new Eintrag(KlassenInhalt.istAbstrakt(element) ? "Nicht mehr abstrakt"
                        : "Abstrakt machen", Aktion.ABSTRAKT, null));
            }
        } else if (kante != null) {
            liste.add(new Eintrag("Linie löschen (Entf)", Aktion.LOESCHEN, null));
        } else {
            for (NodeKind k : arten) {
                liste.add(new Eintrag("Neu hier: " + k.label(), Aktion.NEU_ELEMENT, k.id()));
            }
            liste.add(new Eintrag("Einfügen hier (Strg+V)", Aktion.EINFUEGEN, null));
            liste.add(new Eintrag("", Aktion.TRENNER, null));
            liste.add(new Eintrag("Ganzes Diagramm einpassen (Strg+0)", Aktion.EINPASSEN, null));
            liste.add(new Eintrag("Neu anordnen (Strg+L)", Aktion.NEU_ANORDNEN, null));
        }
        liste.add(new Eintrag("", Aktion.TRENNER, null));
        liste.add(new Eintrag("Hilfe (F1)", Aktion.HILFE, null));
        return liste;
    }
}