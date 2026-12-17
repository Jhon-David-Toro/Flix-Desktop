# Builds the one-click installer: packages the app, then wraps it with Inno Setup.
# Needs JDK 17+ and Inno Setup 6. Run from the project root: powershell -File scripts/build-installer.ps1
$ErrorActionPreference = "Stop"
$version = (Select-String -Path app/build.gradle.kts -Pattern 'packageVersion = "(.+)"').Matches[0].Groups[1].Value
& ./gradlew.bat :app:createDistributable
if ($LASTEXITCODE -ne 0) { throw "Packaging failed" }
$iscc = Join-Path $env:LOCALAPPDATA "Programs\Inno Setup 6\ISCC.exe"
& $iscc "/DAppVersion=$version" scripts/installer.iss
if ($LASTEXITCODE -ne 0) { throw "Installer build failed" }
Write-Host "Installer ready in app\build\installer\Flix-$version-Setup.exe"
