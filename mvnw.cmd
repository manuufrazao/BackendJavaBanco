@echo off
setlocal
set "MAVEN_VERSION=3.9.9"
set "MAVEN_ROOT=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%"
set "MAVEN_HOME=%MAVEN_ROOT%\apache-maven-%MAVEN_VERSION%"

if not exist "%MAVEN_HOME%\bin\mvn.cmd" goto downloadMaven
goto runMaven

:downloadMaven
echo Baixando Maven %MAVEN_VERSION% para o perfil local...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $directory = Join-Path $env:USERPROFILE '.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%'; $archive = Join-Path $env:TEMP 'apache-maven-%MAVEN_VERSION%-bin.zip'; New-Item -ItemType Directory -Force -Path $directory | Out-Null; Invoke-WebRequest -Uri 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile $archive; Expand-Archive -LiteralPath $archive -DestinationPath $directory -Force; Remove-Item -LiteralPath $archive -Force"
if errorlevel 1 exit /b %ERRORLEVEL%

:runMaven
call "%MAVEN_HOME%\bin\mvn.cmd" -f "%~dp0pom.xml" %*
exit /b %ERRORLEVEL%
