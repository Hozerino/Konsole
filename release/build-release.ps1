param(
    [string]$JdkPath = $env:JAVA_HOME,
    [string]$OutputDirectory,
    [switch]$Force
)

$ErrorActionPreference = "Stop"
$repositoryRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$usesDefaultOutputDirectory = -not $OutputDirectory
if (-not $OutputDirectory) {
    $OutputDirectory = Join-Path $repositoryRoot "release\dist"
}
$OutputDirectory = [System.IO.Path]::GetFullPath($OutputDirectory)
$executablePath = Join-Path $OutputDirectory "FantasyKonsoleIDE.exe"
if ((Test-Path $executablePath) -and -not $Force) {
    throw "Release executable already exists. Choose another OutputDirectory or pass -Force to replace it."
}
$csharpCompiler = Join-Path $env:WINDIR "Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if (-not (Test-Path $csharpCompiler)) {
    throw "The built-in .NET Framework 4.x C# compiler was not found at $csharpCompiler."
}
if ([string]::IsNullOrWhiteSpace($JdkPath)) {
    throw "Set JAVA_HOME to an extracted 64-bit JDK 21, or pass -JdkPath <path>."
}
$jdkRoot = (Resolve-Path $JdkPath).Path
if (-not (Test-Path (Join-Path $jdkRoot "bin\java.exe"))) {
    throw "JdkPath must point to an extracted Windows JDK (bin\java.exe was not found)."
}
$jdkRelease = Join-Path $jdkRoot "release"
if (-not (Test-Path $jdkRelease)) {
    throw "The selected Java runtime is missing its JDK release metadata."
}
$jdkMetadata = Get-Content $jdkRelease -Raw
if ($jdkMetadata -notmatch 'JAVA_VERSION="21(?:\.|")' -or $jdkMetadata -notmatch 'OS_ARCH="(?:amd64|x86_64)"') {
    throw "This release currently requires a 64-bit JDK 21 distribution."
}

$scratchRoot = Join-Path ([System.IO.Path]::GetTempPath()) ("konsole-release-" + [guid]::NewGuid().ToString("N"))
$warmGradleHome = Join-Path $scratchRoot "gradle-home"
$bundleRoot = Join-Path $scratchRoot "bundle"
$payloadArchive = Join-Path $scratchRoot "payload.zip"
New-Item -ItemType Directory -Path $warmGradleHome -Force | Out-Null
New-Item -ItemType Directory -Path $bundleRoot -Force | Out-Null

