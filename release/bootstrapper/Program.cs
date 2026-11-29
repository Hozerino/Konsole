using System;
using System.ComponentModel;
using System.Diagnostics;
using System.IO.Compression;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using Microsoft.Win32.SafeHandles;

internal static class Program
{
    private const string ProjectPrefix = "projects/Starter/";

    [STAThread]
    private static int Main()
    {
        var installDirectory = Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
        var localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
        if (String.IsNullOrWhiteSpace(localAppData))
        {
            ShowError("FantasyKonsole IDE could not determine the local application data folder.");
            return 1;
        }

        var supportDirectory = Path.Combine(localAppData, "FKS");
        try
        {
            ExtractPayload(installDirectory, supportDirectory, CalculatePayloadHash());
            LaunchIde(installDirectory, supportDirectory);
            return 0;
        }
        catch (Exception exception)
        {
            try
            {
                var logPath = Path.Combine(
                    supportDirectory,
                    "FantasyKonsoleIDE-startup.log");
                Directory.CreateDirectory(supportDirectory);
                File.AppendAllText(logPath, exception.ToString() + Environment.NewLine);
            }
            catch
            {
            }
            ShowError("FantasyKonsole IDE could not start." + Environment.NewLine +
                Environment.NewLine + exception.Message);
            return 1;
        }
    }

    private static string CalculatePayloadHash()
    {
        using (var payload = Assembly.GetExecutingAssembly().GetManifestResourceStream("payload.zip"))
        {
            if (payload == null)
                throw new InvalidOperationException("The embedded IDE payload is missing.");

            using (var sha256 = SHA256.Create())
                return BitConverter.ToString(sha256.ComputeHash(payload)).Replace("-", "");
        }
    }

    private static void ExtractPayload(
        string installDirectory,
        string supportDirectory,
        string payloadHash)
    {
        CreateDirectoryIfMissing(supportDirectory);
        var markerPath = Path.Combine(supportDirectory, ".fantasykonsole-payload");
        var payloadIsCurrent = File.Exists(markerPath) &&
            String.Equals(File.ReadAllText(markerPath), payloadHash, StringComparison.Ordinal);
        using (var payload = Assembly.GetExecutingAssembly().GetManifestResourceStream("payload.zip"))
        {
            if (payload == null)
                throw new InvalidOperationException("The embedded IDE payload is missing.");

            using (var archive = new ZipArchive(payload, ZipArchiveMode.Read))
            {
                var executableRoot = Path.GetFullPath(installDirectory);
                var supportRoot = Path.GetFullPath(supportDirectory);
                var projectsDirectory = Path.Combine(executableRoot, "Projects");
                var projectRoot = Path.Combine(executableRoot, "Projects", "Starter");
                CreateDirectoryIfMissing(projectsDirectory);
                CreateDirectoryIfMissing(projectRoot);

                foreach (var entry in archive.Entries)
                {
                    if (String.IsNullOrEmpty(entry.Name))
                        continue;

                    var segments = entry.FullName.Replace('\\', '/').Split('/');
                    foreach (var segment in segments)
                    {
                        if (segment.Length == 0 || segment == "." || segment == ".." ||
                            segment.IndexOf(':') >= 0)
                            throw new InvalidDataException(
                                "Invalid path in embedded payload: " + entry.FullName);
                    }

                    var relativePath = String.Join(Path.DirectorySeparatorChar.ToString(), segments);
                    var isStarterProject = entry.FullName.Replace('\\', '/').StartsWith(
                        ProjectPrefix, StringComparison.OrdinalIgnoreCase);
                    var targetRoot = isStarterProject ? projectRoot : supportRoot;
                    var targetSegments = isStarterProject ? segments.Skip(2).ToArray() : segments;
                    if (targetSegments.Length == 0)
                        throw new InvalidDataException("Invalid path in embedded payload: " + entry.FullName);
                    relativePath = String.Join(Path.DirectorySeparatorChar.ToString(), targetSegments);
                    var destination = Path.Combine(targetRoot, relativePath);
                    if (isStarterProject && FileExists(destination))
                        continue;
                    if (!isStarterProject && payloadIsCurrent && FileExists(destination))
                        continue;

                    var longDestination = ToExtendedPath(destination);
                    var currentDirectory = targetRoot;
                    for (var index = 0; index < targetSegments.Length - 1; index++)
                    {
                        currentDirectory = Path.Combine(currentDirectory, targetSegments[index]);
                        CreateDirectoryIfMissing(currentDirectory);
                    }

                    using (var source = entry.Open())
                    {
                        var handle = CreateFile(
                            longDestination,
                            GenericWrite,
                            0,
                            IntPtr.Zero,
                            isStarterProject ? CreateNew : CreateAlways,
                            FileAttributeNormal,
                            IntPtr.Zero);
                        if (handle.IsInvalid)
                            throw new Win32Exception(
                                Marshal.GetLastWin32Error(),
                                "Could not create extracted file: " + longDestination +
                                " (parent exists: " +
                                FileExists(Path.GetDirectoryName(destination)) + ")");

                        using (handle)
                        using (var target = new FileStream(handle, FileAccess.Write))
                        {
                            source.CopyTo(target);
                        }
                    }
                }
                File.WriteAllText(markerPath, payloadHash);
            }
        }
    }

