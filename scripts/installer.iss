; One-click installer for Flix: no questions, only a progress bar, per user (no admin).
; Build with scripts/build-installer.ps1, which packages the app first and passes the version.
#ifndef AppVersion
  #define AppVersion "0.0.0"
#endif

[Setup]
AppId={{6F1C3B52-8D0A-4E7B-9C41-2A5D7E90B3F8}
AppName=Flix
AppVersion={#AppVersion}
AppPublisher=Jhon David Toro
DefaultDirName={localappdata}\Flix
PrivilegesRequired=lowest
DisableProgramGroupPage=yes
DisableDirPage=yes
DisableReadyPage=yes
DisableFinishedPage=yes
DisableWelcomePage=yes
CloseApplications=yes
RestartApplications=no
WizardStyle=modern
SetupIconFile=..\app\icons\flix.ico
UninstallDisplayIcon={app}\Flix.exe
OutputDir=..\app\build\installer
OutputBaseFilename=Flix-{#AppVersion}-Setup
Compression=lzma2
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Files]
Source: "..\app\build\compose\binaries\main\app\Flix\*"; DestDir: "{app}"; Flags: recursesubdirs ignoreversion

[Icons]
Name: "{autoprograms}\Flix"; Filename: "{app}\Flix.exe"
Name: "{autodesktop}\Flix"; Filename: "{app}\Flix.exe"

[Run]
Filename: "{app}\Flix.exe"; Flags: nowait postinstall skipifsilent runasoriginaluser
