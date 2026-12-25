@echo off
if not exist out mkdir out
rem -sourcepath : javac trouve seul les autres classes du serveur
javac --release 11 -encoding UTF-8 -sourcepath src -d out src\serveur\ServeurCentral.java src\client\ClientRmi.java src\test\*.java
if errorlevel 1 (echo Erreur de compilation) else (echo Compilation reussie)
pause
