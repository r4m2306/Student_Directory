$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = Resolve-Path (Join-Path $scriptDir "..")
$outDir = Join-Path $repoRoot "out"
$srcLibDir = Join-Path $repoRoot "src/main/java/lib"

# Determine path separator based on OS
$pathSep = if ($IsWindows) { ';' } else { ':' }

# JavaFX Resolution
$javafxLocations = @()
if ($env:JAVAFX_HOME) {
    $candidate = Join-Path $env:JAVAFX_HOME "lib"
    if (Test-Path $candidate) { $javafxLocations += (Resolve-Path $candidate).Path }
}
$repoCandidate = Join-Path $repoRoot "lib/javafx"
if (Test-Path $repoCandidate) { $javafxLocations += (Resolve-Path $repoCandidate).Path }
$embeddedCandidate = Join-Path $srcLibDir "javafx"
if (Test-Path $embeddedCandidate) { $javafxLocations += (Resolve-Path $embeddedCandidate).Path }

if ($javafxLocations.Count -eq 0) {
    Write-Error "JavaFX SDK not found. Set JAVAFX_HOME or place SDK in lib/javafx."
    exit 1
}
$javafxLibPath = $javafxLocations[0]
$modulePath = $javafxLocations -join $pathSep
$modules = "javafx.controls,javafx.fxml"

# Classpath Resolution (Non-JavaFX JARs)
function Get-ProjectClasspath {
    param([string]$OutputDirectory)
    $cp = @()
    if ($OutputDirectory) { $cp += $OutputDirectory }
    
    if (Test-Path $srcLibDir) {
        $jars = Get-ChildItem -Path $srcLibDir -Filter *.jar -Recurse | Where-Object { $_.DirectoryName -notlike "*javafx*" }
        if ($jars) { $cp += $jars.FullName }
    }
    return ($cp -join $pathSep)
}
