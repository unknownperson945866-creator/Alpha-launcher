package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Button

class GraphicsBridge {
 external fun testSurface(surface: android.view.Surface): String
 companion object { init { System.loadLibrary("alpha_runtime") } }
}

/** Surface lifecycle scaffold. No Minecraft JVM or renderer is attached yet. */
class GameSurfaceActivity : Activity(), SurfaceHolder.Callback {
 private lateinit var surface: SurfaceView
 private lateinit var status: TextView
 private var resumed = false
 private var ready = false
 private var dimensions = "unknown"
 private var surfaceReport = "No surface test yet"
 private fun refresh() {
  status.text = "Minecraft 1.16.5 surface preview\nSurface: " +
   (if (ready) "available" else "unavailable") + "\nSize: " + dimensions +
   "\nActivity: " + (if (resumed) "resumed" else "paused") +
   "\n" + surfaceReport + "\nDiagnostic only — game not running"
 }
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root = FrameLayout(this).apply { setBackgroundColor(Color.rgb(9,8,18)) }
  status = TextView(this).apply {
   setTextColor(Color.WHITE); setBackgroundColor(0xAA141222.toInt())
   textSize = 16f; setPadding(16,12,16,12)
  }
  surface = SurfaceView(this)
  surface.holder.addCallback(this)
  root.addView(surface, FrameLayout.LayoutParams(-1,-1))
  root.addView(status, FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.START))
  root.addView(Button(this).apply {
   text = "Close preview"; setOnClickListener { finish() }
  }, FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.END))
  setContentView(root)
  refresh()
 }
 override fun surfaceCreated(holder: SurfaceHolder) { ready = holder.surface.isValid; surfaceReport = "Surface created; waiting for size"; refresh() }
 override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
  ready = holder.surface.isValid; dimensions = "${width}x${height}"; refresh()
  if (ready) {
   surfaceReport = try { GraphicsBridge().testSurface(holder.surface) } catch (e: LinkageError) { "Native library unavailable: ${e.message}" } catch (e: Exception) { "Native test failed: ${e.message}" }
   refresh()
  }
 }
 override fun surfaceDestroyed(holder: SurfaceHolder) { ready = false; dimensions = "unknown"; surfaceReport = "Surface destroyed"; refresh() }
 override fun onResume() { super.onResume(); resumed = true; refresh() }
 override fun onPause() { resumed = false; refresh(); super.onPause() }
 override fun onDestroy() { surface.holder.removeCallback(this); super.onDestroy() }
}
