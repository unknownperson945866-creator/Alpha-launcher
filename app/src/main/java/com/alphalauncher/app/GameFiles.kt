package com.alphalauncher.app

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Installs the official asset index, asset objects and ordinary Java libraries.
 * Native classifiers, rules beyond OS/architecture and launching are not implemented here.
 */
class GameFiles(private val context: Context) {
    companion object {
        fun allowedOnAndroid(lib: JSONObject): Boolean {
        val rules = lib.optJSONArray("rules") ?: return true
        var allowed = false
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            val os = rule.optJSONObject("os")
            val name = os?.optString("name", "") ?: ""
            // Android uses Linux natives, but native extraction is a separate stage.
            val arch = os?.optString("arch", "") ?: ""
            val version = os?.optString("version", "") ?: ""
            val features = rule.optJSONObject("features")
            if ((name.isEmpty() || name == "linux") &&
                (arch.isEmpty() || arch == "arm64" || arch == "aarch64") &&
                version.isEmpty() && (features == null || features.length() == 0))
                allowed = rule.optString("action") == "allow"
        }
        return allowed
    }
    }
    private val root = File(context.filesDir, "game")
    private fun safe(base: File, path: String): File {
        val f = File(base, path)
        require(f.canonicalPath.startsWith(base.canonicalPath + File.separator)) { "Invalid path" }
        return f
    }
    private fun fetch(url: String, dest: File, sha: String?, size: Long = -1) {
        require(URL(url).protocol == "https") { "HTTPS required" }
        if (dest.isFile && (size < 0 || dest.length() == size) && (sha == null || hash(dest) == sha.lowercase())) return
        check(dest.parentFile!!.mkdirs() || dest.parentFile!!.isDirectory)
        val tmp = File(dest.parentFile, dest.name + ".part")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "AlphaLauncher/0.3")
        try {
            c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            check(size < 0 || tmp.length() == size) { "Size mismatch: ${dest.name}" }
            check(sha == null || hash(tmp) == sha.lowercase()) { "Checksum mismatch: ${dest.name}" }
            check(tmp.renameTo(dest)) { "Cannot save ${dest.name}" }
        } finally { c.disconnect(); if (tmp.exists()) tmp.delete() }
    }
    private fun hash(file: File): String {
        val d = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val b = ByteArray(8192)
            while (true) { val n = input.read(b); if (n < 0) break; d.update(b, 0, n) }
        }
        return d.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    fun install(version: String, progress: (String) -> Unit) {
        require(Regex("""1\.\d+(?:\.\d+)?""").matches(version))
        val metadata = File(context.filesDir, "versions/$version/version.json")
        val m = JSONObject(metadata.readText())
        val libs = m.getJSONArray("libraries")
        for (i in 0 until libs.length()) {
            val lib = libs.getJSONObject(i)
            if (!allowedOnAndroid(lib)) continue
            val a = lib.optJSONObject("downloads")?.optJSONObject("artifact") ?: continue
            val path = a.optString("path")
            val url = a.optString("url")
            if (path.isEmpty() || url.isEmpty()) continue
            progress("Library ${i + 1}/${libs.length()}")
            fetch(url, safe(File(root, "libraries"), path), a.optString("sha1").ifEmpty { null }, a.optLong("size", -1))
        }
        val index = m.getJSONObject("assetIndex")
        val id = index.getString("id")
        require(Regex("[A-Za-z0-9_.-]+").matches(id) && id != "." && id != "..")
        val indexFile = safe(File(root, "assets/indexes"), "$id.json")
        progress("Downloading asset index")
        fetch(index.getString("url"), indexFile, index.optString("sha1").ifEmpty { null }, index.optLong("size", -1))
        val objects = JSONObject(indexFile.readText()).getJSONObject("objects")
        val keys = objects.keys()
        var n = 0
        while (keys.hasNext()) {
            val obj = objects.getJSONObject(keys.next())
            val sha = obj.getString("hash").lowercase()
            require(Regex("[0-9a-f]{40}").matches(sha))
            val path = "${sha.substring(0, 2)}/$sha"
            progress("Asset ${++n}/${objects.length()}")
            fetch("https://resources.download.minecraft.net/$path", safe(File(root, "assets/objects"), path), sha, obj.optLong("size", -1))
        }
        File(metadata.parentFile, "files-ready").writeText("Libraries and assets downloaded; native runtime pending.")
    }
}
