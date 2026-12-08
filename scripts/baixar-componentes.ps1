# Coloca no projeto o que o build local não gera: o Java 21 (roda o Minecraft 1.21.1) e o
# renderizador LTW. Os dois vêm do APK oficial do PojavLauncher gladiolus, que é a base deste launcher.
# Rode uma vez antes do primeiro build (os arquivos ficam fora do git, são grandes).
$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot
$tmp = Join-Path $env:TEMP 'pokedragon-pojav-oficial'
$apk = Join-Path $tmp 'PojavLauncher.apk'
New-Item -ItemType Directory -Force $tmp | Out-Null
if (-not (Test-Path $apk)) {
    Write-Host 'Baixando o APK oficial do PojavLauncher gladiolus (~150 MB)...'
    Invoke-WebRequest 'https://github.com/PojavLauncherTeam/PojavLauncher/releases/download/gladiolus/PojavLauncher.apk' -OutFile $apk
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($apk)
try {
    foreach ($e in $zip.Entries) {
        if ($e.FullName -like 'assets/components/jre-21/*') {
            $dest = Join-Path $raiz "app_pojavlauncher/src/main/$($e.FullName)"
        } elseif ($e.FullName -like 'lib/*/libltw.so') {
            $dest = Join-Path $raiz "app_pojavlauncher/src/main/jniLibs/$($e.FullName.Substring(4))"
        } else { continue }
        New-Item -ItemType Directory -Force (Split-Path $dest) | Out-Null
        [IO.Compression.ZipFileExtensions]::ExtractToFile($e, $dest, $true)
        Write-Host "ok  $($e.FullName)"
    }
} finally { $zip.Dispose() }
