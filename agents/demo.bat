@echo off
start "SERVEUR TEST" cmd /k java -cp out test.ServeurTest
timeout /t 2 >nul
for %%i in (1 2 3) do start "AGENT %%i" cmd /k java -cp out agent.AgentSerre config/serre%%i.properties
