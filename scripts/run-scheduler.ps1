param()

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
. (Join-Path $scriptDir "env.ps1")

$classPath = Get-ProjectClasspath -OutputDirectory $outDir

Write-Host "Classpath: $classPath"
Write-Host "Running Scheduler App..."
& java --module-path $modulePath --add-modules $modules "-Djava.library.path=$javafxLibPath\bin" --enable-native-access=javafx.graphics -cp "$classPath" scheduler.app.App
