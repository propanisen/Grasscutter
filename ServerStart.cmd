@echo off
rem Start the server from this directory. Needs Java 21 and a running MongoDB.
cd /d "%~dp0"
java -Xms2g -Xmx6g -jar "grasscutter-7.2.0.jar" %*
pause
