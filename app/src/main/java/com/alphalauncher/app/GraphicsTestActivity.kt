package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GraphicsTestActivity : Activity() {
 private lateinit var surface: GLSurfaceView
 private lateinit var info: TextView
 private var paused = false
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root = FrameLayout(this)
  info = TextView(this).apply { setTextColor(-1); setBackgroundColor(0x99090812.toInt()); textSize=16f; setPadding(16,12,16,12); text="Starting OpenGL ES 2.0..." }
  surface = GLSurfaceView(this).apply {
   setEGLContextClientVersion(2)
   setRenderer(object : GLSurfaceView.Renderer {
    private var frames=0
    private var start=0L
    private var width=0
    private var height=0
    private var renderer=""
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
     renderer=GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown GPU"
     frames=0; start=System.nanoTime()
    }
    override fun onSurfaceChanged(gl: GL10?, w:Int, h:Int) {
     width=w; height=h; GLES20.glViewport(0,0,w,h)
    }
    override fun onDrawFrame(gl: GL10?) {
     val t=(System.nanoTime()%4000000000L)/4000000000.0
     val pulse=(0.15+0.1*Math.sin(t*2*Math.PI)).toFloat()
     GLES20.glClearColor(pulse,0.03f,0.35f,1f)
     GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
     frames++
     val now=System.nanoTime()
     if(now-start>=1000000000L) {
      val fps=frames*1000000000.0/(now-start)
      val report="Graphics test | OpenGL ES 2.0\\n${width}x${height} | ${"%.1f".format(java.util.Locale.US,fps)} FPS\\n$renderer"
      runOnUiThread { info.text=report.replace("\\n","\n") }
      frames=0; start=now
     }
    }
   })
  }
  root.addView(surface,FrameLayout.LayoutParams(-1,-1))
  root.addView(info,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.START))
  val close=Button(this).apply { text="Close test"; setOnClickListener { finish() } }
  root.addView(close,FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.END))
  setContentView(root)
 }
 override fun onPause() { surface.onPause(); super.onPause() }
 override fun onResume() { super.onResume(); surface.onResume() }
}
