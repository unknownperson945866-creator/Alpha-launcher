package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.media.AudioManager
import android.media.ToneGenerator
import android.graphics.Color
import android.widget.*

class AudioSettingsActivity : Activity() {
 private val prefs by lazy { getSharedPreferences("alpha_audio", MODE_PRIVATE) }
 private var tone: ToneGenerator? = null
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply {
   orientation=LinearLayout.VERTICAL
   setBackgroundColor(Color.parseColor("#090812"))
   setPadding(24,24,24,24)
  }
  fun heading(s:String) { root.addView(TextView(this).apply { text=s; textSize=20f; setTextColor(Color.WHITE) }) }
  heading("Audio settings")
  heading("Game volume preference")
  val value=TextView(this).apply { setTextColor(Color.WHITE); text="${prefs.getInt("volume",80)}%" }
  val slider=SeekBar(this).apply {
   max=100; progress=prefs.getInt("volume",80)
   setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
    override fun onProgressChanged(s:SeekBar?,p:Int,fromUser:Boolean) { value.text="$p%"; if(fromUser) prefs.edit().putInt("volume",p).apply() }
    override fun onStartTrackingTouch(s:SeekBar?) {}
    override fun onStopTrackingTouch(s:SeekBar?) {}
   })
  }
  root.addView(value); root.addView(slider)
  root.addView(Button(this).apply {
   text="Test audio output"
   setOnClickListener {
    try {
     tone?.release()
     tone=ToneGenerator(AudioManager.STREAM_MUSIC,prefs.getInt("volume",80))
     tone?.startTone(ToneGenerator.TONE_PROP_BEEP,500)
    } catch(e:RuntimeException) { Toast.makeText(this@AudioSettingsActivity,"Audio test unavailable",Toast.LENGTH_SHORT).show() }
   }
  })
  root.addView(TextView(this).apply {
   text="This tests Android audio output. Game volume will apply when the game audio bridge is integrated."
   setTextColor(Color.LTGRAY); textSize=16f
  })
  root.addView(Button(this).apply { text="Back"; setOnClickListener { finish() } })
  setContentView(ScrollView(this).apply { addView(root) })
 }
 override fun onStop() { tone?.release(); tone=null; super.onStop() }
}
