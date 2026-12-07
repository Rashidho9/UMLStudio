package com.rashid.umlstudio.controller;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.rashid.umlstudio.model.Diagram;
import com.rashid.umlstudio.model.Project;
import com.rashid.umlstudio.model.catalog.Catalog;

/**
 * Punkt 7: Ein geöffnetes Projekt mit mehreren Diagrammen. Jedes Diagramm hat
 * einen eigenen Controller (eigenes Rückgängig). Ohne JavaFX, daher testbar.
 */
public final class ProjektSitzung {

    private final Project projekt;
    private final Map<Diagram, DocumentController> controller = new IdentityHashMap<>();
    private int aktuell;
    /** Zählt Änderungen an der Diagrammliste (neu, umbenennen, löschen). */
    private long strukturVersion;
    /** Summe der Versionen gelöschter Diagramme, damit die Gesamtversion nie kleiner wird. */
    private long geloeschteVersionen;

    public ProjektSitzung(Project projekt) {
        this.projekt = projekt;
        if (projekt.getDiagrams().isEmpty()) {
            projekt.addDiagram(Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, "Klassendiagramm"));
        }
    }

    public Project getProjekt() {
        return projekt;
    }

    /** Controller des aktuellen Diagramms (wird bei Bedarf angelegt). */
    public DocumentController controller() {
        return controllerVon(projekt.getDiagrams().get(aktuell));
    }

    private DocumentController controllerVon(Diagram d) {
        return controller.computeIfAbsent(d, DocumentController::new);
    }

    public int getAktuell() {
        return aktuell;
    }

    /** Namen aller Diagramme in Reihenfolge. */
    public List<String> namen() {
        List<String> n = new ArrayList<>();
        projekt.getDiagrams().forEach(d -> n.add(d.getName()));
        return n;
    }

    /** Wechselt zum Diagramm an der Position. @return true bei Wechsel */
    public boolean wechseln(int index) {
        if (index < 0 || index >= projekt.getDiagrams().size() || index == aktuell) {
            return false;
        }
        aktuell = index;
        return true;
    }

    /** Legt ein neues, leeres Klassendiagramm an und wechselt dorthin. */
    public Diagram neuesDiagramm(String name) {
        String n = name == null || name.isBlank() ? freierName() : name.trim();
        Diagram d = Catalog.neuesDiagramm(Catalog.KLASSENDIAGRAMM, n);
        projekt.addDiagram(d);
        aktuell = projekt.getDiagrams().size() - 1;
        strukturVersion++;
        return d;
    }

    /** Benennt das aktuelle Diagramm um. @return Fehlermeldung oder null */
    public String umbenennen(String name) {
        if (name == null || name.isBlank()) {
            return "Der Name darf nicht leer sein.";
        }
        Diagram d = projekt.getDiagrams().get(aktuell);
        if (d.getName().equals(name.trim())) {
            return null;
        }
        d.setName(name.trim());
        strukturVersion++;
        return null;
    }

    /** Löscht das aktuelle Diagramm (nicht das letzte). @return Fehlermeldung oder null */
    public String loeschen() {
        if (projekt.getDiagrams().size() <= 1) {
            return "Das letzte Diagramm kann nicht gelöscht werden.";
        }
        Diagram d = projekt.getDiagrams().get(aktuell);
        DocumentController c = controller.remove(d);
        if (c != null) {
            geloeschteVersionen += c.getVersion();
        }
        projekt.removeDiagram(d.getId());
        aktuell = Math.max(0, aktuell - 1);
        strukturVersion++;
        return null;
    }

    /** Gesamtversion für „geändert?“ und Autosave: wächst bei jeder Änderung. */
    public long gesamtVersion() {
        long summe = strukturVersion + geloeschteVersionen;
        for (DocumentController c : controller.values()) {
            summe += c.getVersion();
        }
        return summe;
    }

    /** Vorschlag für einen freien Namen, z. B. "Diagramm 2". */
    public String freierName() {
        List<String> vorhanden = namen();
        for (int i = projekt.getDiagrams().size() + 1; ; i++) {
            String n = "Diagramm " + i;
            if (!vorhanden.contains(n)) {
                return n;
            }
        }
    }
}