@echo off
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
title Zen signing key

rem Makes the key that signs every Zen release, and prepares it for GitHub Actions. Run it once.
rem Running it again keeps the existing key.

set "KEYDIR=%USERPROFILE%\.zen-keys"
set "KEY=%KEYDIR%\zen-release.p12"
set "PROPS=%KEYDIR%\signing.properties"
set "SECRET=%KEYDIR%\ZEN_KEYSTORE_BASE64.b64.txt"
set "PASSFILE=%KEYDIR%\ZEN_STORE_PASSWORD.txt"

if exist "%KEY%" (
    echo A key already exists, so it is kept: %KEY%
    goto :show
)

rem A JDK 17 first, then Android Studio's own Java, then whatever keytool is on PATH.
set "KT="
for /d %%D in ("%ProgramFiles%\Microsoft\jdk-17*" "%ProgramFiles%\Eclipse Adoptium\jdk-17*" "%ProgramFiles%\Java\jdk-17*" "%LOCALAPPDATA%\Programs\Eclipse Adoptium\jdk-17*") do (
    if not defined KT if exist "%%~fD\bin\keytool.exe" set "KT=%%~fD\bin\keytool.exe"
)
if not defined KT if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe" set "KT=%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe"
if not defined KT for /f "delims=" %%K in ('where keytool 2^>nul') do if not defined KT set "KT=%%K"
if not defined KT (
    echo ERROR: Java 17 was not found. Install it with:
    echo   winget install --id Microsoft.OpenJDK.17 --exact
    goto :fail
)

if not exist "%KEYDIR%" mkdir "%KEYDIR%"
set "ZEN_PW="
for /f %%P in ('powershell -NoProfile -Command "[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')"') do set "ZEN_PW=%%P"
if not defined ZEN_PW (
    echo ERROR: couldn't make a password.
    goto :fail
)
"%KT%" -genkeypair -keystore "%KEY%" -storetype PKCS12 -alias zen -keyalg RSA -keysize 4096 -validity 36500 -storepass:env ZEN_PW -keypass:env ZEN_PW -dname "CN=Zen, O=Arnav"
if errorlevel 1 (
    echo ERROR: keytool failed, see above.
    goto :fail
)
>"%PROPS%" echo storeFile=%KEY:\=/%
>>"%PROPS%" echo password=!ZEN_PW!
<nul >"%PASSFILE%" set /p "=!ZEN_PW!"
powershell -NoProfile -Command "[IO.File]::WriteAllText($env:SECRET, [Convert]::ToBase64String([IO.File]::ReadAllBytes($env:KEY)))"
if errorlevel 1 goto :fail
echo The key is ready.

:show
echo.
echo 1. Copy this folder to two safe places, such as a USB stick and a private cloud drive:
echo      %KEYDIR%
echo    If the key is lost, installed copies of Zen can never be updated again.
echo 2. On GitHub, open the repository's Settings, Secrets and variables, Actions.
echo    Add two repository secrets, and paste in everything from the file with the same name:
echo      ZEN_KEYSTORE_BASE64
echo      ZEN_STORE_PASSWORD
echo.
echo Never commit or share these files.
start "" explorer "%KEYDIR%"
start "" "https://github.com/Arnav-Deoghare/Serein-OS/settings/secrets/actions"
echo.
pause
exit /b 0

:fail
echo.
pause
exit /b 1
