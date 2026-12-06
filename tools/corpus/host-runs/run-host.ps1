# Corpus runs of one Windows host for WP-7.3 and WP-7.4 (decisions 1397, 1415, 1419, 1426, 1435).
#
# Run from a clone at a short path (C:\jur), checked out at the commit agreed for all hosts:
#
#   powershell -ExecutionPolicy Bypass -File tools\corpus\host-runs\run-host.ps1 [OutDir]   # default scratch\1206-99
#
# (or pwsh instead of powershell). Writes OutDir\results-windows\ (refuses to overwrite it) and
# OutDir\results-windows.tgz to bring back. Read the results on the macOS host with tools/corpus/host-runs/compare.sh.
#
# Fetches the corpus and regenerates the oracle output with the local PlantUML 1.2026.10 (PLANTUML_JAR, default
# C:\tools\plantuml-1.2026.10.jar), without font-metrics sidecars (decision 1433: sidecars are measured on the
# reference host only). Needs tar.exe (Windows 10 1803 or later).
#
# Stops on a dirty work tree (-AllowDirty overrides), a long repository path (-AllowLongRoot overrides), a failed
# fetch, corpus check or oracle run, and on a Maven build error. Test failures do not stop it: the font-dependent
# tests fail on a host whose fonts differ, and their evidence is the point of the run. Never runs --approve-host
# (decision 1427 item 14). Windows PowerShell 5.1 writes the Tee-Object logs as UTF-16.
param(
  [string]$OutDir = "scratch\1206-99",
  [switch]$AllowDirty,
  [switch]$AllowLongRoot
)
$ExpectedPlantUml = "1.2026.10"
function Check([string]$What) {
  if ($LASTEXITCODE -ne 0) { throw "$What failed with exit status $LASTEXITCODE" }
}

