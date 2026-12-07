param(
    [string]$Java = 'java',
    [string]$Maven = 'mvn',
    [string]$Ffmpeg = 'ffmpeg'
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
Push-Location $projectRoot
try {
    & $Maven -B clean verify 2>&1 | Tee-Object demo/build.log
    if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed' }
    $captureDir = Join-Path ([IO.Path]::GetTempPath()) ('booking-frames-' + [guid]::NewGuid())
    & $Java demo/Walkthrough.java $captureDir
    if ($LASTEXITCODE -ne 0) { throw 'Demonstration failed' }
    & $Ffmpeg -y -framerate 5 -i "$captureDir/frame-%05d.png" -c:v libx264 -pix_fmt yuv420p -movflags +faststart demo/walkthrough.mp4
    if ($LASTEXITCODE -ne 0) { throw 'Video encoding failed' }
    Write-Output "Video: $projectRoot/demo/walkthrough.mp4"
    Write-Output "Captured frames remain in: $captureDir"
} finally { Pop-Location }
