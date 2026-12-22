@echo off
rem Starts RuneLite with this Partybase test build. Keep this file next to partybase-*-all.jar and double-click it.
setlocal enabledelayedexpansion
cd /d "%~dp0"

set "JAR="
for /f "delims=" %%F in ('dir /b /o-d "partybase-*-all.jar" 2^>nul') do if not defined JAR set "JAR=%%F"
if not defined JAR (
	echo Can't find partybase-...-all.jar next to this file.
	pause
	exit /b 1
)

call :findjava
if not defined JAVA (
	echo Java 11 is needed to run RuneLite with Partybase, and it isn't installed.
	choice /m "Install it now (Eclipse Temurin 11, about 45 MB)"
	if errorlevel 2 exit /b 1
	winget install -e --id EclipseAdoptium.Temurin.11.JRE --accept-package-agreements --accept-source-agreements
	call :findjava
)
if not defined JAVA (
	echo Java still isn't found. Install it from https://adoptium.net (version 11^), then run this again.
	pause
	exit /b 1
)

rem -ea and --developer-mode are what RuneLite needs to run a plugin build; javaw has no console window
start "" "%JAVA%" -ea -jar "%JAR%" --developer-mode
exit /b 0

:findjava
set "JAVA="
for %%V in (11 17 21) do (
	for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-%%V*" "%ProgramFiles%\Eclipse Adoptium\jre-%%V*") do (
		if not defined JAVA if exist "%%D\bin\javaw.exe" set "JAVA=%%D\bin\javaw.exe"
	)
)
exit /b 0