$Root = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path.TrimEnd("\")
Set-Location $Root

# The deepest paths the corpus run writes are about 250 characters below the repository root
# (target\conformance\diff\corpus\...), so the root must stay under about 10 characters (tools/oracle/README.md).
if ($Root.Length -gt 10 -and -not $AllowLongRoot) {
  throw "The repository is at $Root ($($Root.Length) characters). Clone to a short path such as C:\jur, or pass -AllowLongRoot."
}

$dirty = git status --porcelain --untracked-files=no; Check "git status"
if ($dirty -and -not $AllowDirty) {
  $dirty | Write-Host
  throw "The work tree has uncommitted changes; the results must belong to one commit. Commit or stash them, or pass -AllowDirty."
}
if (-not (Get-Command tar.exe -ErrorAction SilentlyContinue)) { throw "tar.exe is needed (Windows 10 1803 or later)." }

if (-not $env:PLANTUML_JAR) { $env:PLANTUML_JAR = "C:\tools\plantuml-1.2026.10.jar" }
if (-not (Test-Path $env:PLANTUML_JAR)) { throw "PLANTUML_JAR $env:PLANTUML_JAR does not exist; set it to the PlantUML $ExpectedPlantUml jar." }
$pv = (& java -jar $env:PLANTUML_JAR -version 2>&1 | Out-String)
if ($pv -notmatch "(^|[^0-9.])$([regex]::Escape($ExpectedPlantUml))([^0-9.]|$)") {
  throw "PlantUML $ExpectedPlantUml is needed (PLANTUML_JAR); found: $(($pv -split "`n")[0])"
}

New-Item -ItemType Directory -Force $OutDir | Out-Null
$Out = (Resolve-Path $OutDir).Path.TrimEnd("\")
$R = Join-Path $Out "results-windows"
if (Test-Path $R) { throw "$R already exists; move it away first." }
New-Item -ItemType Directory $R -ErrorAction Stop | Out-Null
"Results: $R"

& {
  "commit $(git rev-parse HEAD)"
  "dirty $([int][bool]$AllowDirty)"
  [System.Environment]::OSVersion.VersionString
  java -version
  py -3 --version
  .\mvnw.cmd -v
  ($pv -split "`n")[0]
} *>&1 | Tee-Object "$R\versions.txt"
Check "version probe"
Get-ChildItem "$env:WINDIR\Fonts", "$env:LOCALAPPDATA\Microsoft\Windows\Fonts" -ErrorAction SilentlyContinue |
  Select-Object -ExpandProperty Name | Sort-Object | Set-Content "$R\fonts-windows.txt"

py -3 tools\corpus\fetch.py *>&1 | Tee-Object "$R\fetch.log"; Check "fetch.py"
py -3 tools\corpus\fetch.py --check *>&1 | Tee-Object "$R\fetch-check.log"; Check "fetch.py --check"
py -3 tools\oracle\run corpus --no-font-metrics *>&1 | Tee-Object "$R\oracle.log"; Check "oracle run"

$env:UML_CORPUS_DIR = Join-Path $Root "testdata\corpus"
$C = "org.hl7.fhir.uml.conformance\target\conformance"
$Modules = "org.hl7.fhir.uml.core", "org.hl7.fhir.uml.cli", "org.hl7.fhir.uml.conformance"

function Save-Run([string]$Mode, [string]$From) {
  $D = Join-Path $R $Mode
  New-Item -ItemType Directory (Join-Path $D "conformance") -ErrorAction Stop | Out-Null
  # What compare_hosts.py and the per-host baseline need: the scorecards, digests and the candidate baseline.
  Get-ChildItem $C -File | Copy-Item -Destination (Join-Path $D "conformance") -ErrorAction Stop
  if ($From -ne $C) {
    $Sub = Join-Path (Join-Path $D "conformance") (Split-Path $From -Leaf)
    New-Item -ItemType Directory $Sub -ErrorAction Stop | Out-Null
    Get-ChildItem $From -File | Copy-Item -Destination $Sub -ErrorAction Stop
  }
  # The whole folder of this run (our SVGs, the diffs, the oracle copies), for a closer look (best effort).
  tar.exe -czf (Join-Path $D "conformance-full.tgz") -C (Split-Path $From -Parent) (Split-Path $From -Leaf)
  if ($LASTEXITCODE -ne 0) { Write-Warning "conformance-full.tgz failed (exit status $LASTEXITCODE); the run goes on" }
  foreach ($m in $Modules) {
    foreach ($f in "surefire-reports", "font-evidence") {
      if (Test-Path "$m\target\$f") { Move-Item "$m\target\$f" (Join-Path $D "$m-$f") -ErrorAction Stop }
    }
  }
}

function Merge([string]$Log, [string[]]$MergeArgs) {
  # The merge check's exit status is recorded, not fatal: 1 is itself evidence (T0/T1 differ, or coverage).
  py -3 tools\corpus\merge_scorecards.py @MergeArgs *>&1 | Tee-Object "$R\$Log"
  "merge_scorecards.py exit status $LASTEXITCODE" | Tee-Object "$R\$Log-status.txt"
}

# Run 1: default mode (JDK font metrics, WP-7.3). `clean` so nothing of an earlier run is copied.
.\mvnw.cmd clean verify "-Dmaven.test.failure.ignore=true" *>&1 | Tee-Object "$R\verify-jdk.log"
Check "mvnw verify (default mode)"
Merge "merge-jdk.log" @()
Save-Run "jdk" $C

# Run 2: built-in font metrics (WP-7.4); writes only target\conformance\built-in-font-metrics\.
.\mvnw.cmd verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance "-Dconformance.builtInFontMetrics=true" `
  "-Dtest=*SuiteTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dmaven.test.failure.ignore=true" `
  *>&1 | Tee-Object "$R\verify-builtin.log"
Check "mvnw verify (built-in font metrics)"
Merge "merge-builtin.log" @("--target", "$C\built-in-font-metrics")
Save-Run "builtin" "$C\built-in-font-metrics"

$lines = Select-String -Path "$R\verify-jdk.log", "$R\verify-builtin.log" -Pattern "FONT-EVIDENCE " -SimpleMatch
$lines | ForEach-Object { $_.Line } | Set-Content "$R\font-evidence-lines.txt"
"FONT-EVIDENCE lines: $(@($lines).Count)"

tar.exe -czf (Join-Path $Out "results-windows.tgz") -C $Out "results-windows"; Check "tar results-windows.tgz"
"Bring back $(Join-Path $Out 'results-windows.tgz')"
