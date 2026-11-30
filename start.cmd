@echo off
rem Starts RuneLite on your friend's server. Starts nothing else. See README.txt.
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found. Install Java 21 ^(see README.txt^), then run this again.
  pause
  exit /b 1
)
java -version 2>&1 | findstr /r /c:"version \"2[1-9]" /c:"version \"[3-9][0-9]" >nul
if errorlevel 1 (
  echo This needs Java 21 or newer. The Java that was found is:
  java -version
  echo Install Java 21 ^(see README.txt^), then run this again.
  pause
  exit /b 1
)
rem RuneLite and RSProx keep everything in the "home" folder here, not in your own RuneLite.
if not exist "%~dp0home" mkdir "%~dp0home"
rem The server's own RuneLite plugins (plugins\: "TSPS League Tasks", the task list, and
rem "TSPS Companion", the kill tracker): RuneLite loads the jars in
rem home\.rlcustom\sideloaded-plugins when it starts.
if exist "%~dp0plugins\*.jar" (
  if not exist "%~dp0home\.rlcustom\sideloaded-plugins" mkdir "%~dp0home\.rlcustom\sideloaded-plugins"
  copy /y "%~dp0plugins\*.jar" "%~dp0home\.rlcustom\sideloaded-plugins\" >nul
)
set JAVA_TOOL_OPTIONS=-Duser.home="%~dp0home"
java -cp "rsprox\lib\*;launch\classes" FriendLaunch
if errorlevel 1 pause
