package com.alphalauncher.app

import android.content.Context
import android.os.Build
import java.io.File

/** Runtime packaging probe. A library being present does not prove the JVM can start. */
class RuntimeManager(private val context: Context) {
    data class Probe(val abi: String, val libraries: List<String>, val jvm: Boolean, val launcher: Boolean)

    fun probe(): Probe {
        val dir = File(context.applicationInfo.nativeLibraryDir)
        val names = listOf("libjvm.so", "libjli.so", "libjava.so", "libverify.so")
        val present = names.filter { File(dir, it).isFile }
        return Probe(Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown", present,
            "libjvm.so" in present, "libjli.so" in present)
    }

    fun report(): String {
        val p = probe()
        return buildString {
            append("Device ABI: ${p.abi}\n")
            append("Packaged JVM library: ${if (p.jvm) "present" else "missing"}\n")
            append("Packaged JLI library: ${if (p.launcher) "present" else "missing"}\n")
            append("Detected libraries: ${p.libraries.joinToString().ifEmpty { "none" }}\n\n")
            append("Runtime execution: not implemented.\n")
            append("A compatible Android runtime must be packaged and integrated before Minecraft can launch.\n\n")
            append(RuntimeRequirements(context).report())
        }
    }
}
