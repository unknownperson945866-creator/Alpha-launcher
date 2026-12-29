package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button

class InputTestActivity : Activity() {
 private lateinit var status: TextView
 private val held = mutableSetOf<Int>()
 private var last = "Press a key, mouse button, or controller button."
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root = LinearLayout(this).apply {
   orientation = LinearLayout.VERTICAL
   setBackgroundColor(Color.rgb(9,8,18))
   setPadding(24,24,24,24)
   isFocusableInTouchMode = true
  }
  status = TextView(this).apply { textSize=19f; setTextColor(Color.WHITE) }
  root.addView(status, LinearLayout.LayoutParams(-1,0,1f))
  root.addView(Button(this).apply { text="Clear input"; setOnClickListener { held.clear(); last="Cleared"; refresh() } })
  root.addView(Button(this).apply { text="Back"; setOnClickListener { finish() } })
  setContentView(root); root.requestFocus(); refresh()
 }
 private fun refresh() {
  status.text="Alpha Input Test\n\n"+last+"\n\nHeld keys: "+held.joinToString { KeyEvent.keyCodeToString(it) }+"\n\nConnect a keyboard, mouse or gamepad. Move sticks or press buttons."
 }
 override fun dispatchKeyEvent(event: KeyEvent): Boolean {
  if(event.keyCode == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
  if(event.action==KeyEvent.ACTION_DOWN) held.add(event.keyCode)
  if(event.action==KeyEvent.ACTION_UP) held.remove(event.keyCode)
  last=KeyEvent.keyCodeToString(event.keyCode)+" • "+if(event.action==KeyEvent.ACTION_DOWN) "DOWN" else "UP"
  refresh(); return true
 }
 override fun onGenericMotionEvent(event: MotionEvent): Boolean {
  if(event.isFromSource(InputDevice.SOURCE_JOYSTICK) && event.action==MotionEvent.ACTION_MOVE) {
   val axes=listOf(MotionEvent.AXIS_X,MotionEvent.AXIS_Y,MotionEvent.AXIS_Z,MotionEvent.AXIS_RZ,MotionEvent.AXIS_LTRIGGER,MotionEvent.AXIS_RTRIGGER)
   last=axes.joinToString("  ") { axis -> MotionEvent.axisToString(axis)+":"+String.format(java.util.Locale.US,"%.2f",event.getAxisValue(axis)) }
   refresh(); return true
  }
  if(event.isFromSource(InputDevice.SOURCE_MOUSE)) {
   last="Mouse X: "+event.x+" Y: "+event.y+" buttons: "+event.buttonState
   refresh(); return true
  }
  return super.onGenericMotionEvent(event)
 }
 override fun onWindowFocusChanged(hasFocus:Boolean) {
  super.onWindowFocusChanged(hasFocus)
  if(!hasFocus && ::status.isInitialized) { held.clear(); refresh() }
 }
}
