# Construit LanterneMC puis crée LanterneMC.exe (Java embarqué) dans dist\
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

mvn -B -q package
if ($LASTEXITCODE -ne 0) { throw "La compilation Maven a échoué" }

if (Test-Path dist) { Remove-Item dist -Recurse -Force }

jpackage `
  --type app-image `
  --name LanterneMC `
  --app-version 1.0.0 `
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