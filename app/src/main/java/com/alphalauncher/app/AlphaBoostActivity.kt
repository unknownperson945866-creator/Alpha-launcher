package com.alphalauncher.app

import android.app.Activity
import android.app.ActivityManager
import android.os.Bundle
import android.graphics.Color
import android.widget.*

class AlphaBoostActivity : Activity() {
 private val prefs by lazy { getSharedPreferences("alpha_boost", MODE_PRIVATE) }
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply {
   orientation=LinearLayout.VERTICAL
   setBackgroundColor(Color.parseColor("#090812"))
   setPadding(24,24,24,24)
  }
  fun label(s:String) { root.addView(TextView(this).apply { text=s; textSize=18f; setTextColor(Color.WHITE); setPadding(0,10,0,10) }) }
  val am=getSystemService(ACTIVITY_SERVICE) as ActivityManager
  val info=ActivityManager.MemoryInfo()
  am.getMemoryInfo(info)
  label("AlphaBoost — performance settings")
  label("Available RAM: ${info.availMem / 1048576} MB / ${info.totalMem / 1048576} MB")
  label("Low memory state: ${if(info.lowMemory) "Yes" else "No"}")
  label("Graphics preset")
  val presets=listOf("Battery saver","Balanced","Performance")
  val group=RadioGroup(this)
  presets.forEachIndexed { index, name ->
   val radio=RadioButton(this).apply { id=100+index; text=name; setTextColor(Color.WHITE) }
   group.addView(radio)
  }
  group.check(100+prefs.getInt("preset",1).coerceIn(0,2))
  group.setOnCheckedChangeListener { _, id -> prefs.edit().putInt("preset",(id-100).coerceIn(0,2)).apply() }
  root.addView(group)
  label("Target FPS")
  val fps=listOf(30,60,90,120)
  val spinner=Spinner(this)
  spinner.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,fps.map { it.toString() })
  spinner.setSelection(prefs.getInt("fps_index",1).coerceIn(0,3))
  spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
   override fun onItemSelected(parent:AdapterView<*>?,view:android.view.View?,position:Int,id:Long) { prefs.edit().putInt("fps_index",position).apply() }
   override fun onNothingSelected(parent:AdapterView<*>?) {}
  }
  root.addView(spinner)
  label("Presets are saved preferences. They do not yet change Minecraft rendering or guarantee FPS.")
  root.addView(Button(this).apply { text="Refresh memory"; setOnClickListener { recreate() } })
  root.addView(Button(this).apply { text="Back"; setOnClickListener { finish() } })
  setContentView(ScrollView(this).apply { addView(root) })
 }
}
