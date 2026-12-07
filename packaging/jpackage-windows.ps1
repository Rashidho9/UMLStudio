<#
  Punkt 11: Baut UMLStudio als Windows-Programm mit jpackage (im JDK 21 enthalten).

  Aufruf im Projektordner (PowerShell):
      powershell -ExecutionPolicy Bypass -File packaging\jpackage-windows.ps1
      powershell -ExecutionPolicy Bypass -File packaging\jpackage-windows.ps1 -Typ exe

  -Typ app-image  (Standard) Ordner mit UMLStudio.exe, ohne Installation. Braucht nichts extra.
  -Typ exe / msi  Installationsprogramm. Braucht zusätzlich das WiX Toolset (wixtoolset.org).
  -Ziel           Ausgabeordner (Standard: target\installer)
  -OhneTests      Tests beim Bauen überspringen
#>
param(
    [ValidateSet('app-image', 'exe', 'msi')]
    [string]$Typ = 'app-image',
    [string]$Ziel = '',
    [switch]$OhneTests
)
$ErrorActionPreference = 'Stop'
$projekt = Split-Path -Parent $PSScriptRoot
Set-Location $projekt

# Version aus der pom.xml lesen (z. B. 1.0.0)
[xml]$pom = Get-Content (Join-Path $projekt 'pom.xml')
$version = $pom.project.version -replace '-SNAPSHOT', ''
if ([string]::IsNullOrEmpty($Ziel)) { $Ziel = Join-Path $projekt 'target\installer' }

# 1. JAR und Bibliotheken bauen
$mvnArgs = @('-B', '-ntp', '-Ppaket', 'package')
if ($OhneTests) { $mvnArgs += '-DskipTests' }
& (Join-Path $projekt 'mvnw.cmd') @mvnArgs
if ($LASTEXITCODE -ne 0) { throw 'Maven-Build fehlgeschlagen.' }

# 2. Eingabeordner für jpackage: unser JAR + alle Bibliotheken
$eingabe = Join-Path $projekt 'target\jpackage-eingabe'
if (Test-Path $eingabe) { Remove-Item -Recurse -Force $eingabe }
New-Item -ItemType Directory $eingabe | Out-Null
$jar = Get-ChildItem (Join-Path $projekt 'target') -Filter 'umlstudio-*.jar' | Select-Object -First 1
Copy-Item $jar.FullName $eingabe
Copy-Item (Join-Path $projekt 'target\libs\*.jar') $eingabe

# 3. jpackage
$jpArgs = @(
    '--type', $Typ,
    '--name', 'UMLStudio',
    '--app-version', $version,
    '--vendor', 'Rashid Hosseini',
    '--description', 'UML-Klassendiagramme mit Java-Code-Abgleich',
    '--input', $eingabe,
    '--main-jar', $jar.Name,
    '--main-class', 'com.rashid.umlstudio.Launcher',
    '--dest', $Ziel
)
if ($Typ -ne 'app-image') {
    $jpArgs += @('--win-menu', '--win-shortcut', '--win-dir-chooser')
}
& jpackage @jpArgs
if ($LASTEXITCODE -ne 0) { throw 'jpackage fehlgeschlagen.' }
Write-Host "Fertig: $Ziel"