$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

Write-Host "== 1. Scope gate: editing pom.xml must be blocked =="
'{"tool_name":"Write","tool_input":{"file_path":"pom.xml"}}' | python harness/guard.py
$guardExit = $LASTEXITCODE
Write-Host "guard exit=$guardExit (expected 2)"
if ($guardExit -ne 2) { throw "scope gate did not block pom.xml" }

Write-Host "`n== 2. Scope gate: editing a vehicle API file is allowed =="
'{"tool_name":"Write","tool_input":{"file_path":"services/vehicle-service/src/main/java/com/sealevel/iov/vehicle/api/VehicleView.java"}}' | python harness/guard.py
$allowExit = $LASTEXITCODE
Write-Host "guard exit=$allowExit (expected 0)"
if ($allowExit -ne 0) { throw "scope gate blocked an allowed path" }

Write-Host "`n== 3. Evidence gate: missing evidence must be blocked =="
$latest = Join-Path $root ".harness\latest.json"
$backup = Join-Path $root ".harness\latest.json.demo-bak"
if (Test-Path $latest) { Move-Item -Force $latest $backup }
'{}' | python harness/evidence.py
$evidenceExit = $LASTEXITCODE
if (Test-Path $backup) { Move-Item -Force $backup $latest }
Write-Host "evidence exit=$evidenceExit (expected 2)"
if ($evidenceExit -ne 2) { throw "evidence gate did not block missing evidence" }

Write-Host "`nDEMO FAILURES OK: scope and evidence gates are real."
