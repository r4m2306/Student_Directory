param([string]$Url = $env:SCHEDULER_WEB_URL)
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
if (-not $Url) { $Url = Join-Path $root "web\index.html" }
Start-Process $Url
