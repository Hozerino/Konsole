<#
.SYNOPSIS
Builds the portable FantasyKonsole IDE executable.

.DESCRIPTION
The release bundles the IDE, the starter project, the JDK, and a dedicated
Gradle home containing only the starter project's dependencies.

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
$executablePath = Join-Path $OutputDirectory "FantasyKonsoleIDE.exe"
if ((Test-Path $executablePath) -and -not $Force) {
    throw "Release executable already exists. Choose another OutputDirectory or pass -Force to replace it."
}

$mode = if ($Offline) { "offline" } else { "online (first run warms the template Gradle home)" }
$stopwatch = [System.Diagnostics.Stopwatch]::StartNew()
Write-Host "FantasyKonsole release build"
Write-Host "  Repository : $repositoryRoot"
Write-Host "  JDK        : $jdkRoot"
Write-Host "  Output     : $executablePath"
Write-Host "  Mode       : $mode"
Write-Host "  Gradle logs each step below; the first build can take several minutes."
Write-Host ""

Push-Location $repositoryRoot
try {
    if ($Offline -and $RefreshTemplateHome) {
        throw "Cannot refresh the template Gradle home while building offline."
    }
    $arguments = @(
        "packageRelease",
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
    if (-not (Test-Path $executablePath)) {
        throw "Gradle reported success but the release executable was not found at $executablePath."
    }
    $artifact = Get-Item $executablePath
    Write-Host ""
    Write-Host ("Release built in {0:N1} min." -f $stopwatch.Elapsed.TotalMinutes)
    Write-Host ("  Artifact : {0}" -f $artifact.FullName)
    Write-Host ("  Size     : {0:N1} MB" -f ($artifact.Length / 1MB))
} finally {
    Pop-Location
}
