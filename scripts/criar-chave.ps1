# Cria a chave que assina o APK final do PokeDragon Mobile (rodar uma vez só).
# A senha é digitada aqui e fica só neste PC, no keystore.properties (que não vai pro git).
# GUARDE UMA CÓPIA da pasta da chave: sem ela, quem já instalou não consegue atualizar o app.
# Uso: .\criar-chave.ps1            (pede a senha)
#      .\criar-chave.ps1 -SenhaAleatoria   (gera uma senha forte e grava no keystore.properties)
param([switch]$SenhaAleatoria)
$ErrorActionPreference = "Stop"
$raiz = Split-Path $PSScriptRoot -Parent
$pasta = Join-Path $env:USERPROFILE "PokeDragon-chave"
$jks = Join-Path $pasta "pokedragon-release.jks"
$keytool = "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"

if (Test-Path $jks) { Write-Host "A chave já existe em $jks. Nada a fazer."; exit 0 }
New-Item -ItemType Directory -Force $pasta | Out-Null

if ($SenhaAleatoria) {
    $bytes = New-Object byte[] 24
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $senha = [Convert]::ToBase64String($bytes) -replace '[+/=]', 'x'
} else {
$s1 = Read-Host "Escolha a senha da chave (mínimo 6 caracteres)" -AsSecureString
$s2 = Read-Host "Repita a senha" -AsSecureString
$senha = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s1))
$conf = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s2))
if ($senha -ne $conf) { throw "As senhas não batem." }
if ($senha.Length -lt 6) { throw "A senha precisa ter pelo menos 6 caracteres." }
}

& $keytool -genkeypair -v -storetype PKCS12 -keystore $jks -alias pokedragon -keyalg RSA -keysize 4096 `
    -validity 10000 -storepass $senha -keypass $senha -dname "CN=PokeDragon, O=PokeDragon, C=BR"
if ($LASTEXITCODE -ne 0) { throw "O keytool falhou." }

$props = "storeFile=$($jks.Replace('\', '/'))`nalias=pokedragon`npassword=$senha`n"
[IO.File]::WriteAllText((Join-Path $raiz "keystore.properties"), $props)
Write-Host ""
Write-Host "Pronto! Chave criada em $jks"
Write-Host "Faça uma cópia dessa pasta e do keystore.properties (a senha está nele), num pendrive ou no Google Drive."
