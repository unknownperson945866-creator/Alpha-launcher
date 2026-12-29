package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.*

class AccountActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply {
   orientation=LinearLayout.VERTICAL
   setBackgroundColor(Color.parseColor("#090812"))
   setPadding(24,24,24,24)
  }
  fun label(s:String) { root.addView(TextView(this).apply { text=s; textSize=18f; setTextColor(Color.WHITE); setPadding(0,12,0,12) }) }
  label("Microsoft account")
  label("Status: Not signed in")
  label("Microsoft sign-in and Minecraft ownership verification are not connected yet.")
  label("An approved application registration is required before sign-in can be enabled.")
  label("No account credentials are collected by this screen.")
  root.addView(Button(this).apply { text="Back"; setOnClickListener { finish() } })
  setContentView(ScrollView(this).apply { addView(root) })
 }
}
