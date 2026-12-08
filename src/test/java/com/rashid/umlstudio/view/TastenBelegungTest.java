package com.rashid.umlstudio.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.rashid.umlstudio.view.TastenBelegung.Befehl;

import javafx.scene.input.KeyCode;

/** Punkt 14: Tastenbelegung ohne Fenster testen. */
class TastenBelegungTest {

    private static Befehl strg(KeyCode k) {
        return TastenBelegung.befehl(k, true, false, false, false, false);
    }

    @Test
    void ablageTastenNurOhneTextfeld() {
        assertEquals(Befehl.KOPIEREN, strg(KeyCode.C));
        assertEquals(Befehl.AUSSCHNEIDEN, strg(KeyCode.X));
        assertEquals(Befehl.EINFUEGEN, strg(KeyCode.V));
        assertEquals(Befehl.DUPLIZIEREN, strg(KeyCode.D));
        assertEquals(Befehl.ALLE_AUSWAEHLEN, strg(KeyCode.A));
        // Im Textfeld gehört Strg+C dem Textfeld
        assertEquals(Befehl.KEINER,
                TastenBelegung.befehl(KeyCode.C, true, false, false, false, true));
    }

    @Test
    void undoUndRedo() {
        assertEquals(Befehl.RUECKGAENGIG, strg(KeyCode.Z));
        assertEquals(Befehl.WIEDERHOLEN, strg(KeyCode.Y));
        assertEquals(Befehl.WIEDERHOLEN,
                TastenBelegung.befehl(KeyCode.Z, true, true, false, false, false));
        // Undo geht auch, wenn ein Textfeld den Fokus hat (bisheriges Verhalten)
        assertEquals(Befehl.RUECKGAENGIG,
                TastenBelegung.befehl(KeyCode.Z, true, false, false, false, true));
    }

    @Test
    void zoomTasten() {
        assertEquals(Befehl.ZOOM_PLUS, strg(KeyCode.PLUS));
        assertEquals(Befehl.ZOOM_PLUS, strg(KeyCode.EQUALS));
        assertEquals(Befehl.ZOOM_MINUS, strg(KeyCode.SUBTRACT));
        assertEquals(Befehl.ZOOM_EINPASSEN, strg(KeyCode.DIGIT0));
        assertEquals(Befehl.ZOOM_100, strg(KeyCode.NUMPAD1));
    }

    @Test
    void ohneStrgKeineKombination() {
        assertEquals(Befehl.KEINER,
                TastenBelegung.befehl(KeyCode.Z, false, false, false, false, false));
        assertEquals(Befehl.KEINER,
                TastenBelegung.befehl(KeyCode.C, true, false, true, false, false));
    }

    @Test
    void leertasteRuecktasteUndSuche() {
        assertEquals(Befehl.VERSCHIEBEN_AN,
                TastenBelegung.befehl(KeyCode.SPACE, false, false, false, false, false));
        assertEquals(Befehl.KEINER,
                TastenBelegung.befehl(KeyCode.SPACE, false, false, false, false, true));
        assertEquals(Befehl.LOESCHEN,
                TastenBelegung.befehl(KeyCode.BACK_SPACE, false, false, false, false, false));
        assertEquals(Befehl.KEINER,
                TastenBelegung.befehl(KeyCode.BACK_SPACE, false, false, false, false, true));
        assertEquals(Befehl.WEITERSUCHEN,
                TastenBelegung.befehl(KeyCode.F3, false, false, false, false, true));
        assertEquals(Befehl.SUCHEN, strg(KeyCode.F));
        // Oberfläche 1A: Esc beendet das Linienwerkzeug, aber nicht im Textfeld
        assertEquals(Befehl.ABBRECHEN,
                TastenBelegung.befehl(KeyCode.ESCAPE, false, false, false, false, false));
        assertEquals(Befehl.KEINER,
                TastenBelegung.befehl(KeyCode.ESCAPE, false, false, false, false, true));
        assertEquals(Befehl.KEINER, TastenBelegung.befehl(null, true, false, false, false, false));
    }
}