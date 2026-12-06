# Corpus runs of one Windows host for WP-7.3 and WP-7.4 (decisions 1397, 1415, 1419, 1426, 1435).
#
# Run from a clone at a short path (C:\jur), checked out at the commit agreed for all hosts:
#
#   powershell -ExecutionPolicy Bypass -File tools\corpus\host-runs\run-host.ps1 [OutDir]
#
# (or pwsh instead of powershell). OutDir defaults to scratch\1206-99; a relative OutDir is taken from the repository
# root. Writes OutDir\results-windows\ (refuses to overwrite it) and OutDir\results-windows.tgz to bring back (packed
# even when the run stops early). Read the results on the macOS host with tools/corpus/host-runs/compare.sh.
#
# Fetches the corpus and regenerates the oracle output with the local PlantUML 1.2026.10 (PLANTUML_JAR, default
# C:\tools\plantuml-1.2026.10.jar), without font-metrics sidecars (decision 1433: sidecars are measured on the
# reference host only). Needs git, java, the py launcher and tar.exe (Windows 10 1803 or later) on the path.
#
# Stops on uncommitted changes (-AllowDirty overrides), a long repository path (-AllowLongRoot overrides), a failed
# fetch, corpus check or oracle run, and on a Maven build error. Test failures do not stop it: the font-dependent
# tests fail on a host whose fonts differ, and their evidence is the point of the run. Never runs --approve-host
# (decision 1427 item 14). Windows PowerShell 5.1 writes the Tee-Object logs as UTF-16.
param(
  [string]$OutDir = "scratch\1206-99",
  [switch]$AllowDirty,
  [switch]$AllowLongRoot
)
$ExpectedPlantUml = "1.2026.10"
$Modules = "org.hl7.fhir.uml.core", "org.hl7.fhir.uml.cli", "org.hl7.fhir.uml.conformance"

# $LASTEXITCODE keeps its old value when a command cannot be started, so each checked step resets it first.
function Reset-Exit { $global:LASTEXITCODE = -1 }
function Check([string]$What) {
  if ($LASTEXITCODE -ne 0) { throw "$What failed with exit status $LASTEXITCODE" }
}

foreach ($tool in "git", "java", "py", "tar.exe") {
  if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { throw "$tool is not on the path." }
}

