package com.rashid.umlstudio.view;

import javafx.scene.input.KeyCode;

/**
 * NEU (Punkt 14): Ordnet Tastendrücke einem Befehl zu – ohne Fenster und ohne
 * JavaFX-Ereignis. So lässt sich die Tastenbelegung mit JUnit testen.
 * UmlStudioApp fragt hier nur nach, WELCHER Befehl gemeint ist, und führt ihn aus.
 */
public final class TastenBelegung {

    /** Alle Befehle, die über die Tastatur ausgelöst werden. */
    public enum Befehl {
        KEINER, VERSCHIEBEN_AN, LOESCHEN, WEITERSUCHEN, SUCHEN, ABBRECHEN,
        KOPIEREN, AUSSCHNEIDEN, EINFUEGEN, DUPLIZIEREN, ALLE_AUSWAEHLEN,
        RUECKGAENGIG, WIEDERHOLEN, ZOOM_PLUS, ZOOM_MINUS, ZOOM_EINPASSEN, ZOOM_100
    }

    private TastenBelegung() {
    }

    /**
     * @param taste    gedrückte Taste
     * @param strg     Strg gedrückt
     * @param umschalt Umschalttaste gedrückt
     * @param alt      Alt gedrückt
     * @param meta     Meta/Windows-Taste gedrückt
     * @param textfeld ein Textfeld hat gerade den Fokus
     * @return der gemeinte Befehl oder KEINER
     */
    public static Befehl befehl(KeyCode taste, boolean strg, boolean umschalt,
            boolean alt, boolean meta, boolean textfeld) {
        if (taste == null) {
            return Befehl.KEINER;
        }
        // Leertaste: Ansicht verschieben (nicht beim Tippen)
        if (taste == KeyCode.SPACE && !strg && !alt && !meta) {
            return textfeld ? Befehl.KEINER : Befehl.VERSCHIEBEN_AN;
        }
        // Rücktaste löscht die Auswahl (nicht beim Tippen)
        if (taste == KeyCode.BACK_SPACE && !strg && !alt && !meta && !umschalt) {
            return textfeld ? Befehl.KEINER : Befehl.LOESCHEN;
        }
        // NEU (Oberfläche 1A): Esc beendet das Linienwerkzeug (nicht beim Tippen)
        if (taste == KeyCode.ESCAPE && !strg && !alt && !meta && !umschalt) {
            return textfeld ? Befehl.KEINER : Befehl.ABBRECHEN;
        }
        if (taste == KeyCode.F3) {
            return Befehl.WEITERSUCHEN;
        }
        // Ab hier nur Strg-Kombinationen
        if (!strg || alt || meta) {
            return Befehl.KEINER;
        }
        if (taste == KeyCode.F && !umschalt) {
            return Befehl.SUCHEN;
        }
        if (!textfeld && !umschalt) {
            switch (taste) {
                case C: return Befehl.KOPIEREN;
                case X: return Befehl.AUSSCHNEIDEN;
                case V: return Befehl.EINFUEGEN;
                case D: return Befehl.DUPLIZIEREN;
                case A: return Befehl.ALLE_AUSWAEHLEN;
                default: break;
            }
        }
        return switch (taste) {
            case Z -> umschalt ? Befehl.WIEDERHOLEN : Befehl.RUECKGAENGIG;
            case Y -> Befehl.WIEDERHOLEN;
            case PLUS, ADD, EQUALS -> Befehl.ZOOM_PLUS;
            case MINUS, SUBTRACT -> Befehl.ZOOM_MINUS;
            case DIGIT0, NUMPAD0 -> Befehl.ZOOM_EINPASSEN;
            case DIGIT1, NUMPAD1 -> Befehl.ZOOM_100;
            default -> Befehl.KEINER;
        };
    }
}