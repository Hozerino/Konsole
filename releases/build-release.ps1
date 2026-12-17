<#
.SYNOPSIS
Builds the portable FantasyKonsole IDE folder and ZIP.

.DESCRIPTION
The release bundles the runnable IDE JAR, the launcher, the Gradle starter
template, the JDK, and a dedicated Gradle home containing only the starter
project's dependencies.

The first run needs internet access to populate
releases/build/template-gradle-home. Later runs reuse that home; use -Offline
to make the build fail instead of reaching the network.

.PARAMETER Offline
Passes --offline to Gradle and requires the dedicated template Gradle home to
already be warm. The build fails with a clear message if it is not.

.PARAMETER RefreshTemplateHome
Deletes and repopulates releases/build/template-gradle-home. Requires internet.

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
$versionFile = Join-Path $PSScriptRoot "build-release.version"
$releaseVersion = (Get-Content -Path $versionFile -Raw).Trim()
if ($releaseVersion -notmatch '^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$') {
    throw "Invalid release version in $versionFile. Expected major.minor.patch."
}
$versionParts = $releaseVersion.Split('.')
$nextReleaseVersion = "$($versionParts[0]).$($versionParts[1]).$([int]$versionParts[2] + 1)"
if ([string]::IsNullOrWhiteSpace($JdkPath)) {
    throw "Set JAVA_HOME to an extracted 64-bit JDK 21, or pass -JdkPath <path>."
}
$jdkRoot = (Resolve-Path $JdkPath).Path
if (-not $OutputDirectory) {
    $OutputDirectory = Join-Path $repositoryRoot "releases\dist"
}
$OutputDirectory = [System.IO.Path]::GetFullPath($OutputDirectory)
$installDirectory = Join-Path $OutputDirectory "FantasyKonsole"
$launcherPath = Join-Path $installDirectory "FantasyKonsoleIDE.cmd"
$runnerDirectory = Join-Path $OutputDirectory "FantasyKonsoleRunner"
$runnerLauncherPath = Join-Path $runnerDirectory "KonsoleRunner.cmd"
$runnerJarPath = Join-Path $runnerDirectory "Runner\konsole_runner.jar"
if (((Test-Path $installDirectory) -or (Test-Path $runnerDirectory)) -and -not $Force) {
    throw "Release output already exists. Choose another OutputDirectory or pass -Force to replace it."
}

function Stop-PackagedReleaseGradleDaemons {
    param([string]$InstallDirectory)
    $templateDirectory = Join-Path $InstallDirectory "templates\project"
    $wrapperPath = Join-Path $templateDirectory "gradlew.bat"
    $gradleHome = Join-Path $InstallDirectory "runtime\gradle"
    $jdkHome = Join-Path $InstallDirectory "runtime\jdk"
    if (-not (Test-Path -LiteralPath $wrapperPath) -or
        -not (Test-Path -LiteralPath $gradleHome) -or
        -not (Test-Path -LiteralPath (Join-Path $jdkHome "bin\java.exe"))) {
        return
    }
    Write-Host "[release] Stopping Gradle daemons started from the previous release folder..."
    $previousGradleUserHome = $env:GRADLE_USER_HOME
    $previousJavaHome = $env:JAVA_HOME
    $previousPath = $env:PATH
    $previousErrorActionPreference = $ErrorActionPreference
    Push-Location $templateDirectory
    try {
        $env:GRADLE_USER_HOME = $gradleHome
        $env:JAVA_HOME = $jdkHome
        $env:PATH = (Join-Path $jdkHome "bin") + [System.IO.Path]::PathSeparator + $previousPath
        $ErrorActionPreference = "Continue"
        & $wrapperPath --stop --console=plain 2>&1 | ForEach-Object { Write-Host $_ }
    } catch {
        Write-Host "[release] Could not stop previous Gradle daemons: $($_.Exception.Message)"
    } finally {
        $ErrorActionPreference = $previousErrorActionPreference
        $env:GRADLE_USER_HOME = $previousGradleUserHome
        $env:JAVA_HOME = $previousJavaHome
        $env:PATH = $previousPath
        Pop-Location
    }
}

if (Test-Path -LiteralPath $installDirectory) {
    Stop-PackagedReleaseGradleDaemons -InstallDirectory $installDirectory
}

$mode = if ($Offline) { "offline" } else { "online (first run warms the template Gradle home)" }
$stopwatch = [System.Diagnostics.Stopwatch]::StartNew()
Write-Host "FantasyKonsole release build"
Write-Host "  Repository : $repositoryRoot"
Write-Host "  JDK        : $jdkRoot"
Write-Host "  Version    : $releaseVersion (next: $nextReleaseVersion)"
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
        "-PreleaseVersion=$releaseVersion",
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
    if ((Get-Content -Path (Join-Path $installDirectory "release.version") -Raw).Trim() -ne $releaseVersion) {
        throw "Gradle reported success but the packaged release version is incorrect."
    }
    if (-not (Test-Path $runnerLauncherPath) -or -not (Test-Path $runnerJarPath)) {
        throw "Gradle reported success but the standalone runner is incomplete at $runnerDirectory."
    }
    if (-not (Test-Path (Join-Path $runnerDirectory "runtime\jdk\bin\java.exe"))) {
        throw "Gradle reported success but the standalone runner JDK is missing from $runnerDirectory."
    }
    $archive = Join-Path $OutputDirectory "FantasyKonsole-$releaseVersion-windows-x64.zip"
    $runnerArchive = Join-Path $OutputDirectory "FantasyKonsoleRunner-$releaseVersion-windows-x64.zip"
    if (-not (Test-Path $archive)) {
        throw "Gradle reported success but the IDE release ZIP was not found at $archive."
    }
    if (-not (Test-Path $runnerArchive)) {
        throw "Gradle reported success but the standalone runner ZIP was not found at $runnerArchive."
    }
    Set-Content -Path $versionFile -Value $nextReleaseVersion -NoNewline
    Write-Host ""
    Write-Host ("Release built in {0:N1} min." -f $stopwatch.Elapsed.TotalMinutes)
    Write-Host ("  Folder  : {0}" -f (Get-Item $installDirectory).FullName)
    Write-Host ("  Launcher: {0}" -f (Get-Item $launcherPath).FullName)
    if ($archive) {
        Write-Host ("  Archive : {0} ({1:N1} MB)" -f $archive, ((Get-Item $archive).Length / 1MB))
    }
    Write-Host ("  Runner  : {0}" -f (Get-Item $runnerLauncherPath).FullName)
    if ($runnerArchive) {
        Write-Host ("  Runner ZIP: {0} ({1:N1} MB)" -f $runnerArchive, ((Get-Item $runnerArchive).Length / 1MB))
    }
    Write-Host ("  Next version: {0}" -f $nextReleaseVersion)
} finally {
    Pop-Location
}
