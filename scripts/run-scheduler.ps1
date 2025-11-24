param()

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = Resolve-Path (Join-Path $scriptDir "..")

$outPath = Join-Path $repoRoot "out"
$libPath = Join-Path $repoRoot "src/main/java/lib"

# JavaFX Setup
$javafxLocations = @()

if ($env:JAVAFX_HOME) {
    $candidate = Join-Path $env:JAVAFX_HOME "lib"
    if (Test-Path $candidate) {
        $javafxLocations += (Resolve-Path $candidate).Path
    }
}

$repoCandidate = Join-Path $repoRoot "lib/javafx"
if (Test-Path $repoCandidate) {
    $javafxLocations += (Resolve-Path $repoCandidate).Path
}

$embeddedCandidate = Join-Path $repoRoot "src/main/java/lib/javafx"
if (Test-Path $embeddedCandidate) {
    $javafxLocations += (Resolve-Path $embeddedCandidate).Path
}

if ($javafxLocations.Count -eq 0) {
    Write-Error "JavaFX SDK not found."
    exit 1
}

$modulePath = $javafxLocations -join ';'
$modules = "javafx.controls,javafx.fxml"

# Classpath (SQLite + Output)
$classPath = $outPath
if (Test-Path $libPath) {
    $jars = Get-ChildItem -Path $libPath -Filter *.jar
    if ($jars.Count -gt 0) {
        $classPath += ";" + ($jars.FullName -join ';')
    }
}

Write-Host "Running Scheduler App..."
& java --module-path $modulePath --add-modules $modules "-Djava.library.path=$($javafxLocations[0])\bin" --enable-native-access=javafx.graphics -cp $classPath scheduler.app.App
