# UMLStudio als Windows-Programm (jpackage)

`jpackage` ist im JDK 21 enthalten. Es packt UMLStudio zusammen mit einer
eigenen Java-Laufzeit, sodass auf dem Zielrechner kein Java installiert sein muss.

## Ordner mit UMLStudio.exe (ohne Installation)

```powershell
powershell -ExecutionPolicy Bypass -File packaging\jpackage-windows.ps1
```

Ergebnis: `target\installer\UMLStudio\UMLStudio.exe` (den ganzen Ordner weitergeben).

## Installationsprogramm (.exe oder .msi)

Dafür braucht jpackage zusätzlich das **WiX Toolset** (https://wixtoolset.org).

```powershell
powershell -ExecutionPolicy Bypass -File packaging\jpackage-windows.ps1 -Typ exe
```

## Optionen

| Option        | Bedeutung                                         |
|---------------|---------------------------------------------------|
| `-Typ`        | `app-image` (Standard), `exe` oder `msi`          |
| `-Ziel`       | Ausgabeordner (Standard `target\installer`)       |
| `-OhneTests`  | Tests beim Bauen überspringen                     |

## Was das Skript macht

1. `mvnw -Ppaket package`: baut das JAR und kopiert alle Bibliotheken nach `target\libs`.
2. Legt JAR und Bibliotheken in `target\jpackage-eingabe`.
3. Ruft `jpackage` mit Startklasse `com.rashid.umlstudio.Launcher` auf.

Getestet: Der Typ `app-image` wurde auf dem Surface gebaut (Ordner mit
`UMLStudio.exe` entstand). Das gebaute Programm wurde dabei **nicht gestartet**.
Die Typen `exe`/`msi` wurden nicht getestet (WiX nicht installiert).