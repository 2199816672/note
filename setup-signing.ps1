<#
.SYNOPSIS
  Generate a local release keystore and keystore.properties for Memoranda.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\setup-signing.ps1

.NOTES
  The keystore and its passwords are local-only (gitignored). Never commit them.
  Losing the .p12 or the passwords means you can no longer publish app updates
  signed with the same key. Back both up somewhere safe.
  -Force  Regenerate everything (invalidates the old signing key).
#>
[CmdletBinding()]
param(
    [switch]$Force,
    [string]$Alias = 'memoranda'
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$signingDir = Join-Path $root 'signing'
$storeFile = Join-Path $signingDir 'memoranda-release.p12'
$propsPath = Join-Path $root 'keystore.properties'

if ((Test-Path -LiteralPath $propsPath) -and (Test-Path -LiteralPath $storeFile) -and -not $Force) {
    Write-Host 'Release signing already configured; nothing to do. Use -Force to regenerate.'
    exit 0
}

if ($Force) {
    Write-Host 'WARNING: -Force replaces the signing key. Old installs can no longer be upgraded.'
    if (Test-Path -LiteralPath $storeFile) { Remove-Item -LiteralPath $storeFile -Force }
    if (Test-Path -LiteralPath $propsPath) { Remove-Item -LiteralPath $propsPath -Force }
}

# Locate keytool from JAVA_HOME, ~/.jdks, or PATH.
$keytool = $null
if ($env:JAVA_HOME) {
    $candidate = Join-Path $env:JAVA_HOME 'bin/keytool.exe'
    if (Test-Path -LiteralPath $candidate) { $keytool = $candidate }
}
if (-not $keytool) {
    $jdks = Join-Path $env:USERPROFILE '.jdks'
    if (Test-Path -LiteralPath $jdks) {
        $candidate = @(Get-ChildItem -LiteralPath $jdks -Directory |
            ForEach-Object { Join-Path $_.FullName 'bin/keytool.exe' } |
            Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1)
        if ($candidate.Count -gt 0) { $keytool = $candidate[0] }
    }
}
if (-not $keytool) {
    $cmd = Get-Command keytool -ErrorAction SilentlyContinue
    if ($cmd) { $keytool = $cmd.Source }
}
if (-not $keytool) { throw 'keytool not found. Set JAVA_HOME to a JDK 17+ installation.' }

New-Item -ItemType Directory -Path $signingDir -Force | Out-Null
# PKCS12 stores the private key under the store password, so an independent
# -keypass is silently ignored by keytool and would break Gradle signing.
$storePwd = (New-Guid).ToString('N') + (New-Guid).ToString('N')

& $keytool -genkeypair -keystore $storeFile -alias $Alias -keyalg RSA -keysize 2048 `
    -validity 10000 -storetype PKCS12 -storepass $storePwd `
    -dname 'CN=Shiguang Memo, OU=Personal, O=Shiguang, L=Beijing, ST=Beijing, C=CN'
if ($LASTEXITCODE -ne 0) { throw "keytool failed with exit code $LASTEXITCODE" }

$lines = @(
    '# Local release signing config - DO NOT COMMIT',
    'storeFile=signing/memoranda-release.p12',
    "storePassword=$storePwd",
    "keyAlias=$Alias",
    "keyPassword=$storePwd"
)
Set-Content -LiteralPath $propsPath -Value $lines -Encoding ascii

Write-Host ''
Write-Host "Keystore : $storeFile"
Write-Host "Config   : $propsPath"
Write-Host 'Both are gitignored. Back up the .p12 and the passwords; losing them blocks app updates.'
