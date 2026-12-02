@REM Minimal Maven wrapper for Windows: downloads Maven named in
@REM .mvn\wrapper\maven-wrapper.properties and runs it.
@echo off
setlocal
set "BASE_DIR=%~dp0"
set "PROPS=%BASE_DIR%.mvn\wrapper\maven-wrapper.properties"
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "$url=(Get-Content '%PROPS%' | Where-Object { $_ -like 'distributionUrl=*' }).Substring(16).Trim();" ^
  "$name=[IO.Path]::GetFileNameWithoutExtension($url) -replace '-bin$','';" ^
  "$home1=if($env:MAVEN_USER_HOME){$env:MAVEN_USER_HOME}else{Join-Path $env:USERPROFILE '.m2'};" ^
  "$dist=Join-Path $home1 ('wrapper\dists\'+$name); $mvn=Join-Path $dist ($name+'\bin\mvn.cmd');" ^
  "if(-not (Test-Path $mvn)){ New-Item -ItemType Directory -Force $dist | Out-Null; $zip=Join-Path $dist 'dist.zip'; Write-Host \"mvnw: downloading $url\"; Invoke-WebRequest -UseBasicParsing $url -OutFile $zip; Expand-Archive -Force $zip $dist; Remove-Item $zip };" ^
  "Set-Content -Path (Join-Path $env:TEMP 'mvnw-path.txt') -Value $mvn"
if errorlevel 1 exit /b 1
set /p MVN_CMD=<"%TEMP%\mvnw-path.txt"
set "MAVEN_PROJECTBASEDIR=%BASE_DIR%"
call "%MVN_CMD%" %*
exit /b %ERRORLEVEL%
