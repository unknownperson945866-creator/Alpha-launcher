package com.alphalauncher.app

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Inspect official native classifier metadata without loading desktop binaries. */
class NativeGraphicsAudit(private val context: Context) {
 fun report(): String = buildString {
  append("Minecraft 1.16.5 native graphics audit\n\n")
  val metadata = File(context.filesDir, "versions/1.16.5/version.json")
  if (!metadata.isFile) { append("Download Minecraft 1.16.5 first."); return@buildString }
  val libs = JSONObject(metadata.readText()).getJSONArray("libraries")
  var count = 0
  for (i in 0 until libs.length()) {
   val lib = libs.getJSONObject(i)
   val natives = lib.optJSONObject("natives") ?: continue
   val classifier = natives.optString("linux", "")
   if (classifier.isEmpty()) continue
   count++
   val entry = lib.optJSONObject("downloads")?.optJSONObject("classifiers")?.optJSONObject(classifier)
   append(lib.optString("name")).append("\n")
   append("  Linux classifier: ").append(classifier).append("\n")
   append("  Metadata: ").append(if (entry != null) "available" else "missing").append("\n")
  }
  append("\nLinux native entries: ").append(count).append("\n")
  append("\nDesktop Linux natives are not necessarily compatible with Android ARM64. ")
  append("An Android-compatible LWJGL, GLFW and OpenGL bridge is still required. ")
  append("This audit does not install or execute native libraries.")
 }
}
