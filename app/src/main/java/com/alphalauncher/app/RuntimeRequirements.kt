package com.alphalauncher.app

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Resolves the Java major version declared by the installed Minecraft metadata.
 * This is a requirements inspector, not a Java runtime or game executor.
 */
class RuntimeRequirements(private val context: Context) {
    data class Requirement(val version: String, val major: Int, val component: String)

    fun installed(): List<Requirement> {
        val root = File(context.filesDir, "versions")
        return root.listFiles()?.filter { it.isDirectory && it.name.matches(Regex("""1\.\d+(?:\.\d+)?""")) }
            ?.mapNotNull { dir ->
                val metadata = File(dir, "version.json")
                if (!metadata.isFile || !File(dir, "client.jar").isFile) return@mapNotNull null
                try {
                    val json = JSONObject(metadata.readText())
                    val java = json.optJSONObject("javaVersion")
                    val major = java?.optInt("majorVersion", 8) ?: 8
                    require(major > 0) { "Invalid Java version" }
                    Requirement(dir.name, major, java?.optString("component", "unknown") ?: "legacy")
                } catch (_: Exception) { null }
            }?.sortedBy { it.version } ?: emptyList()
    }

    fun report(): String {
        val versions = installed()
        if (versions.isEmpty()) return "No installed Minecraft versions found. Download a version first."
        return versions.joinToString("\n\n") {
            "Minecraft ${it.version}\nRequired Java: ${it.major}\nRuntime component: ${it.component}\nStatus: Runtime integration pending"
        }
    }
}
