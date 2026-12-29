package com.alphalauncher.app

import android.content.Context
import android.os.Build
import java.io.File
import java.util.Properties

/** Static checks only. Passing does not establish that a JVM can execute. */
class RuntimeCompatibility(private val context: Context) {
    data class Result(val version: String, val runtime: String?, val issues: List<String>) {
        val readyForFurtherTesting: Boolean get() = runtime != null && issues.isEmpty()
    }

    private fun arm64Elf(file: File): Boolean {
        if (!file.isFile || file.length() < 20) return false
        return try {
            file.inputStream().use { input ->
                val h = ByteArray(20)
                var n = 0
                while (n < h.size) {
                    val count = input.read(h, n, h.size - n)
                    if (count <= 0) return false
                    n += count
                }
                h[0] == 0x7f.toByte() && h[1] == 0x45.toByte() &&
                    h[2] == 0x4c.toByte() && h[3] == 0x46.toByte() &&
                    h[4] == 2.toByte() && h[5] == 1.toByte() &&
                    h[18] == 183.toByte() && h[19] == 0.toByte()
            }
        } catch (_: Exception) { false }
    }

    fun inspect(): List<Result> {
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        val root = File(context.filesDir, "runtimes")
        return RuntimeRequirements(context).installed().map { requirement ->
            val dir = File(root, "java-${requirement.major}-$abi")
            val issues = mutableListOf<String>()
            if (abi != "arm64-v8a") issues.add("Only ARM64 preflight is supported")
            if (!dir.isDirectory) {
                issues.add("Matching Java ${requirement.major} runtime not imported")
            } else {
                try {
                    val props = Properties()
                    File(dir, "runtime.properties").inputStream().use { props.load(it) }
                    if (props.getProperty("abi") != abi) issues.add("ABI mismatch")
                    if (props.getProperty("java.major") != requirement.major.toString()) issues.add("Java version mismatch")
                } catch (_: Exception) { issues.add("Invalid runtime properties") }
                for (name in listOf("libjvm.so", "libjava.so", "libjli.so")) {
                    val lib = File(dir, "lib/$name")
                    if (!arm64Elf(lib)) issues.add("Missing or non-ARM64 ELF: $name")
                }
            }
            Result(requirement.version, if (dir.isDirectory) dir.name else null, issues)
        }
    }

    fun report(): String {
        val results = inspect()
        if (results.isEmpty()) return "No installed Minecraft versions to check."
        return results.joinToString("\n\n") { result ->
            "Minecraft ${result.version}\nRuntime: ${result.runtime ?: "missing"}\n" +
                (if (result.issues.isEmpty()) "Static checks passed; execution untested."
                 else result.issues.joinToString("\n"))
        }
    }
}
