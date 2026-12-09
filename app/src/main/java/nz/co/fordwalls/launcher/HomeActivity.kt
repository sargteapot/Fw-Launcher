package nz.co.fordwalls.launcher

import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import android.appwidget.AppWidgetHostView
import android.graphics.Rect
import android.os.SystemClock
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.ClipData
import android.view.DragEvent
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.WindowManager
import android.text.TextUtils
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

class HomeActivity : ComponentActivity() {
 private val navy = Color.rgb(16,25,35)
 private val panel = Color.rgb(23,36,49)
 private val line = Color.rgb(50,66,83)
 private val blue = Color.rgb(128,186,255)
 private val white = Color.rgb(243,245,248)
 private val muted = Color.rgb(169,184,201)
 private val prefs by lazy { getSharedPreferences("fw", MODE_PRIVATE) }
 private val store by lazy { AtomicFile(File(filesDir,"layout.json")) }
 private val recoveryStore by lazy { AtomicFile(File(filesDir,"layout-recovery.json")) }
 private var lastCommitted:ByteArray?=null
 private val launcher by lazy { requireNotNull(getSystemService(LauncherApps::class.java)) }
 private val manager by lazy { AppWidgetManager.getInstance(this) }
 private val host by lazy { AppWidgetHost(this, 1942) }
 private var state = LayoutState()
 private val folders = linkedMapOf<String, MutableList<String>>()
 private val widgets = mutableListOf<Pair<Int,Int>>() // page index, host id
 private var pendingWidget = -1
 private var pendingPage = 0
 private var drawer = false
 private var drawerTab=0
 private var gestureX=0f
 private var gestureY=0f
 private var gestureStarted=0L
 private var gestureAllowed=false
 private var dragging=false
 private data class DropSlot(val view:View,val index:Int,val dock:Boolean)
 private val dropSlots=mutableListOf<DropSlot>()
 private var highlighted:View?=null
 private var homeScroll:ScrollView?=null
 private val activeWidgets=mutableListOf<AppWidgetHostView>()
 private val widgetHeights=mutableMapOf<Int,Int>()
 private val usage by lazy { getSharedPreferences("launch_counts",MODE_PRIVATE) }
 private var packageDates=mapOf<String,Long>()
 private var checking = false
 private var updateMessage = ""
 private var recoveryNeeded = false
 private lateinit var root: LinearLayout
 private data class App(val key:String,val label:String,val component:ComponentName)
 private var apps = listOf<App>()

 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){
   override fun handleOnBackPressed(){if(drawer){closeDrawer()}else if(state.page!=state.homePage){state.goHome();render()}}
  })
  restore()
  state.goHome()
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
  super.onResume(); refreshApps(); if(!dragging) render()
  if(prefs.getBoolean("autoCheck",true) && System.currentTimeMillis()-prefs.getLong("lastCheck",0)>86400000L) checkUpdates(false)
 }
 override fun onNewIntent(intent:Intent) { super.onNewIntent(intent); drawer=false;state.goHome();render() }
 private fun openDrawer(){drawer=true;drawerTab=0;render()}
 private fun closeDrawer(){
  (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(root.windowToken,0)
  drawer=false;render()
 }
 override fun dispatchTouchEvent(event:MotionEvent):Boolean {
  when(event.actionMasked){
   MotionEvent.ACTION_DOWN->{
    gestureX=event.x;gestureY=event.y;gestureStarted=SystemClock.uptimeMillis()
    gestureAllowed=!drawer && !dragging && activeWidgets.none { w -> val rect=Rect();w.getGlobalVisibleRect(rect) && rect.contains(event.rawX.toInt(),event.rawY.toInt()) }
   }
   MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL->gestureAllowed=false
   MotionEvent.ACTION_UP->{
    val dx=event.x-gestureX;val dy=event.y-gestureY
    val threshold=maxOf(dp(55).toFloat(),ViewConfiguration.get(this).scaledTouchSlop*3f)
    val direction=SwipeNavigation.direction(dx,dy,threshold,gestureAllowed && !dragging && !drawer && SystemClock.uptimeMillis()-gestureStarted<900,homeScroll?.canScrollVertically(1)==true)
    if(direction!=0){
     val cancel=MotionEvent.obtain(event);cancel.action=MotionEvent.ACTION_CANCEL;super.dispatchTouchEvent(cancel);cancel.recycle()
     gestureAllowed=false
     if(direction==2)openDrawer() else {state.next(direction);render()}
     return true
    }
    gestureAllowed=false
   }
  }
  return super.dispatchTouchEvent(event)
 }

 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun shape(color:Int,r:Int=16,stroke:Int=Color.TRANSPARENT)=GradientDrawable().apply { setColor(color);cornerRadius=dp(r).toFloat();if(stroke!=Color.TRANSPARENT)setStroke(dp(1),stroke) }
 private fun text(s:String,size:Float=14f)=TextView(this).apply { text=s; textSize=size; setTextColor(white); gravity=Gravity.CENTER }
 private fun touchSurface(color:Int,r:Int=16,stroke:Int=Color.TRANSPARENT)=RippleDrawable(ColorStateList.valueOf(Color.argb(42,128,186,255)),shape(color,r,stroke),shape(Color.WHITE,r))
 private fun heading(s:String,size:Float=18f)=text(s,size).apply{gravity=Gravity.START;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
 private fun detail(s:String)=text(s,12f).apply{gravity=Gravity.START;setTextColor(muted)}
 private fun sectionLabel(s:String)=detail(s).apply{setTextColor(blue);typeface=Typeface.DEFAULT_BOLD;letterSpacing=.10f;setPadding(dp(4),dp(16),dp(4),dp(8))}
 private fun gap(height:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(height))}
 private fun brandHeader(title:String,subtitle:String):LinearLayout{
  val r=row()
  val art=ImageView(this).apply{setImageResource(R.drawable.fw_launcher_brand);scaleType=ImageView.ScaleType.FIT_CENTER;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
  r.addView(art,LinearLayout.LayoutParams(dp(48),dp(48)).apply{marginEnd=dp(12)})
  val labels=col();labels.addView(heading(title,20f));labels.addView(detail(subtitle))
  r.addView(labels,LinearLayout.LayoutParams(0,-2,1f));return r
 }
 private fun actionRow(glyph:String,title:String,subtitle:String="",action:()->Unit):View{
  val r=row().apply{background=touchSurface(panel,14,line);setPadding(dp(12),dp(10),dp(12),dp(10));minimumHeight=dp(58);isClickable=true;isFocusable=true;contentDescription=if(subtitle.isEmpty())title else "$title, $subtitle";setOnClickListener{action()}}
  val icon=FwGlyph(this,glyph,blue)
  r.addView(icon,LinearLayout.LayoutParams(dp(24),dp(24)).apply{marginEnd=dp(14)})
  val labels=col();labels.addView(heading(title,15f));if(subtitle.isNotEmpty())labels.addView(detail(subtitle))
  r.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
  r.addView(FwGlyph(this,"chevron",muted),LinearLayout.LayoutParams(dp(18),dp(18)))
  return r
 }
 private fun actionTile(glyph:String,title:String,action:()->Unit):View{
  val v=col().apply{gravity=Gravity.CENTER;background=touchSurface(Color.rgb(24,47,70),18,Color.rgb(47,81,111));setPadding(dp(5),dp(14),dp(5),dp(12));minimumHeight=dp(86);isClickable=true;isFocusable=true;contentDescription=title;setOnClickListener{action()}}
  v.addView(FwGlyph(this,glyph,blue),LinearLayout.LayoutParams(dp(26),dp(26)))
  v.addView(text(title,13f).apply{setPadding(0,dp(7),0,0);maxLines=2})
  return v
 }
 private fun sheet(title:String,subtitle:String,build:(LinearLayout,Dialog)->Unit){
  if(isFinishing||isDestroyed)return
  val dialog=Dialog(this)
  val surface=col().apply{background=shape(navy,24,line);setPadding(dp(16),dp(10),dp(16),dp(14))}
  val handle=View(this).apply{background=shape(line,4)}
  surface.addView(handle,LinearLayout.LayoutParams(dp(38),dp(4)).apply{gravity=Gravity.CENTER_HORIZONTAL;bottomMargin=dp(14)})
  surface.addView(brandHeader(title,subtitle))
  surface.addView(gap(14))
  val body=col()
  val scroll=ScrollView(this).apply{isFillViewport=false;isVerticalScrollBarEnabled=false;addView(body)}
  surface.addView(scroll,LinearLayout.LayoutParams(-1,-2))
  build(body,dialog)
  surface.addView(gap(8))
  surface.addView(button("Done"){dialog.dismiss()})
  dialog.setContentView(surface)
  dialog.window?.apply{
   setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
   addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
   setDimAmount(.38f)
   setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
  }
  dialog.show()
  val screen=resources.displayMetrics
  val maxWidth=minOf(screen.widthPixels-dp(16),dp(520)).coerceAtLeast(dp(200))
  val cap=(screen.heightPixels*.80f).toInt()
  dialog.window?.setLayout(maxWidth,WindowManager.LayoutParams.WRAP_CONTENT)
  surface.measure(View.MeasureSpec.makeMeasureSpec(maxWidth,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
  if(surface.measuredHeight>cap){val excess=surface.measuredHeight-cap;scroll.layoutParams=LinearLayout.LayoutParams(-1,(scroll.measuredHeight-excess).coerceAtLeast(dp(96)));dialog.window?.setLayout(maxWidth,WindowManager.LayoutParams.WRAP_CONTENT)}
 }

 private fun button(s:String, action:()->Unit)=Button(this).apply {
  text=s; isAllCaps=false; setTextColor(white); background=touchSurface(panel,14,line); minHeight=dp(48);setPadding(dp(8),dp(4),dp(8),dp(4))
  setOnClickListener { action() }
 }
 private fun row()=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
 private fun col()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
 private fun addEqual(parent:LinearLayout,v:View) { parent.addView(v,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))}) }
 private fun slotHeight()=dp(maxOf(78,prefs.getInt("iconSize",45)+38))
 private fun addSlot(parent:LinearLayout,v:View){
  parent.addView(v,LinearLayout.LayoutParams(0,slotHeight(),1f).apply{setMargins(dp(3),dp(2),dp(3),dp(2))})
 }
 private fun refreshApps() {
  apps=runCatching { launcher.getActivityList(null,Process.myUserHandle()).map {
   App(it.componentName.flattenToString(),it.label.toString(),it.componentName)
  }.distinctBy { it.key }.sortedBy { it.label.lowercase() } }.getOrDefault(apps)
  packageDates=apps.map{it.component.packageName}.distinct().associateWith{pkg->
   runCatching {
    @Suppress("DEPRECATION")
    val info=packageManager.getPackageInfo(pkg,0)
    maxOf(info.firstInstallTime,info.lastUpdateTime)
   }.getOrDefault(0L)
  }
 }
 private fun snapshot()=LayoutSnapshot(state,folders,widgets,widgetHeights)
 private fun applySnapshot(value:LayoutSnapshot){
  state=value.state;folders.clear();folders.putAll(value.folders);widgets.clear();widgets.addAll(value.widgets)
  widgetHeights.clear();widgetHeights.putAll(value.widgetHeights)
 }
 private fun writeVerified(file:AtomicFile,bytes:ByteArray){
  val stream=file.startWrite()
  try{stream.write(bytes);stream.fd.sync();file.finishWrite(stream)}
  catch(e:Exception){file.failWrite(stream);throw e}
  require(file.readFully().contentEquals(bytes)){"Layout write verification failed"}
 }
 private fun exists(file:AtomicFile)=file.baseFile.exists()||File(file.baseFile.path+".bak").exists()||File(file.baseFile.path+".new").exists()
 private fun validBytes(file:AtomicFile):ByteArray?=runCatching{
  val bytes=file.readFully();LayoutCodec.decode(bytes);bytes
 }.getOrNull()
 private fun save():Boolean {
  if(recoveryNeeded){lastCommitted?.let{applySnapshot(LayoutCodec.decode(it))};toast("Layout recovery required; changes will not be saved");return false}
  val bytes=runCatching{LayoutCodec.encode(snapshot()).also{LayoutCodec.decode(it)}}.getOrElse{
   lastCommitted?.let{applySnapshot(LayoutCodec.decode(it))};toast("Invalid layout; changes were not saved");return false
  }
  try{writeVerified(store,bytes)}catch(e:Exception){
   lastCommitted?.let{applySnapshot(LayoutCodec.decode(it))}
   toast("Layout could not be saved; previous layout retained");return false
  }
  lastCommitted=bytes
  if(runCatching{writeVerified(recoveryStore,bytes)}.isFailure)toast("Layout saved, but recovery copy could not be refreshed")
  return true
 }
 private fun restore(){
  val main=validBytes(store)
  val recovery=if(main==null)validBytes(recoveryStore)else null
  val bytes=main ?: recovery
  if(bytes!=null){
   applySnapshot(LayoutCodec.decode(bytes));lastCommitted=bytes
   if(main==null){
    runCatching{if(store.baseFile.exists())store.baseFile.copyTo(File(filesDir,"layout-unreadable-"+System.currentTimeMillis()+".json"))}
    if(runCatching{writeVerified(store,bytes)}.isFailure)recoveryNeeded=true
    toast(if(recoveryNeeded)"Layout recovered; storage needs attention" else "Saved home layout recovered")
   }else if(validBytes(recoveryStore)?.contentEquals(bytes)!=true){
    runCatching{writeVerified(recoveryStore,bytes)}
   }
   return
  }
  lastCommitted=LayoutCodec.encode(snapshot())
  if(exists(store)||exists(recoveryStore)){
   recoveryNeeded=true
   toast("Saved layout cannot be read; original files retained")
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
  runCatching { launcher.startMainActivity(c,Process.myUserHandle(),null,null) }.onSuccess{val p=c.packageName;usage.edit().putLong(p,(usage.getLong(p,0L)+1).coerceAtMost(1000000000L)).apply()}.onFailure{toast("Application unavailable")}
 }
 private fun label(key:String)=if(key.startsWith("folder:")) key.removePrefix("folder:") else apps.firstOrNull{it.key==key}?.label ?: "Unavailable"
 private fun tile(key:String, fromDrawer:Boolean=false, dock:Boolean=false):View {
  val cell=col().apply { gravity=Gravity.CENTER; setPadding(dp(2),dp(7),dp(2),dp(7)); isClickable=true; isFocusable=true }
  val icon=ImageView(this).apply { scaleType=ImageView.ScaleType.FIT_CENTER }
  val app=apps.firstOrNull{it.key==key}
  val drawable=app?.let { runCatching { packageManager.getActivityIcon(it.component) }.getOrNull() }
  if(drawable!=null) {icon.setImageDrawable(drawable);cell.addView(icon,LinearLayout.LayoutParams(dp(prefs.getInt("iconSize",45)),dp(prefs.getInt("iconSize",45))))}
  else cell.addView(text(if(key.startsWith("folder:")) "▦" else "?",32f),LinearLayout.LayoutParams(dp(prefs.getInt("iconSize",45)),dp(prefs.getInt("iconSize",45))))
  cell.addView(text(label(key),12f).apply{maxLines=2;ellipsize=TextUtils.TruncateAt.END;setPadding(0,dp(3),0,0);if(!fromDrawer)setShadowLayer(3f,0f,1f,Color.BLACK)})
  cell.contentDescription=label(key)
  cell.setOnClickListener{launch(key)}
  cell.setOnLongClickListener{
   if(state.locked){appInfo(key);true}
   else {
    val item=DragItem(key,fromDrawer,dock,state.page)
    gestureAllowed=false
    val started=cell.startDragAndDrop(ClipData.newPlainText("FW Launcher icon",""),View.DragShadowBuilder(cell),item,0)
    if(started){
     dragging=true
     if(fromDrawer){
      root.post{
       if(dragging){
        (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(root.windowToken,0)
        drawer=false;render()
       }
      }
     }
    }else if(fromDrawer)appMenu(key) else homeMenu(key,dock)
    true
   }
  }
  return cell
 }
 private data class DragItem(val key:String,val fromDrawer:Boolean,val dock:Boolean,val page:Int)
 private fun homeMenu(key:String,dock:Boolean){
  if(state.locked)return
  AlertDialog.Builder(this).setTitle(label(key)).setItems(arrayOf("Remove from layout","App info","Add widget","Launcher settings")){_,i->
   val list=if(dock)state.dock else state.pages[state.page]
   when(i){
    0->{val index=list.indexOf(key);if(index>=0){list[index]="";save();render()}}
    1->appInfo(key)
    2->pickWidget()
    3->settings()
   }
  }.show()
 }
 private fun hitSlot(x:Float,y:Float):DropSlot?{
  val origin=IntArray(2);root.getLocationOnScreen(origin)
  return dropSlots.firstOrNull{slot->val rect=Rect();slot.view.getGlobalVisibleRect(rect)&&rect.contains((x+origin[0]).toInt(),(y+origin[1]).toInt())}
 }
 private fun highlight(slot:DropSlot?){
  highlighted?.alpha=1f;highlighted=slot?.view;highlighted?.alpha=.55f
 }
 private fun handleDrag(event:DragEvent):Boolean {
  val item=event.localState as? DragItem ?: return false
  when(event.action){
   DragEvent.ACTION_DRAG_STARTED->return !state.locked
   DragEvent.ACTION_DRAG_LOCATION->{highlight(hitSlot(event.x,event.y));return true}
   DragEvent.ACTION_DRAG_EXITED->{highlight(null);return true}
   DragEvent.ACTION_DROP->{
    highlight(null)
    val slot=hitSlot(event.x,event.y)
    if(slot!=null && !state.locked){
     dragging=false
     val same=!item.fromDrawer&&item.page==state.page&&item.dock==slot.dock&&(if(slot.dock)state.dock else state.pages[state.page]).getOrNull(slot.index)==item.key
     if(same){root.post{homeMenu(item.key,item.dock)}}
     else {dropAt(item,slot);root.post{render()}}
     return true
    }
    return false
   }
   DragEvent.ACTION_DRAG_ENDED->{
    highlight(null);dragging=false
    if(!event.result && !drawer) root.post{render();if(!item.fromDrawer)homeMenu(item.key,item.dock)}
    return true
   }
  }
  return true
 }
 private fun dropAt(item:DragItem,slot:DropSlot){
  val dest=if(slot.dock)state.dock else state.pages[state.page]
  val source=if(item.fromDrawer)null else if(item.dock)state.dock else state.pages.getOrNull(item.page)
  val sourceIndex=source?.indexOf(item.key) ?: -1
  if(!item.fromDrawer && sourceIndex<0)return
  val target=dest.getOrNull(slot.index).orEmpty()
  if(target==item.key)return
  if(item.key in dest && source!==dest){toast("Already on this screen");return}
  if(target.startsWith("folder:") && !item.key.startsWith("folder:")){
   val list=folders[target.removePrefix("folder:")] ?: return
   if(item.key !in list)list.add(item.key)
   if(source!=null)source[sourceIndex]=""
  }else if(target.isNotEmpty() && item.fromDrawer && !target.startsWith("folder:")){
   var name="Folder";var suffix=2
   while(name in folders){name="Folder "+suffix;suffix++}
   folders[name]=mutableListOf(target,item.key)
   dest[slot.index]="folder:"+name
  }else if(target.isNotEmpty() && source!=null){
   if(source!==dest && target in source){toast("Already on this screen");return}
   source[sourceIndex]=target;dest[slot.index]=item.key
  }else if(target.isEmpty()){
   while(dest.size<=slot.index)dest.add("")
   dest[slot.index]=item.key
   if(source!=null)source[sourceIndex]=""
  }else return
  save()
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
 private fun slotView(key:String,index:Int,dock:Boolean):View{
  val v=if(key.isNotBlank())tile(key,dock=dock) else View(this).apply{
   minimumHeight=dp(78)
   setOnLongClickListener{homeOptions();true}
   if(dragging)background=shape(Color.argb(28,128,186,255),12,line)
  }
  dropSlots.add(DropSlot(v,index,dock));return v
 }
 private fun grid(keys:List<String>,columns:Int):LinearLayout {
  val out=col()
  val count=maxOf(columns*5,keys.size).coerceAtMost(36)
  for(base in 0 until count step columns){
   val r=row()
   for(i in base until base+columns){
    if(i<count)addSlot(r,slotView(keys.getOrNull(i).orEmpty(),i,false))
    else addSlot(r,View(this).apply{setOnLongClickListener{homeOptions();true}})
   }
   out.addView(r)
  }
  return out
 }
 private fun render() {
  state.normalize()
  activeWidgets.clear();homeScroll=null;dropSlots.clear()
  val first=!::root.isInitialized
  if(first){
   root=col()
   root.setOnDragListener{_,event->handleDrag(event)}
   root.setOnLongClickListener{if(!drawer)homeOptions();true}
   setContentView(root)
  }
  root.removeAllViews()
  root.background=if(drawer)shape(Color.argb(249,16,25,35),0) else null
  root.setOnApplyWindowInsetsListener{v,i->
   if(Build.VERSION.SDK_INT >= 30) {
    val insets=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
    v.setPadding(dp(10)+insets.left,dp(4)+insets.top,dp(10)+insets.right,dp(8)+insets.bottom)
   } else { v.setPadding(dp(10)+i.systemWindowInsetLeft,dp(4)+i.systemWindowInsetTop,dp(10)+i.systemWindowInsetRight,dp(8)+i.systemWindowInsetBottom) };i
  }
  root.requestApplyInsets()
  if(drawer){renderDrawer();return}
  val content=col().apply{background=null;setOnLongClickListener{homeOptions();true}}
  val scroll=ScrollView(this).apply{background=null;isFillViewport=true;isVerticalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER;addView(content)}
  root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));homeScroll=scroll
  content.addView(grid(state.pages[state.page],state.columns))
  widgets.filter{it.first==state.page}.forEach{(_,id)->
   val info=manager.getAppWidgetInfo(id)
   if(info!=null) runCatching {
    val widget=host.createView(this,id,info)
    activeWidgets.add(widget)
    val initial=maxOf(48,(info.minHeight/resources.displayMetrics.density).toInt())
    val height=widgetHeights[id] ?: initial
    content.addView(widget,LinearLayout.LayoutParams(-1,dp(height)))
    widget.addOnLayoutChangeListener{_,l,t,r,b,ol,ot,or,ob->
     if(r-l!=or-ol || b-t!=ob-ot){
      val width=(widget.width/resources.displayMetrics.density).toInt().coerceAtLeast(1)
      val h=(widget.height/resources.displayMetrics.density).toInt().coerceAtLeast(1)
      @Suppress("DEPRECATION")
      widget.updateAppWidgetSize(null,width,h,width,h)
     }
    }
   }
  }
  val d=row().apply{background=null;setOnLongClickListener{homeOptions();true}}
  val dockSlots=maxOf(4,state.dock.size).coerceAtMost(7)
  for(i in 0 until dockSlots)addSlot(d,slotView(state.dock.getOrNull(i).orEmpty(),i,true))
  root.addView(d,LinearLayout.LayoutParams(-1,slotHeight()+dp(4)))
 }
 private fun homeOptions(){
  if(drawer||dragging)return
  sheet("Personalise","Page "+(state.page+1)+" of "+state.pages.size+(if(state.page==state.homePage)"  •  Main home" else "")){body,dialog->
   fun run(action:()->Unit){dialog.dismiss();action()}
   val quick=row()
   addEqual(quick,actionTile("widgets","Widgets"){run{pickWidget()}})
   addEqual(quick,actionTile("wallpaper","Wallpaper"){run{changeWallpaper()}})
   addEqual(quick,actionTile("settings","Settings"){run{settings()}})
   body.addView(quick)
   body.addView(sectionLabel("HOME SCREEN"))
   body.addView(actionRow("home",if(state.page==state.homePage)"Main home screen" else "Set as main home",if(state.page==state.homePage)"This is your default page" else "Return here with the Home gesture"){
    run{if(state.locked)toast("Unlock the layout first")else{state.homePage=state.page;if(save())toast("Main home screen saved");render()}}
   })
   body.addView(gap(7))
   body.addView(actionRow("plus","Add a page","More space for your apps"){run{addPage()}})
   body.addView(gap(7))
   body.addView(actionRow("apps","Add apps","Choose an app to pin or drag"){run{chooseApp()}})
   body.addView(gap(7))
   body.addView(actionRow("widgets","Manage widgets","Resize or remove existing widgets"){run{manageWidgets()}})
   body.addView(gap(7))
   body.addView(actionRow(if(state.locked)"unlock" else "lock",if(state.locked)"Unlock layout" else "Lock layout",if(state.locked)"Allow editing" else "Prevent accidental changes"){run{state.locked=!state.locked;save();render()}})
  }
 }
 private fun chooseApp(){
  if(state.locked){toast("Unlock the layout first");return}
  sheet("Add apps","Tap an app to add it to this page"){body,dialog->
   val search=EditText(this).apply{hint="Find an app";setSingleLine();setTextColor(white);setHintTextColor(muted);background=shape(panel,14,line);setPadding(dp(14),dp(8),dp(14),dp(8));minHeight=dp(48)}
   body.addView(search);body.addView(gap(8))
   val list=col();body.addView(list)
   fun populate(){
    list.removeAllViews()
    apps.filter{it.label.contains(search.text.toString(),true)}.forEach{app->
     list.addView(actionRow("apps",app.label){if(state.add(app.key)){val saved=save();render();if(saved)dialog.dismiss()}else toast("Already on this page or no room")});list.addView(gap(5))
    }
   }
   search.addTextChangedListener(object:android.text.TextWatcher{
    override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
    override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){populate()}
    override fun afterTextChanged(s:android.text.Editable?){}
   });populate()
  }
 }
 private fun addPage(){
  if(state.locked){toast("Unlock the layout first");return}
  if(state.pages.size>=12){toast("Maximum home pages reached");return}
  state.pages.add(mutableListOf());state.page=state.pages.lastIndex;save();render()
 }
 private fun changeWallpaper(){
  runCatching{startActivity(Intent(Intent.ACTION_SET_WALLPAPER))}.onFailure{
   runCatching{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),54)}.onFailure{toast("No wallpaper picker available")}
  }
 }
 private fun manageWidgets(){
  if(state.locked){toast("Unlock the layout first");return}
  val ids=widgets.filter{it.first==state.page}.map{it.second}
  if(ids.isEmpty()){toast("No widgets on this page");return}
  val names=ids.map{id->manager.getAppWidgetInfo(id)?.loadLabel(packageManager) ?: "Unavailable widget"}
  AlertDialog.Builder(this).setTitle("Manage widgets").setItems(names.toTypedArray()){_,i->
   val id=ids[i];val info=manager.getAppWidgetInfo(id)
   val resizable=info!=null && info.resizeMode and android.appwidget.AppWidgetProviderInfo.RESIZE_VERTICAL!=0
   val options=if(resizable)arrayOf("Resize","Remove")else arrayOf("Remove")
   AlertDialog.Builder(this).setTitle(names[i]).setItems(options){_,choice->
    if(resizable&&choice==0&&info!=null){
     val initial=maxOf(48,(info.minHeight/resources.displayMetrics.density).toInt())
     val minH=if(info.minResizeHeight>0)(info.minResizeHeight/resources.displayMetrics.density).toInt().coerceAtLeast(48) else initial
     val sizes=listOf(minH,120,180,240,320,480,640).filter{it>=minH}.distinct().sorted()
     AlertDialog.Builder(this).setTitle("Widget height").setItems(sizes.map{it.toString()+" dp"}.toTypedArray()){_,p->widgetHeights[id]=sizes[p];save();render()}.show()
    }else{
     widgets.removeAll{it.second==id};widgetHeights.remove(id)
     if(save())runCatching{host.deleteAppWidgetId(id)}
     render()
    }
   }.setNegativeButton("Cancel",null).show()
  }.setNegativeButton("Close",null).show()
 }
 private fun renderDrawer() {
  val bar=row().apply{setPadding(dp(3),dp(6),dp(3),dp(12))}
  bar.addView(brandHeader("Applications","Your apps, your way"),LinearLayout.LayoutParams(0,-2,1f))
  val homeIcon=FwGlyph(this,"home",blue).apply{background=touchSurface(panel,14,line);contentDescription="Return to home";isClickable=true;isFocusable=true;setOnClickListener{closeDrawer()};setPadding(dp(12),dp(12),dp(12),dp(12))}
  bar.addView(homeIcon,LinearLayout.LayoutParams(dp(48),dp(48)))
  root.addView(bar)
  val search=EditText(this).apply{hint="Search applications";setSingleLine();setTextColor(white);setHintTextColor(Color.rgb(169,184,201));background=shape(panel,16,line);setPadding(dp(14),dp(10),dp(14),dp(10));minHeight=dp(48)}
  root.addView(search)
  val tabs=row().apply{setPadding(0,dp(6),0,dp(6))};root.addView(tabs)
  val empty=text("",14f).apply{visibility=View.GONE;setPadding(dp(8),dp(20),dp(8),dp(20))}
  root.addView(empty)
  val grid=GridView(this).apply{numColumns=state.columns;verticalSpacing=dp(4);horizontalSpacing=dp(4);stretchMode=GridView.STRETCH_COLUMN_WIDTH}
  root.addView(grid,LinearLayout.LayoutParams(-1,0,1f))
  var visible=listOf<App>()
  val adapter=object:BaseAdapter(){
   override fun getCount()=visible.size
   override fun getItem(position:Int)=visible[position]
   override fun getItemId(position:Int)=position.toLong()
   override fun getView(position:Int,convertView:View?,parent:ViewGroup):View=tile(getItem(position).key,true)
  }
  grid.adapter=adapter
  fun populate(){
   val q=search.text.toString()
   val filtered=apps.filter{it.label.contains(q,true)}
   val now=System.currentTimeMillis()
   visible=when(drawerTab){
    1->filtered.filter{usage.getLong(it.component.packageName,0L)>0}.sortedWith(compareByDescending<App>{usage.getLong(it.component.packageName,0L)}.thenBy{it.label.lowercase()})
    2->filtered.filter{DrawerRules.isRecent(packageDates[it.component.packageName] ?: 0L,now)}.sortedWith(compareByDescending<App>{packageDates[it.component.packageName] ?: 0L}.thenBy{it.label.lowercase()})
    else->filtered
   }
   empty.text=when(drawerTab){1->"Apps you open from FW Launcher appear here.";2->"No matching apps installed or updated in the past two weeks.";else->"No matching apps."}
   empty.visibility=if(visible.isEmpty())View.VISIBLE else View.GONE
   adapter.notifyDataSetChanged();grid.setSelection(0)
  }
  fun showTabs(){
   tabs.removeAllViews()
   val choices=mutableListOf(0 to "All apps")
   if(prefs.getBoolean("frequentTab",true))choices.add(1 to "Frequent")
   if(prefs.getBoolean("recentTab",true))choices.add(2 to "New & updated")
   if(choices.none{it.first==drawerTab})drawerTab=0
   choices.forEach{(id,name)->addEqual(tabs,button(name){drawerTab=id;showTabs();populate()}.apply{textSize=12f;maxLines=2;isSelected=id==drawerTab;if(id==drawerTab){setTextColor(blue);background=touchSurface(Color.rgb(21,57,92),14,blue)}else{setTextColor(muted);background=touchSurface(Color.TRANSPARENT,14)}})}
  }
  search.addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){populate()}
   override fun afterTextChanged(s:android.text.Editable?){}
  })
  showTabs();populate();root.isFocusableInTouchMode=true;root.requestFocus()
 }
 private fun settings() {
  val options=arrayOf("Set / change default home","Add home page","Grid columns: "+state.columns,"Layout lock: "+state.locked,"Add Android widget","Drawer tabs","Automatic update checks: "+prefs.getBoolean("autoCheck",true),"Check launcher releases"+(if(updateMessage.isNotEmpty()) " • last check available" else ""),"Android settings","Icon size","Clear frequent app history")
  AlertDialog.Builder(this).setTitle("FW Launcher • Alpha").setItems(options){_,i->
   when(i){
    0->{val rm=requireNotNull(getSystemService(RoleManager::class.java));if(!rm.isRoleHeld(RoleManager.ROLE_HOME))startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME),51) else startActivity(Intent(Settings.ACTION_HOME_SETTINGS))}
    1->addPage()
    2->{if(!state.locked)AlertDialog.Builder(this).setTitle("Grid columns").setItems((3..7).map{it.toString()}.toTypedArray()){_,p->state.columns=p+3;save();render()}.show()}
    3->{state.locked=!state.locked;save();render()}
    4->pickWidget()
    5->{
     val keys=arrayOf("frequentTab","recentTab")
     val checked=BooleanArray(2){prefs.getBoolean(keys[it],true)}
     AlertDialog.Builder(this).setTitle("Optional drawer tabs").setMultiChoiceItems(arrayOf("Frequent","New & updated"),checked){_,i,value->checked[i]=value}
      .setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->prefs.edit().putBoolean(keys[0],checked[0]).putBoolean(keys[1],checked[1]).apply()}.show()
    }
    6->{prefs.edit().putBoolean("autoCheck",!prefs.getBoolean("autoCheck",true)).apply();toast("Update preference saved")}
    7->checkUpdates(true)
    8->startActivity(Intent(Settings.ACTION_SETTINGS))
    9->{val sizes=listOf(36,40,45,50,56,64);AlertDialog.Builder(this).setTitle("Icon size").setItems(sizes.map{it.toString()+" dp"}.toTypedArray()){_,i->prefs.edit().putInt("iconSize",sizes[i]).apply();render()}.show()}
    10->AlertDialog.Builder(this).setTitle("Clear frequent app history?").setNegativeButton("Cancel",null).setPositiveButton("Clear"){_,_->usage.edit().clear().apply()}.show()
   }
  }.setNegativeButton("Close",null).show()
 }
 private fun pickWidget() {
  if(state.locked){toast("Unlock the layout first");return}
  if(pendingWidget!=-1)return
  val providers=manager.installedProviders.sortedBy{it.loadLabel(packageManager).lowercase()}
  if(providers.isEmpty()){toast("No available widgets");return}
  sheet("Widgets","Choose a widget for your home screen"){body,dialog->
   val search=EditText(this).apply{hint="Search widgets";setSingleLine();setTextColor(white);setHintTextColor(muted);background=shape(panel,14,line);setPadding(dp(14),dp(8),dp(14),dp(8));minHeight=dp(48)}
   body.addView(search);body.addView(gap(8))
   val list=col();body.addView(list)
   fun populate(){
    list.removeAllViews()
    val query=search.text.toString()
    val matches=providers.filter{it.loadLabel(packageManager).contains(query,true)||it.provider.packageName.contains(query,true)}
    if(matches.isEmpty())list.addView(detail("No matching widgets"))
    matches.forEach{p->
     val appName=runCatching{packageManager.getApplicationLabel(packageManager.getApplicationInfo(p.provider.packageName,0)).toString()}.getOrDefault(p.provider.packageName)
     val size=if(p.resizeMode!=0)"Resizable" else "Fixed size"
     list.addView(actionRow("widgets",p.loadLabel(packageManager),"$appName  •  $size"){
      dialog.dismiss()
      pendingWidget=host.allocateAppWidgetId();pendingPage=state.page
      if(manager.bindAppWidgetIdIfAllowed(pendingWidget,p.provider))configureWidget()
      else runCatching{startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,pendingWidget).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,p.provider),52)}.onFailure{cancelWidget()}
     });list.addView(gap(5))
    }
   }
   search.addTextChangedListener(object:android.text.TextWatcher{
    override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
    override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){populate()}
    override fun afterTextChanged(s:android.text.Editable?){}
   });populate()
  }
 }
 private fun configureWidget(){
  val info=manager.getAppWidgetInfo(pendingWidget)
  if(info==null){cancelWidget();return}
  if(info.configure!=null)runCatching{host.startAppWidgetConfigureActivityForResult(this,pendingWidget,0,53,null)}.onFailure{cancelWidget()}
  else finishWidget()
 }
 private fun cancelWidget(){if(pendingWidget!=-1)runCatching{host.deleteAppWidgetId(pendingWidget)};pendingWidget=-1;toast("Widget not added")}
 private fun finishWidget(){if(pendingWidget!=-1){val id=pendingWidget;widgets.add(pendingPage.coerceIn(0,state.pages.lastIndex) to id);pendingWidget=-1;if(!save())runCatching{host.deleteAppWidgetId(id)};render()}}
 @Deprecated("Framework activity results for widget hosts")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  when(requestCode){52->if(resultCode==RESULT_OK)configureWidget()else cancelWidget();53->if(resultCode==RESULT_OK)finishWidget()else cancelWidget()
   54->if(resultCode==RESULT_OK)data?.data?.let{uri->
    runCatching{val intent=android.app.WallpaperManager.getInstance(this).getCropAndSetWallpaperIntent(uri);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(intent)}.onFailure{toast("Could not open wallpaper editor")}
   }
  }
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
