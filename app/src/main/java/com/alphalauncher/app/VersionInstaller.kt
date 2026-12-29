package com.alphalauncher.app

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Downloads official version metadata and the client jar. Libraries and launch are separate stages. */
class VersionInstaller(private val context: Context) {
    data class Version(val id: String, val url: String)
    private fun connection(url: String): HttpURLConnection {
        val u = URL(url)
        require(u.protocol == "https") { "HTTPS required" }
        return (u.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("User-Agent", "AlphaLauncher/0.2")
        }
    }
    private fun json(url: String): JSONObject {
        val c = connection(url)
        return try { c.inputStream.bufferedReader().use { JSONObject(it.readText()) } }
        finally { c.disconnect() }
    }
    fun versions(): List<Version> {
        val a = json("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").getJSONArray("versions")
        val result = mutableListOf<Version>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val id = o.getString("id")
            val minor = Regex("""1\.(\d+)(?:\.\d+)?""").matchEntire(id)?.groupValues?.get(1)?.toIntOrNull()
            if (o.optString("type") == "release" && minor != null && minor >= 16)
                result.add(Version(id, o.getString("url")))
        }
        return result
    }
    fun install(version: Version): File {
        require(Regex("""1\.\d+(?:\.\d+)?""").matches(version.id))
        val dir = File(context.filesDir, "versions/${version.id}")
        check(dir.exists() || dir.mkdirs()) { "Cannot create version directory" }
        val metadata = json(version.url)
        val client = metadata.getJSONObject("downloads").getJSONObject("client")
        val tmp = File(dir, "client.jar.part")
        val target = File(dir, "client.jar")
        val c = connection(client.getString("url"))
        try {
            c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            val digest = java.security.MessageDigest.getInstance("SHA-1")
            tmp.inputStream().use { input ->
                val buf = ByteArray(8192)
                while (true) { val n = input.read(buf); if (n < 0) break; digest.update(buf, 0, n) }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            check(actual.equals(client.getString("sha1"), true)) { "Client checksum mismatch" }
            check(tmp.renameTo(target)) { "Cannot save client" }
            File(dir, "version.json").writeText(metadata.toString())
            return target
        } finally { c.disconnect(); if (tmp.exists()) tmp.delete() }
    }
}
