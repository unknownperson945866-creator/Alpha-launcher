package com.alphalauncher.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Diagnostic argument preview. No authentication or game execution. */
class LaunchArguments(private val context: Context) {
    data class Preview(val jvm: List<String>, val game: List<String>, val issues: List<String>) {
        fun report(): String = buildString {
            append("Minecraft 1.16.5 — argument preview\n\nJVM arguments:\n")
            jvm.forEach { append(it).append("\n") }
            append("\nGame arguments:\n")
            game.forEach { append(it).append("\n") }
            append("\nRemaining blockers:\n")
            issues.forEach { append("• ").append(it).append("\n") }
            append("\nPreview only; no game is started.")
        }
    }
    fun preview(): Preview {
        val plan = LaunchPlan(context).prepare("1.16.5")
        val root = File(context.filesDir, "versions/1.16.5")
        val json = JSONObject(File(root, "version.json").readText())
        val assets = json.getJSONObject("assetIndex").getString("id")
        require(assets.matches(Regex("[A-Za-z0-9_.-]+")) && assets != "." && assets != "..")
        val profile = context.getSharedPreferences("alpha_offline", Context.MODE_PRIVATE)
        val playerName = profile.getString("name", null)
            ?: error("Create an offline player profile first")
        require(playerName.matches(Regex("[A-Za-z0-9_]{3,16}"))) { "Invalid offline player name" }
        val playerUuid = java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + playerName).toByteArray(Charsets.UTF_8))
        val vars = mapOf(
            "auth_player_name" to playerName, "version_name" to plan.version,
            "game_directory" to File(context.filesDir, "game").path,
            "assets_root" to File(context.filesDir, "game/assets").path,
            "assets_index_name" to assets, "auth_uuid" to playerUuid.toString().replace("-", ""),
            "auth_access_token" to "UNAUTHENTICATED", "user_type" to "legacy",
            "version_type" to json.optString("type", "release"), "user_properties" to "{}",
            "game_assets" to File(context.filesDir, "game/assets").path,
            "auth_session" to "UNAUTHENTICATED",
            "launcher_name" to "AlphaLauncher", "launcher_version" to "0.3",
            "resolution_width" to "854", "resolution_height" to "480"
        )
        val issues = plan.blockers.toMutableList()
        if (plan.classpath.isEmpty()) issues.add("Empty game classpath")
        if (!plan.mainClass.matches(Regex("[A-Za-z_$][A-Za-z0-9_$.]*"))) issues.add("Invalid game main class")
        val args = mutableListOf<String>()
        val raw = json.optString("minecraftArguments", "")
        if (raw.isNotBlank()) {
            val pattern = Regex("\\$\\{([A-Za-z0-9_]+)\\}")
            raw.trim().split(Regex("\\s+")).forEach { token ->
                args.add(pattern.replace(token) { match ->
                    val key = match.groupValues[1]
                    vars[key] ?: run { issues.add("Unresolved argument: $key"); match.value }
                })
            }
        } else issues.add("Legacy game arguments missing")
        issues.add("Offline profile only; online-mode servers are unsupported")
        issues.add("Android-compatible graphics/natives and JVM game execution are not integrated")
        val nativeDir = File(context.filesDir, "game/natives/${plan.version}")
        if (!nativeDir.isDirectory) issues.add("Native library directory not prepared: ${nativeDir.path}")
        val jvm = listOf("-Djava.library.path=${nativeDir.path}", "-Djava.home=" +
            File(context.filesDir, "runtimes/java-${plan.javaMajor}-arm64-v8a").path,
            "-cp", plan.classpath.joinToString(File.pathSeparator), plan.mainClass)
        return Preview(jvm, args, issues.distinct())
    }
}
