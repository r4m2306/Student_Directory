param()

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
. (Join-Path $scriptDir "env.ps1")

$buildDir = Join-Path $repoRoot "build"
$compileScript = Join-Path $scriptDir "compile-scheduler.ps1"

if (Test-Path $buildDir) {
	Remove-Item -Path $buildDir -Recurse -Force
}
New-Item -ItemType Directory -Path $buildDir | Out-Null

& $compileScript
if ($LASTEXITCODE -ne 0) {
	exit $LASTEXITCODE
}

if (-not (Test-Path $outDir)) {
	Write-Error "Compiled output directory not found at $outDir"
	exit 1
}

function Resolve-JarExecutable {
	$names = @("jar", "jar.exe")
	foreach ($name in $names) {
		try {
			return (Get-Command $name -ErrorAction Stop).Source
		} catch {}
	}

	if ($env:JAVA_HOME) {
		foreach ($name in $names) {
			$candidate = Join-Path $env:JAVA_HOME (Join-Path "bin" $name)
			if (Test-Path $candidate) {
				return $candidate
			}
		}
	}

	try {
		$javac = Get-Command javac -ErrorAction Stop
		$javacDir = Split-Path $javac.Source -Parent
		foreach ($name in $names) {
			$candidate = Join-Path $javacDir $name
			if (Test-Path $candidate) {
				return $candidate
			}
		}
	} catch {}

	$searchRoots = @()
	if ($env:ProgramFiles) {
		$searchRoots += Join-Path $env:ProgramFiles "Java"
	}
	if (${env:ProgramFiles(x86)}) {
		$searchRoots += Join-Path ${env:ProgramFiles(x86)} "Java"
	}
	foreach ($root in $searchRoots) {
		if (-not (Test-Path $root)) {
			continue
		}
		$found = Get-ChildItem -Path $root -Recurse -ErrorAction SilentlyContinue -Filter jar.exe -File | Select-Object -First 1
		if ($found) {
			return $found.FullName
		}
	}

	throw "Could not locate the jar tool. Ensure a full JDK is installed and on PATH."
}

function Get-RelativePathSafe {
	param(
		[string]$BasePath,
		[string]$TargetPath
	)

	$separator = [System.IO.Path]::DirectorySeparatorChar
	$baseFull = [System.IO.Path]::GetFullPath($BasePath)
	if (-not $baseFull.EndsWith([string]$separator)) {
		$baseFull += $separator
	}
	$targetFull = [System.IO.Path]::GetFullPath($TargetPath)
	$baseUri = New-Object System.Uri($baseFull)
	$targetUri = New-Object System.Uri($targetFull)
	$relativeUri = $baseUri.MakeRelativeUri($targetUri)
	$relativePath = [Uri]::UnescapeDataString($relativeUri.ToString())
	return $relativePath -replace "\\", "/"
}

$jarExe = Resolve-JarExecutable
$jarPath = Join-Path $buildDir "Scheduler-all.jar"
$manifestPath = Join-Path $buildDir "MANIFEST.MF"

$libDir = Join-Path $buildDir "lib"
New-Item -ItemType Directory -Path $libDir | Out-Null

# Copy all dependencies to build/lib
# We use $srcLibDir from env.ps1
if (Test-Path $srcLibDir) {
    Get-ChildItem -Path $srcLibDir | ForEach-Object {
        Copy-Item -Path $_.FullName -Destination $libDir -Recurse -Force
    }
}

# Calculate Class-Path for Manifest (excluding JavaFX if we want to keep it separate, but here we copy everything)
# However, for the manifest, we only want the non-JavaFX jars if we are running with module-path for JavaFX.
# The run-gui.bat below uses module-path for JavaFX.
# So we should include all other jars in Class-Path.

$jarFiles = Get-ChildItem -Path $libDir -Filter *.jar -Recurse | Where-Object { $_.FullName -notlike "*javafx*" } | ForEach-Object {
	Get-RelativePathSafe -BasePath $buildDir -TargetPath $_.FullName
}

$manifestLines = @(
	"Manifest-Version: 1.0",
	"Main-Class: scheduler.app.App"
)
if ($jarFiles.Count -gt 0) {
	$manifestLines += "Class-Path: " + ($jarFiles -join " ")
}
Set-Content -Path $manifestPath -Value $manifestLines -Encoding ASCII

& $jarExe --create --file $jarPath --manifest $manifestPath -C $outDir .
if ($LASTEXITCODE -ne 0) {
	exit $LASTEXITCODE
}

Remove-Item -Path $manifestPath -Force

Write-Host "Packaged application to $jarPath"

# Create a robust run script that finds JavaFX in the lib folder
$runBatPath = Join-Path $buildDir "run-gui.bat"
$runBatContent = @"
@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA_EXE%" set "JAVA_EXE=java"

REM Find JavaFX lib directory inside the build lib folder
if exist "%SCRIPT_DIR%lib\javafx\lib" (
    set "JAVAFX_LIB=%SCRIPT_DIR%lib\javafx\lib"
    set "JAVAFX_BIN=%SCRIPT_DIR%lib\javafx\bin"
) else (
    REM Fallback if structure is flat or different
    set "JAVAFX_LIB=%SCRIPT_DIR%lib\javafx"
    set "JAVAFX_BIN=%SCRIPT_DIR%lib\javafx\bin"
)

"%JAVA_EXE%" --module-path "%JAVAFX_LIB%" --add-modules javafx.controls,javafx.fxml --enable-native-access=ALL-UNNAMED -Djava.library.path="%JAVAFX_BIN%" -Dprism.order=sw -jar "%SCRIPT_DIR%Scheduler-all.jar" %*
"@
Set-Content -Path $runBatPath -Value $runBatContent -Encoding ASCII
