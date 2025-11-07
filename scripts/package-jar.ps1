param()

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = (Resolve-Path (Join-Path $scriptDir "..")).Path
$buildDir = Join-Path $repoRoot "build"
$outDir = Join-Path $repoRoot "out"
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

$dependencyRoots = @(
	(Join-Path $repoRoot "lib"),
	(Join-Path $repoRoot "src/main/java/lib")
)

foreach ($root in $dependencyRoots) {
	if (-not (Test-Path $root)) {
		continue
	}
	Get-ChildItem -Path $root | ForEach-Object {
		Copy-Item -Path $_.FullName -Destination $libDir -Recurse -Force
	}
}

$jarFiles = Get-ChildItem -Path $libDir -Filter *.jar -Recurse | ForEach-Object {
	Get-RelativePathSafe -BasePath $buildDir -TargetPath $_.FullName
}

$manifestLines = @(
	"Manifest-Version: 1.0",
	"Main-Class: scheduler.ui.GuiLauncher"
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

$runPs1Path = Join-Path $buildDir "run-gui.ps1"
$runPs1Content = @"
param(
	[string]$JavaExe = "java"
)

$scriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path

& $JavaExe `
	"--module-path" "${scriptRoot}\lib\javafx" `
	"--add-modules" "javafx.controls,javafx.fxml" `
	"--enable-native-access=ALL-UNNAMED" `
	"-Djava.library.path=${scriptRoot}\lib\javafx\bin" `
	"-Dprism.order=sw" `
	"-jar" "${scriptRoot}\Scheduler-all.jar" `
	@args
"@
Set-Content -Path $runPs1Path -Value $runPs1Content -Encoding ASCII

$runBatPath = Join-Path $buildDir "run-gui.bat"
$runBatContent = @"
@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA_EXE%" set "JAVA_EXE=java"
"%JAVA_EXE%" --module-path "%SCRIPT_DIR%lib\javafx" --add-modules javafx.controls,javafx.fxml --enable-native-access=ALL-UNNAMED -Djava.library.path="%SCRIPT_DIR%lib\javafx\bin" -Dprism.order=sw -jar "%SCRIPT_DIR%Scheduler-all.jar" %*
"@
Set-Content -Path $runBatPath -Value $runBatContent -Encoding ASCII
