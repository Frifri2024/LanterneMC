# Construit LanterneMC puis crée LanterneMC.exe (Java embarqué) dans dist\
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$jar = "target\app\LanterneMC.jar"

# 1) Compilation : mvn si installé, sinon on utilise le jar compilé par IntelliJ
if (Get-Command mvn -ErrorAction SilentlyContinue) {
  mvn -B -q package
  if ($LASTEXITCODE -ne 0) { throw "La compilation Maven a échoué" }
} elseif (Test-Path $jar) {
  Write-Host "mvn introuvable : utilisation de $jar (pense à relancer 'package' dans IntelliJ après tes modifs)"
} else {
  throw "Lance d'abord Maven > Lifecycle > package dans IntelliJ"
}

# 2) Trouver jpackage (PATH, JAVA_HOME ou JDK téléchargés par IntelliJ)
$jpackage = (Get-Command jpackage -ErrorAction SilentlyContinue).Source
if (-not $jpackage -and $env:JAVA_HOME) {
  $candidate = Join-Path $env:JAVA_HOME "bin\jpackage.exe"
  if (Test-Path $candidate) { $jpackage = $candidate }
}
if (-not $jpackage) {
  $jpackage = Get-ChildItem "$env:USERPROFILE\.jdks\*\bin\jpackage.exe" -ErrorAction SilentlyContinue |
          Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $jpackage) { throw "jpackage introuvable : installe un JDK 21 (pas un JRE)" }
Write-Host "jpackage : $jpackage"

# 3) Création de l'application
if (Test-Path dist) { Remove-Item dist -Recurse -Force }

& $jpackage `
  --type app-image `
  --name LanterneMC `
  --app-version 1.1.0 `
  --vendor "LanterneMC" `
  --input target\app `
  --main-jar LanterneMC.jar `
  --main-class fr.lanternemc.LanterneMC `
  --icon packaging\icon.ico `
  --dest dist `
  --add-modules java.desktop,java.logging,java.net.http,jdk.crypto.ec,java.management,jdk.management,jdk.unsupported `
  --jlink-options "--strip-debug --no-man-pages --no-header-files"
if ($LASTEXITCODE -ne 0) { throw "jpackage a échoué" }

Write-Host "Application créée : dist\LanterneMC\LanterneMC.exe"