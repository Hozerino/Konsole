/*
 * Copyright 2020 damios
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Note, the above license and copyright applies to this file only.
package konsole.runner.adapters.out.libgdx

import com.badlogic.gdx.Version
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3NativesLoader
import org.lwjgl.system.JNI
import org.lwjgl.system.linux.UNISTD
import org.lwjgl.system.macosx.LibC
import org.lwjgl.system.macosx.ObjCRuntime
import java.io.File
import java.lang.management.ManagementFactory

/** Performs LWJGL startup workarounds for Windows, macOS, and NVIDIA Linux. */
object StartupHelper {
    private const val JVM_RESTARTED_ARG = "jvmIsRestarted"

    fun isLinuxNvidia(): Boolean =
        File("/proc/driver").list { _, path: String -> "NVIDIA" in path.uppercase() }.isNullOrEmpty().not()

    @JvmOverloads
    fun startNewJvmIfRequired(inheritIO: Boolean = true, args: Array<String> = emptyArray()): Boolean {
        val osName = System.getProperty("os.name").lowercase()
        if ("mac" in osName) return startNewJvm0(isMac = true, inheritIO, args)
        if ("windows" in osName) {
            val programData = System.getenv("ProgramData") ?: "C:\\Temp"
            val previousTemp = System.getProperty("java.io.tmpdir", programData)
            val previousUser = System.getProperty("user.name", "libGDX_User")
            System.setProperty("java.io.tmpdir", "$programData\\libGDX-temp")
            System.setProperty(
                "user.name",
                "User_${previousUser.hashCode()}_GDX${Version.VERSION}".replace('.', '_'),
            )
            Lwjgl3NativesLoader.load()
            System.setProperty("java.io.tmpdir", previousTemp)
            System.setProperty("user.name", previousUser)
            return false
        }
        return startNewJvm0(isMac = false, inheritIO, args)
    }

    private const val MAC_JRE_ERR_MSG =
        "A Java installation could not be found. If you are distributing this app with a bundled JRE, " +
            "be sure to set the '-XstartOnFirstThread' argument manually!"
    private const val LINUX_JRE_ERR_MSG =
        "A Java installation could not be found. If you are distributing this app with a bundled JRE, " +
            "be sure to set the environment variable '__GL_THREADED_OPTIMIZATIONS' to '0'!"
    private const val CHILD_LOOP_ERR_MSG =
        "The current JVM process is a spawned child JVM process, but StartupHelper has attempted to spawn " +
            "another child JVM process! This is a broken state, and your game may crash."

    @JvmOverloads
    fun startNewJvm0(isMac: Boolean, inheritIO: Boolean, args: Array<String> = emptyArray()): Boolean {
        val processID = if (isMac) LibC.getpid() else UNISTD.getpid().toLong()
        if (!isMac) {
            if (!isLinuxNvidia() || System.getenv("__GL_THREADED_OPTIMIZATIONS") == "0") return false
        } else {
            if (System.getProperty("org.graalvm.nativeimage.imagecode", "").isNotEmpty()) return false
            val objcMsgSend = ObjCRuntime.getLibrary().getFunctionAddress("objc_msgSend")
            val nsThread = ObjCRuntime.objc_getClass("NSThread")
            val currentThread =
                JNI.invokePPP(nsThread, ObjCRuntime.sel_getUid("currentThread"), objcMsgSend)
            val isMainThread =
                JNI.invokePPZ(currentThread, ObjCRuntime.sel_getUid("isMainThread"), objcMsgSend)
            if (isMainThread || System.getenv("JAVA_STARTED_ON_FIRST_THREAD_$processID") == "1") return false
        }

        if (System.getProperty(JVM_RESTARTED_ARG) == "true") {
            System.err.println(CHILD_LOOP_ERR_MSG)
            return false
        }

        val javaExecPath = "${System.getProperty("java.home")}/bin/java"
        if (!File(javaExecPath).exists()) {
            System.err.println(if (isMac) MAC_JRE_ERR_MSG else LINUX_JRE_ERR_MSG)
            return false
        }
        val jvmArgs = mutableListOf(javaExecPath)
        if (isMac) jvmArgs += "-XstartOnFirstThread"
        jvmArgs += "-D$JVM_RESTARTED_ARG=true"
        jvmArgs += ManagementFactory.getRuntimeMXBean().inputArguments
        jvmArgs += "-cp"
        jvmArgs += System.getProperty("java.class.path")
        jvmArgs += System.getenv("JAVA_MAIN_CLASS_$processID") ?: run {
            val trace = Thread.currentThread().stackTrace
            if (trace.isNotEmpty()) trace[trace.lastIndex].className else {
                System.err.println("The main class could not be determined through stacktrace.")
                return false
            }
        }
        jvmArgs.addAll(args)

        try {
            val processBuilder = ProcessBuilder(jvmArgs)
            if (!isMac) processBuilder.environment()["__GL_THREADED_OPTIMIZATIONS"] = "0"
            if (!inheritIO) processBuilder.start()
            else processBuilder.inheritIO().start().waitFor()
        } catch (error: Exception) {
            System.err.println("There was a problem restarting the JVM.")
            error.printStackTrace()
        }
        return true
    }
}
