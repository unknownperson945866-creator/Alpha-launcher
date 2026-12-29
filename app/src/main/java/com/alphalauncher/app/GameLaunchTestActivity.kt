package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Disposable process for experimental JVM entry-point testing, not a playable surface. */
class GameLaunchTestActivity : Activity() {
    private var started = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val output = TextView(this).apply {
            text = "Preparing experimental Minecraft 1.16.5 launch test…"
            textSize = 16f
            setPadding(24, 24, 24, 24)
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundColor(android.graphics.Color.rgb(9, 8, 18))
            setTextIsSelectable(true)
        }
        setContentView(ScrollView(this).apply { addView(output) })
        if (savedInstanceState != null) {
            output.text = "Test interrupted. Close and retry from the launcher."
            return
        }
        val prefs = getSharedPreferences("game_launch_test", MODE_PRIVATE)
        val previous = prefs.getString("last_status", null)
        if (previous != null) output.text = "Previous test: $previous\nStarting new test…"
        Thread {
            val result = try {
                val plan = LaunchPlan(this).prepare("1.16.5")
                val preflight = plan.report()
                prefs.edit().putString("last_status", preflight).commit()
                runOnUiThread { if (!isFinishing) output.text = preflight + "\n\nChecking experimental launch prerequisites…" }
                require(plan.javaMajor == 8) { "This test requires Java 8" }
                val runtime = File(filesDir, "runtimes/java-8-arm64-v8a")
                require(File(runtime, "lib/libjvm.so").isFile) { "Import an Android ARM64 Java 8 runtime first" }
                require(File(filesDir, "versions/1.16.5/files-ready").isFile) { "Download Minecraft 1.16.5 and its assets first" }
                require(plan.classpath.isNotEmpty()) { "Game classpath is empty" }
                require(plan.blockers.none { it.startsWith("Missing ") || it.startsWith("Invalid ") || it.startsWith("Unreadable ") || it.startsWith("Main class not found") }) {
                    "Preparation incomplete:\n" + plan.blockers.joinToString("\n")
                }
                val preview = LaunchArguments(this).preview()
                val nativeDir = File(filesDir, "game/natives/1.16.5")
                require(nativeDir.isDirectory && nativeDir.listFiles()?.any { it.isFile && it.name.endsWith(".so") } == true) {
                    "Android-compatible native libraries are not prepared. Graphics integration is still required."
                }
                prefs.edit().putString("last_status", "Native launch entered; if interrupted, the process may have crashed.").commit()
                started = true
                NativeRuntimeProbe().launchMain(runtime.path, plan.classpath.joinToString(File.pathSeparator), plan.mainClass, preview.game.toTypedArray())
            } catch (e: Throwable) {
                "Launch test stopped: ${e.message ?: e.javaClass.simpleName}"
            }
            prefs.edit().putString("last_status", result).commit()
            runOnUiThread { if (!isFinishing) output.text = result + "\n\nExperimental test only. No playable graphics surface is integrated." }
        }.start()
    }
    override fun onDestroy() {
        super.onDestroy()
        if (started) android.os.Process.killProcess(android.os.Process.myPid())
    }
}
