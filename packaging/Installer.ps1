# Cree l'installateur Windows dist\LanterneMC-Setup-<version>.exe
# Prerequis : avoir lance packaging\package.ps1 (dossier dist\LanterneMC) et installe Inno Setup 6.
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

if (-not (Test-Path "dist\LanterneMC\LanterneMC.exe")) {
    throw "dist\LanterneMC\LanterneMC.exe introuvable : lance d'abord packaging\package.ps1"
}

# Version lue dans LanterneMC.java (VERSION = "x.y.z")
$source = Get-Content "src\main\java\fr\lanternemc\LanterneMC.java" -Raw
if ($source -notmatch 'VERSION\s*=\s*"([^"]+)"') { throw "Version introuvable dans LanterneMC.java" }
$version = $Matches[1]

# Recherche du compilateur Inno Setup
$iscc = @(
    (Get-Command ISCC.exe -ErrorAction SilentlyContinue | ForEach-Object Source),
    "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe",
    "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
    "$env:ProgramFiles\Inno Setup 6\ISCC.exe"
) | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $iscc) { throw "Inno Setup 6 introuvable. Installe-le : winget install JRSoftware.InnoSetup" }

Write-Host "Inno Setup : $iscc"
& $iscc "/DAppVersion=$version" "packaging\installer.iss"
if ($LASTEXITCODE -ne 0) { throw "La creation de l'installateur a echoue" }

Write-Host "Installateur cree : dist\LanterneMC-Setup-$version.exe"