$previousJavaHome = $env:JAVA_HOME
$previousGradleHome = $env:GRADLE_USER_HOME
$previousPath = $env:PATH
try {
    $env:JAVA_HOME = $jdkRoot
    $env:PATH = (Join-Path $jdkRoot "bin") + ";" + $previousPath
    $env:GRADLE_USER_HOME = $warmGradleHome

    Push-Location $repositoryRoot
    try {
        Write-Host "Resolving and building Compose IDE/game dependencies..."
        & .\gradlew.bat :compose-ide:createDistributable :konsole-runner:installDist :core:test :konsole-runner:compileKotlin --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle failed while preparing the Compose IDE and dependency cache (exit $LASTEXITCODE)."
        }
    } finally {
        Pop-Location
    }

    $composeDistribution = Join-Path $repositoryRoot "compose-ide\build\compose\binaries\main\app\compose-ide"
    if (-not (Test-Path (Join-Path $composeDistribution "compose-ide.exe"))) {
        throw "Gradle did not produce the Compose IDE application distribution."
    }

    New-Item -ItemType Directory -Path (Join-Path $bundleRoot "compose-ide") -Force | Out-Null
    Copy-Item -Path (Join-Path $composeDistribution "*") -Destination (Join-Path $bundleRoot "compose-ide") -Recurse -Force
    $runtimeRoot = Join-Path $bundleRoot "runtime"
    New-Item -ItemType Directory -Path $runtimeRoot -Force | Out-Null
    & robocopy $jdkRoot $runtimeRoot /E /COPY:DAT /R:1 /W:1 | Out-Null
    if ($LASTEXITCODE -ge 8) {
        throw "Failed to copy the bundled JDK (robocopy exit $LASTEXITCODE)."
    }

    $templateRoot = Join-Path $bundleRoot "projects\Starter"
    New-Item -ItemType Directory -Path $templateRoot -Force | Out-Null
    foreach ($file in @("gradle.properties", "gradlew", "gradlew.bat")) {
        Copy-Item -LiteralPath (Join-Path $repositoryRoot $file) -Destination $templateRoot
    }
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "template\build.gradle") -Destination $templateRoot
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "template\settings.gradle") -Destination (Join-Path $templateRoot "settings.gradle")
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "template\README.md") -Destination (Join-Path $templateRoot "README.md")
    Copy-Item -LiteralPath (Join-Path $repositoryRoot "gradle") -Destination $templateRoot -Recurse
    Copy-Item -LiteralPath (Join-Path $repositoryRoot "assets") -Destination $templateRoot -Recurse
    $gameSourceRoot = Join-Path $templateRoot "src\main\kotlin\game"
    New-Item -ItemType Directory -Path $gameSourceRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $repositoryRoot "core\src\main\kotlin\game\FakeGame.kt") -Destination $gameSourceRoot
    Copy-Item -LiteralPath (Join-Path $repositoryRoot "core\src\main\resources\game") -Destination (Join-Path $templateRoot "assets") -Recurse

    $runnerLibraries = Join-Path $repositoryRoot "konsole-runner\build\install\Konsole\lib"
    foreach ($libraryJar in @("Konsole-1.0.0.jar", "core-1.0.0.jar")) {
        if (-not (Test-Path (Join-Path $runnerLibraries $libraryJar))) {
            throw "The runner distribution is missing required library $libraryJar."
        }
    }
    Copy-Item -LiteralPath $runnerLibraries -Destination (Join-Path $templateRoot "libs") -Recurse

    $licensesRoot = Join-Path $bundleRoot "licenses"
    $gradleLicenses = Join-Path $licensesRoot "gradle"
    New-Item -ItemType Directory -Path $gradleLicenses -Force | Out-Null
    $wrapperDists = Join-Path $warmGradleHome "wrapper\dists"
    $gradleInstall = Get-ChildItem -Path $wrapperDists -Recurse -Directory -Filter "gradle-9.8.0" -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if (-not $gradleInstall) {
        throw "The Gradle 9.8 distribution was not found in the warmed Gradle home."
    }
    foreach ($licenseFile in @("LICENSE", "NOTICE")) {
        $source = Join-Path $gradleInstall.FullName $licenseFile
        if (Test-Path $source) {
            Copy-Item -LiteralPath $source -Destination $gradleLicenses
        }
    }
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "THIRD-PARTY-NOTICES.txt") -Destination $licensesRoot
    if (-not (Test-Path (Join-Path $warmGradleHome "caches\modules-2"))) {
        throw "Gradle did not populate its dependency cache."
    }
    $bundledGradleHome = Join-Path $bundleRoot "gradle-home"
    New-Item -ItemType Directory -Path $bundledGradleHome -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $warmGradleHome "caches") -Destination $bundledGradleHome -Recurse
    $wrapperRoot = Join-Path $bundledGradleHome "wrapper"
    New-Item -ItemType Directory -Path $wrapperRoot -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $warmGradleHome "wrapper\dists") -Destination $wrapperRoot -Recurse

    Write-Host "Checking the starter project with the bundled dependency cache in offline mode..."
    $env:GRADLE_USER_HOME = $bundledGradleHome
    Push-Location $templateRoot
    try {
        if ((Test-Path (Join-Path $templateRoot "core\src")) -or
            (Test-Path (Join-Path $templateRoot "konsole-runner\src"))) {
            throw "The starter project must not contain core or runner source files."
        }
        & .\gradlew.bat compileKotlin jar --offline --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) {
            throw "The starter project did not build offline (exit $LASTEXITCODE)."
        }
    } finally {
        Pop-Location
    }
    Remove-Item -LiteralPath (Join-Path $templateRoot ".gradle") -Recurse -Force -ErrorAction SilentlyContinue
    Remove-Item -LiteralPath (Join-Path $templateRoot ".kotlin") -Recurse -Force -ErrorAction SilentlyContinue
    Remove-Item -LiteralPath (Join-Path $templateRoot "build") -Recurse -Force -ErrorAction SilentlyContinue
    foreach ($transientGradleDirectory in @("daemon", "kotlin-profile", ".tmp")) {
        Remove-Item -LiteralPath (Join-Path $bundledGradleHome $transientGradleDirectory) -Recurse -Force -ErrorAction SilentlyContinue
    }

    New-Item -ItemType Directory -Path (Split-Path $OutputDirectory -Parent) -Force | Out-Null
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::CreateFromDirectory(
        $bundleRoot,
        $payloadArchive,
        [System.IO.Compression.CompressionLevel]::Optimal,
        $false
    )
    Write-Host "Compiling portable launcher with embedded IDE, runtime, dependencies, and starter project..."
    New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
    $bootstrapSource = Join-Path $PSScriptRoot "bootstrapper\Program.cs"
    $compressionAssembly = Join-Path (Split-Path $csharpCompiler -Parent) "System.IO.Compression.dll"
    $zipAssembly = Join-Path (Split-Path $csharpCompiler -Parent) "System.IO.Compression.ZipFile.dll"
    foreach ($assembly in @($compressionAssembly, $zipAssembly)) {
        if (-not (Test-Path $assembly)) {
            throw "Required .NET Framework assembly is missing: $assembly"
        }
    }
    & $csharpCompiler /nologo /target:winexe "/out:$executablePath" `
        "/resource:$payloadArchive,payload.zip" "/reference:$compressionAssembly" `
        "/reference:$zipAssembly" $bootstrapSource
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to compile the Windows launcher (exit $LASTEXITCODE)."
    }
    if ($usesDefaultOutputDirectory -and
        (Test-Path (Join-Path $OutputDirectory ".fantasykonsole-payload"))) {
        foreach ($legacySupportDirectory in @("compose-ide", "gradle-home", "licenses", "runtime")) {
            Remove-Item -LiteralPath (Join-Path $OutputDirectory $legacySupportDirectory) `
                -Recurse -Force -ErrorAction SilentlyContinue
        }
        Remove-Item -LiteralPath (Join-Path $OutputDirectory ".fantasykonsole-payload") `
            -Force -ErrorAction SilentlyContinue
    }
    Write-Host "Portable executable: $executablePath"
} finally {
    $env:JAVA_HOME = $previousJavaHome
    $env:GRADLE_USER_HOME = $previousGradleHome
    $env:PATH = $previousPath
    if (Test-Path $scratchRoot) {
        Remove-Item -LiteralPath $scratchRoot -Recurse -Force
    }
}
