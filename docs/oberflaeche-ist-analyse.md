# Oberfläche – Ist-Analyse (Stand vor „Oberfläche 1A“)

Geprüft am 08.12.2026 mit einem unsichtbaren Test-Fenster (Node.snapshot) bei
1024×700, 1366×768 und 1920×1080. Gezählt wurden Beschriftungen, die JavaFX mit „…“ abkürzt.

## Was es gab

**Menüleiste:** Datei, Bearbeiten, Ansicht, Diagramm, Export, Code, Hilfe (ohne Alt-Buchstaben).

**Eine einzige Werkzeugleiste (HBox, 20 Teile):**
„Diagramm:“ + Auswahlliste, Rückgängig, Wiederholen, Diagramm prüfen, Neu anordnen,
Suchfeld, „Verbindungsart:“ + Auswahlliste (englische Werte wie `association`),
Umschalter „Verbinden“, Hinweistext „Strg+Z / Strg+Y / Entf“, Zoom +, −, 100 %, Einpassen,
Prozentanzeige und ein langer Hinweistext zu Mausrad und Leertaste.

**Links:** Palette mit sechs Text-Knöpfen (Klasse, Schnittstelle, Aufzählung, Record, Paket, Notiz).
Verbindungsarten gab es nur oben in der Auswahlliste.

**Rechts:** Übersichtskarte, Eigenschaften (Name, X, Y, Breite, Höhe, Abstrakt, Attribute, Methoden,
Übernehmen) und darunter das Verbindungsfeld.

**Unten:** eine Textzeile mit festem Willkommenstext.

## Gefundene Probleme

| Fensterbreite | abgeschnittene Beschriftungen |
|---------------|-------------------------------|
| 1024 px | 15 in der Werkzeugleiste (fast alle Knöpfe nur noch „…“) |
| 1366 px | 15 in der Werkzeugleiste (z. B. „Rü…“, „Diagram…“, „V…“) |
| 1920 px | 0 in der Werkzeugleiste |

Zusätzlich im Verbindungsfeld rechts: 10 Beschriftungen (z. B. „Multiplizität:“, „Übernehmen“),
sobald es angezeigt wird.

## Warum wurde abgeschnitten?

1. **HBox ohne Mindestbreiten:** Eine HBox verkleinert ihre Kinder unter die Wunschbreite,
   wenn der Platz nicht reicht. Knöpfe und Labels haben als Mindestbreite fast 0, also kürzt
   JavaFX den Text mit „…“ ab.
2. **Zu viele Teile in einer Zeile:** Die Leiste brauchte mehr als 1 366 px (erst bei 1 920 px passte alles). Auf dem Surface mit
   150–200 % Skalierung stehen nur etwa 1 280–1 370 logische Pixel zur Verfügung.
3. **Lange Hinweistexte in der Leiste:** Die Texte „Strg+Mausrad …“ und „Strg+Z / Strg+Y / Entf“
   nahmen viel Platz weg, gehören aber in Tooltips oder die Statuszeile.
4. **GridPane ohne Spaltenregeln:** Im Verbindungsfeld durfte die Beschriftungsspalte schrumpfen.
5. **Kein Überlauf:** Es gab kein „»“-Menü für Knöpfe, die nicht mehr passen.

## Bedienbarkeit

- Keine Symbole, keine Tooltips mit Tastenkürzel bei den meisten Knöpfen.
- Linien zeichnen war versteckt (Umschalttaste + Ziehen oder Umschalter „Verbinden“).
- Englische Namen der Verbindungsarten.
- Keine Rückmeldung nach dem Speichern oder Exportieren.
- Leeres Diagramm: nur ein grauer Satz, keine Startkarte.
- Keine Alt-Buchstaben (Mnemonics) in den Menüs.

## Ergebnis nach dem Umbau (Messung am 08.12.2026)

Gleiche Messung (JavaFX-Schnappschuss, Suche nach gekürzten Beschriftungen) bei 960 × 540, 1024 × 700,
1280 × 720, 1366 × 768 und 1920 × 1080, jeweils hell, dunkel, mit Einführung und mit leerem Diagramm:

- Werkzeugleiste: alle 11 Knöpfe sichtbar, nichts abgeschnitten (auch bei 960 px).
- Palette, Seitenleiste, Startkarte und Menüs: nichts abgeschnitten.
- Einzige Kürzung: der lange Tipp in der Statuszeile bei 960 px. Das ist gewollt; der volle Text steht im Tooltip.
- 960 × 540 entspricht einem Full-HD-Bildschirm mit 200 % Skalierung, 1280 × 720 mit 150 %.
  Die Skalierung selbst wurde nur über diese logischen Größen nachgestellt, nicht an einem echten Bildschirm.