    private static void CreateDirectoryIfMissing(string path)
    {
        if (CreateDirectory(ToExtendedPath(path), IntPtr.Zero))
            return;

        var error = Marshal.GetLastWin32Error();
        if (error != ErrorAlreadyExists)
            throw new Win32Exception(error, "Could not create directory: " + path);
    }

    private static bool FileExists(string path)
    {
        var attributes = GetFileAttributes(ToExtendedPath(path));
        if (attributes != InvalidFileAttributes)
            return true;

        var error = Marshal.GetLastWin32Error();
        if (error == ErrorFileNotFound || error == ErrorPathNotFound)
            return false;
        throw new Win32Exception(error, "Could not inspect project file: " + path);
    }

    private static string ToExtendedPath(string path)
    {
        if (path.StartsWith(@"\\?\", StringComparison.Ordinal))
            return path;
        if (path.StartsWith(@"\\", StringComparison.Ordinal))
            return @"\\?\UNC\" + path.Substring(2);
        return @"\\?\" + path;
    }

    private const uint GenericWrite = 0x40000000;
    private const uint CreateNew = 1;
    private const uint CreateAlways = 2;
    private const uint FileAttributeNormal = 0x80;
    private const uint InvalidFileAttributes = 0xFFFFFFFF;
    private const int ErrorFileNotFound = 2;
    private const int ErrorPathNotFound = 3;
    private const int ErrorAlreadyExists = 183;

    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool CreateDirectory(string path, IntPtr securityAttributes);

    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern SafeFileHandle CreateFile(
        string fileName,
        uint desiredAccess,
        uint shareMode,
        IntPtr securityAttributes,
        uint creationDisposition,
        uint flagsAndAttributes,
        IntPtr templateFile);

    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern uint GetFileAttributes(string fileName);

    private static void LaunchIde(string installDirectory, string supportDirectory)
    {
        var runtimeDirectory = Path.Combine(supportDirectory, "runtime");
        var gradleHome = Path.Combine(supportDirectory, "gradle-home");
        var projectDirectory = Path.Combine(installDirectory, "Projects", "Starter");
        var ideExecutable = Path.Combine(supportDirectory, "compose-ide", "compose-ide.exe");
        if (!File.Exists(ideExecutable))
            throw new FileNotFoundException(
                "The embedded Compose IDE executable was not extracted.", ideExecutable);

        Environment.SetEnvironmentVariable("KONSOLE_HOME", supportDirectory);
        Environment.SetEnvironmentVariable("JAVA_HOME", runtimeDirectory);
        Environment.SetEnvironmentVariable(
            "PATH",
            Path.Combine(runtimeDirectory, "bin") + ";" + Environment.GetEnvironmentVariable("PATH"));
        Environment.SetEnvironmentVariable("GRADLE_USER_HOME", gradleHome);

        var javaOptions = Environment.GetEnvironmentVariable("JAVA_TOOL_OPTIONS") ?? String.Empty;
        var portableOptions = "-Dkonsole.projectDir=\"" + projectDirectory +
            "\" -Dkonsole.gradleUserHome=\"" + gradleHome + "\" -Dkonsole.offline=true";
        Environment.SetEnvironmentVariable(
            "JAVA_TOOL_OPTIONS",
            String.IsNullOrWhiteSpace(javaOptions)
                ? portableOptions
                : javaOptions + " " + portableOptions);

        var startInfo = new ProcessStartInfo();
        startInfo.FileName = ideExecutable;
        startInfo.WorkingDirectory = supportDirectory;
        startInfo.UseShellExecute = false;
        if (Process.Start(startInfo) == null)
            throw new InvalidOperationException("Windows did not start the Compose IDE.");
    }

    private static void ShowError(string message)
    {
        MessageBox(IntPtr.Zero, message, "FantasyKonsole IDE", 0x10);
    }

    [DllImport("user32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern int MessageBox(IntPtr window, string text, string caption, uint type);
}
