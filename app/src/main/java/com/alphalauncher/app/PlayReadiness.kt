package com.alphalauncher.app

import android.content.Context
import java.io.File

/** Preflight only. A passing file check is not proof of a playable game. */
class PlayReadiness(private val context: Context) {
 fun report(): String = buildString {
  append("Minecraft 1.16.5 — play readiness\n\n")
  val plan = try { LaunchPlan(context).prepare("1.16.5") } catch(e: Exception) {
   append("Preparation unavailable: ${e.message}\n")
   null
  }
  if (plan != null) {
   append("Java required: ${plan.javaMajor}\n")
   append("Classpath entries: ${plan.classpath.size}\n")
   plan.blockers.forEach { append("• ").append(it).append("\n") }
  }
  val runtime = File(context.filesDir, "runtimes/java-8-arm64-v8a")
  append("\nJava 8 ARM64 bundle: ")
  append(if (runtime.isDirectory) "present (not execution-verified)" else "not imported")
  append("\n\nNot playable yet: Android-compatible LWJGL/native libraries, a working JVM launch bridge, graphics and input integration, and authentication are still required.")
  append("\nNo game was started.")
 }
}
