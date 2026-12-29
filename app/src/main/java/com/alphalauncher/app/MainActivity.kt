package com.alphalauncher.app
import android.app.Activity
import android.app.ActivityManager
import android.os.Bundle
import android.os.Build
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.*

class MainActivity : Activity() {
 private val bg = Color.parseColor("#090812")
 private val panel = Color.parseColor("#1C1830")
 private val accent = Color.parseColor("#A56AFF")
 private val prefs by lazy { getSharedPreferences("alpha", MODE_PRIVATE) }
 private fun dp(n:Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
 private fun label(s:String, size:Float, color:Int=Color.WHITE) = TextView(this).apply {
  text=s; textSize=size; setTextColor(color); setPadding(dp(12),dp(8),dp(12),dp(8))
 }
 private fun button(s:String, action:()->Unit) = Button(this).apply {
  text=s; isAllCaps=false; setTextColor(Color.WHITE)
  background=GradientDrawable().apply { setColor(panel); cornerRadius=dp(12).toFloat() }
  setOnClickListener { action() }
 }
 @Deprecated("Legacy activity result")
 override fun onActivityResult(requestCode:Int, resultCode:Int, data:android.content.Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode != 404 || resultCode != RESULT_OK) return
  val uri=data?.data ?: return
  val progress=android.app.ProgressDialog(this).apply { setMessage("Importing runtime bundle…"); setCancelable(false); show() }
  Thread {
   try {
    val name=RuntimeManager(this).importBundle(uri)
    runOnUiThread { progress.dismiss(); Toast.makeText(this,"Imported $name (execution not enabled)",Toast.LENGTH_LONG).show(); showPage("Performance") }
   } catch(e:Exception) {
    runOnUiThread { progress.dismiss(); Toast.makeText(this,"Import failed: ${e.message}",Toast.LENGTH_LONG).show() }
   }
  }.start()
 }
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); showPage("Home") }
 private fun chooseVersion() {
  val installer = VersionInstaller(this)
  val progress = android.app.ProgressDialog(this).apply { setMessage("Loading official versions…"); setCancelable(false); show() }
  Thread {
   try {
    val versions = installer.versions()
    runOnUiThread {
     progress.dismiss()
     android.app.AlertDialog.Builder(this).setTitle("Minecraft releases")
      .setItems(versions.map { it.id }.toTypedArray()) { _, index -> downloadVersion(versions[index]) }
      .setNegativeButton("Cancel", null).show()
    }
   } catch (e: Exception) {
    runOnUiThread { progress.dismiss(); Toast.makeText(this, "Version list failed: ${e.message}", Toast.LENGTH_LONG).show() }
   }
  }.start()
 }
 private fun downloadVersion(version: VersionInstaller.Version) {
  val progress = android.app.ProgressDialog(this).apply { setMessage("Downloading ${version.id} client…"); setCancelable(false); show() }
  Thread {
   try {
    VersionInstaller(this).install(version)
    GameFiles(this).install(version.id) { message ->
     runOnUiThread { if (!isFinishing) progress.setMessage(message) }
    }
    runOnUiThread { progress.dismiss(); Toast.makeText(this, "Libraries and assets downloaded", Toast.LENGTH_LONG).show() }
   } catch (e: Exception) {
    runOnUiThread { progress.dismiss(); Toast.makeText(this, "Download failed: ${e.message}", Toast.LENGTH_LONG).show() }
   }
  }.start()
 }
 private fun showPage(page:String) {
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(bg) }
  root.addView(label("ALPHA LAUNCHER",24f,accent).apply { typeface=Typeface.DEFAULT_BOLD })
  val nav=HorizontalScrollView(this)
  val tabs=LinearLayout(this)
  for (name in listOf("Home","Instances","Performance","Recovery")) tabs.addView(button(name) { showPage(name) })
  nav.addView(tabs); root.addView(nav)
  val scroll=ScrollView(this)
  val content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),dp(12),dp(12),dp(12)) }
  scroll.addView(content); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f)); setContentView(root)
  when(page) {
   "Home" -> {
    content.addView(label("Welcome to Alpha Launcher",23f))
    content.addView(label("Minecraft Java Edition • 1.16+",16f,accent))
    content.addView(button("Download Minecraft 1.16.5") {
     val installer=VersionInstaller(this)
     val progress=android.app.ProgressDialog(this).apply { setMessage("Finding official 1.16.5 release…"); setCancelable(false); show() }
     Thread {
      try {
       val version=installer.versions().firstOrNull { it.id=="1.16.5" } ?: error("Release not found")
       runOnUiThread { progress.dismiss(); if (!isFinishing) downloadVersion(version) }
      } catch(e:Exception) {
       runOnUiThread { progress.dismiss(); if (!isFinishing) Toast.makeText(this,"Release lookup failed: ${e.message}",Toast.LENGTH_LONG).show() }
      }
     }.start()
    })
    content.addView(button("Download other releases") { chooseVersion() })
    content.addView(button("Check 1.16.5 play readiness") {
     val report=PlayReadiness(this).report()
     val message=TextView(this).apply { text=report; setTextIsSelectable(true); setPadding(dp(12),dp(12),dp(12),dp(12)) }
     android.app.AlertDialog.Builder(this).setTitle("Play readiness")
      .setView(ScrollView(this).apply { addView(message) }).setPositiveButton("Close",null).show()
    })
    content.addView(button("Manage instances") { showPage("Instances") })
    content.addView(label("Foundation v0.1.0 — game launching is not yet implemented.",15f))
   }
   "Instances" -> {
    content.addView(label("Instance profiles",22f))
    val version=EditText(this).apply { hint="Version, e.g. 1.21.11"; setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY); setSingleLine() }
    content.addView(version)
    content.addView(button("Save profile") {
     val v=version.text.toString().trim()
     val minor=Regex("""1\.(\d+)(?:\.\d+)?""").matchEntire(v)?.groupValues?.get(1)?.toIntOrNull()
     if(minor != null && minor>=16) {
      val all=prefs.getStringSet("profiles",emptySet())!!.toMutableSet()
      all.add(v); prefs.edit().putStringSet("profiles",all).apply(); showPage("Instances")
     } else Toast.makeText(this,"Enter a version 1.16 or newer",Toast.LENGTH_SHORT).show()
    })
    prefs.getStringSet("profiles",emptySet())!!.sorted().forEach { content.addView(label("Profile: $it",16f)) }
   }
   "Performance" -> {
    val am=getSystemService(ACTIVITY_SERVICE) as ActivityManager
    val mem=ActivityManager.MemoryInfo(); am.getMemoryInfo(mem)
    content.addView(label("Device overview",22f))
    content.addView(label("Device: ${Build.MANUFACTURER} ${Build.MODEL}",16f))
    content.addView(label("CPU cores: ${Runtime.getRuntime().availableProcessors()}",16f))
    content.addView(label("ABI: ${Build.SUPPORTED_ABIS.joinToString()}",16f))
    content.addView(label("Available RAM: ${mem.availMem / 1048576} MB",16f))
    content.addView(button("Offline player profile") {
     startActivity(android.content.Intent(this,AccountActivity::class.java))
    })
    content.addView(button("Mod profiles") {
     startActivity(android.content.Intent(this,ModProfilesActivity::class.java))
    })
    content.addView(button("AlphaBoost performance presets") {
     startActivity(android.content.Intent(this,AlphaBoostActivity::class.java))
    })
    content.addView(button("Audio settings and output test") {
     startActivity(android.content.Intent(this,AudioSettingsActivity::class.java))
    })
    content.addView(button("Audit Minecraft graphics natives") {
     val report=try { NativeGraphicsAudit(this).report() } catch(e:Exception) { "Audit failed: ${e.message}" }
     val message=TextView(this).apply { text=report; setTextIsSelectable(true); setPadding(dp(12),dp(12),dp(12),dp(12)) }
     android.app.AlertDialog.Builder(this).setTitle("Native graphics audit")
      .setView(ScrollView(this).apply { addView(message) }).setPositiveButton("Close",null).show()
    })
    content.addView(button("Experimental Minecraft 1.16.5 launch test") {
     android.app.AlertDialog.Builder(this).setTitle("Experimental launch test")
      .setMessage("This is not playable yet. Requires Java 8, downloaded game files and Android-compatible natives. The test process may crash.")
      .setPositiveButton("Run test") { _, _ ->
       startActivity(android.content.Intent(this,GameLaunchTestActivity::class.java))
      }.setNegativeButton("Cancel",null).show()
    })
    content.addView(button("Check Minecraft 1.16.5 play readiness") {
     val report=PlayReadiness(this).report()
     val message=TextView(this).apply { text=report; setTextIsSelectable(true); setPadding(dp(12),dp(12),dp(12),dp(12)) }
     android.app.AlertDialog.Builder(this).setTitle("Play readiness")
      .setView(ScrollView(this).apply { addView(message) }).setPositiveButton("Close",null).show()
    })
    content.addView(button("Preview game surface") {
     startActivity(android.content.Intent(this,GameSurfaceActivity::class.java))
    })
    content.addView(button("Test keyboard, mouse and controller") {
     startActivity(android.content.Intent(this,InputTestActivity::class.java))
    })
    content.addView(button("Customize touch controls") {
     startActivity(android.content.Intent(this,TouchControlsActivity::class.java))
    })
    content.addView(button("Test OpenGL ES graphics") {
     startActivity(android.content.Intent(this,GraphicsTestActivity::class.java))
    })
    content.addView(button("Java runtime requirements") {
     android.app.AlertDialog.Builder(this).setTitle("Java runtime requirements").setMessage(RuntimeManager(this).report()).setPositiveButton("Close", null).show()
    })
    content.addView(button("Preview Minecraft launch arguments") {
     try {
      val preview=LaunchArguments(this).preview()
      val message=TextView(this).apply { text=preview.report(); setTextIsSelectable(true); setPadding(dp(12),dp(12),dp(12),dp(12)) }
      android.app.AlertDialog.Builder(this).setTitle("Launch argument preview")
       .setView(ScrollView(this).apply { addView(message) }).setPositiveButton("Close",null).show()
     } catch(e:Exception) { Toast.makeText(this,e.message ?: "Preview failed",Toast.LENGTH_LONG).show() }
    })
    content.addView(button("Prepare Minecraft 1.16.5") {
     try {
      val plan=LaunchPlan(this).prepare("1.16.5")
      android.app.AlertDialog.Builder(this).setTitle("Launch preparation")
       .setMessage(plan.report()).setPositiveButton("Close", null).show()
     } catch(e:Exception) {
      Toast.makeText(this,e.message ?: "Preparation failed",Toast.LENGTH_LONG).show()
     }
    })
    content.addView(button("Check runtime compatibility") {
     android.app.AlertDialog.Builder(this).setTitle("Runtime preflight")
      .setMessage(RuntimeCompatibility(this).report()).setPositiveButton("Close", null).show()
    })
    content.addView(button("Test native runtime loading") {
     val runtimes=RuntimeManager(this).installed().filter { it.endsWith("-arm64-v8a") }
     if (runtimes.isEmpty()) {
      Toast.makeText(this,"Import an ARM64 runtime first",Toast.LENGTH_LONG).show()
     } else {
      android.app.AlertDialog.Builder(this).setTitle("Select runtime")
       .setItems(runtimes.toTypedArray()) { _, index ->
        startActivity(android.content.Intent(this,RuntimeProbeActivity::class.java).putExtra("runtime",runtimes[index]))
       }.setNegativeButton("Cancel",null).show()
     }
    })
    content.addView(button("Test JVM startup (experimental)") {
     val runtimes=RuntimeManager(this).installed().filter { it.endsWith("-arm64-v8a") }
     if (runtimes.isEmpty()) Toast.makeText(this,"Import an ARM64 runtime first",Toast.LENGTH_LONG).show()
     else android.app.AlertDialog.Builder(this).setTitle("Select runtime for JVM test")
      .setMessage("Experimental: the diagnostic process may crash if the runtime is incompatible.")
      .setPositiveButton("Select") { _, _ ->
       android.app.AlertDialog.Builder(this).setTitle("Select runtime")
        .setItems(runtimes.toTypedArray()) { _, index ->
         startActivity(android.content.Intent(this,RuntimeProbeActivity::class.java)
          .putExtra("runtime",runtimes[index]).putExtra("startJvm",true))
        }.setNegativeButton("Cancel",null).show()
      }.setNegativeButton("Cancel",null).show()
    })
    content.addView(button("Inspect ARM64 runtime dependencies") {
     val progress=android.app.ProgressDialog(this).apply { setMessage("Inspecting runtime libraries…"); setCancelable(false); show() }
     Thread {
      val report=try { RuntimeElfInspector(this).report() } catch(e:Exception) { "Inspection failed: ${e.message}" }
      runOnUiThread {
       progress.dismiss()
       if (!isFinishing) android.app.AlertDialog.Builder(this).setTitle("Runtime dependency report")
        .setMessage(report).setPositiveButton("Close", null).show()
      }
     }.start()
    })
    content.addView(button("Import Android runtime ZIP") {
     val intent=android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
      addCategory(android.content.Intent.CATEGORY_OPENABLE); type="application/zip"
     }
     startActivityForResult(intent,404)
    })
    content.addView(label("Imported runtimes: ${RuntimeManager(this).installed().joinToString().ifEmpty { "none" }}",15f))
    content.addView(label("Runtime execution and AlphaBoost tuning are planned.",15f,accent))
   }
   "Recovery" -> {
    content.addView(label("Alpha Doctor",22f))
    content.addView(label("Crash recovery is planned. No mods or worlds are modified by this build.",16f))
   }
  }
 }
}
