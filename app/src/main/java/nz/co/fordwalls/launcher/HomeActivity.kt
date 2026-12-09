package nz.co.fordwalls.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.util.AtomicFile
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.math.abs

class HomeActivity : Activity() {
 private val navy = Color.rgb(16,28,48)
 private val blue = Color.rgb(82,182,249)
 private val white = Color.WHITE
 private val prefs by lazy { getSharedPreferences("fw", MODE_PRIVATE) }
 private val store by lazy { AtomicFile(File(filesDir,"layout.json")) }
 private val launcher by lazy { requireNotNull(getSystemService(LauncherApps::class.java)) }
 private val manager by lazy { AppWidgetManager.getInstance(this) }
 private val host by lazy { AppWidgetHost(this, 1942) }
 private var state = LayoutState()
 private val folders = linkedMapOf<String, MutableList<String>>()
 private val widgets = mutableListOf<Pair<Int,Int>>() // page index, host id
 private var pendingWidget = -1
 private var pendingPage = 0
 private var drawer = false
 private var checking = false
 private var updateMessage = ""
 private var recoveryNeeded = false
 private lateinit var root: LinearLayout
 private data class App(val key:String,val label:String,val component:ComponentName)
 private var apps = listOf<App>()

 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  restore()
  pendingWidget=savedInstanceState?.getInt("pending",-1) ?: -1
  pendingPage=savedInstanceState?.getInt("pendingPage",0) ?: 0
  refreshApps(); render()
 }
 override fun onSaveInstanceState(outState:Bundle) {
  outState.putInt("pending",pendingWidget); outState.putInt("pendingPage",pendingPage)
  super.onSaveInstanceState(outState)
 }
 override fun onStart() { super.onStart(); runCatching { host.startListening() } }
 override fun onStop() { runCatching { host.stopListening() }; super.onStop() }
 override fun onResume() {
  super.onResume(); refreshApps(); if(!drawer) render()
  if(prefs.getBoolean("autoCheck",true) && System.currentTimeMillis()-prefs.getLong("lastCheck",0)>86400000L) checkUpdates(false)
 }
 override fun onNewIntent(intent:Intent) { super.onNewIntent(intent); drawer=false; render() }
 @Deprecated("Framework back for alpha")
 override fun onBackPressed() { drawer=false; render() }

 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun shape(color:Int,r:Int=16)=GradientDrawable().apply { setColor(color); cornerRadius=dp(r).toFloat() }
 private fun text(s:String,size:Float=14f)=TextView(this).apply { text=s; textSize=size; setTextColor(white); gravity=Gravity.CENTER }
 private fun button(s:String, action:()->Unit)=Button(this).apply {
  text=s; isAllCaps=false; setTextColor(white); background=shape(navy); setPadding(dp(8),dp(4),dp(8),dp(4))
  setOnClickListener { action() }
 }
 private fun row()=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
 private fun col()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
 private fun addEqual(parent:LinearLayout,v:View) { parent.addView(v,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))}) }
 private fun refreshApps() {
  apps=runCatching { launcher.getActivityList(null,Process.myUserHandle()).map {
   App(it.componentName.flattenToString(),it.label.toString(),it.componentName)
  }.distinctBy { it.key }.sortedBy { it.label.lowercase() } }.getOrDefault(apps)
 }
 private fun save() {
  if(recoveryNeeded){toast("Layout recovery required; changes will not be saved");return}
  val json=JSONObject().put("schema",1).put("columns",state.columns).put("page",state.page).put("locked",state.locked)
   .put("pages",JSONArray(state.pages.map{JSONArray(it)})).put("dock",JSONArray(state.dock))
   .put("folders",JSONObject(folders.mapValues{JSONArray(it.value)}))
   .put("widgets",JSONArray(widgets.map{JSONArray(listOf(it.first,it.second))}))
  var stream:java.io.FileOutputStream?=null
  try { val s=store.startWrite(); stream=s; s.write(json.toString().toByteArray()); store.finishWrite(s) }
  catch(e:Exception){ stream?.let{store.failWrite(it)}; toast("Layout could not be saved") }
 }
 private fun restore() {
  if(!store.baseFile.exists() && !File(filesDir,"layout.json.bak").exists()) return
  try {
   val j=JSONObject(String(store.readFully(),Charsets.UTF_8))
   require(j.getInt("schema")==1)
   fun strings(a:JSONArray)=MutableList(a.length()){a.getString(it)}
   val p=j.getJSONArray("pages")
   val restored=LayoutState(MutableList(p.length()){strings(p.getJSONArray(it))},strings(j.getJSONArray("dock")),j.getInt("columns"),j.optInt("page"),j.optBoolean("locked"))
   restored.normalize()
   val f=j.getJSONObject("folders"); val fs=linkedMapOf<String,MutableList<String>>()
   f.keys().forEach{fs[it]=strings(f.getJSONArray(it))}
   val w=j.getJSONArray("widgets"); val ws=MutableList(w.length()){ val a=w.getJSONArray(it); a.getInt(0) to a.getInt(1) }
   state=restored; folders.putAll(fs); widgets.addAll(ws)
  } catch(e:Exception) {
   // Preserve unreadable data, never silently overwrite the only recovery copy.
   recoveryNeeded=true
   runCatching { File(filesDir,"layout-unreadable-"+System.currentTimeMillis()+".json").writeBytes(store.readFully()) }
   toast("Layout recovery needed; original retained where possible")
  }
 }
 private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
 private fun launch(key:String) {
  if(key.startsWith("folder:")) {
   val name=key.removePrefix("folder:")
   val list=folders[name].orEmpty()
   AlertDialog.Builder(this).setTitle(name).setItems(list.map{label(it)}.toTypedArray()){_,i->launch(list[i])}.setNegativeButton("Close",null).show()
   return
  }
  val c=ComponentName.unflattenFromString(key) ?: return
  runCatching { launcher.startMainActivity(c,Process.myUserHandle(),null,null) }.onFailure{toast("Application unavailable")}
 }
 private fun label(key:String)=if(key.startsWith("folder:")) key.removePrefix("folder:") else apps.firstOrNull{it.key==key}?.label ?: "Unavailable"
 private fun tile(key:String, fromDrawer:Boolean=false, dock:Boolean=false):View {
  val cell=col().apply { gravity=Gravity.CENTER; setPadding(dp(2),dp(7),dp(2),dp(7)); isClickable=true; isFocusable=true }
  val icon=ImageView(this).apply { scaleType=ImageView.ScaleType.FIT_CENTER }
  val app=apps.firstOrNull{it.key==key}
  val drawable=app?.let { runCatching { packageManager.getActivityIcon(it.component) }.getOrNull() }
  if(drawable!=null) {icon.setImageDrawable(drawable);cell.addView(icon,LinearLayout.LayoutParams(dp(45),dp(45)))}
  else cell.addView(text(if(key.startsWith("folder:")) "▦" else "?",32f),LinearLayout.LayoutParams(dp(45),dp(45)))
  cell.addView(text(label(key),12f).apply{maxLines=2; setShadowLayer(3f,0f,1f,Color.BLACK)})
  cell.contentDescription=label(key)
  cell.setOnClickListener{launch(key)}
  cell.setOnLongClickListener{
   if(fromDrawer) appMenu(key) else if(!state.locked) AlertDialog.Builder(this).setTitle(label(key))
    .setItems(arrayOf("Remove from layout","Move to dock","App info")){_,i->
     val list=if(dock) state.dock else state.pages[state.page]
     when(i){0->{list.remove(key);save();render()}
      1->{if(!dock && state.add(key,true)){list.remove(key);save();render()}}
      2->appInfo(key)}
    }.show()
   true
  }
  return cell
 }
 private fun appInfo(key:String) {
  ComponentName.unflattenFromString(key)?.let { c -> runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+c.packageName))) } }
 }
 private fun appMenu(key:String) {
  AlertDialog.Builder(this).setTitle(label(key)).setItems(arrayOf("Add to home page","Add to dock","Add to folder","App info")){_,i->
   when(i){0,1->{if(state.add(key,i==1)){save();drawer=false;render()}else toast("Layout locked, full or already added")}
    2->addToFolder(key);3->appInfo(key)}
  }.show()
 }
 private fun addToFolder(key:String) {
  if(state.locked){toast("Layout locked");return}
  val names=folders.keys.toList()
  fun create() {
   val input=EditText(this).apply{hint="Folder name";setSingleLine()}
   AlertDialog.Builder(this).setTitle("New folder").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Create"){_,_->
    val name=input.text.toString().trim()
    if(name.isBlank() || name in folders || !state.add("folder:"+name)){toast("Invalid name or page full");return@setPositiveButton}
    folders[name]=mutableListOf(key);save();drawer=false;render()
   }.show()
  }
  AlertDialog.Builder(this).setTitle("Add to folder").setItems((names+"New folder").toTypedArray()){_,i->
   if(i==names.size)create() else {val list=folders.getValue(names[i]);if(key !in list)list.add(key);save();drawer=false;render()}
  }.show()
 }
 private fun grid(keys:List<String>,columns:Int,fromDrawer:Boolean=false):LinearLayout {
  val out=col()
  keys.chunked(columns).forEach{ chunk->
   val r=row();chunk.forEach{addEqual(r,tile(it,fromDrawer))}
   repeat(columns-chunk.size){addEqual(r,View(this))};out.addView(r)
  }
  return out
 }
 private fun render() {
  state.normalize()
  root=col().apply { setPadding(dp(10),dp(4),dp(10),dp(8));setBackgroundColor(if(drawer) navy else Color.TRANSPARENT) }
  setContentView(root)
  root.setOnApplyWindowInsetsListener{v,i->
   if(Build.VERSION.SDK_INT >= 30) {
    val insets=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
    v.setPadding(dp(10)+insets.left,dp(4)+insets.top,dp(10)+insets.right,dp(8)+insets.bottom)
   } else { v.setPadding(dp(10)+i.systemWindowInsetLeft,dp(4)+i.systemWindowInsetTop,dp(10)+i.systemWindowInsetRight,dp(8)+i.systemWindowInsetBottom) };i
  }
  root.requestApplyInsets()
  if(drawer){renderDrawer();return}
  val bar=row();addEqual(bar,button("FW • Settings"){settings()});addEqual(bar,button("Apps ↑"){drawer=true;render()});root.addView(bar)
  val content=col()
  val scroll=ScrollView(this).apply{isFillViewport=true;addView(content)}
  root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(state.pages[state.page].isEmpty() && widgets.none{it.first==state.page}) content.addView(text("Your home, your rules.\nOpen Apps and hold an icon to begin.",16f).apply{setShadowLayer(3f,0f,1f,Color.BLACK);setPadding(0,dp(40),0,dp(20))})
  content.addView(grid(state.pages[state.page],state.columns))
  widgets.filter{it.first==state.page}.forEach{(_,id)->
   val info=manager.getAppWidgetInfo(id)
   if(info!=null) runCatching {
    val widget=host.createView(this,id,info)
    content.addView(widget,LinearLayout.LayoutParams(-1,dp(130)))
   }
   if(!state.locked)content.addView(button("Remove widget"){widgets.removeAll{it.second==id};runCatching{host.deleteAppWidgetId(id)};save();render()})
  }
  val pages=row();addEqual(pages,button("‹"){state.next(-1);save();render()});addEqual(pages,text("Page "+(state.page+1)+" / "+state.pages.size));addEqual(pages,button("›"){state.next(1);save();render()});root.addView(pages)
  if(state.dock.isNotEmpty()){
   val d=row().apply{background=shape(Color.argb(210,16,28,48))}
   state.dock.forEach{addEqual(d,tile(it,dock=true))};root.addView(d)
  }
 }
 private fun renderDrawer() {
  val bar=row();addEqual(bar,button("Home"){drawer=false;render()});addEqual(bar,text("Applications",20f));root.addView(bar)
  val search=EditText(this).apply{hint="Search applications";setSingleLine();setTextColor(white);setHintTextColor(Color.LTGRAY)}
  root.addView(search)
  val list=col();val scroll=ScrollView(this).apply{addView(list)};root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  fun populate(q:String){list.removeAllViews();list.addView(grid(apps.filter{it.label.contains(q,true)}.map{it.key},state.columns,true))}
  search.addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){populate(s?.toString().orEmpty())}
   override fun afterTextChanged(s:android.text.Editable?){}
  })
  populate("");root.isFocusableInTouchMode=true;root.requestFocus()
 }
 private fun settings() {
  val options=arrayOf("Set / change default home","Add home page","Grid columns: "+state.columns,"Layout lock: "+state.locked,"Add Android widget","Open FW Hub","Automatic update checks: "+prefs.getBoolean("autoCheck",true),"Check launcher releases"+(if(updateMessage.isNotEmpty()) " • last check available" else ""),"Android settings")
  AlertDialog.Builder(this).setTitle("FW Launcher • Alpha").setItems(options){_,i->
   when(i){
    0->{val rm=requireNotNull(getSystemService(RoleManager::class.java));if(!rm.isRoleHeld(RoleManager.ROLE_HOME))startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME),51) else startActivity(Intent(Settings.ACTION_HOME_SETTINGS))}
    1->{if(!state.locked && state.pages.size<12){state.pages.add(mutableListOf());state.page=state.pages.lastIndex;save();render()}}
    2->{if(!state.locked)AlertDialog.Builder(this).setTitle("Grid columns").setItems((3..7).map{it.toString()}.toTypedArray()){_,p->state.columns=p+3;save();render()}.show()}
    3->{state.locked=!state.locked;save();render()}
    4->pickWidget()
    5->{val intent=packageManager.getLaunchIntentForPackage("nz.co.fordwalls.hub");if(intent!=null)startActivity(intent)else toast("FW Hub is not installed")}
    6->{prefs.edit().putBoolean("autoCheck",!prefs.getBoolean("autoCheck",true)).apply();toast("Update preference saved")}
    7->checkUpdates(true)
    8->startActivity(Intent(Settings.ACTION_SETTINGS))
   }
  }.setNegativeButton("Close",null).show()
 }
 private fun pickWidget() {
  if(state.locked || pendingWidget!=-1)return
  val providers=manager.installedProviders.sortedBy{it.loadLabel(packageManager).lowercase()}
  if(providers.isEmpty()){toast("No available widgets");return}
  AlertDialog.Builder(this).setTitle("Choose widget").setItems(providers.map{it.loadLabel(packageManager)}.toTypedArray()){_,i->
   val p=providers[i];pendingWidget=host.allocateAppWidgetId();pendingPage=state.page
   if(manager.bindAppWidgetIdIfAllowed(pendingWidget,p.provider)) configureWidget()
   else runCatching{startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,pendingWidget).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,p.provider),52)}.onFailure{cancelWidget()}
  }.show()
 }
 private fun configureWidget(){
  val info=manager.getAppWidgetInfo(pendingWidget)
  if(info==null){cancelWidget();return}
  if(info.configure!=null)runCatching{host.startAppWidgetConfigureActivityForResult(this,pendingWidget,0,53,null)}.onFailure{cancelWidget()}
  else finishWidget()
 }
 private fun cancelWidget(){if(pendingWidget!=-1)runCatching{host.deleteAppWidgetId(pendingWidget)};pendingWidget=-1;toast("Widget not added")}
 private fun finishWidget(){if(pendingWidget!=-1){widgets.add(pendingPage.coerceIn(0,state.pages.lastIndex) to pendingWidget);pendingWidget=-1;save();render()}}
 @Deprecated("Framework activity results for widget hosts")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  when(requestCode){52->if(resultCode==RESULT_OK)configureWidget()else cancelWidget();53->if(resultCode==RESULT_OK)finishWidget()else cancelWidget()}
 }
 private fun checkUpdates(manual:Boolean){
  if(checking){if(manual)toast("Already checking");return}
  checking=true
  prefs.edit().putLong("lastCheck",System.currentTimeMillis()).apply()
  Thread{
   var connection:HttpsURLConnection?=null
   val result=runCatching{
    val c=URL("https://api.github.com/repos/sargteapot/Fw-Launcher/releases/latest").openConnection() as HttpsURLConnection
    connection=c;c.connectTimeout=5000;c.readTimeout=5000;c.instanceFollowRedirects=false
    c.setRequestProperty("Accept","application/vnd.github+json")
    when(c.responseCode){
     404->"No stable release published yet."
     200->{val body=c.inputStream.bufferedReader().use { reader -> val buf=CharArray(4096); val out=StringBuilder(); while(true){val n=reader.read(buf);if(n<0)break;require(out.length+n<=262144);out.append(buf,0,n)};out.toString() };val tag=JSONObject(body).getString("tag_name");"Latest published release: "+tag+". Verify signing and catalogue status before installing."}
     else->"Release check unavailable."
    }
   }.getOrDefault("Release check unavailable.")
   connection?.disconnect()
   runOnUiThread{checking=false;updateMessage=result;if(manual && !isFinishing && !isDestroyed)AlertDialog.Builder(this).setTitle("FW Launcher updates").setMessage(result).setPositiveButton("Close",null).show()}
  }.start()
 }
}
