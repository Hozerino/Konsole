using System;
using System.ComponentModel;
using System.Diagnostics;
using System.IO.Compression;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using Microsoft.Win32.SafeHandles;

internal static class Program
{
    [STAThread]
    private static int Main()
    {
        var installDirectory = Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
        if (String.IsNullOrWhiteSpace(installDirectory))
        {
            ShowError("FantasyKonsole IDE could not determine the folder that contains FantasyKonsoleIDE.exe.");
            return 1;
        }

        // Keep every runtime file beside the EXE so the whole folder can be
        // moved or copied without leaving anything in %LOCALAPPDATA%.
        var supportDirectory = Path.Combine(installDirectory, "FantasyKonsoleIDE-data");
        try
        {
            var payloadHash = CalculatePayloadHash();
            // Extract each payload into its own directory. Updating the IDE must
            // never overwrite files that a previous IDE or Gradle daemon still
            // has open in the portable data directory.
            var payloadDirectory = Path.Combine(supportDirectory, "payload-" + payloadHash);
            ExtractPayload(payloadDirectory, payloadHash);
            LaunchIde(installDirectory, payloadDirectory);
            return 0;
        }
        catch (Exception exception)
        {
            try
            {
                var logPath = Path.Combine(supportDirectory, "FantasyKonsoleIDE-startup.log");
                Directory.CreateDirectory(supportDirectory);
                File.AppendAllText(logPath, exception.ToString() + Environment.NewLine);
            }
            catch
            {
            }
            ShowError(StartFailureMessage(exception));
            return 1;
        }
    }

    private static string StartFailureMessage(Exception exception)
    {
        var message = "FantasyKonsole IDE could not start." + Environment.NewLine +
            Environment.NewLine + exception.Message;
        var win32 = exception as Win32Exception;
        if (exception is UnauthorizedAccessException ||
            (win32 != null && (win32.NativeErrorCode == ErrorAccessDenied ||
                win32.NativeErrorCode == ErrorWriteProtect)))
        {
            message += Environment.NewLine + Environment.NewLine +
                "The folder that contains FantasyKonsoleIDE.exe must be writable. " +
                "Move the EXE to a folder such as your Desktop or Documents and try again.";
        }
        return message;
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

    private static void ExtractPayload(string payloadDirectory, string payloadHash)
    {
        CreateDirectoryIfMissing(payloadDirectory);
        var markerPath = Path.Combine(payloadDirectory, ".fantasykonsole-payload");
        var payloadIsCurrent = File.Exists(markerPath) &&
            String.Equals(File.ReadAllText(markerPath), payloadHash, StringComparison.Ordinal);
        using (var payload = Assembly.GetExecutingAssembly().GetManifestResourceStream("payload.zip"))
        {
            if (payload == null)
                throw new InvalidOperationException("The embedded IDE payload is missing.");

            using (var archive = new ZipArchive(payload, ZipArchiveMode.Read))
            {
                var supportRoot = Path.GetFullPath(payloadDirectory);

                foreach (var entry in archive.Entries)
                {
                    if (String.IsNullOrEmpty(entry.Name))
                        continue;
                    // Gradle lock files are recreated by Gradle and must not be
                    // copied out of the build machine's cache.
                    if (entry.Name.EndsWith(".lock", StringComparison.OrdinalIgnoreCase))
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
                    var targetRoot = supportRoot;
                    var targetSegments = segments;
                    if (targetSegments.Length == 0)
                        throw new InvalidDataException("Invalid path in embedded payload: " + entry.FullName);
                    relativePath = String.Join(Path.DirectorySeparatorChar.ToString(), targetSegments);
                    var destination = Path.Combine(targetRoot, relativePath);
                    if (payloadIsCurrent && FileExists(destination))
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
                            FileShareAll,
                            IntPtr.Zero,
                            CreateAlways,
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
        if (error == ErrorAlreadyExists)
            return;

        // CreateDirectory does not create intermediate directories. On a first
        // run the portable data directory does not exist yet, so create the
        // parent chain first and retry.
        if (error == ErrorPathNotFound)
        {
            var parent = Path.GetDirectoryName(path);
            if (!String.IsNullOrEmpty(parent) &&
                !String.Equals(parent, path, StringComparison.Ordinal))
            {
                CreateDirectoryIfMissing(parent);
                if (CreateDirectory(ToExtendedPath(path), IntPtr.Zero))
                    return;

                error = Marshal.GetLastWin32Error();
                if (error == ErrorAlreadyExists)
                    return;
            }
        }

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
    private const uint FileShareRead = 0x1;
    private const uint FileShareWrite = 0x2;
    private const uint FileShareDelete = 0x4;
    private const uint FileShareAll = FileShareRead | FileShareWrite | FileShareDelete;
    private const uint CreateAlways = 2;
    private const uint FileAttributeNormal = 0x80;
    private const uint InvalidFileAttributes = 0xFFFFFFFF;
    private const int ErrorFileNotFound = 2;
    private const int ErrorPathNotFound = 3;
    private const int ErrorAccessDenied = 5;
    private const int ErrorWriteProtect = 19;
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

    private static void LaunchIde(string installDirectory, string payloadDirectory)
    {
        var runtimeDirectory = Path.Combine(payloadDirectory, "runtime");
        var gradleHome = Path.Combine(payloadDirectory, "gradle-home");
        var projectsDirectory = Path.Combine(installDirectory, "Projects");
        var ideExecutable = Path.Combine(payloadDirectory, "compose-ide", "compose-ide.exe");
        if (!File.Exists(ideExecutable))
            throw new FileNotFoundException(
                "The embedded Compose IDE executable was not extracted.", ideExecutable);

        Environment.SetEnvironmentVariable("KONSOLE_HOME", payloadDirectory);
        Environment.SetEnvironmentVariable("KONSOLE_PROJECTS_DIR", projectsDirectory);
        Environment.SetEnvironmentVariable("JAVA_HOME", runtimeDirectory);
        Environment.SetEnvironmentVariable(
            "PATH",
            Path.Combine(runtimeDirectory, "bin") + ";" + Environment.GetEnvironmentVariable("PATH"));
        Environment.SetEnvironmentVariable("GRADLE_USER_HOME", gradleHome);

        var javaOptions = Environment.GetEnvironmentVariable("JAVA_TOOL_OPTIONS") ?? String.Empty;
        var templateDirectory = Path.Combine(payloadDirectory, "project-template");
        var portableOptions = "-Dkonsole.projectsDir=\"" + projectsDirectory +
            "\" -Dkonsole.templateDir=\"" + templateDirectory +
            "\" -Dkonsole.gradleUserHome=\"" + gradleHome + "\" -Dkonsole.offline=true";
        Environment.SetEnvironmentVariable(
            "JAVA_TOOL_OPTIONS",
            String.IsNullOrWhiteSpace(javaOptions)
                ? portableOptions
                : javaOptions + " " + portableOptions);

        var startInfo = new ProcessStartInfo();
        startInfo.FileName = ideExecutable;
        startInfo.WorkingDirectory = payloadDirectory;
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
