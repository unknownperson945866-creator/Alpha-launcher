package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.widget.*
import java.io.File
import java.util.UUID

class ModProfilesActivity : Activity() {
 private val prefs by lazy { getSharedPreferences("alpha_mods", MODE_PRIVATE) }
 private val root by lazy { File(filesDir,"mod_profiles").apply { mkdirs() } }
 private var selected: String? = null
 private val names get() = prefs.getStringSet("profiles",emptySet())!!.toList().sorted()
 private fun folder(name:String) = File(root,name).apply { mkdirs() }
 private fun render() {
  val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#090812")); setPadding(24,24,24,24) }
  fun label(s:String) { body.addView(TextView(this).apply { text=s; textSize=18f; setTextColor(Color.WHITE); setPadding(0,8,0,8) }) }
  fun button(s:String, action:()->Unit) { body.addView(Button(this).apply { text=s; setOnClickListener { action() } }) }
  label("Mod profiles")
  label("Microsoft login and ownership verification are not implemented yet.")
  val input=EditText(this).apply { hint="Profile name"; setSingleLine(); setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY) }
  body.addView(input)
  button("Create profile") {
   val name=input.text.toString().trim()
   if(name.matches(Regex("[A-Za-z0-9 _-]{1,40}"))) {
    prefs.edit().putStringSet("profiles",(names+name).toSet()).apply()
    selected=name; render()
   } else Toast.makeText(this,"Use 1–40 letters, numbers, spaces, _ or -",Toast.LENGTH_LONG).show()
  }
  names.forEach { name -> button("Open $name") { selected=name; render() } }
  selected?.let { name ->
   label("Selected: $name")
   button("Import mod JAR") {
    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/java-archive" },701)
   }
   folder(name).listFiles()?.filter { it.extension=="jar" }?.sortedBy { it.name }?.forEach { file ->
    label(file.name)
    button("Remove ${file.name}") {
     android.app.AlertDialog.Builder(this).setMessage("Remove this mod from the profile?")
      .setPositiveButton("Remove") { _,_ -> file.delete(); render() }.setNegativeButton("Cancel",null).show()
    }
   }
  }
  label("Local storage only. Fabric/Forge installation and game launching are not connected.")
  button("Back") { finish() }
  setContentView(ScrollView(this).apply { addView(body) })
 }
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); selected=savedInstanceState?.getString("selected"); render() }
 override fun onSaveInstanceState(outState:Bundle) { super.onSaveInstanceState(outState); outState.putString("selected",selected) }
 @Deprecated("Legacy activity result")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=701 || resultCode!=RESULT_OK) return
  val uri=data?.data ?: return
  val name=selected ?: return
  if(name !in names) return
  try {
   var display="mod.jar"
   contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use { if(it.moveToFirst()) display=it.getString(0) ?: display }
   require(display.endsWith(".jar",true)) { "Select a JAR file" }
   val safe=display.replace(Regex("[^A-Za-z0-9._-]"),"_").take(100)
   val dest=File(folder(name),"${UUID.randomUUID()}-$safe")
   try {
    contentResolver.openInputStream(uri)!!.use { input -> dest.outputStream().use { output ->
     val buffer=ByteArray(8192); var total=0L
     while(true) { val n=input.read(buffer); if(n<0) break; total+=n; require(total<=256L*1024*1024) { "Mod exceeds 256 MB" }; output.write(buffer,0,n) }
    } }
   } catch(e:Exception) { dest.delete(); throw e }
   render()
  } catch(e:Exception) { Toast.makeText(this,"Import failed: ${e.message}",Toast.LENGTH_LONG).show() }
 }
}
