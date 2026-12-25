@echo off
rem Le serveur et au moins un agent doivent deja tourner
java -cp out client.ClientRmi localhost 1099 admin admin123
pause
