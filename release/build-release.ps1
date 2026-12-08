<#
.SYNOPSIS
Builds the portable FantasyKonsole IDE folder and ZIP.

.DESCRIPTION
The release bundles the runnable IDE JAR, the launcher, the FAT and LITE
starter templates, the Kotlin compiler, the JDK, and a dedicated Gradle home
containing only the starter project's dependencies.

The first run needs internet access to populate
build/release/template-gradle-home. Later runs reuse that home; use -Offline
to make the build fail instead of reaching the network.

.PARAMETER Offline
Passes --offline to Gradle and requires the dedicated template Gradle home to
already be warm. The build fails with a clear message if it is not.

.PARAMETER RefreshTemplateHome
Deletes and repopulates build/release/template-gradle-home. Requires internet.

.PARAMETER Info
Passes --info to Gradle for detailed task, dependency, and cache logs.
#>
param(
    [string]$JdkPath = $env:JAVA_HOME,
    [string]$OutputDirectory,
    [switch]$Force,
    [switch]$Offline,
    [switch]$RefreshTemplateHome,
    [switch]$Info
)

$ErrorActionPreference = "Stop"
$repositoryRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
if ([string]::IsNullOrWhiteSpace($JdkPath)) {
    throw "Set JAVA_HOME to an extracted 64-bit JDK 21, or pass -JdkPath <path>."
}
$jdkRoot = (Resolve-Path $JdkPath).Path
if (-not $OutputDirectory) {
    $OutputDirectory = Join-Path $repositoryRoot "release\dist"
}
$OutputDirectory = [System.IO.Path]::GetFullPath($OutputDirectory)
$installDirectory = Join-Path $OutputDirectory "FantasyKonsole"
$launcherPath = Join-Path $installDirectory "FantasyKonsoleIDE.cmd"
if ((Test-Path $installDirectory) -and -not $Force) {
    throw "Release folder already exists. Choose another OutputDirectory or pass -Force to replace it."
}

$mode = if ($Offline) { "offline" } else { "online (first run warms the template Gradle home)" }
$stopwatch = [System.Diagnostics.Stopwatch]::StartNew()
Write-Host "FantasyKonsole release build"
Write-Host "  Repository : $repositoryRoot"
Write-Host "  JDK        : $jdkRoot"
Write-Host "  Output     : $installDirectory"
Write-Host "  Mode       : $mode"
Write-Host "  Gradle logs each step below; the first build can take several minutes."
Write-Host ""

Push-Location $repositoryRoot
try {
    if ($Offline -and $RefreshTemplateHome) {
        throw "Cannot refresh the template Gradle home while building offline."
    }
    $arguments = @(
        "packageReleaseArchive",
        "-PreleaseJdkPath=$jdkRoot",
        "-PreleaseOutputDirectory=$OutputDirectory",
        "-PreleaseForce=$($Force.ToString().ToLowerInvariant())",
        "-PreleaseOffline=$($Offline.ToString().ToLowerInvariant())",
        "-PreleaseRefreshTemplateHome=$($RefreshTemplateHome.ToString().ToLowerInvariant())",
        "--console=plain"
    )
    if ($Offline) {
        $arguments += "--offline"
    }
    if ($Info) {
        $arguments += "--info"
    }
    $previousErrorActionPreference = $ErrorActionPreference
    $previousJavaToolOptions = $env:JAVA_TOOL_OPTIONS
    $ErrorActionPreference = "Continue"
    $env:JAVA_TOOL_OPTIONS = $null
    try {
        & .\gradlew.bat @arguments 2>&1
        $gradleExitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousErrorActionPreference
        $env:JAVA_TOOL_OPTIONS = $previousJavaToolOptions
    }
    if ($gradleExitCode -ne 0) {
        $stopwatch.Stop()
        Write-Host ("Release build failed after {0:N1} min." -f $stopwatch.Elapsed.TotalMinutes)
        throw "Gradle failed to build the portable Windows release (exit $gradleExitCode)."
    }
    $stopwatch.Stop()
    if (-not (Test-Path $launcherPath)) {
        throw "Gradle reported success but the release launcher was not found at $launcherPath."
    }
    $archive = Get-ChildItem -Path $OutputDirectory -Filter "FantasyKonsole-*-windows-x64.zip" |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    Write-Host ""
    Write-Host ("Release built in {0:N1} min." -f $stopwatch.Elapsed.TotalMinutes)
    Write-Host ("  Folder  : {0}" -f (Get-Item $installDirectory).FullName)
    Write-Host ("  Launcher: {0}" -f (Get-Item $launcherPath).FullName)
    if ($archive) {
        Write-Host ("  Archive : {0} ({1:N1} MB)" -f $archive.FullName, ($archive.Length / 1MB))
    }
} finally {
    Pop-Location
}
