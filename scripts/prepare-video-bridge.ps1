$ErrorActionPreference = 'Stop'

$target = Join-Path $PSScriptRoot '../app/src/video/assets/MyTube-new.apk'
$source = 'https://github.com/TTCenjoyer/YT-Custom/releases/download/playstore-test-2026-11-28/MyTube-21.47.483-test.apk'
$expected = 'D0B21294071E21C40ADC2431C716BD102512DCD16B49F5AF1104E5C7592C0FA7'

New-Item -ItemType Directory -Force (Split-Path $target) | Out-Null
if (-not (Test-Path -LiteralPath $target) -or
    (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $expected) {
    Invoke-WebRequest -Uri $source -OutFile $target
}
if ((Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $expected) {
    Remove-Item -LiteralPath $target
    throw 'Pobrany APK ma nieprawidłową sumę SHA-256.'
}
Write-Output $target
