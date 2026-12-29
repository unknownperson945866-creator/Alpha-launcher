package com.alphalauncher.app

import android.app.Activity
import android.os.Bundle
import android.view.MotionEvent
import android.view.Gravity
import android.widget.*

class TouchControlsActivity : Activity() {
 private val names=listOf("Forward","Back","Left","Right","Jump","Attack","Use","Inventory")
 private val prefs by lazy { getSharedPreferences("touch_layout", MODE_PRIVATE) }
 private lateinit var area: FrameLayout
 private lateinit var status: TextView
 private var editing=true
 private val positions=mutableMapOf<String,Pair<Float,Float>>()
 private val active=mutableMapOf<Int,String>()
 private val defaults=listOf(.16f to .52f,.16f to .82f,.06f to .67f,.26f to .67f,.85f to .75f,.75f to .53f,.88f to .43f,.50f to .85f)
 private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(0xff090812.toInt()) }
  val bar=LinearLayout(this)
  val toggle=Button(this).apply { text="Test input" }
  val reset=Button(this).apply { text="Reset" }
  val save=Button(this).apply { text="Save" }
  val close=Button(this).apply { text="Close"; setOnClickListener { finish() } }
  listOf(toggle,reset,save,close).forEach { bar.addView(it,LinearLayout.LayoutParams(0,-2,1f)) }
  root.addView(bar)
  status=TextView(this).apply { setTextColor(-1); text="Edit: drag buttons to reposition" }
  root.addView(status)
  area=FrameLayout(this)
  root.addView(area,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(root)
  names.forEachIndexed { i,n -> positions[n]=(prefs.getFloat(n+"_x",defaults[i].first) to prefs.getFloat(n+"_y",defaults[i].second)) }
  area.addOnLayoutChangeListener { _,l,t,r,b,ol,ot,or,ob -> if(r-l!=or-ol || b-t!=ob-ot) area.post { render() } }
  toggle.setOnClickListener { active.clear(); editing=!editing; toggle.text=if(editing) "Test input" else "Edit"; status.text=if(editing) "Edit: drag buttons" else "Test: press multiple buttons"; render() }
  reset.setOnClickListener { names.forEachIndexed { i,n -> positions[n]=defaults[i] }; render(); status.text="Defaults restored (save to keep)" }
  save.setOnClickListener { val e=prefs.edit(); positions.forEach { (n,p) -> e.putFloat(n+"_x",p.first).putFloat(n+"_y",p.second) }; e.apply(); status.text="Layout saved" }
 }
 private fun render() {
  if(area.width<=0 || area.height<=0) return
  area.removeAllViews()
  val size=dp(68)
  names.forEach { n ->
   val p=positions[n] ?: return@forEach
   val v=Button(this).apply { text=n; textSize=11f; setTextColor(-1); backgroundTintList=android.content.res.ColorStateList.valueOf(0xff6533a0.toInt()) }
   area.addView(v,FrameLayout.LayoutParams(size,size))
   v.x=(p.first*area.width-size/2f).coerceIn(0f,(area.width-size).coerceAtLeast(0).toFloat())
   v.y=(p.second*area.height-size/2f).coerceIn(0f,(area.height-size).coerceAtLeast(0).toFloat())
   var downX=0f; var downY=0f; var oldX=0f; var oldY=0f
   v.setOnTouchListener { view,event ->
    val id=event.getPointerId(0)
    if(editing) {
     when(event.actionMasked) {
      MotionEvent.ACTION_DOWN -> { downX=event.rawX; downY=event.rawY; oldX=view.x; oldY=view.y }
      MotionEvent.ACTION_MOVE -> {
       view.x=(oldX+event.rawX-downX).coerceIn(0f,(area.width-size).coerceAtLeast(0).toFloat())
       view.y=(oldY+event.rawY-downY).coerceIn(0f,(area.height-size).coerceAtLeast(0).toFloat())
       positions[n]=((view.x+size/2f)/area.width to (view.y+size/2f)/area.height)
      }
     }
    } else {
     when(event.actionMasked) {
      MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> { active[id]=n; view.isPressed=true }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> { active.remove(id); view.isPressed=false }
     }
     status.text="Pressed: "+active.values.joinToString().ifEmpty { "none" }
    }
    true
   }
  }
 }
 override fun onPause() { active.clear(); super.onPause() }
}
