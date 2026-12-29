package com.alphalauncher.app

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Builds a diagnostic plan only; no JVM or game is started. */
class LaunchPlan(private val context: Context) {
    data class Plan(val version: String, val javaMajor: Int, val classpath: List<String>,
                    val mainClass: String, val blockers: List<String>) {
        fun report(): String = buildString {
            append("Minecraft $version\nRequired Java: $javaMajor\n")
            append("Main class: $mainClass\nClasspath entries: ${classpath.size}\n")
            append("Status: ${if (blockers.isEmpty()) "Preparation checks passed" else "Blocked"}\n")
            blockers.forEach { append("• $it\n") }
            append("\nJVM execution and rendering are not implemented.")
        }
    }

    fun prepare(version: String): Plan {
        require(version == "1.16.5") { "This launch plan currently supports 1.16.5 only" }
        val dir = File(context.filesDir, "versions/$version")
        val metadata = File(dir, "version.json")
        require(metadata.isFile) { "Download Minecraft $version first" }
        val json = JSONObject(metadata.readText())
        val blockers = mutableListOf<String>()
        val javaMajor = json.optJSONObject("javaVersion")?.optInt("majorVersion", 8) ?: 8
        val main = json.optString("mainClass")
        if (main.isBlank()) blockers.add("Missing main class")
        val entries = mutableListOf<String>()
        val nativeCandidates = mutableListOf<String>()
        val libs = json.optJSONArray("libraries")
        if (libs == null) blockers.add("Missing library list")
        else for (i in 0 until libs.length()) {
            val lib = libs.getJSONObject(i)
            if (!GameFiles.allowedOnAndroid(lib)) continue
            if (lib.has("natives")) nativeCandidates.add(lib.optString("name", "unnamed"))
            val artifact = lib.optJSONObject("downloads")?.optJSONObject("artifact") ?: continue
            val path = artifact.optString("path")
            if (path.isBlank()) continue
            val root = File(context.filesDir, "game/libraries").canonicalFile
            val file = File(root, path).canonicalFile
            if (!file.path.startsWith(root.path + File.separator)) {
                blockers.add("Invalid library path")
            } else if (file.isFile) entries.add(file.path)
            else blockers.add("Missing library: ${lib.optString("name", path)}")
            // Some libraries are platform-specific; native/rule selection is still pending.
        }
        val client = File(dir, "client.jar")
        if (client.isFile) entries.add(client.path) else blockers.add("Missing client JAR")
        // Verify that the declared entry class actually exists in the prepared classpath.
        if (main.isNotBlank() && main.matches(Regex("[A-Za-z_$][A-Za-z0-9_$.]*"))) {
            val entry = main.replace('.', '/') + ".class"
            val found = entries.any { path ->
                try {
                    java.util.zip.ZipFile(path).use { it.getEntry(entry) != null }
                } catch (_: java.io.IOException) {
                    blockers.add("Unreadable classpath JAR: " + File(path).name)
                    false
                }
            }
            if (!found) blockers.add("Main class not found in prepared JARs: $main")
        } else if (main.isNotBlank()) blockers.add("Invalid main class name")
        if (!File(dir, "files-ready").isFile) blockers.add("Library and asset download incomplete")
        val runtime = RuntimeCompatibility(context).inspect().find { it.version == version }
        if (runtime == null) blockers.add("Runtime requirements unavailable")
        else blockers.addAll(runtime.issues)
        if (nativeCandidates.isNotEmpty()) blockers.add("Native extraction and Android ABI compatibility required for ${nativeCandidates.size} libraries: " + nativeCandidates.joinToString())
        val nativeDir = File(context.filesDir, "game/natives/$version")
        if (!nativeDir.isDirectory) {
            blockers.add("Native library directory not prepared")
        } else {
            val nativeFiles = nativeDir.listFiles()?.filter { it.isFile && it.name.endsWith(".so") } ?: emptyList()
            if (nativeFiles.isEmpty()) blockers.add("No native shared libraries prepared")
            else blockers.add("Native libraries present (" + nativeFiles.size + "); Android ABI and graphics compatibility still require verification")
        }
        val indexId = json.optJSONObject("assetIndex")?.optString("id", "") ?: ""
        if (indexId.isBlank() || !indexId.matches(Regex("[A-Za-z0-9_.-]+")) || indexId == "." || indexId == "..") {
            blockers.add("Invalid or missing asset index ID")
        } else if (!File(context.filesDir, "game/assets/indexes/$indexId.json").isFile) {
            blockers.add("Missing asset index")
        }
        blockers.add("Android graphics compatibility layer and JVM game execution are not integrated")
        return Plan(version, javaMajor, entries.distinct(), main, blockers)
    }
}