$Root = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path.TrimEnd("\")
Set-Location $Root

# A precaution: the deepest paths the corpus run writes are about 250 characters below the repository root
# (target\conformance\diff\corpus\..., more in built-in mode). Java handles long paths itself; tar.exe and other
# tools may not. C:\jur is 6 characters.
if ($Root.Length -gt 8 -and -not $AllowLongRoot) {
  throw "The repository is at $Root ($($Root.Length) characters). Clone to a short path such as C:\jur, or pass -AllowLongRoot."
}

# Tracked changes anywhere, and untracked files where the build or the tools would pick them up. The output folder
# (scratch\ by default) is not ignored in every clone, so other untracked files do not count.
Reset-Exit; $tracked = @(git status --porcelain --untracked-files=no); Check "git status"
Reset-Exit; $untracked = @(git ls-files --others --exclude-standard -- pom.xml tools @Modules); Check "git ls-files"
$changes = @($tracked + $untracked | Where-Object { $_ })
if ($changes.Count -gt 0 -and -not $AllowDirty) {
  $changes | Write-Host
  throw "The work tree has changes; the results must belong to one commit. Commit, stash or remove them, or pass -AllowDirty."
}

if (-not $env:PLANTUML_JAR) { $env:PLANTUML_JAR = "C:\tools\plantuml-1.2026.10.jar" }
if (-not (Test-Path -PathType Leaf $env:PLANTUML_JAR)) {
  throw "PLANTUML_JAR $env:PLANTUML_JAR does not exist; set it to the PlantUML $ExpectedPlantUml jar."
}
# The oracle runs each diagram from its own temporary folder, so the jar path must be absolute.
$env:PLANTUML_JAR = (Resolve-Path $env:PLANTUML_JAR).Path
# PlantUML's --version exits non-zero even when it works (the oracle runner ignores the status too), so only the
# banner counts.
$pv = (& java -jar $env:PLANTUML_JAR --version 2>&1 | Out-String)
if ($pv -notmatch "PlantUML version 1\.2026\.10([^0-9]|$)") {
  throw "PlantUML $ExpectedPlantUml is needed (PLANTUML_JAR); found: $(($pv -split "`n")[0])"
}

New-Item -ItemType Directory -Force $OutDir | Out-Null
$Out = (Resolve-Path $OutDir).Path.TrimEnd("\")
$R = Join-Path $Out "results-windows"
if (Test-Path $R) { throw "$R already exists; move it away first." }
New-Item -ItemType Directory $R -ErrorAction Stop | Out-Null
"Results: $R"
$Archive = Join-Path $Out "results-windows.tgz"
$packed = $false

function Pack {
  Reset-Exit
  tar.exe -czf $Archive -C $Out "results-windows"
  if ($LASTEXITCODE -eq 0) { $script:packed = $true }
}

try {
  & {
    "commit $(git rev-parse HEAD)"
    "allow-dirty $([int][bool]$AllowDirty)"
    "git status:"
    $changes
    [System.Environment]::OSVersion.VersionString
    java -version
    py -3 --version
    .\mvnw.cmd -v
    ($pv -split "`n")[0]
  } *>&1 | Tee-Object "$R\versions.txt"
  Get-ChildItem "$env:WINDIR\Fonts", "$env:LOCALAPPDATA\Microsoft\Windows\Fonts" -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty Name | Sort-Object | Set-Content -Encoding UTF8 "$R\fonts-windows.txt"

  Reset-Exit; py -3 tools\corpus\fetch.py *>&1 | Tee-Object "$R\fetch.log"; Check "fetch.py"
  Reset-Exit; py -3 tools\corpus\fetch.py --check *>&1 | Tee-Object "$R\fetch-check.log"; Check "fetch.py --check"
  Reset-Exit; py -3 tools\oracle\run corpus --no-font-metrics *>&1 | Tee-Object "$R\oracle.log"; Check "oracle run"

  $env:UML_CORPUS_DIR = Join-Path $Root "testdata\corpus"
  $C = "org.hl7.fhir.uml.conformance\target\conformance"

  function Save-Run([string]$Mode, [string]$From) {
    $D = Join-Path $R $Mode
    # What compare_hosts.py and the per-host baseline need: the scorecards, digests and the candidate baseline.
    if ($From -eq $C) { $Dest = Join-Path $D "conformance" }
    else { $Dest = Join-Path (Join-Path $D "conformance") (Split-Path $From -Leaf) }
    New-Item -ItemType Directory $Dest -ErrorAction Stop | Out-Null
    Get-ChildItem $From -File | Copy-Item -Destination $Dest -ErrorAction Stop
    # The whole folder of this run (our SVGs, the diffs, the oracle copies, links followed so it reads on another
    # host), for a closer look at differences. Best effort.
    $Full = Join-Path $D "conformance-full.tgz"
    Reset-Exit
    tar.exe -czhf $Full -C (Split-Path $From -Parent) (Split-Path $From -Leaf)
    if ($LASTEXITCODE -ne 0) {
      Write-Warning "conformance-full.tgz for $Mode failed (exit status $LASTEXITCODE); the run goes on"
      Remove-Item -Force -ErrorAction SilentlyContinue $Full
    }
    foreach ($m in $Modules) {
      foreach ($f in "surefire-reports", "font-evidence") {
        if (Test-Path "$m\target\$f") { Move-Item "$m\target\$f" (Join-Path $D "$m-$f") -ErrorAction Stop }
      }
    }
  }

  function Merge([string]$Name, [string[]]$MergeArgs) {
    # The merge check's exit status is recorded, not fatal: 1 is itself evidence (T0/T1 differ, or coverage).
    Reset-Exit
    py -3 tools\corpus\merge_scorecards.py @MergeArgs *>&1 | Tee-Object "$R\$Name.log"
    "merge_scorecards.py exit status $LASTEXITCODE" | Tee-Object -Append "$R\$Name.log"
  }

  # Run 1: default mode (JDK font metrics, WP-7.3). `clean` so nothing of an earlier run is copied.
  Reset-Exit
  .\mvnw.cmd clean verify "-Dmaven.test.failure.ignore=true" *>&1 | Tee-Object "$R\verify-jdk.log"
  Check "mvnw verify (default mode)"
  Merge "merge-jdk" @()
  Save-Run "jdk" $C

  # Run 2: built-in font metrics (WP-7.4); writes only target\conformance\built-in-font-metrics\.
  Reset-Exit
  .\mvnw.cmd verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance "-Dconformance.builtInFontMetrics=true" `
    "-Dtest=*SuiteTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dmaven.test.failure.ignore=true" `
    *>&1 | Tee-Object "$R\verify-builtin.log"
  Check "mvnw verify (built-in font metrics)"
  Merge "merge-builtin" @("--target", "$C\built-in-font-metrics")
  Save-Run "builtin" "$C\built-in-font-metrics"

  $lines = @(Select-String -Path "$R\verify-jdk.log", "$R\verify-builtin.log" -Pattern "FONT-EVIDENCE " -SimpleMatch)
  $lines | ForEach-Object { $_.Line } | Set-Content -Encoding UTF8 "$R\font-evidence-lines.txt"
  "FONT-EVIDENCE lines: $($lines.Count)"

  Pack
  if (-not $packed) { throw "tar results-windows.tgz failed with exit status $LASTEXITCODE" }
  "Bring back $Archive"
} finally {
  if (-not $packed) {
    Write-Warning "The run stopped early; packing the partial results"
    Pack
    if ($packed) { Write-Warning "Bring back $Archive (partial)" }
  }
}
