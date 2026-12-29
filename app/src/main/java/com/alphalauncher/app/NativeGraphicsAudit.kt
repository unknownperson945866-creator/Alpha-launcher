package com.alphalauncher.app

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Inventory only: desktop Linux natives must not be loaded into Android. */
class NativeGraphicsAudit(private val context: Context) {
 data class Requirement(val library: String, val classifier: String, val metadataAvailable: Boolean)
 fun requirements(): List<Requirement> {
  val metadata = File(context.filesDir, "versions/1.16.5/version.json")
  require(metadata.isFile) { "Download Minecraft 1.16.5 first" }
  val libs = JSONObject(metadata.readText()).getJSONArray("libraries")
  val result = mutableListOf<Requirement>()
  for (i in 0 until libs.length()) {
   val lib = libs.getJSONObject(i)
   if (!GameFiles.allowedOnAndroid(lib)) continue
   val classifier = lib.optJSONObject("natives")?.optString("linux", "") ?: ""
   if (classifier.isEmpty()) continue
   val entry = lib.optJSONObject("downloads")?.optJSONObject("classifiers")?.optJSONObject(classifier)
   result.add(Requirement(lib.optString("name"), classifier, entry != null))
  }
  return result
 }
 fun report(): String = buildString {
  append("Minecraft 1.16.5 — native dependency inventory\n\n")
  val entries = try { requirements() } catch(e: Exception) {
   append("Inventory unavailable: ${e.message}\n"); return@buildString
  }
  entries.forEach {
   append(it.library).append("\n  Classifier: ").append(it.classifier)
   append("\n  Metadata: ").append(if (it.metadataAvailable) "available" else "missing").append("\n")
  }
  append("\nSelected native entries: ").append(entries.size).append("\n")
  append("Android ARM64-compatible LWJGL and graphics/input bridge are still required. ")
  append("Desktop Linux binaries are not Android-compatible by default. ")
  append("No native libraries were loaded and no game was started.")
 }
}
