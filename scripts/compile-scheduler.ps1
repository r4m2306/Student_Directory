param()

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
. (Join-Path $scriptDir "env.ps1")

$sources = Get-ChildItem -Recurse -Filter *.java -Path (Join-Path $repoRoot "src/main/java")
if ($sources.Count -eq 0) {
    Write-Error "No sources found"
    exit 1
}

if (-not (Test-Path $outDir)) {
    New-Item -ItemType Directory -Path $outDir | Out-Null
}

$classPath = Get-ProjectClasspath

Write-Host "Compiling..."
if ($classPath) {
    javac --release 21 -d $outDir --module-path $modulePath --add-modules $modules -cp $classPath @($sources.FullName)
} else {
    javac --release 21 -d $outDir --module-path $modulePath --add-modules $modules @($sources.FullName)
}

# Copy resources
$resourcesPath = Join-Path $repoRoot "src/main/resources"
if (Test-Path $resourcesPath) {
    Write-Host "Copying resources..."
    Copy-Item -Path (Join-Path $resourcesPath '*') -Destination $outDir -Recurse -Force
}
