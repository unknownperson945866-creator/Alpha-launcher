package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import android.widget.ScrollView
import java.io.File

/** Run in a separate app process: native runtime libraries may crash the process. */
class NativeRuntimeProbe {
    external fun probe(path: String): String
    companion object {
        init { System.loadLibrary("alpha_runtime") }
    }
}

class RuntimeProbeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = TextView(this).apply {
            text = "Checking native runtime libraries…"
            textSize = 16f
            setPadding(24, 24, 24, 24)
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundColor(android.graphics.Color.rgb(9, 8, 18))
        }
        setContentView(ScrollView(this).apply { addView(text) })
        val name = intent.getStringExtra("runtime") ?: ""
        Thread {
            val report = try {
                require(name.matches(Regex("java-[0-9]+-arm64-v8a"))) { "Invalid runtime name" }
                val root = File(filesDir, "runtimes").canonicalFile
                val dir = File(root, name).canonicalFile
                require(dir.parentFile == root && dir.isDirectory) { "Runtime not found" }
                NativeRuntimeProbe().probe(dir.path)
            } catch (e: Throwable) {
                "Native probe failed: ${e.message}"
            }
            runOnUiThread { if (!isFinishing) text.text = report }
        }.start()
    }
}
