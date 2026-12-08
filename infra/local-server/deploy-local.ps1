param(
    [switch]$Build,
    [string]$ServerDir = (Join-Path $PSScriptRoot "runtime")
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path

if ($Build) {
    Push-Location $RepoRoot
    try {
        & .\gradlew.bat shadowJar --console=plain
        if ($LASTEXITCODE -ne 0) {
            throw "gradlew shadowJar failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
}

$Jar = Get-ChildItem -Path (Join-Path $RepoRoot "build\libs") -Filter "frontier-core*.jar" |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

if (-not $Jar) {
    throw "No frontier-core*.jar found in build\libs. Re-run with -Build."
}

$PluginsDir = Join-Path $ServerDir "plugins"
New-Item -ItemType Directory -Force -Path $PluginsDir | Out-Null
Copy-Item -Path $Jar.FullName -Destination (Join-Path $PluginsDir $Jar.Name) -Force
Write-Host "Deployed $($Jar.Name) -> $PluginsDir"

$Sha1File = Join-Path $RepoRoot "build\resourcepack\frontier-pack.sha1"
if (Test-Path $Sha1File) {
    $Sha1 = (Get-Content $Sha1File -Raw).Trim()
    Write-Host "Resource Pack SHA-1: $Sha1"
} else {
    Write-Host "Resource Pack SHA-1 not found. Run: python tools\pack-builder\build_pack.py"
}
