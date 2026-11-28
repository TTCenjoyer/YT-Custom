$ErrorActionPreference = 'Stop'

$target = Join-Path $PSScriptRoot '../app/src/music/assets/MyTube-Music-new.apk'
$source = 'https://github.com/TTCenjoyer/YT-Custom/releases/download/playstore-test-2026-11-28/MyTube-Music-9.47.52-test.apk'
$expected = '28B3541AF0AD8507962FE7116C6E3AAEDBDB89BD8B9A5529C1CD57018990F9D7'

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
