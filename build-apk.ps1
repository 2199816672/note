<#
.SYNOPSIS
  Build, verify and archive the signed Memoranda release APK (the only published variant).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\build-apk.ps1

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\build-apk.ps1 -DevBuild -SkipTests

.NOTES
  Published builds are ALWAYS the release variant, signed with keystore.properties
  (see setup-signing.ps1). Debug APKs are no longer shipped.

  -DevBuild  Build the debug variant for local development ONLY (never publish it).
             Note: -Debug is a PowerShell common parameter and cannot be used here.
  -Release   Kept as a no-op compatibility alias; release is the default now.
  -KeepOld   Keep previously archived APKs (off by default: only the newest is kept).
  -SkipTests Skip unit tests (useful when a full verification just passed).
#>
[CmdletBinding()]
param(
    [switch]$KeepOld,
    [switch]$SkipTests,
    [switch]$DevBuild,
    [switch]$Release
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$distDir = Join-Path $root 'dist'

function Resolve-JavaHome {
    if ($env:JAVA_HOME -and (Test-Path -LiteralPath $env:JAVA_HOME)) {
        return $env:JAVA_HOME
    }
    $jdks = Join-Path $env:USERPROFILE '.jdks'
    if (Test-Path -LiteralPath $jdks) {
        $dir = Get-ChildItem -LiteralPath $jdks -Directory |
               Sort-Object Name -Descending | Select-Object -First 1
        if ($dir) { return $dir.FullName }
    }
    throw 'JAVA_HOME is not set and no JDK was found under ~/.jdks.'
}

function Resolve-Gradle {
    $wrapper = Join-Path $root 'gradlew.bat'
    if (Test-Path -LiteralPath $wrapper) { return $wrapper }

    if ($env:GRADLE_HOME) {
        $candidate = Join-Path $env:GRADLE_HOME 'bin/gradle.bat'
        if (Test-Path -LiteralPath $candidate) { return $candidate }
    }

    $dists = Join-Path $env:USERPROFILE '.gradle/wrapper/dists'
    if (Test-Path -LiteralPath $dists) {
        $all = @(Get-ChildItem -LiteralPath $dists -Filter 'gradle.bat' -Recurse -File -ErrorAction SilentlyContinue)
        $preferredVersion = $null
        $props = Join-Path $root 'gradle/wrapper/gradle-wrapper.properties'
        if (Test-Path -LiteralPath $props) {
            $text = Get-Content -LiteralPath $props -Raw
            if ($text -match 'gradle-([\d.]+)-bin') { $preferredVersion = $Matches[1] }
        }
        if ($preferredVersion) {
            $pattern = 'gradle-' + [regex]::Escape($preferredVersion) + '-bin'
            $match = @($all | Where-Object { $_.FullName -match $pattern } |
                       Sort-Object FullName -Descending | Select-Object -First 1)
            if ($match.Count -gt 0) { return $match[0].FullName }
        }
        $fallback = $all | Sort-Object FullName -Descending | Select-Object -First 1
        if ($fallback) { return $fallback.FullName }
    }

    $cmd = Get-Command 'gradle.bat' -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw 'Gradle was not found. Install Gradle or generate the wrapper (gradle wrapper).'
}

$env:JAVA_HOME = Resolve-JavaHome
$gradle = Resolve-Gradle
Write-Host "Gradle : $gradle"
Write-Host "JDK    : $env:JAVA_HOME"

# Release is the default. -DevBuild is the only way to get a debug APK.
$buildRelease = -not $DevBuild

# Release signing is opt-in via the local, gitignored keystore.properties.
$signingProps = Join-Path $root 'keystore.properties'
$releaseSigned = $buildRelease -and (Test-Path -LiteralPath $signingProps)
if ($buildRelease -and -not $releaseSigned) {
    Write-Host 'WARNING : no keystore.properties -> release APK will be UNSIGNED and cannot be installed.'
    Write-Host '          Run: powershell -ExecutionPolicy Bypass -File .\setup-signing.ps1'
}
if ($DevBuild) {
    Write-Host 'NOTICE  : -DevBuild produces a DEBUG APK for local development only; do not publish it.'
}

$gradleFile = Get-Content -LiteralPath (Join-Path $root 'app/build.gradle.kts') -Raw
$versionName = '0.0.0'
if ($gradleFile -match 'versionName\s*=\s*"([^"]+)"') { $versionName = $Matches[1] }

$tasks = @('--console=plain', '-p', $root)
if (-not $SkipTests) { $tasks += ':app:testDebugUnitTest' }
if ($buildRelease) { $tasks += ':app:assembleRelease' } else { $tasks += ':app:assembleDebug' }

Write-Host "Tasks  : $($tasks -join ' ')"
& $gradle @tasks
if ($LASTEXITCODE -ne 0) { throw "Gradle failed with exit code $LASTEXITCODE." }

$variant = if ($buildRelease) { 'release' } else { 'debug' }
$apk = Join-Path $root "app/build/outputs/apk/$variant/app-$variant.apk"
if (-not (Test-Path -LiteralPath $apk)) {
    $alt = Join-Path $root "app/build/outputs/apk/$variant/app-$variant-unsigned.apk"
    if (Test-Path -LiteralPath $alt) { $apk = $alt }
}
if (-not (Test-Path -LiteralPath $apk)) { throw "APK not found at $apk" }

$suffix = if ($buildRelease -and $apk -like '*unsigned*') { 'release-unsigned' } else { $variant }
$stamp = Get-Date -Format 'yyyyMMdd-HHmm'
$outName = "Memoranda-v$versionName-$suffix-$stamp.apk"
$out = Join-Path $distDir $outName
New-Item -ItemType Directory -Path $distDir -Force | Out-Null
Copy-Item -LiteralPath $apk -Destination $out -Force

# Only archives produced by this script are pruned; build outputs and git-tracked
# files are never touched. The freshly built APK is always excluded.
if (-not $KeepOld) {
    $old = @(Get-ChildItem -LiteralPath $distDir -Filter 'Memoranda-v*.apk' -File |
             Where-Object { $_.FullName -ne $out })
    foreach ($f in $old) {
        Write-Host "Removing old build: $($f.Name)"
        Remove-Item -LiteralPath $f.FullName -Force
    }
}

# Best-effort signature check when apksigner is on PATH; never blocks the build.
if ($buildRelease -and $releaseSigned -and $suffix -ne 'release-unsigned') {
    $verifier = Get-Command 'apksigner.bat' -ErrorAction SilentlyContinue
    if (-not $verifier) { $verifier = Get-Command 'apksigner' -ErrorAction SilentlyContinue }
    if ($verifier) {
        & $verifier.Source verify --print-certs $out
        if ($LASTEXITCODE -ne 0) { throw "apksigner verification failed for $out" }
    } else {
        Write-Host 'Verify  : apksigner not on PATH; run it manually before publishing.'
    }
}

$sizeMb = [math]::Round((Get-Item -LiteralPath $out).Length / 1MB, 2)
Write-Host ''
Write-Host "APK     : $out"
Write-Host "Size    : $sizeMb MB"
Write-Host "Variant : $suffix"
if ($buildRelease) {
    if ($suffix -eq 'release-unsigned') { Write-Host 'Signing : UNSIGNED (cannot be installed)' }
    else { Write-Host 'Signing : release keystore (keystore.properties)' }
} else {
    Write-Host 'Signing : development build - DO NOT PUBLISH'
}
if ($suffix -eq 'release-unsigned') {
    Write-Host 'WARNING : unsigned release APK cannot be installed. Run setup-signing.ps1 first.'
}
if ($KeepOld) { Write-Host 'Older archived APKs were kept (-KeepOld).' }
