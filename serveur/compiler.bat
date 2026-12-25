@echo off
if not exist out mkdir out
javac --release 11 -encoding UTF-8 -d out src\serveur\*.java src\client\*.java src\test\*.java
if errorlevel 1 (echo Erreur de compilation) else (echo Compilation reussie)
pause
