@echo off
title Serveur UDP 3333 (SAE 302)
chcp 65001 >nul
set JDK=C:\Program Files\Android\Android Studio\jbr\bin
cd /d "%~dp0"

echo 1) Je libere le port 3333 (ancien serveur encore ouvert ?)
powershell -NoProfile -Command "$e = Get-NetUDPEndpoint -LocalPort 3333 -ErrorAction SilentlyContinue; if ($e) { Stop-Process -Id $e.OwningProcess -Force; echo '   ancien serveur arrete' } else { echo '   port libre' }"

echo 2) Je compile le serveur
if exist classes rmdir /s /q classes
mkdir classes
"%JDK%\javac.exe" -encoding UTF-8 -d classes src\Serveur\*.java
if errorlevel 1 (
  echo ERREUR de compilation : regarde les messages ci-dessus.
  pause
  exit /b 1
)

echo 3) Je lance le serveur (ferme cette fenetre pour l'arreter)
echo.
"%JDK%\java.exe" -Dstdout.encoding=UTF-8 -cp classes Serveur.Serveur
pause
