package com.rashid.umlstudio.view;

/**
 * NEU (Punkt 16): macht aus einer Ausnahme (exception) einen kurzen,
 * verständlichen Text für einen Fehlerdialog.
 */
public final class FehlerText {

    private FehlerText() {
    }

    /** z. B. "Datei nicht gefunden (NoSuchFileException)". */
    public static String kurz(Throwable t) {
        if (t == null) {
            return "Unbekannter Fehler.";
        }
        Throwable ursache = t;
        while (ursache.getCause() != null && ursache.getCause() != ursache
                && (ursache.getMessage() == null || ursache.getMessage().isBlank())) {
            ursache = ursache.getCause();
        }
        String art = ursache.getClass().getSimpleName();
        String text = ursache.getMessage();
        if (text == null || text.isBlank()) {
            return "Unerwarteter Fehler (" + art + ").";
        }
        text = text.strip();
        if (text.length() > 300) {
            text = text.substring(0, 300) + " …";
        }
        return text + " (" + art + ")";
    }
}