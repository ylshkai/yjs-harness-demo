param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$terminalJar = Join-Path $root "services\terminal-service\target\terminal-service-1.0.0-SNAPSHOT.jar"
$vehicleJar = Join-Path $root "services\vehicle-service\target\vehicle-service-1.0.0-SNAPSHOT.jar"

if (-not $SkipBuild -and (-not (Test-Path $terminalJar) -or -not (Test-Path $vehicleJar))) {
    Write-Host "[start] building jars..."
    if (Test-Path (Join-Path $root "mvnw.cmd")) {
        & (Join-Path $root "mvnw.cmd") -q -DskipTests package
    } else {
        mvn -q -DskipTests package
    }
}

if (-not (Test-Path $terminalJar) -or -not (Test-Path $vehicleJar)) {
    throw "jars not found; build first"
}

Write-Host "[start] terminal-service :8081"
$terminal = Start-Process -FilePath "java" -ArgumentList "-jar", $terminalJar `
    -WorkingDirectory $root -PassThru -WindowStyle Hidden
Write-Host "[start] vehicle-service  :8080"
$vehicle = Start-Process -FilePath "java" -ArgumentList "-jar", $vehicleJar `
    -WorkingDirectory $root -PassThru -WindowStyle Hidden

$deadline = (Get-Date).AddSeconds(40)
$ready = $false
while ((Get-Date) -lt $deadline) {
    try {
        $a = Invoke-WebRequest -Uri "http://127.0.0.1:8081/actuator/health" -TimeoutSec 2
        $b = Invoke-WebRequest -Uri "http://127.0.0.1:8080/actuator/health" -TimeoutSec 2
        if ($a.StatusCode -eq 200 -and $b.StatusCode -eq 200) {
            $ready = $true
            break
        }
    } catch {
        Start-Sleep -Milliseconds 800
    }
}

if (-not $ready) {
    Write-Warning "services did not become healthy in 40s"
    Write-Host "terminal pid=$($terminal.Id) vehicle pid=$($vehicle.Id)"
    exit 1
}

Write-Host "[start] ready"
Write-Host "  vehicle  http://127.0.0.1:8080/swagger-ui.html"
Write-Host "  terminal http://127.0.0.1:8081/swagger-ui.html"
Write-Host "  pids: terminal=$($terminal.Id) vehicle=$($vehicle.Id)"
Write-Host "  stop: Stop-Process -Id $($terminal.Id),$($vehicle.Id)"
