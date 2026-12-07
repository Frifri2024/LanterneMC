; Installateur Windows de LanterneMC (Inno Setup 6)
; Ne pas lancer a la main : utiliser packaging\installer.ps1 (il donne la version).

#ifndef AppVersion
  #define AppVersion "1.0.0"
#endif

#define AppName "LanterneMC"
#define AppExe  "LanterneMC.exe"

[Setup]
; Identifiant unique de l'appli : NE JAMAIS LE CHANGER (sert aux mises a jour et a la desinstallation)
AppId={{F3F6737C-52F9-457D-AB1D-BF360BAE368E}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher=LanterneMC
AppPublisherURL=https://github.com/Frifri2024/LanterneMC
AppSupportURL=https://github.com/Frifri2024/LanterneMC/issues
AppUpdatesURL=https://github.com/Frifri2024/LanterneMC/releases

; Installation pour l'utilisateur seulement (pas besoin d'etre administrateur), comme Modrinth
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
DefaultDirName={autopf}\{#AppName}
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
DisableDirPage=auto
DisableReadyPage=no

; Apparence
WizardStyle=modern
WizardSizePercent=110
SetupIconFile=icon.ico
UninstallDisplayIcon={app}\{#AppExe}
UninstallDisplayName={#AppName}

; Fichier produit
OutputDir=..\dist
OutputBaseFilename={#AppName}-Setup-{#AppVersion}
Compression=lzma2/ultra64
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

; Ferme LanterneMC s'il est ouvert pendant une mise a jour
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "french"; MessagesFile: "compiler:Languages\French.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
; Tout le dossier cree par jpackage (exe + Java embarque)
Source: "..\dist\LanterneMC\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppExe}"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExe}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppExe}"; Description: "{cm:LaunchProgram,{#AppName}}"; Flags: nowait postinstall skipifsilent

[UninstallDelete]
; Les instances, mondes et skins (dossier .lanternemc) ne sont PAS supprimes : seulement l'appli
Type: filesandordirs; Name: "{app}"