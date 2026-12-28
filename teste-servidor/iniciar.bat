@echo off
rem Servidor de teste do REINOS. Precisa do Java 25.
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Instale o Java 25: https://adoptium.net
  pause
  exit /b 1
)
if exist paper.jar goto eula
echo Baixando o Paper...
curl -fL "https://fill-data.papermc.io/v1/objects/2279e4e07120679c8847eee24565b37494b8189b7fd9f33767a3757f2f041364/paper-26.3-273.jar" -o paper.tmp
if errorlevel 1 goto falhou
certutil -hashfile paper.tmp SHA256 | findstr /i "2279e4e07120679c8847eee24565b37494b8189b7fd9f33767a3757f2f041364" >nul
if errorlevel 1 goto falhou
move paper.tmp paper.jar >nul
:eula
findstr /b "eula=true" eula.txt >nul 2>nul
if not errorlevel 1 goto ligar
set "R="
set /p R=Aceita a EULA do Minecraft (https://aka.ms/MinecraftEULA)? Digite sim: 
if /i not "%R%"=="sim" exit /b 1
>eula.txt echo eula=true
:ligar
java -Xms2G -Xmx4G -jar paper.jar --nogui
pause
exit /b
:falhou
echo O download do Paper falhou. Tente de novo.
pause
exit /b 1
