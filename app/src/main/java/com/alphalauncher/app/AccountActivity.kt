package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.*
import java.util.UUID

class AccountActivity : Activity() {
 private val prefs by lazy { getSharedPreferences("alpha_offline", MODE_PRIVATE) }
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
 private fun render() {
  val root=LinearLayout(this).apply {
   orientation=LinearLayout.VERTICAL
   setBackgroundColor(Color.parseColor("#090812"))
   setPadding(24,24,24,24)
  }
  fun label(s:String) { root.addView(TextView(this).apply { text=s; textSize=18f; setTextColor(Color.WHITE); setPadding(0,12,0,12) }) }
  label("Offline player profile")
  val current=prefs.getString("name",null)
  label("Current player: ${current ?: "None"}")
  val input=EditText(this).apply {
   hint="Player name (3–16 letters, numbers or _)"
   setSingleLine(); setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
   setText(current ?: "")
  }
  root.addView(input)
  root.addView(Button(this).apply {
   text="Save offline profile"
   setOnClickListener {
    val name=input.text.toString().trim()
    if(!name.matches(Regex("[A-Za-z0-9_]{3,16}"))) {
     input.error="Use 3–16 letters, numbers or underscores"
    } else {
     val uuid=UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).toByteArray(Charsets.UTF_8))
     prefs.edit().putString("name",name).putString("uuid",uuid.toString()).apply()
     render()
    }
   }
  })
  if(current!=null) {
   label("Offline UUID: ${prefs.getString("uuid","")}")
   root.addView(Button(this).apply { text="Clear profile"; setOnClickListener { prefs.edit().clear().apply(); render() } })
  }
  label("Local profile only. No Microsoft sign-in or ownership verification. Offline profiles do not authenticate with online-mode servers.")
  label("Game launching is not connected yet.")
  root.addView(Button(this).apply { text="Back"; setOnClickListener { finish() } })
  setContentView(ScrollView(this).apply { addView(root) })
 }
}
