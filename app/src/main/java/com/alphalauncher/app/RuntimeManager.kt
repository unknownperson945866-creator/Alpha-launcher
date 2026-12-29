package com.alphalauncher.app

import android.content.Context
import android.os.Build
import java.io.File
import android.net.Uri
import java.util.zip.ZipInputStream
import java.util.Properties
import java.util.UUID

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


    // Staging only: importing does not execute native code.
    fun importBundle(uri: Uri): String {
        val root = File(context.filesDir, "runtimes").apply { mkdirs() }
        val staging = File(root, ".stage-" + UUID.randomUUID()).apply { check(mkdirs()) }
        try {
            var total = 0L
            var count = 0
            val seen = mutableSetOf<String>()
            val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open bundle")
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    check(++count <= 20000) { "Too many entries" }
                    val name = entry.name
                    check(name.isNotBlank() && !name.startsWith("/") && !name.contains('\\')) { "Invalid path" }
                    val out = File(staging, name)
                    check(out.canonicalPath.startsWith(staging.canonicalPath + File.separator)) { "Unsafe path" }
                    check(seen.add(out.canonicalPath)) { "Duplicate entry" }
                    if (entry.isDirectory) {
                        check(out.isDirectory || out.mkdirs()) { "Cannot create directory" }
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { dest ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = zip.read(buffer)
                                if (n < 0) break
                                total += n
                                check(total <= 1024L * 1024 * 1024) { "Bundle exceeds 1 GiB" }
                                dest.write(buffer, 0, n)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            val props = Properties()
            File(staging, "runtime.properties").inputStream().use { props.load(it) }
            val abi = props.getProperty("abi") ?: error("Missing abi")
            val major = props.getProperty("java.major")?.toIntOrNull() ?: error("Missing Java version")
            check(abi in Build.SUPPORTED_ABIS) { "Unsupported ABI" }
            check(major >= 8) { "Invalid Java version" }
            check(File(staging, "lib/libjvm.so").isFile) { "Missing lib/libjvm.so" }
            val target = File(root, "java-$major-$abi")
            check(!target.exists()) { "Runtime already imported" }
            check(staging.renameTo(target)) { "Cannot install runtime" }
            return target.name
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    fun installed(): List<String> = File(context.filesDir, "runtimes").listFiles()
        ?.filter { it.isDirectory && !it.name.startsWith(".") }?.map { it.name }?.sorted() ?: emptyList()

    fun report(): String {
        val p = probe()
        return buildString {
            append("Device ABI: ${p.abi}\n")
            append("Packaged JVM library: ${if (p.jvm) "present" else "missing"}\n")
            append("Packaged JLI library: ${if (p.launcher) "present" else "missing"}\n")
            append("Detected libraries: ${p.libraries.joinToString().ifEmpty { "none" }}\n\n")
            append("Imported bundles: ${installed().joinToString().ifEmpty { "none" }}\n")
            append("Runtime execution: not implemented.\n")
            append("A compatible Android runtime must be packaged and integrated before Minecraft can launch.\n\n")
            append(RuntimeRequirements(context).report())
        }
    }
}
