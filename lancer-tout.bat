@echo off
rem Compile le projet, puis lance le serveur central, les 3 agents et l'interface Web, chacun dans sa fenetre
cd /d "%~dp0"

if not exist serveur\out mkdir serveur\out
javac --release 11 -encoding UTF-8 -sourcepath serveur\src -d serveur\out serveur\src\serveur\ServeurCentral.java serveur\src\client\ClientRmi.java
if errorlevel 1 goto erreur
if not exist agents\out mkdir agents\out
javac --release 11 -encoding UTF-8 -d agents\out agents\src\agent\*.java
if errorlevel 1 goto erreur

start "SERVEUR CENTRAL" /d serveur cmd /k java -cp out serveur.ServeurCentral config/serveur.properties
timeout /t 3 >nul
for %%i in (1 2 3) do start "AGENT %%i" /d agents cmd /k java -cp out agent.AgentSerre config/serre%%i.properties

where npm >nul 2>nul
if errorlevel 1 goto sansnode
start "INTERFACE WEB" /d interface-web cmd /k "npm install && npm run dev -- --open"
exit /b

:sansnode
echo Interface Web non lancee : installer Node.js 22.12 ou plus recent (https://nodejs.org)
pause
exit /b

:erreur
echo Erreur de compilation. Verifier que le JDK 11 ou plus recent est installe : javac -version
pause
