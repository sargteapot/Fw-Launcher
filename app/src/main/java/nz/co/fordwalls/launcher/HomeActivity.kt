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
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import java.lang.ref.WeakReference
import java.util.concurrent.Executors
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
 private val migrationUndo by lazy { AtomicFile(File(filesDir,"layout-before-import.json")) }
 private val resetUndo by lazy { AtomicFile(File(filesDir,"layout-before-reset.json")) }
 private var lastCommitted:ByteArray?=null
 private val launcher by lazy { requireNotNull(getSystemService(LauncherApps::class.java)) }
 private val manager by lazy { AppWidgetManager.getInstance(this) }
 private val host by lazy { FwWidgetHost(this,1942) }
 private var widgetListening=false
 private val widgetHostErrors=mutableMapOf<Int,String>()
 private var state = LayoutState()
 private val folders = linkedMapOf<String, MutableList<String>>()
 private val widgets = mutableListOf<Pair<Int,Int>>() // page index, host id
 private var pendingWidget = -1
 private var pendingPage = 0
 private var drawer = false
 private var homeImePending=false
 private var homeImeGeneration=0
 private var drawerTab=0
 private var drawerSort=DrawerSort.ALPHABETICAL
 private var drawerGroup=0
 private var arrangement=DrawerArrangement()
 private var randomOrder=listOf<String>()
 private var gestureX=0f
 private var gestureY=0f
 private var gestureStarted=0L
 private var gestureAllowed=false
 private var drawerDismissAllowed=false
 private var drawerGrid:GridView?=null
 private var dragging=false
 private var trashView:LinearLayout?=null
 private var trashLabel:TextView?=null
 private var trashHoverAt:Long?=null
 private var trashArmed=false
 private val trashHold=Runnable{
  if(fingerDown&&trashHoverAt!=null&&trashContains(fingerX,fingerY)){
   trashArmed=true;paintTrash()
   root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
  }
 }
 private var fingerDown=false
 private var fingerX=0f
 private var fingerY=0f
 private var dragItem:DragItem?=null
 private var openFolderLayer:FrameLayout?=null
 private var dragShadow:ImageView?=null
 private var dragStartX=0f
 private var dragStartY=0f
 private var dragMoved=false
 private var dragOriginPage=0
 private var previewSide=0
 private var edgeDirection=0
 private var edgeLatched=false
 private val edgeHold=Runnable{switchDragPage()}
 private var cancelChild=false
 private var refreshAfterDrag=false
 private data class DropSlot(val view:View,val index:Int,val dock:Boolean)
 private val dropSlots=mutableListOf<DropSlot>()
 private var highlighted:View?=null
 private data class FolderTarget(val page:Int,val dock:Boolean,val index:Int,val key:String)
 private var folderTarget:FolderTarget?=null
 private var folderReady=false
 private var folderEntered=0L
 private val folderHold=Runnable{
  if(dragging&&fingerDown&&dragMoved&&folderTarget!=null&&folderTarget==folderCandidate(hitSlot(fingerX,fingerY))){
   folderReady=true
   highlighted?.foreground=shape(Color.argb(115,128,186,255),12,blue).apply{setStroke(dp(2),blue)}
   root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
  }
 }
 private var homeScroll:ScrollView?=null
 private val activeWidgets=mutableListOf<AppWidgetHostView>()
 private val widgetViews=mutableMapOf<Int,AppWidgetHostView>()
 private val widgetSizes=mutableMapOf<Int,Pair<Int,Int>>() // measured pixels
 private val widgetRefreshes=mutableMapOf<Int,Runnable>()
 private var widgetReconnect:Runnable?=null
 private val widgetHeights=mutableMapOf<Int,Int>()
 private val widgetWidths=mutableMapOf<Int,Int>()
 private val widgetPositions=mutableMapOf<Int,WidgetPosition>()
 private val borderlessWidgets=mutableSetOf<Int>()
 private val widgetRects=linkedMapOf<Int,WidgetBox>()
 private var workspace:FrameLayout?=null
 private var widgetGrid:WidgetGrid?=null
 private var widgetOutline:WidgetEditOutline?=null
 private var selectedWidget:Int?=null
 private var widgetGesture:WidgetGesture?=null
 private var pendingWidgetHold:Int?=null
 private var widgetHoldX=0f
 private var widgetHoldY=0f
 private var widgetCancelChild=false
 private var widgetEatTouch=false
 private val widgetHold=Runnable{beginHeldWidget()}
 private data class WidgetGesture(val id:Int,val original:WidgetBox,val startX:Float,val startY:Float,val gripX:Int,val gripY:Int,var current:WidgetBox)
 private val usage by lazy { getSharedPreferences("launch_counts",MODE_PRIVATE) }
 private var packageDates=mapOf<String,Long>()
 private var checking = false
 private var updateMessage = ""
 private var recoveryNeeded = false
 private lateinit var root: LinearLayout
 private data class App(val key:String,val label:String,val component:ComponentName)
 private var apps = listOf<App>()
 private var appsByKey=mapOf<String,App>()
 private val mainHandler=Handler(Looper.getMainLooper())
 private val appWorker=Executors.newSingleThreadExecutor()
 private val iconWorker=Executors.newFixedThreadPool(2)
 private val iconCache=object:LruCache<String,Bitmap>(minOf(24*1024*1024,(Runtime.getRuntime().maxMemory()/12).toInt())){override fun sizeOf(key:String,value:Bitmap)=value.byteCount}
 private val iconWaiters=mutableMapOf<String,MutableList<WeakReference<ImageView>>>()
 private var iconGeneration=0
 private var scanRunning=false
 private var scanAgain=false
 private var appListDirty=true
 private var registered=false
 private var drawerRefresh:(()->Unit)?=null
 private val appCallback=object:LauncherApps.Callback(){
  override fun onPackageAdded(packageName:String,user:UserHandle){invalidateApps(user)}
  override fun onPackageRemoved(packageName:String,user:UserHandle){invalidateApps(user)}
  override fun onPackageChanged(packageName:String,user:UserHandle){invalidateApps(user)}
  override fun onPackagesAvailable(packageNames:Array<out String>,user:UserHandle,replacing:Boolean){invalidateApps(user)}
  override fun onPackagesUnavailable(packageNames:Array<out String>,user:UserHandle,replacing:Boolean){invalidateApps(user)}
 }
 private fun invalidateApps(user:UserHandle){
  if(user!=Process.myUserHandle())return
  appListDirty=true;iconGeneration++;iconCache.evictAll();iconWaiters.clear();refreshApps()
 }

 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){
   override fun handleOnBackPressed(){if(openFolderLayer!=null){closeFolder();return};if(selectedWidget!=null){endWidgetEditing();return};if(drawer){closeDrawer()}else if(state.page!=state.homePage){state.goHome();render()}}
  })
  restore()
  restoreDrawerOrder()
  state.goHome()
  savedInstanceState?.let{saved->
   state.page=saved.getInt("visiblePage",state.homePage).coerceIn(0,state.pages.lastIndex)
   drawer=saved.getBoolean("drawerOpen",false);drawerTab=saved.getInt("drawerTab",0)
  }
  pendingWidget=savedInstanceState?.getInt("pending",-1) ?: -1
  pendingPage=savedInstanceState?.getInt("pendingPage",0) ?: 0
  render();refreshApps()
  if(intent?.action==LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT)handlePinRequest(intent)
  else if(intent?.action==Intent.ACTION_SEND)handleSharedLink(intent)
 }
 override fun onSaveInstanceState(outState:Bundle) {
  outState.putInt("pending",pendingWidget); outState.putInt("pendingPage",pendingPage)
  outState.putInt("visiblePage",if(dragging)dragOriginPage else state.page)
  outState.putBoolean("drawerOpen",drawer&&!dragging);outState.putInt("drawerTab",drawerTab)
  super.onSaveInstanceState(outState)
 }
 override fun onStart() {
  super.onStart();startWidgetListening()
  if(!registered)registered=runCatching{launcher.registerCallback(appCallback,mainHandler);true}.getOrDefault(false)
  if(appListDirty)refreshApps()
 }
 override fun onStop(){cancelWidgetReconnect();cancelWidgetRefreshes();if(widgetListening){runCatching{host.stopListening()}.onFailure{android.util.Log.w("FWWidget","stopListening failed",it)};widgetListening=false};super.onStop()}
 override fun onPause(){closeFolder();fingerDown=false;cancelWidgetHold();endWidgetEditing();if(dragging)finishDrag(false);super.onPause()}
 override fun onDestroy(){
  cancelWidgetReconnect();cancelWidgetRefreshes()
  mainHandler.removeCallbacks(edgeHold);mainHandler.removeCallbacks(widgetHold);mainHandler.removeCallbacks(folderHold);hideTrash()
  if(registered)runCatching{launcher.unregisterCallback(appCallback)}
  appWorker.shutdownNow();iconWorker.shutdownNow();iconWaiters.clear();iconCache.evictAll();super.onDestroy()
 }
 override fun onResume() {
  super.onResume();startWidgetListening();if(!registered||appListDirty)refreshApps()
  if(drawer&&drawerTab==1)drawerRefresh?.invoke()
  if(prefs.getBoolean("autoCheck",true) && System.currentTimeMillis()-prefs.getLong("lastCheck",0)>86400000L) checkUpdates(false)
 }
 override fun onNewIntent(intent:Intent) {
  super.onNewIntent(intent);closeFolder();endWidgetEditing();if(dragging)finishDrag(false)
  if(intent.action==LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT){setIntent(intent);handlePinRequest(intent);return}
  if(intent.action==Intent.ACTION_SEND){setIntent(intent);handleSharedLink(intent);return}
  val changed=drawer||state.page!=state.homePage
  requestHomeKeyboardDismiss()
  drawer=false;state.goHome();if(changed)render()
  finishHomeKeyboardDismiss()
 }
 private fun shortcutPlacementAllowed()=!state.locked&&!recoveryNeeded&&!dragging&&widgetGesture==null&&pendingWidget<0
 private fun addHomeShortcut(key:String,accept:(()->Boolean)?=null){
  if(!shortcutPlacementAllowed()){toast("Unlock the layout and finish current changes first");return}
  if(HomeShortcut.existing(snapshot(),key)){
   if(accept==null)toast("Link already on your layout")
   else toast(if(runCatching{accept()}.getOrDefault(false))"Shortcut already on your layout" else "Shortcut request expired; try again")
   return
  }
  val before=LayoutCodec.encode(snapshot())
  if(!HomeShortcut.place(snapshot(),key)){toast("No suitable home screen space");return}
  if(!save()){render();return}
  if(accept!=null&&!runCatching{accept()}.getOrDefault(false)){
   applySnapshot(LayoutCodec.decode(before));save();render();toast("Shortcut request failed or expired; try again");return
  }
  drawer=false;render();toast("Shortcut added to home")
 }
 private fun pinStatus(message:String){
  // No shortcut IDs, titles, URLs or content in diagnostics.
  prefs.edit().putString("lastPinStatus",message).apply()
 }
 private fun handlePinRequest(intent:Intent){
  // Only Android's validated, user-specific request is accepted, never an incoming raw Intent.
  pinStatus("Android shortcut request received")
  val request=runCatching{launcher.getPinItemRequest(intent)}.getOrNull() ?: run{pinStatus("Android request unavailable or invalid");toast("Shortcut request unavailable");return}
  val info=runCatching{
   require(request.requestType==LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT&&request.isValid&&launcher.hasShortcutHostPermission())
   requireNotNull(request.shortcutInfo).also{require(it.userHandle==Process.myUserHandle())}
  }.getOrNull() ?: run{pinStatus("Request invalid, wrong profile or FW not default launcher");toast("Shortcut request is invalid or expired");return}
  if(!shortcutPlacementAllowed()){pinStatus("Layout locked or busy");toast("Unlock the layout before adding shortcuts");return}
  val key=HomeShortcut.pinned(info.`package`,info.id,info.shortLabel?.toString().orEmpty()) ?: run{pinStatus("Unsupported shortcut data");toast("Unsupported shortcut");return}
  pinStatus("Awaiting user confirmation")
  val appName=runCatching{packageManager.getApplicationLabel(packageManager.getApplicationInfo(info.`package`,0)).toString()}.getOrDefault(info.`package`)
  AlertDialog.Builder(this).setTitle("Add to home screen?")
   .setMessage(label(key)+"\nFrom "+appName+"\n\nAdd this shortcut to FW Launcher?")
   .setNegativeButton("Cancel"){_,_->pinStatus("User cancelled");setIntent(Intent(Intent.ACTION_MAIN))}
   .setPositiveButton("Add"){_,_->setIntent(Intent(Intent.ACTION_MAIN));pinStatus("User confirmed; placement requested");addHomeShortcut(key){(request.isValid&&request.accept()).also{pinStatus(if(it)"Android accepted shortcut" else "Android declined or expired")}}}
   .setOnCancelListener{pinStatus("User cancelled");setIntent(Intent(Intent.ACTION_MAIN))}.show()
 }
 private fun handleSharedLink(incoming:Intent){
  setIntent(Intent(Intent.ACTION_MAIN))
  if(incoming.type!="text/plain")return
  val shared=runCatching{incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()}.getOrDefault("")
  val url=HomeShortcut.sharedUrl(shared)
  if(url==null){toast("No single valid web link found; paste the link manually");addWebsite();return}
  val title=runCatching{incoming.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().take(100)}.getOrDefault("")
  addWebsite(url,HomeShortcut.redditCommunity(url)?.let{"r/"+it} ?: title.ifBlank{HomeShortcut.suggestedTitle(url)})
 }
 private fun publishedAppShortcuts(packageId:String){
  if(!shortcutPlacementAllowed()){toast("Unlock the layout and finish current changes first");return}
  if(!runCatching{launcher.hasShortcutHostPermission()}.getOrDefault(false)){toast("Set FW Launcher as your default home app first");return}
  if(appWorker.isShutdown)return
  appWorker.execute{
   val result=runCatching{
    val query=LauncherApps.ShortcutQuery().setPackage(packageId).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
    launcher.getShortcuts(query,Process.myUserHandle()).orEmpty().filter{it.isEnabled&&it.userHandle==Process.myUserHandle()}
     .mapNotNull{info->HomeShortcut.pinned(info.`package`,info.id,info.shortLabel?.toString().orEmpty())?.let{it to info.isPinned}}
     .distinctBy{HomeShortcut.parse(it.first)?.target}.sortedBy{HomeShortcut.parse(it.first)?.title.orEmpty().lowercase()}
   }
   runOnUiThread{
    if(isDestroyed||isFinishing)return@runOnUiThread
    if(result.isFailure){toast("Could not read app shortcuts");return@runOnUiThread}
    val choices=result.getOrThrow().filterNot{HomeShortcut.existing(snapshot(),it.first)}
    sheet("App shortcuts","Add a shortcut published by this application"){body,dialog->
     if(choices.isEmpty())body.addView(detail("No additional shortcuts are exposed by this app. Use its Share link or native Add to home screen option."))
     choices.forEach{(key,pinned)->
      body.addView(actionRow("plus",label(key),if(pinned)"Restore pinned shortcut" else "Pin app shortcut"){dialog.dismiss();confirmPublishedShortcut(key)})
      body.addView(gap(5))
     }
    }
   }
  }
 }
 private fun confirmPublishedShortcut(key:String){
  val item=HomeShortcut.parse(key) ?: return
  AlertDialog.Builder(this).setTitle("Add to home screen?").setMessage(item.title)
   .setNegativeButton("Cancel",null).setPositiveButton("Add"){_,_->
    addHomeShortcut(key){
     // Android pinShortcuts replaces the package's pin set. Preserve every existing pin.
     val query=LauncherApps.ShortcutQuery().setPackage(item.publisher).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
     val prior=launcher.getShortcuts(query,Process.myUserHandle()) ?: return@addHomeShortcut false
     val ids=(prior.filter{it.isPinned}.map{it.id}+item.target).distinct()
     launcher.pinShortcuts(item.publisher,ids,Process.myUserHandle())
     true
    }
   }.show()
 }
 private fun recoverPinnedShortcuts(){
  if(!shortcutPlacementAllowed()){toast("Unlock the layout and finish current changes first");return}
  if(!runCatching{launcher.hasShortcutHostPermission()}.getOrDefault(false)){toast("Set FW Launcher as your default home app first");return}
  if(appWorker.isShutdown)return
  appWorker.execute{
   val result=runCatching{
    val query=LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
    launcher.getShortcuts(query,Process.myUserHandle()).orEmpty().filter{it.isEnabled&&it.isPinned&&it.userHandle==Process.myUserHandle()}
     .mapNotNull{info->
      HomeShortcut.pinned(info.`package`,info.id,info.shortLabel?.toString().orEmpty())?.let{key->
       val publisher=runCatching{packageManager.getApplicationLabel(packageManager.getApplicationInfo(info.`package`,0)).toString()}.getOrDefault(info.`package`)
       key to publisher
      }
     }.distinctBy{it.first}.sortedWith(compareBy<Pair<String,String>>{it.second.lowercase()}.thenBy{HomeShortcut.parse(it.first)?.title.orEmpty().lowercase()})
   }
   runOnUiThread{
    if(isDestroyed||isFinishing)return@runOnUiThread
    if(result.isFailure){toast("Could not read Android pinned shortcuts");return@runOnUiThread}
    val missing=result.getOrThrow().filterNot{HomeShortcut.existing(snapshot(),it.first)}
    sheet("Recover pinned shortcuts","Android shortcuts not currently placed"){body,dialog->
     body.addView(detail("Only shortcuts already pinned for FW are listed. Choose one to restore. No apps or links will be added automatically."))
     if(missing.isEmpty())body.addView(detail("No missing pinned shortcuts found. You can share a web link to FW Launcher instead."))
     missing.forEach{(key,publisher)->
      body.addView(actionRow("plus",label(key),publisher){dialog.dismiss();addHomeShortcut(key)})
      body.addView(gap(5))
     }
    }
   }
  }
 }
 private fun shortcutTools(){
  sheet("Home shortcuts","Add or recover links"){body,dialog->
   body.addView(actionRow("plus","Add website link","Paste or share an HTTP or HTTPS address"){dialog.dismiss();addWebsite()})
   body.addView(gap(7))
   body.addView(actionRow("history","Recover pinned shortcuts","Restore Android-pinned links missing from the layout"){dialog.dismiss();recoverPinnedShortcuts()})
   body.addView(gap(8))
   body.addView(detail("Last native request: "+prefs.getString("lastPinStatus","None recorded")))
   body.addView(detail("If an app's Add to home screen fails, use Share > FW Launcher, or copy its link and add it manually."))
  }
 }
 private fun pasteWebsite(){
  if(!shortcutPlacementAllowed()){toast("Unlock the layout first");return}
  val text=runCatching{(getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager)?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()}.getOrDefault("")
  val link=HomeShortcut.sharedUrl(text)
  if(link==null){toast("No web link in clipboard");addWebsite();return}
  addWebsite(link,HomeShortcut.suggestedTitle(link))
 }
 private fun addWebsite(initialUrl:String="",initialTitle:String=""){
  if(!shortcutPlacementAllowed()){toast("Unlock the layout and finish current changes first");return}
  val fields=col().apply{setPadding(dp(20),dp(6),dp(20),0)}
  val url=EditText(this).apply{hint="https://example.com";setText(initialUrl);setSingleLine();inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI}
  val title=EditText(this).apply{hint="Shortcut name (optional)";setText(initialTitle);setSingleLine()}
  fields.addView(url);fields.addView(title)
  val dialog=AlertDialog.Builder(this).setTitle("Add website link").setView(fields).setNegativeButton("Cancel",null).setPositiveButton("Add",null).create()
  if(initialUrl.isNotBlank()){fields.isFocusableInTouchMode=true;fields.requestFocus();dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)}
  dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   val link=url.text.toString().trim()
   val key=HomeShortcut.web(link,title.text.toString().ifBlank{HomeShortcut.suggestedTitle(link)})
   if(key==null){url.error="Enter a valid http or https address";return@setOnClickListener}
   dialog.dismiss();addHomeShortcut(key)
  }}
  dialog.show()
 }
 private fun openDrawer(){homeImePending=false;homeImeGeneration++;endWidgetEditing();drawer=true;drawerTab=0;randomOrder=apps.map{it.key}.shuffled();render()}
 private fun drawerSwipeStartsAtTop(event:MotionEvent):Boolean{
  val grid=drawerGrid ?: return false
  if(!drawer||dragging||grid.canScrollVertically(-1))return false
  val bounds=Rect();if(!grid.getLocalVisibleRect(bounds))return false
  val origin=IntArray(2);grid.getLocationOnScreen(origin);bounds.offset(origin[0],origin[1])
  return bounds.contains(event.rawX.toInt(),event.rawY.toInt())
 }
 private fun hideLauncherKeyboard(){
  if(!::root.isInitialized)return
  val focus=currentFocus
  val token=focus?.windowToken ?: root.windowToken
  if(focus is EditText)focus.clearFocus()
  root.isFocusableInTouchMode=true
  root.requestFocus()
  if(Build.VERSION.SDK_INT>=30)window.insetsController?.hide(WindowInsets.Type.ime())
  if(token!=null)(getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(token,0)
 }
 private fun requestHomeKeyboardDismiss(){
  homeImePending=true;homeImeGeneration++
  hideLauncherKeyboard()
 }
 private fun finishHomeKeyboardDismiss(){
  if(!homeImePending||drawer||!::root.isInitialized||!hasWindowFocus())return
  hideLauncherKeyboard()
  val generation=homeImeGeneration
  // Retry after focus/insets settle, but never hide a newly opened drawer's keyboard.
  root.postDelayed({
   if(!isDestroyed&&!drawer&&homeImePending&&generation==homeImeGeneration&&hasWindowFocus()){
    hideLauncherKeyboard();homeImePending=false
   }
  },120L)
 }
 override fun onWindowFocusChanged(hasFocus:Boolean){
  super.onWindowFocusChanged(hasFocus)
  if(hasFocus)finishHomeKeyboardDismiss()
 }
 private fun closeDrawer(){
  requestHomeKeyboardDismiss()
  drawer=false;render()
 }
 override fun dispatchTouchEvent(event:MotionEvent):Boolean {
  fingerX=event.rawX;fingerY=event.rawY
  if(event.actionMasked==MotionEvent.ACTION_DOWN)fingerDown=true
  if(openFolderLayer!=null&&!dragging){
   gestureAllowed=false;drawerDismissAllowed=false
   if(event.actionMasked==MotionEvent.ACTION_UP||event.actionMasked==MotionEvent.ACTION_CANCEL||event.actionMasked==MotionEvent.ACTION_POINTER_DOWN)fingerDown=false
   return super.dispatchTouchEvent(event)
  }
  if(!dragging&&handleWidgetTouch(event))return true
  if(dragging){
   if(cancelChild){cancelChild=false;val cancel=MotionEvent.obtain(event);cancel.action=MotionEvent.ACTION_CANCEL;super.dispatchTouchEvent(cancel);cancel.recycle()}
   when(event.actionMasked){
    MotionEvent.ACTION_MOVE->{moveDrag(fingerX,fingerY);return true}
    MotionEvent.ACTION_UP->{fingerDown=false;moveDrag(fingerX,fingerY);finishDrag(true);return true}
    MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->{fingerDown=false;finishDrag(false);return true}
   }
   return true
  }
  if(event.actionMasked==MotionEvent.ACTION_UP||event.actionMasked==MotionEvent.ACTION_CANCEL||event.actionMasked==MotionEvent.ACTION_POINTER_DOWN)fingerDown=false
  when(event.actionMasked){
   MotionEvent.ACTION_DOWN->{
    gestureX=event.x;gestureY=event.y;gestureStarted=SystemClock.uptimeMillis()
    drawerDismissAllowed=drawerSwipeStartsAtTop(event)
    gestureAllowed=!drawer && !dragging && activeWidgets.none { w -> val rect=Rect();w.getGlobalVisibleRect(rect) && rect.contains(event.rawX.toInt(),event.rawY.toInt()) }
   }
   MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL->{gestureAllowed=false;drawerDismissAllowed=false}
   MotionEvent.ACTION_UP->{
    val dx=event.x-gestureX;val dy=event.y-gestureY
    val threshold=maxOf(dp(55).toFloat(),ViewConfiguration.get(this).scaledTouchSlop*3f)
    val dismiss=SwipeNavigation.dismissDrawer(dx,dy,threshold,drawer&&drawerDismissAllowed&&!dragging&&SystemClock.uptimeMillis()-gestureStarted<1200,drawerGrid?.canScrollVertically(-1)==false)
    drawerDismissAllowed=false
    if(dismiss){
     val cancel=MotionEvent.obtain(event);cancel.action=MotionEvent.ACTION_CANCEL;super.dispatchTouchEvent(cancel);cancel.recycle()
     gestureAllowed=false;closeDrawer();return true
    }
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
 private fun toggleRow(glyph:String,title:String,subtitle:String,checked:Boolean,change:(Boolean)->Boolean):View{
  val r=row().apply{background=shape(panel,14,line);setPadding(dp(12),dp(10),dp(12),dp(10));minimumHeight=dp(60)}
  r.addView(FwGlyph(this,glyph,blue),LinearLayout.LayoutParams(dp(24),dp(24)).apply{marginEnd=dp(14)})
  val labels=col();labels.addView(heading(title,15f));labels.addView(detail(subtitle))
  r.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
  val toggle=Switch(this).apply{
   isChecked=checked;contentDescription=title;showText=false
   thumbTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf()),intArrayOf(blue,muted))
   trackTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf()),intArrayOf(Color.rgb(21,87,166),line))
  }
  var resetting=false
  toggle.setOnCheckedChangeListener{_,value->
   if(!resetting&&!change(value)){resetting=true;toggle.isChecked=!value;resetting=false}
  }
  r.addView(toggle,LinearLayout.LayoutParams(-2,-2))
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
 // Reserve two complete scaled text lines rather than a fixed dp allowance.
 private var tileMetrics:TileMetrics?=null
 private fun iconSizeDp()=prefs.getInt("iconSize",if(resources.configuration.smallestScreenWidthDp>=600)64 else 45)
 private fun dockLabels()=prefs.getBoolean("dockLabels",true)
 private fun singleLineLabels()=prefs.getBoolean("singleLineLabels",false)
 private fun metrics():TileMetrics{
  tileMetrics?.let{return it}
  val sample=TextView(this).apply{textSize=12f;includeFontPadding=false;setLineSpacing(0f,1f)}
  val fm=sample.paint.fontMetrics
  val lineHeight=kotlin.math.ceil(maxOf(sample.lineHeight.toFloat(),fm.descent-fm.ascent)).toInt()
  return TileMetrics(dp(iconSizeDp()),lineHeight,dp(4),dp(4),dp(3),dp(3)).also{tileMetrics=it}
 }
 private fun slotHeight()=metrics().height
 private fun dockHeight()=metrics().height-(if(!dockLabels())metrics().labelHeight else if(singleLineLabels())metrics().lineHeight else 0)
 private fun homeMinRow()=if(state.fixedRows>0)dp(24)+metrics().topPadding+metrics().bottomPadding+metrics().lineHeight+(if(singleLineLabels())0 else metrics().lineHeight)+metrics().labelTopPadding+metrics().textSafety+dp(4) else slotHeight()+dp(4)
 private fun responsiveGridEnabled()=prefs.getBoolean("responsiveWideGrid",true)
 private fun displayColumns(width:Int):Int=HomeGridGeometry.responsiveColumns((width/resources.displayMetrics.density).toInt(),state.columns,iconSizeDp(),responsiveGridEnabled())
 private fun estimatedWorkspaceWidth()=(resources.displayMetrics.widthPixels-dp(20)).coerceAtLeast(1)
 private fun addSlot(parent:LinearLayout,v:View,height:Int=slotHeight()){
  parent.addView(v,LinearLayout.LayoutParams(0,height,1f).apply{setMargins(dp(3),dp(2),dp(3),dp(2))})
 }
 private fun refreshApps(){
  if(isDestroyed||appWorker.isShutdown)return
  if(scanRunning){if(appListDirty)scanAgain=true;return}
  scanRunning=true;appListDirty=false
  appWorker.execute{
   val result=runCatching{
    val list=launcher.getActivityList(null,Process.myUserHandle()).map{
     App(it.componentName.flattenToString(),it.label.toString(),it.componentName)
    }.distinctBy{it.key}.sortedBy{it.label.lowercase()}
    val dates=list.map{it.component.packageName}.distinct().associateWith{pkg->
     runCatching{
      @Suppress("DEPRECATION")
      val info=packageManager.getPackageInfo(pkg,0)
      maxOf(info.firstInstallTime,info.lastUpdateTime)
     }.getOrDefault(0L)
    }
    list to dates
   }.getOrNull()
   runOnUiThread{
    if(isDestroyed)return@runOnUiThread
    scanRunning=false
    if(result!=null){
     val changed=apps!=result.first||packageDates!=result.second||iconCache.size()==0
     apps=result.first;appsByKey=apps.associateBy{it.key};packageDates=result.second
     if(changed){
      if(dragging||widgetGesture!=null)refreshAfterDrag=true
      else if(drawer)drawerRefresh?.invoke()
      else render()
     }
    }else appListDirty=true
    if(scanAgain){scanAgain=false;refreshApps()}
   }
  }
 }
 private fun iconAppearance()=IconAppearance(IconShape.read(prefs.getString("iconShape",null)),prefs.getInt("iconCornerPercent",24),prefs.getBoolean("normalizeIcons",false))
 private fun updateIconAppearance(appearance:IconAppearance):Boolean{
  val ok=prefs.edit().putString("iconShape",appearance.shape.name).putInt("iconCornerPercent",appearance.cornerPercent).putBoolean("normalizeIcons",appearance.normalize).commit()
  if(!ok){toast("Icon appearance could not be saved");return false}
  iconGeneration++;iconCache.evictAll();iconWaiters.clear();render()
  return true
 }
 private fun websiteIcon(title:String,pixels:Int,reddit:Boolean):Bitmap{
  val bitmap=Bitmap.createBitmap(pixels,pixels,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(bitmap)
  val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
  paint.color=if(reddit)Color.rgb(255,69,0) else Color.rgb(28,78,132)
  val size=pixels.toFloat()
  canvas.drawRoundRect(0f,0f,size,size,size*.23f,size*.23f,paint)
  paint.color=Color.WHITE;paint.textAlign=android.graphics.Paint.Align.CENTER
  paint.typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)
  paint.textSize=size*.48f
  val mark=if(reddit)"r/" else title.firstOrNull{it.isLetterOrDigit()}?.uppercaseChar()?.toString() ?: "↗"
  canvas.drawText(mark,size/2f,size/2f-(paint.ascent()+paint.descent())/2f,paint)
  return bitmap
 }
 private fun bindIcon(view:ImageView,key:String){
  val previous=view.tag
  view.tag=key
  val app=appsByKey[key]
  val special=HomeShortcut.parse(key)
  if(app==null&&special==null){view.setImageDrawable(null);return}

  val cached=iconCache.get(key)
  if(cached!=null){
   val current=view.drawable as? android.graphics.drawable.BitmapDrawable
   if(previous!=key||current?.bitmap!==cached)view.setImageBitmap(cached)
   return
  }
  if(previous!=key)view.setImageDrawable(null)
  val existing=iconWaiters[key]
  if(existing!=null){existing.removeAll{it.get()==null||it.get()===view};existing.add(WeakReference(view));return}
  iconWaiters[key]=mutableListOf(WeakReference(view))
  val generation=iconGeneration
  val pixels=dp(56).coerceIn(72,168)
  val appearance=iconAppearance()
  if(iconWorker.isShutdown)return
  iconWorker.execute{
   val bitmap=runCatching{
    val drawable=if(special?.kind=="web"){
     val reddit=HomeShortcut.redditCommunity(special.target)!=null
     val redditIcon=if(reddit)runCatching{packageManager.getApplicationIcon("com.reddit.frontpage")}.getOrNull() else null
     redditIcon ?: android.graphics.drawable.BitmapDrawable(resources,websiteIcon(special.title,pixels,reddit))
    }else if(special!=null){
     val query=LauncherApps.ShortcutQuery().setPackage(special.publisher).setShortcutIds(listOf(special.target)).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
     val info=runCatching{launcher.getShortcuts(query,Process.myUserHandle())?.firstOrNull()}.getOrNull()
     (info?.let{runCatching{launcher.getShortcutIconDrawable(it,resources.displayMetrics.densityDpi)}.getOrNull()} ?: runCatching{packageManager.getApplicationIcon(special.publisher)}.getOrNull() ?: getDrawable(android.R.drawable.ic_menu_view))
    }else packageManager.getActivityIcon(requireNotNull(app).component)
    IconRenderer.render(requireNotNull(drawable),pixels,appearance)
   }.getOrNull()
   runOnUiThread{
    if(isDestroyed||generation!=iconGeneration)return@runOnUiThread
    val waiting=iconWaiters.remove(key).orEmpty()
    if(bitmap!=null){
     iconCache.put(key,bitmap)
     waiting.forEach{ref->ref.get()?.let{target->if(target.tag==key)target.setImageBitmap(bitmap)}}
    }
   }
  }
 }
 private fun snapshot()=LayoutSnapshot(state,folders,widgets,widgetHeights,widgetWidths,widgetPositions,borderlessWidgets)
 private fun applySnapshot(value:LayoutSnapshot){
  state=value.state;folders.clear();folders.putAll(value.folders);widgets.clear();widgets.addAll(value.widgets)
  widgetHeights.clear();widgetHeights.putAll(value.widgetHeights)
  widgetWidths.clear();widgetWidths.putAll(value.widgetWidths)
  widgetPositions.clear();widgetPositions.putAll(value.widgetPositions)
  borderlessWidgets.clear();borderlessWidgets.addAll(value.borderlessWidgets)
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
 /** Private layout history; historical widget IDs are not portable. */
 private fun archivePrevious(bytes:ByteArray){
  val directory=File(filesDir,"layout-history")
  require(directory.isDirectory||directory.mkdirs()){"Cannot create layout history"}
  val existing=directory.listFiles{f->f.isFile&&f.name.endsWith(".json")}?.sortedByDescending{it.name} ?: error("Cannot list layout history")
  if(existing.firstOrNull()?.let{validBytes(AtomicFile(it))?.contentEquals(bytes)}==true)return
  val file=AtomicFile(File(directory,System.currentTimeMillis().toString()+"-"+java.util.UUID.randomUUID()+".json"))
  writeVerified(file,bytes)
  existing.drop(7).forEach{AtomicFile(it).delete()}
 }
 private fun save():Boolean {
  if(recoveryNeeded){lastCommitted?.let{applySnapshot(LayoutCodec.decode(it))};toast("Layout recovery required; changes will not be saved");return false}
  val bytes=runCatching{LayoutCodec.encode(snapshot()).also{LayoutCodec.decode(it)}}.getOrElse{
   lastCommitted?.let{applySnapshot(LayoutCodec.decode(it))};toast("Invalid layout; changes were not saved");return false
  }
  val previous=lastCommitted
  if(previous!=null&&!previous.contentEquals(bytes)&&validBytes(store)!=null){
   if(runCatching{archivePrevious(previous)}.isFailure){
    applySnapshot(LayoutCodec.decode(previous));toast("Layout history could not be saved; change cancelled");return false
   }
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
  if(drawer)hideLauncherKeyboard()
  if(key.startsWith("folder:")){
   openFolder(key.removePrefix("folder:"));return
  }
  val special=HomeShortcut.parse(key)
  if(special!=null){
   runCatching{
    if(special.kind=="pin")launcher.startShortcut(special.publisher,special.target,null,null,Process.myUserHandle())
    else startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(special.target)).addCategory(Intent.CATEGORY_BROWSABLE))
   }.onFailure{toast("Shortcut unavailable; add it again from its app or browser")};return
  }
  val c=ComponentName.unflattenFromString(key) ?: return
  runCatching { launcher.startMainActivity(c,Process.myUserHandle(),null,null) }.onSuccess{val p=c.packageName;usage.edit().putLong(p,(usage.getLong(p,0L)+1).coerceAtMost(1000000000L)).apply()}.onFailure{toast("Application unavailable")}
 }
 private fun closeFolder(){
  openFolderLayer?.let{(it.parent as? ViewGroup)?.removeView(it)}
  openFolderLayer=null
 }
 private fun openFolder(name:String,anchor:View?=null){
  val members=folders[name]?.toList() ?: return
  if(!::root.isInitialized||root.width<=0||root.height<=0)return
  val content=findViewById<FrameLayout>(android.R.id.content) ?: return
  closeFolder();endWidgetEditing()
  val layer=FrameLayout(this).apply{setBackgroundColor(Color.argb(85,0,0,0));isClickable=true;setOnClickListener{closeFolder()}}
  val card=col().apply{background=shape(Color.argb(225,16,25,35),24,line);setPadding(dp(12),dp(12),dp(12),dp(12));isClickable=true;elevation=dp(8).toFloat()}
  val title=heading(name,18f).apply{gravity=Gravity.CENTER;maxLines=1;ellipsize=TextUtils.TruncateAt.END}
  card.addView(title,LinearLayout.LayoutParams(-1,dp(36)))
  val scroll=ScrollView(this).apply{isFillViewport=false;isVerticalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_IF_CONTENT_SCROLLS}
  val grid=col()
  val columns=minOf(4,maxOf(2,state.columns))
  for(group in members.chunked(columns)){
   val row=row()
   for(key in group){
    val member=tile(key)
    member.setOnClickListener{closeFolder();launch(key)}
    member.setOnLongClickListener{
     if(!state.locked&&fingerDown)startIconDrag(member,DragItem(key,false,false,state.page,name))
     else if(!state.locked){closeFolder();folderSettings(name,false)}
     true
    }
    addSlot(row,member)
   }
   repeat(columns-group.size){addSlot(row,View(this))}
   grid.addView(row,LinearLayout.LayoutParams(-1,-2))
  }
  scroll.addView(grid,FrameLayout.LayoutParams(-1,-2))
  val maxGrid=(root.height-root.paddingTop-root.paddingBottom-dp(100)).coerceAtLeast(slotHeight()+dp(4))
  val desiredGrid=((members.size+columns-1)/columns).coerceAtLeast(1)*(slotHeight()+dp(4))
  card.addView(scroll,LinearLayout.LayoutParams(-1,minOf(desiredGrid,maxGrid,dp(420))))
  val width=minOf(dp(340),(root.width-root.paddingLeft-root.paddingRight).coerceAtLeast(1))
  val origin=IntArray(2);root.getLocationOnScreen(origin)
  val contentOrigin=IntArray(2);content.getLocationOnScreen(contentOrigin)
  val anchorOrigin=IntArray(2);anchor?.getLocationOnScreen(anchorOrigin)
  val centerX=if(anchor!=null)anchorOrigin[0]-origin[0]+anchor.width/2 else root.width/2
  val centerY=if(anchor!=null)anchorOrigin[1]-origin[1]+anchor.height/2 else root.height/2
  val height=dp(60)+minOf(desiredGrid,maxGrid,dp(420))
  val left=(centerX-width/2).coerceIn(root.paddingLeft,maxOf(root.paddingLeft,root.width-root.paddingRight-width))
  val top=(centerY-height/2).coerceIn(root.paddingTop,maxOf(root.paddingTop,root.height-root.paddingBottom-height))
  layer.addView(card,FrameLayout.LayoutParams(width,-2).apply{leftMargin=left+origin[0]-contentOrigin[0];topMargin=top+origin[1]-contentOrigin[1]})
  content.addView(layer,FrameLayout.LayoutParams(-1,-1));openFolderLayer=layer
  card.pivotX=(centerX-left).toFloat();card.pivotY=(centerY-top).toFloat()
  card.scaleX=.72f;card.scaleY=.72f;card.alpha=.65f
  card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(150L).start()
 }
 private fun folderSettings(name:String,dock:Boolean){
  if(state.locked||name !in folders)return
  sheet(name,"Folder settings"){body,dialog->
   body.addView(actionRow("folder","Rename folder","Choose a name"){dialog.dismiss();renameFolder(name)})
   body.addView(gap(7))
   body.addView(actionRow("apps","Move app out","Choose a member or drag it from the open folder"){
    dialog.dismiss()
    sheet("Move app out",name){members,chooser->
     for(key in folders[name].orEmpty().toList()){
      members.addView(actionRow("apps",label(key),"Move to current page"){
       if(LayoutHousekeeping.moveMember(snapshot(),name,key,state.page)){
        val ok=save();render();chooser.dismiss();if(ok)toast("App moved to home screen")
       }else toast("No room on this page or layout is locked")
      })
     }
    }
   })
   body.addView(gap(7))
   body.addView(actionRow("remove","Remove folder shortcut","Keep its saved members and installed apps"){
    dialog.dismiss()
    val slots=if(dock)state.dock else state.pages[state.page]
    val index=slots.indexOf("folder:"+name);if(index>=0){slots[index]="";save();render()}
   })
  }
 }
 private fun renameFolder(old:String){
  if(state.locked)return
  val input=EditText(this).apply{setSingleLine();setText(old);setSelectAllOnFocus(true)}
  val dialog=AlertDialog.Builder(this).setTitle("Rename folder").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create()
  dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   val name=input.text.toString().trim()
   if(name.isBlank()||name.length>64||(name!=old&&name in folders)){input.error="Choose a unique folder name";return@setOnClickListener}
   if(name!=old){
    val members=folders.remove(old) ?: return@setOnClickListener
    folders[name]=members
    (state.pages+listOf(state.dock)).forEach{page->for(i in page.indices)if(page[i]=="folder:"+old)page[i]="folder:"+name}
    save();render()
   }
   dialog.dismiss()
  }}
  dialog.show()
 }
 private fun label(key:String)=if(key.startsWith("folder:")) key.removePrefix("folder:") else HomeShortcut.parse(key)?.title ?: appsByKey[key]?.label ?: "Unavailable"
 private inner class IconTile:LinearLayout(this@HomeActivity){
  private val icon=ImageView(this@HomeActivity).apply{scaleType=ImageView.ScaleType.FIT_CENTER}
  private val placeholder=text("?",32f)
  private val folderIcon=col().apply{background=shape(Color.argb(215,23,36,49),12,line);setPadding(dp(4),dp(4),dp(4),dp(4))}
  private val previewIcons=List(4){ImageView(this@HomeActivity).apply{scaleType=ImageView.ScaleType.FIT_CENTER;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}}
  init{
   repeat(2){r->
    val line=row()
    repeat(2){c->line.addView(previewIcons[r*2+c],LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(dp(1),dp(1),dp(1),dp(1))})}
    folderIcon.addView(line,LinearLayout.LayoutParams(-1,0,1f))
   }
  }
  private val name=text("",12f).apply{
   includeFontPadding=false;setLineSpacing(0f,1f);maxLines=2;ellipsize=TextUtils.TruncateAt.END
   gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL
   setPadding(0,dp(3),0,0)
  }
  init{
   orientation=VERTICAL;gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL;setPadding(dp(2),dp(4),dp(2),dp(4));isClickable=true;isFocusable=true
   addView(icon);addView(placeholder);addView(folderIcon);addView(name,LinearLayout.LayoutParams(-1,metrics().labelHeight))
  }
  override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
   val m=metrics()
   val available=if(View.MeasureSpec.getMode(widthMeasureSpec)==View.MeasureSpec.UNSPECIFIED)m.iconSize else (View.MeasureSpec.getSize(widthMeasureSpec)-paddingLeft-paddingRight).coerceAtLeast(1)
   val labelSpace=if(name.visibility==View.GONE)0 else name.layoutParams.height
   val heightLimit=if(View.MeasureSpec.getMode(heightMeasureSpec)==View.MeasureSpec.UNSPECIFIED)m.iconSize else (View.MeasureSpec.getSize(heightMeasureSpec)-paddingTop-paddingBottom-labelSpace).coerceAtLeast(1)
   val iconWidth=minOf(m.fitIcon(available),heightLimit)
   if(icon.layoutParams.width!=iconWidth||icon.layoutParams.height!=iconWidth){
    icon.layoutParams.width=iconWidth;icon.layoutParams.height=iconWidth
    placeholder.layoutParams.width=iconWidth;placeholder.layoutParams.height=iconWidth
    folderIcon.layoutParams.width=iconWidth;folderIcon.layoutParams.height=iconWidth
   }
   super.onMeasure(widthMeasureSpec,heightMeasureSpec)
  }
  fun setDragSource(hidden:Boolean){
   val opacity=if(hidden)0f else 1f
   icon.alpha=opacity;placeholder.alpha=opacity;folderIcon.alpha=opacity;name.alpha=opacity
  }
  fun bind(key:String,fromDrawer:Boolean,dock:Boolean){
   setDragSource(false)
   val m=metrics()
   val size=m.iconSize
   if(icon.layoutParams.width!=size||icon.layoutParams.height!=size){icon.layoutParams=LinearLayout.LayoutParams(size,size);placeholder.layoutParams=LinearLayout.LayoutParams(size,size);folderIcon.layoutParams=LinearLayout.LayoutParams(size,size)}
   val labelHeight=m.labelHeight-(if(singleLineLabels())m.lineHeight else 0)
   name.maxLines=if(singleLineLabels())1 else 2
   name.visibility=if(dock&&!dockLabels())View.GONE else View.VISIBLE
   if(name.layoutParams.height!=labelHeight)name.layoutParams=LinearLayout.LayoutParams(-1,labelHeight)
   gravity=(if(!fromDrawer&&!dock&&state.fixedRows>0)Gravity.CENTER_VERTICAL else Gravity.TOP) or Gravity.CENTER_HORIZONTAL
   if(fromDrawer&&(layoutParams?.height!=m.height))layoutParams=AbsListView.LayoutParams(-1,m.height)
   val known=appsByKey.containsKey(key)||HomeShortcut.parse(key)!=null
   icon.visibility=if(known)View.VISIBLE else View.GONE
   val isFolder=key.startsWith("folder:")
   placeholder.visibility=if(known||isFolder)View.GONE else View.VISIBLE
   folderIcon.visibility=if(isFolder)View.VISIBLE else View.GONE
   val preview=if(isFolder)folders[key.removePrefix("folder:")].orEmpty().take(4) else emptyList()
   previewIcons.forEachIndexed{i,image->
    val member=preview.getOrNull(i)
    image.visibility=if(member==null)View.INVISIBLE else View.VISIBLE
    bindIcon(image,member.orEmpty())
    if(member!=null&&member !in appsByKey&&HomeShortcut.parse(member)==null)image.setImageResource(android.R.drawable.ic_menu_help)
   }
   placeholder.text="?"
   bindIcon(icon,key)
   val title=label(key);if(name.text.toString()!=title)name.text=title;if(fromDrawer)name.setShadowLayer(0f,0f,0f,Color.TRANSPARENT)else name.setShadowLayer(3f,0f,1f,Color.BLACK)
   contentDescription=label(key)
   setOnClickListener{if(isFolder)openFolder(key.removePrefix("folder:"),this)else launch(key)}
   setOnLongClickListener{
    if(state.locked){appInfo(key);true}
    else if(!fingerDown){if(fromDrawer)appMenu(key)else homeMenu(key,dock);true}
    else{startIconDrag(this,DragItem(key,fromDrawer,dock,state.page));true}
   }
  }
 }
 private fun tile(key:String,fromDrawer:Boolean=false,dock:Boolean=false,recycled:View?=null):View=
  ((recycled as? IconTile) ?: IconTile()).apply{bind(key,fromDrawer,dock)}
 private fun showTrash(){
  if(trashView!=null||!::root.isInitialized||root.width<=0||state.locked)return
  val label=heading("Hold to remove",13f)
  val target=row().apply{
   gravity=Gravity.CENTER
   setPadding(dp(10),dp(8),dp(10),dp(8))
   elevation=dp(8).toFloat()
   addView(FwGlyph(this@HomeActivity,"trash",white),LinearLayout.LayoutParams(dp(23),dp(23)).apply{marginEnd=dp(7)})
   addView(label)
   importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
  trashView=target;trashLabel=label;paintTrash()
  val w=minOf(dp(184),(root.width-root.paddingLeft-root.paddingRight).coerceAtLeast(1))
  val h=dp(54);val left=root.paddingLeft+(root.width-root.paddingLeft-root.paddingRight-w)/2
  val top=root.paddingTop+dp(4)
  target.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
  target.layout(left,top,left+w,top+h)
  root.overlay.add(target)
 }
 private fun paintTrash(){
  val hovering=trashHoverAt!=null
  trashView?.background=shape(if(trashArmed)Color.rgb(155,44,49)else if(hovering)Color.rgb(98,40,51)else panel,18,if(hovering)Color.rgb(255,133,135)else line)
  trashLabel?.text=if(trashArmed)"Release to remove"else "Hold to remove"
 }
 private fun trashContains(x:Float,y:Float):Boolean{
  val v=trashView ?: return false
  val p=IntArray(2);root.getLocationOnScreen(p)
  return x>=p[0]+v.left&&x<p[0]+v.right&&y>=p[1]+v.top&&y<p[1]+v.bottom
 }
 private fun updateTrash(x:Float,y:Float,eligible:Boolean):Boolean{
  val inside=eligible&&trashContains(x,y)
  if(!inside){
   if(trashHoverAt!=null){mainHandler.removeCallbacks(trashHold);trashHoverAt=null;trashArmed=false;paintTrash()}
   return false
  }
  if(fingerDown&&trashHoverAt==null){
   trashHoverAt=SystemClock.uptimeMillis();trashArmed=false;paintTrash()
   mainHandler.postDelayed(trashHold,TrashDrop.HOLD_MS)
  }
  return true
 }
 private fun trashConfirmed(x:Float,y:Float,commit:Boolean):Boolean{
  val entered=trashHoverAt ?: return false
  return TrashDrop.confirmed(commit,trashContains(x,y),trashArmed,SystemClock.uptimeMillis()-entered)
 }
 private fun hideTrash(){
  mainHandler.removeCallbacks(trashHold)
  trashView?.let{if(::root.isInitialized)root.overlay.remove(it)}
  trashView=null;trashLabel=null;trashHoverAt=null;trashArmed=false
 }
 private fun removeDraggedShortcut(item:DragItem):Boolean{
  if(state.locked||item.fromDrawer)return false
  if(item.folder!=null)return LayoutHousekeeping.removeMember(snapshot(),item.folder,item.key)&&save()
  val source=if(item.dock)state.dock else state.pages.getOrNull(item.page) ?: return false
  val i=source.indexOf(item.key)
  if(i<0)return false
  source[i]=""
  return save()
 }
 private fun startIconDrag(source:View,item:DragItem){
  if(dragging||state.locked)return
  val w=HomeGridGeometry.shadowWidth(source.width,metrics().iconSize,dp(48))
  val h=minOf(source.height,metrics().height).coerceAtLeast(1)
  val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(bitmap);canvas.translate(-(source.width-w)/2f,0f);source.draw(canvas)
  (source as? IconTile)?.setDragSource(true)
  val shadow=ImageView(this).apply{setImageBitmap(bitmap);alpha=.88f;scaleType=ImageView.ScaleType.FIT_CENTER;layout(0,0,w,h)}
  if(item.folder!=null)closeFolder()
  dragItem=item;dragShadow=shadow;dragging=true;gestureAllowed=false;drawerDismissAllowed=false;cancelChild=true
  dragStartX=fingerX;dragStartY=fingerY;dragMoved=false;dragOriginPage=state.page;previewSide=0;edgeDirection=0;edgeLatched=false;clearFolderHover()
  if(item.fromDrawer){
   requestHomeKeyboardDismiss()
   drawer=false;render()
  }
  root.overlay.add(shadow);if(!item.fromDrawer)showTrash();moveDrag(fingerX,fingerY)
 }
 private fun moveDrag(x:Float,y:Float){
  val origin=IntArray(2);root.getLocationOnScreen(origin)
  dragShadow?.let{v->
   v.translationX=(x-origin[0]-v.width/2f).coerceIn(0f,(root.width-v.width).coerceAtLeast(0).toFloat())
   v.translationY=(y-origin[1]-v.height/2f).coerceIn(0f,(root.height-v.height).coerceAtLeast(0).toFloat())
  }
  if(abs(x-dragStartX)>dp(8)||abs(y-dragStartY)>dp(8))dragMoved=true
  if(dragItem?.fromDrawer==false&&updateTrash(x,y,dragMoved)){
   clearFolderHover();highlight(null);mainHandler.removeCallbacks(edgeHold);edgeDirection=0;edgeLatched=false
   return
  }
  val slot=hitSlot(x,y)
  highlight(slot)
  if(fingerDown&&dragMoved)updateFolderHover(slot)
  if(!fingerDown||!dragMoved){mainHandler.removeCallbacks(edgeHold);return}
  val workspace=homeScroll
  val workspaceBounds=Rect()
  val inWorkspace=workspace!=null&&workspace.getLocalVisibleRect(workspaceBounds)&&run{
   val p=IntArray(2);workspace.getLocationOnScreen(p);workspaceBounds.offset(p[0],p[1])
   y>=workspaceBounds.top&&y<workspaceBounds.bottom
  }
  val side=if(inWorkspace)EdgeDrag.direction(x-origin[0],root.width,dp(30))else 0
  if(side!=edgeDirection){
   mainHandler.removeCallbacks(edgeHold);edgeDirection=side;edgeLatched=false
  }
  if(side!=0&&!edgeLatched){
   edgeLatched=true;mainHandler.postDelayed(edgeHold,650L)
  }
 }
 private fun switchDragPage(){
  if(!dragging||!fingerDown||state.locked||edgeDirection==0)return
  val count=state.pages.size-(if(previewSide!=0)1 else 0)
  val decision=EdgeDrag.next(state.page,count,previewSide,edgeDirection,12) ?: return
  clearFolderHover();highlight(null)
  if(previewSide!=0&&decision.previewSide==0)state.pages.removeAt(state.pages.lastIndex)
  if(previewSide==0&&decision.previewSide!=0)state.pages.add(mutableListOf())
  previewSide=decision.previewSide;state.page=decision.page
  dragMoved=true;render()
  if(previewSide!=0)toast("New page — drop to keep it")
  root.post{if(dragging)moveDrag(fingerX,fingerY)}
 }
 private fun discardPreview(){
  if(previewSide!=0){state.pages.removeAt(state.pages.lastIndex);previewSide=0}
 }
 private fun keepPreview(){
  if(previewSide<0){
   val page=state.pages.removeAt(state.pages.lastIndex)
   state.pages.add(0,page)
   for(i in widgets.indices){val w=widgets[i];widgets[i]=(w.first+1) to w.second}
   state.homePage+=1
   if(state.smartPage>=0)state.smartPage+=1
   state.page=0
  }
  previewSide=0
 }
 private fun finishDrag(commit:Boolean){
  val item=dragItem ?: return
  mainHandler.removeCallbacks(edgeHold);edgeDirection=0;edgeLatched=false
  val overTrash=trashContains(fingerX,fingerY)
  val delete=trashConfirmed(fingerX,fingerY,commit&&dragMoved&&!item.fromDrawer&&!state.locked)
  hideTrash()
  if(overTrash){
   clearFolderHover();highlight(null)
   dragShadow?.let{root.overlay.remove(it)};dragShadow=null;dragItem=null;dragging=false;cancelChild=false
   discardPreview();state.page=dragOriginPage.coerceIn(0,state.pages.lastIndex)
   if(delete&&removeDraggedShortcut(item))toast("Shortcut removed")
   refreshAfterDrag=false;render();return
  }
  val slot=if(commit&&dragMoved&&!state.locked)hitSlot(fingerX,fingerY)else null
  val group=folderTarget!=null&&folderTarget==folderCandidate(slot)&&FolderDrop.ready(folderReady,SystemClock.uptimeMillis()-folderEntered)
  clearFolderHover()
  dragShadow?.let{root.overlay.remove(it)};dragShadow=null;dragItem=null
  highlight(null);dragging=false;cancelChild=false
  val same=slot!=null&&!item.fromDrawer&&item.folder==null&&item.dock==slot.dock&&(slot.dock||item.page==state.page)&&(if(slot.dock)state.dock else state.pages[state.page]).getOrNull(slot.index)==item.key
  if(previewSide!=0&&slot?.dock==true){discardPreview();state.page=dragOriginPage}
  val changed=slot!=null&&!same&&applyDrop(item,slot,group)
  val saved=if(changed){keepPreview();save()}else false
  if(saved&&group)toast("Folder created or updated")
  if(!saved){
   discardPreview()
   state.page=dragOriginPage.coerceIn(0,state.pages.lastIndex)
  }
  if(item.fromDrawer&&commit&&dragMoved&&!saved&&slot==null)toast("Drop on a home or dock position")
  refreshAfterDrag=false;render()
  if(commit&&(!dragMoved||same)){
   if(item.folder!=null)openFolder(item.folder)else if(item.fromDrawer)appMenu(item.key)else homeMenu(item.key,item.dock)
  }else if(item.folder!=null&&commit&&!saved)toast("Drop on an empty home or dock position")
 }
 private data class DragItem(val key:String,val fromDrawer:Boolean,val dock:Boolean,val page:Int,val folder:String?=null)
 private fun homeMenu(key:String,dock:Boolean){
  if(state.locked)return
  if(key.startsWith("folder:")){folderSettings(key.removePrefix("folder:"),dock);return}
  sheet(label(key),if(dock)"Dock shortcut" else "Home screen shortcut"){body,dialog->
   fun entry(glyph:String,title:String,subtitle:String,action:()->Unit){
    body.addView(actionRow(glyph,title,subtitle){dialog.dismiss();action()});body.addView(gap(7))
   }
   entry("remove","Remove from layout","Keep the application installed"){
    val list=if(dock)state.dock else state.pages[state.page]
    val index=list.indexOf(key);if(index>=0){list[index]="";save();render()}
   }
   if(!key.startsWith("folder:")&&!HomeShortcut.isSpecial(key)){
    ComponentName.unflattenFromString(key)?.let{component->entry("plus","App shortcuts","Find shortcuts provided by this app"){publishedAppShortcuts(component.packageName)}}
    entry("info","App info","Open Android application details"){appInfo(key)}
   }
   entry("widgets","Add widget","Personalise this home screen"){pickWidget()}
   entry("settings","Launcher settings","Configure your FW experience"){settings()}
  }
 }
 private fun hitSlot(x:Float,y:Float):DropSlot?{
  if(widgetAt(x,y)!=null)return null
  val candidates=dropSlots.mapNotNull{slot->
   val rect=Rect()
   if(!slot.view.getLocalVisibleRect(rect))null else{
    val location=IntArray(2);slot.view.getLocationOnScreen(location);rect.offset(location[0],location[1])
    if(rect.width()<=0||rect.height()<=0)null else slot to SlotBounds(rect.left,rect.top,rect.right,rect.bottom)
   }
  }
  val index=DropGeometry.target(candidates.map{it.second},x.toInt(),y.toInt(),dp(10))
  return candidates.getOrNull(index)?.first
 }
 private fun highlight(slot:DropSlot?){
  val next=slot?.view;if(highlighted===next)return
  highlighted?.foreground=null;highlighted=next
  next?.foreground=shape(Color.argb(65,128,186,255),12,blue)
 }
 private fun clearFolderHover(){
  mainHandler.removeCallbacks(folderHold);folderTarget=null;folderReady=false;folderEntered=0L
 }
 private fun folderCandidate(slot:DropSlot?):FolderTarget?{
  val item=dragItem ?: return null
  if(slot==null||state.locked)return null
  val target=(if(slot.dock)state.dock else state.pages[state.page]).getOrNull(slot.index).orEmpty()
  if(!FolderDrop.canGroup(item.key,target)||item.folder!=null&&target=="folder:"+item.folder)return null
  if(target.startsWith("folder:")&&folders[target.removePrefix("folder:")]==null)return null
  return FolderTarget(if(slot.dock)-1 else state.page,slot.dock,slot.index,target)
 }
 private fun updateFolderHover(slot:DropSlot?){
  val candidate=folderCandidate(slot)
  if(candidate==folderTarget)return
  clearFolderHover()
  slot?.view?.foreground=shape(Color.argb(65,128,186,255),12,blue)
  if(candidate!=null){
   folderTarget=candidate;folderEntered=SystemClock.uptimeMillis()
   mainHandler.postDelayed(folderHold,FolderDrop.HOLD_MS)
  }
 }
 private fun applyDrop(item:DragItem,slot:DropSlot,group:Boolean):Boolean{
  val capacity=if(slot.dock)state.dockColumns else 36
  if(slot.index !in 0 until capacity)return false
  val dest=if(slot.dock)state.dock else state.pages[state.page]
  if(item.folder!=null)return LayoutHousekeeping.dropMember(snapshot(),item.folder,item.key,dest,slot.index,capacity,group)
  val source=if(item.fromDrawer)null else if(item.dock)state.dock else state.pages.getOrNull(item.page)
  val sourceIndex=source?.indexOf(item.key) ?: -1
  if(!item.fromDrawer && sourceIndex<0)return false
  val target=dest.getOrNull(slot.index).orEmpty()
  if(target==item.key)return false
  if(item.key in dest && source!==dest){toast("Already on this screen");return false}
  if(group&&FolderDrop.canGroup(item.key,target)){
   if(!FolderDrop.merge(item.key,target,dest,slot.index,source,sourceIndex,folders))return false
  }else if(target.isNotEmpty()&&item.fromDrawer){
   toast("Hold over an app to create a folder");return false
  }else if(target.isNotEmpty() && source!=null){
   if(source!==dest && target in source){toast("Already on this screen");return false}
   source[sourceIndex]=target;dest[slot.index]=item.key
  }else if(target.isEmpty()){
   while(dest.size<=slot.index)dest.add("")
   dest[slot.index]=item.key
   if(source!=null)source[sourceIndex]=""
  }else return false
  return true
 }
 private fun appInfo(key:String) {
  ComponentName.unflattenFromString(key)?.let { c -> runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+c.packageName))) } }
 }
 private fun appMenu(key:String){
  sheet(label(key),"Application shortcuts"){body,dialog->
   fun entry(glyph:String,title:String,subtitle:String,action:()->Unit){
    body.addView(actionRow(glyph,title,subtitle){dialog.dismiss();action()});body.addView(gap(7))
   }
   fun add(dock:Boolean){
    if(state.add(key,dock)){if(save()){drawer=false;render()}else render()}
    else toast("Layout locked, full or already added")
   }
   entry("home","Add to home page","Pin to the current page"){add(false)}
   entry("plus","Add to dock","Keep this app available across pages"){add(true)}
   entry("folder","Add to folder","Organise your shortcuts"){addToFolder(key)}
   ComponentName.unflattenFromString(key)?.let{component->entry("plus","App shortcuts","Find shortcuts provided by this app"){publishedAppShortcuts(component.packageName)}}
   entry("info","App info","Open Android application details"){appInfo(key)}
  }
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
  val item=dragItem
  if(dragging&&item!=null&&!item.fromDrawer&&item.folder==null&&item.key==key&&item.dock==dock&&(dock||item.page==state.page))(v as? IconTile)?.setDragSource(true)
  dropSlots.add(DropSlot(v,index,dock));return v
 }
 private fun grid(keys:List<String>,columns:Int,plan:HomeGridPlan):LinearLayout{
  val out=col()
  val margin=dp(2)*2
  for(rowIndex in 0 until plan.rows){
   val r=row()
   val height=(plan.rowHeight(rowIndex)-margin).coerceAtLeast(1)
   val base=rowIndex*columns
   for(i in base until base+columns){
    if(i<plan.slots)addSlot(r,slotView(keys.getOrNull(i).orEmpty(),i,false),height)
    else addSlot(r,View(this).apply{setOnLongClickListener{homeOptions();true}},height)
   }
   out.addView(r,LinearLayout.LayoutParams(-1,plan.rowHeight(rowIndex)))
  }
  return out
 }
 private fun render() {
  if(!drawer&&drawerGrid!=null)requestHomeKeyboardDismiss()
  closeFolder()
  state.normalize()
  clearFolderHover();highlight(null)
  tileMetrics=null
  activeWidgets.clear();widgetRects.clear();workspace=null;widgetGrid=null;widgetOutline=null;homeScroll=null;dropSlots.clear();drawerRefresh=null;drawerGrid=null;drawerDismissAllowed=false
  if(drawer||state.locked||widgets.none{it.first==state.page&&it.second==selectedWidget})selectedWidget=null
  val first=!::root.isInitialized
  if(first){
   root=col().apply{isFocusableInTouchMode=true}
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
  val canvas=FrameLayout(this).apply{background=null;setOnLongClickListener{homeOptions();true}}
  workspace=canvas
  val scroll=ScrollView(this).apply{background=null;isFillViewport=true;isVerticalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER;addView(canvas,FrameLayout.LayoutParams(-1,-2))}
  root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));homeScroll=scroll
  val gridHolder=col()
  canvas.addView(gridHolder,FrameLayout.LayoutParams(-1,-2))
  val currentPage=state.page
  var lastPlan:HomeGridPlan?=null
  var lastWidth=0
  var canvasHeight=0
  fun fitGrid(viewport:Int,workspaceWidth:Int){
   if(drawer||homeScroll!==scroll||state.page!=currentPage||viewport<=0||workspaceWidth<=0||widgetGesture!=null)return
   val occupied=state.pages[currentPage]
   val columns=state.columns
   val plan=HomeGridGeometry.plan(viewport,columns,occupied.size,homeMinRow(),36,state.fixedRows)
   if(plan==lastPlan&&workspaceWidth==lastWidth)return
   lastPlan=plan;lastWidth=workspaceWidth
   canvasHeight=plan.totalHeight
   val snapGrid=WidgetGrid(workspaceWidth,columns,plan);widgetGrid=snapGrid
   canvas.layoutParams=FrameLayout.LayoutParams(-1,canvasHeight)
   highlight(null);dropSlots.removeAll{!it.dock};gridHolder.removeAllViews()
   gridHolder.addView(grid(occupied,columns,plan),LinearLayout.LayoutParams(-1,plan.totalHeight))
   val avoid=mutableListOf<WidgetBox>()
   var rowTop=0
   for(rowIndex in 0 until plan.rows){
    val rh=plan.rowHeight(rowIndex)
    for(column in 0 until columns){
     val i=rowIndex*columns+column
     if(!occupied.getOrNull(i).isNullOrBlank()){
      val left=column*workspaceWidth/columns
      val right=(column+1)*workspaceWidth/columns
      avoid.add(WidgetBox(left,rowTop,right-left,rh))
     }
    }
    rowTop+=rh
   }
   widgetRects.clear()
   activeWidgets.forEach{w->
    val id=w.appWidgetId
    val info=manager.getAppWidgetInfo(id) ?: return@forEach
    val width=(widgetWidths[id]?.let{dp(it)} ?: workspaceWidth).coerceIn(1,workspaceWidth)
    val height=dp(widgetHeights[id] ?: widgetDp(info.minHeight).coerceIn(48,1000)).coerceIn(1,canvasHeight)
    val pos=widgetPositions[id]
    val limits=widgetLimits(info,workspaceWidth,canvasHeight)
    val box=if(pos!=null)snapGrid.snap(WidgetPlacement.place(pos,width,height,workspaceWidth,canvasHeight),limits[0],limits[1],limits[2],limits[3])
    else snapGrid.initial(WidgetBox(0,0,width,height),limits[0],limits[1],limits[2],limits[3],avoid)
    widgetRects[id]=box;avoid.add(box)
    w.layoutParams=FrameLayout.LayoutParams(box.width,box.height).apply{leftMargin=box.x;topMargin=box.y}
   }
   syncWidgetOutline()
   if(dragging)gridHolder.post{if(dragging&&homeScroll===scroll)moveDrag(fingerX,fingerY)}
  }
  widgets.filter{it.first==state.page}.forEach{(_,id)->
   val info=manager.getAppWidgetInfo(id)
   if(info!=null)runCatching{
    val widget=widgetViews.getOrPut(id){
     ensureHomeCategory(id)
     host.createView(this,id,info).also{widgetSizes.remove(id);widgetHostErrors.remove(id)}
    }
    (widget.parent as? ViewGroup)?.removeView(widget)
    applyWidgetAppearance(id,widget)
    widget.translationX=0f;widget.translationY=0f;widget.alpha=1f
    activeWidgets.add(widget)
    canvas.addView(widget,FrameLayout.LayoutParams(1,1))
    if(widget.getTag(android.R.id.custom)==null){
     widget.setTag(android.R.id.custom,true)
     widget.addOnLayoutChangeListener{_,l,t,r,b,ol,ot,or,ob->
      if(r-l!=or-ol||b-t!=ob-ot)widget.post{reportWidgetSize(widget)}
     }
    }
    widget.post{if(widget.isAttachedToWindow)reportWidgetSize(widget)}
   }.onFailure{error->
    widgetHostErrors[id]="Could not create widget view"
    android.util.Log.w("FWWidget","Host view creation failed for widget "+id,error)
   }else widgetHostErrors[id]="Widget provider is unavailable"
  }
  val outline=WidgetEditOutline(this,blue,dp(6).toFloat(),dp(16).toFloat())
  canvas.addView(outline,FrameLayout.LayoutParams(-1,-1));widgetOutline=outline
  val estimate=(root.height-root.paddingTop-root.paddingBottom-dockHeight()-dp(2)*2).takeIf{it>0} ?: (resources.displayMetrics.heightPixels-dockHeight()-dp(56)).coerceAtLeast(1)
  fitGrid(estimate,(root.width-root.paddingLeft-root.paddingRight).takeIf{it>0} ?: (resources.displayMetrics.widthPixels-dp(20)).coerceAtLeast(1))
  scroll.addOnLayoutChangeListener{_,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom->
   if(bottom-top!=oldBottom-oldTop||right-left!=oldRight-oldLeft)scroll.post{if(homeScroll===scroll)fitGrid(scroll.height,scroll.width)}
  }
  scroll.post{if(homeScroll===scroll)fitGrid(scroll.height,scroll.width)}
  val d=row().apply{background=null;setOnLongClickListener{homeOptions();true}}
  val dockSlots=state.dockColumns
  for(i in 0 until dockSlots)addSlot(d,slotView(state.dock.getOrNull(i).orEmpty(),i,true),dockHeight())
  val dockHolder=FrameLayout(this).apply{setOnLongClickListener{homeOptions();true}}
  val dockParams=FrameLayout.LayoutParams(-1,-1,Gravity.CENTER)
  dockHolder.addView(d,dockParams)
  root.addView(dockHolder,LinearLayout.LayoutParams(-1,dockHeight()+dp(2)*2))
  fun fitDock(width:Int){
   if(width<=0)return
   val target=HomeGridGeometry.dockWidth(width,dockSlots,dp(maxOf(100,iconSizeDp()+36)),prefs.getBoolean("compactWideDock",true)&&width>=dp(600))
   if(d.layoutParams.width!=target)d.layoutParams=FrameLayout.LayoutParams(target,-1,Gravity.CENTER)
  }
  dockHolder.addOnLayoutChangeListener{_,l,_,r,_,ol,_,or,_->if(r-l!=or-ol)fitDock(r-l)}
  dockHolder.post{fitDock(dockHolder.width)}
  finishHomeKeyboardDismiss()
 }
 private fun smartHomeMenu(){
  if(state.locked||recoveryNeeded||dragging||widgetGesture!=null||pendingWidget>=0){toast("Unlock the layout and finish any current changes first");return}
  if(apps.isEmpty()||scanRunning||appListDirty){toast("Applications are still loading. Try again shortly.");refreshApps();return}
  val target=SmartHome.target(snapshot())
  if(target==null){toast("Smart Home unavailable: page limit reached, or its page contains a folder, saved link or widget");return}
  val refreshing=state.smartPage>=0
  val launchCounts=usage.all
  val capacity=minOf(36,state.columns*(if(state.fixedRows>0)minOf(3,state.fixedRows)else 3))
  val dockKeys=state.dock.flatMap{key->if(key.startsWith("folder:"))folders[key.removePrefix("folder:")].orEmpty()else listOf(key)}
  val recommendations=SmartHome.recommend(apps.filter{it.component.packageName!=packageName}.map{SmartHome.App(it.key,it.label,(launchCounts[it.component.packageName] as? Long)?:0L)},dockKeys,capacity)
  sheet(if(refreshing)"Refresh Smart Home" else "Auto set up home","Essentials and your most-used apps"){body,dialog->
   body.addView(detail(if(refreshing)"Only the Smart Home page's shortcuts will be replaced. Your other pages and dock stay unchanged." else "Use an empty main page or create a new page, and make it the default home. Existing customised pages and dock stay unchanged."))
   body.addView(gap(8))
   body.addView(detail("Recommendations use installed essential apps and launches recorded by FW Launcher, not your system-wide history. Nothing changes until you confirm."))
   body.addView(sectionLabel("SUGGESTED APPS"))
   if(recommendations.isEmpty())body.addView(detail("No suitable apps yet. Launch some apps from FW and try again."))
   for(key in recommendations)body.addView(detail(label(key)))
   if(recommendations.isNotEmpty())body.addView(button(if(refreshing)"Refresh this page" else "Create Smart Home"){
    if(recoveryNeeded||pendingWidget>=0||dragging||widgetGesture!=null||!SmartHome.apply(snapshot(),target,recommendations)){toast("Layout changed; reopen Smart Home");dialog.dismiss();return@button}
    if(save()){drawer=false;toast("Smart Home updated")}
    dialog.dismiss();render()
   })
   if(refreshing){
    body.addView(gap(8))
    body.addView(button("Keep as ordinary page"){
     if(!state.locked){state.smartPage=-1;if(save())toast("Smart Home is now a normal page");dialog.dismiss();render()}
    })
   }
  }
 }
 private fun homeOptions(){
  if(drawer||dragging||widgetGesture!=null)return
  if(selectedWidget!=null){endWidgetEditing();return}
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
   body.addView(actionRow("sort","Manage pages","Reorder or remove empty pages"){run{managePages()}})
   body.addView(gap(7))
   body.addView(actionRow("apps","Add apps","Choose an app to pin or drag"){run{chooseApp()}})
   body.addView(gap(7))
   body.addView(actionRow("plus","Add website link","Paste an HTTP or HTTPS address"){run{addWebsite()}})
   body.addView(gap(7))
   body.addView(actionRow("plus","Paste link from clipboard","Create a shortcut from a copied web address"){run{pasteWebsite()}})
   body.addView(gap(7))
   body.addView(actionRow("widgets","Manage widgets","Resize on the grid or remove widgets"){run{manageWidgets()}})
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
 private fun managePages(){
  if(state.locked){toast("Unlock the layout first");return}
  sheet("Manage pages","Move pages without losing their apps or widgets"){body,dialog->
   val index=state.page
   body.addView(heading("Page "+(index+1)+" of "+state.pages.size,18f))
   body.addView(detail(if(index==state.homePage)"Main home screen" else "Current home screen"))
   fun move(to:Int){
    if(LayoutHousekeeping.movePage(snapshot(),index,to)){
     val ok=save();render();dialog.dismiss();if(ok)managePages()
    }
   }
   if(index>0)body.addView(actionRow("sort","Move left","Keep everything on this page"){move(index-1)})
   if(index<state.pages.lastIndex)body.addView(actionRow("sort","Move right","Keep everything on this page"){move(index+1)})
   if(LayoutHousekeeping.canDeletePage(snapshot(),index)){
    body.addView(actionRow("trash","Delete empty page","No apps or widgets will be removed"){
     dialog.dismiss()
     sheet("Delete empty page?","The remaining pages and widgets will be preserved"){confirm,confirmation->
      confirm.addView(button("Delete empty page"){
       if(LayoutHousekeeping.deleteEmptyPage(snapshot(),index)){save();render()}
       confirmation.dismiss()
      })
      confirm.addView(button("Cancel"){confirmation.dismiss()})
     }
    })
   }else body.addView(detail("Only empty pages can be deleted. At least one page must remain."))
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
 private fun cancelWidgetHold(){
  mainHandler.removeCallbacks(widgetHold);pendingWidgetHold=null
 }
 private fun widgetAt(rawX:Float,rawY:Float):Int?{
  if(drawer)return null
  return activeWidgets.asReversed().firstOrNull{w->
   val r=Rect()
   if(!w.getLocalVisibleRect(r))false else{
    val origin=IntArray(2);w.getLocationOnScreen(origin);r.offset(origin[0],origin[1]);r.contains(rawX.toInt(),rawY.toInt())
   }
  }?.appWidgetId
 }
 private fun workspacePoint(x:Float,y:Float):Pair<Float,Float>{
  val origin=IntArray(2);workspace?.getLocationOnScreen(origin)
  return (x-origin[0]) to (y-origin[1])
 }
 private fun canResize(id:Int,axis:Int):Boolean{
  val info=manager.getAppWidgetInfo(id) ?: return false
  return info.resizeMode and axis !=0
 }
 private fun syncWidgetOutline(){
  val id=selectedWidget
  val box=widgetGesture?.current ?: widgetRects[id]
  widgetOutline?.update(box,id!=null&&canResize(id,android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL),id!=null&&canResize(id,android.appwidget.AppWidgetProviderInfo.RESIZE_VERTICAL))
 }
 private fun endWidgetEditing(){
  cancelWidgetHold();hideTrash()
  widgetGesture?.let{g->widgetViews[g.id]?.apply{translationX=0f;translationY=0f;alpha=1f}}
  widgetGesture=null;selectedWidget=null;widgetCancelChild=false;widgetEatTouch=false
  syncWidgetOutline()
 }
 private fun beginHeldWidget(){
  val id=pendingWidgetHold ?: return
  pendingWidgetHold=null
  if(!fingerDown||drawer||dragging||state.locked||widgetAt(fingerX,fingerY)!=id)return
  val box=widgetRects[id] ?: return
  selectedWidget=id;gestureAllowed=false;drawerDismissAllowed=false;widgetCancelChild=true
  val (x,y)=workspacePoint(fingerX,fingerY)
  widgetGesture=WidgetGesture(id,box,x,y,0,0,box)
  showTrash()
  workspace?.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
  syncWidgetOutline()
 }
 private fun handleWidgetTouch(event:MotionEvent):Boolean{
  if(drawer||state.locked){cancelWidgetHold();return false}
  val action=event.actionMasked
  if(widgetEatTouch){
   if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){widgetEatTouch=false;fingerDown=false}
   return true
  }
  val g=widgetGesture
  if(g!=null){
   if(widgetCancelChild){
    widgetCancelChild=false
    val cancel=MotionEvent.obtain(event);cancel.action=MotionEvent.ACTION_CANCEL;super.dispatchTouchEvent(cancel);cancel.recycle()
   }
   when(action){
    MotionEvent.ACTION_MOVE->{updateWidgetGesture(g,event.rawX,event.rawY);return true}
    MotionEvent.ACTION_UP->{fingerDown=false;updateWidgetGesture(g,event.rawX,event.rawY);finishWidgetGesture(true);return true}
    MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->{fingerDown=false;finishWidgetGesture(false);return true}
   }
   return true
  }
  when(action){
   MotionEvent.ACTION_DOWN->{
    cancelWidgetHold()
    val selected=selectedWidget
    if(selected!=null){
     val box=widgetRects[selected]
     val (x,y)=workspacePoint(event.rawX,event.rawY)
     if(box!=null&&box.contains(x.toInt(),y.toInt(),dp(12))){
      val grip=WidgetPlacement.grip(box,x.toInt(),y.toInt(),dp(22),canResize(selected,android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL),canResize(selected,android.appwidget.AppWidgetProviderInfo.RESIZE_VERTICAL))
      widgetGesture=WidgetGesture(selected,box,x,y,grip.first,grip.second,box)
      if(grip.first==0&&grip.second==0)showTrash()
      gestureAllowed=false;drawerDismissAllowed=false;return true
     }
     endWidgetEditing();widgetEatTouch=true;gestureAllowed=false;return true
    }
    pendingWidgetHold=widgetAt(event.rawX,event.rawY)
    if(pendingWidgetHold!=null){
     widgetHoldX=event.rawX;widgetHoldY=event.rawY
     mainHandler.postDelayed(widgetHold,(ViewConfiguration.getLongPressTimeout()-40).coerceAtLeast(200).toLong())
    }
   }
   MotionEvent.ACTION_MOVE->if(abs(event.rawX-widgetHoldX)>ViewConfiguration.get(this).scaledTouchSlop||abs(event.rawY-widgetHoldY)>ViewConfiguration.get(this).scaledTouchSlop)cancelWidgetHold()
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->cancelWidgetHold()
  }
  return false
 }
 private fun widgetLimits(info:android.appwidget.AppWidgetProviderInfo,width:Int,height:Int):IntArray{
  val minW=(if(info.minResizeWidth>0)info.minResizeWidth else info.minWidth).coerceIn(1,width)
  val minH=(if(info.minResizeHeight>0)info.minResizeHeight else info.minHeight).coerceIn(1,height)
  val maxW=if(Build.VERSION.SDK_INT>=31&&info.maxResizeWidth>0)info.maxResizeWidth.coerceIn(minW,width)else width
  val maxH=if(Build.VERSION.SDK_INT>=31&&info.maxResizeHeight>0)info.maxResizeHeight.coerceIn(minH,height)else height
  return intArrayOf(minW,minH,maxW,maxH)
 }
 private fun updateWidgetGesture(g:WidgetGesture,rawX:Float,rawY:Float){
  val canvas=workspace ?: return
  if(canvas.width<=0||canvas.height<=0)return
  val (x,y)=workspacePoint(rawX,rawY)
  val dx=(x-g.startX).toInt();val dy=(y-g.startY).toInt()
  if(g.gripX==0&&g.gripY==0&&updateTrash(rawX,rawY,abs(dx)>dp(8)||abs(dy)>dp(8)))return
  val info=manager.getAppWidgetInfo(g.id) ?: return
  val limits=widgetLimits(info,canvas.width,canvas.height)
  val target=WidgetPlacement.adjust(g.original,dx,dy,g.gripX,g.gripY,canvas.width,canvas.height,limits[0],limits[1],limits[2],limits[3])
  g.current=widgetGrid?.adjust(g.original,target,g.gripX,g.gripY,limits[0],limits[1],limits[2],limits[3]) ?: target
  widgetViews[g.id]?.apply{
   translationX=(g.current.x-g.original.x).toFloat();translationY=(g.current.y-g.original.y).toFloat()
   alpha=if(g.gripX!=0||g.gripY!=0).60f else 1f
  }
  syncWidgetOutline()
 }
 private fun finishWidgetGesture(commit:Boolean){
  val g=widgetGesture ?: return
  val canvas=workspace
  val overTrash=trashContains(fingerX,fingerY)
  val delete=trashConfirmed(fingerX,fingerY,commit&&!state.locked&&g.gripX==0&&g.gripY==0)
  hideTrash()
  widgetGesture=null;widgetCancelChild=false
  widgetViews[g.id]?.apply{translationX=0f;translationY=0f;alpha=1f}
  if(delete){removeWidget(g.id);refreshAfterDrag=false;return}
  if(commit&&!overTrash&&canvas!=null&&g.current!=g.original){
   widgetPositions[g.id]=WidgetPlacement.position(g.current,canvas.width,canvas.height)
   widgetWidths[g.id]=widgetDp(g.current.width).coerceIn(48,1000)
   widgetHeights[g.id]=widgetDp(g.current.height).coerceIn(48,1000)
   val saved=save()
   if(saved&&!refreshAfterDrag){
    // Keep the native host attached and report its actual measured size.
    widgetRects[g.id]=g.current
    widgetViews[g.id]?.apply{
     layoutParams=FrameLayout.LayoutParams(g.current.width,g.current.height).apply{leftMargin=g.current.x;topMargin=g.current.y}
     requestLayout();invalidate()
    }
    syncWidgetOutline()
   }else render()
   if(saved&&(g.original.width!=g.current.width||g.original.height!=g.current.height))scheduleWidgetReconnect(g.id)
  }else if(refreshAfterDrag)render() else syncWidgetOutline()
  refreshAfterDrag=false
 }
 private fun cancelWidgetReconnect(){
  widgetReconnect?.let{mainHandler.removeCallbacks(it)};widgetReconnect=null
 }
 /** One bounded native lifecycle refresh after an explicit resize. Never rebind or poll. */
 private fun scheduleWidgetReconnect(id:Int){
  cancelWidgetReconnect()
  val callback=Runnable{
   widgetReconnect=null
   val view=widgetViews[id] ?: return@Runnable
   if(!WidgetRefreshPolicy.shouldReconnect(visibleWidget(view),widgetGesture!=null||dragging,isFinishing||isDestroyed))return@Runnable
   reportWidgetSize(view)
   // Samsung provider may deliver its responsive layout only on host resubscription.
   // Do not clear the size cache or schedule another reconnect from this callback.
   cancelWidgetRefresh(id)
   runCatching{host.stopListening()}.onSuccess{
    widgetListening=false
    runCatching{host.startListening();widgetListening=true;widgetHostErrors.remove(id)}
     .onFailure{error->widgetHostErrors[id]="Widget reconnect failed";android.util.Log.w("FWWidget","Resize reconnect failed",error)}
   }.onFailure{error->android.util.Log.w("FWWidget","Resize disconnect failed",error)}
   view.requestLayout();view.invalidate()
  }
  widgetReconnect=callback;mainHandler.postDelayed(callback,650L)
 }
 private fun startWidgetListening(){
  if(widgetListening)return
  runCatching{host.startListening();widgetListening=true
    widgetSizes.clear()
    activeWidgets.forEach{widget->widget.post{if(widgetListening&&widget.isAttachedToWindow)reportWidgetSize(widget)}}
   }
   .onFailure{android.util.Log.w("FWWidget","startListening failed",it)}
 }
 private fun initialWidgetDimensions(info:android.appwidget.AppWidgetProviderInfo):Pair<Int,Int>{
  val areaWidth=widgetDp(homeScroll?.width?.takeIf{it>0} ?: (resources.displayMetrics.widthPixels-dp(20)).coerceAtLeast(1)).coerceIn(48,1000)
  val cellWidth=areaWidth/(widgetGrid?.let{it.xEdges.size-1} ?: state.columns)
  val cellHeight=widgetGrid?.let{widgetDp(it.yEdges.last()/(it.yEdges.size-1))} ?: widgetDp(slotHeight()+dp(2)*2)
  val padding=AppWidgetHostView.getDefaultPaddingForWidget(this,info.provider,null)
  val minWidth=widgetDp(info.minWidth+padding.left+padding.right).coerceIn(48,1000)
  val minHeight=widgetDp(info.minHeight+padding.top+padding.bottom).coerceIn(48,1000)
  val targetWidth=if(Build.VERSION.SDK_INT>=31&&info.targetCellWidth>0)info.targetCellWidth.coerceIn(1,12)*cellWidth else minWidth
  val targetHeight=if(Build.VERSION.SDK_INT>=31&&info.targetCellHeight>0)info.targetCellHeight.coerceIn(1,12)*cellHeight else minHeight
  return maxOf(minWidth,targetWidth).coerceIn(48,areaWidth) to maxOf(minHeight,targetHeight).coerceIn(48,1000)
 }
 private fun initialWidgetOptions(info:android.appwidget.AppWidgetProviderInfo):Bundle{
  val (w,h)=initialWidgetDimensions(info)
  val padding=AppWidgetHostView.getDefaultPaddingForWidget(this,info.provider,null)
  val contentW=(w-widgetDp(padding.left+padding.right)).coerceAtLeast(1)
  val contentH=(h-widgetDp(padding.top+padding.bottom)).coerceAtLeast(1)
  return Bundle().apply{
   putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
   putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,contentW)
   putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,contentW)
   putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,contentH)
   putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,contentH)
   if(Build.VERSION.SDK_INT>=31)putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES,arrayListOf(android.util.SizeF(contentW.toFloat(),contentH.toFloat())))
  }
 }
 private fun ensureHomeCategory(id:Int){
  runCatching{
   if(manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY)!=android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN){
    manager.updateAppWidgetOptions(id,Bundle().apply{putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)})
   }
  }.onFailure{android.util.Log.w("FWWidget","Widget category update failed for "+id,it)}
 }
 private fun cancelWidgetRefresh(id:Int){
  widgetRefreshes.remove(id)?.let{mainHandler.removeCallbacks(it)}
 }
 private fun cancelWidgetRefreshes(){
  widgetRefreshes.values.forEach{mainHandler.removeCallbacks(it)};widgetRefreshes.clear()
 }
 private fun visibleWidget(widget:AppWidgetHostView):Boolean =
  widgetListening&&!drawer&&widget.isAttachedToWindow&&widgetViews[widget.appWidgetId]===widget&&widget in activeWidgets&&widget.width>1&&widget.height>1
 @Suppress("DEPRECATION")
 private fun reportWidgetSize(widget:AppWidgetHostView){
  if(!visibleWidget(widget))return
  val id=widget.appWidgetId
  val size=widget.width to widget.height
  val previous=widgetSizes[id]
  if(previous==size)return
  cancelWidgetRefresh(id)
  val view=widget as? FwWidgetView
  val revision=view?.contentRevision ?: 0L
  runCatching{
   val options=Bundle().apply{putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)}
   if(Build.VERSION.SDK_INT>=31)widget.updateAppWidgetSize(options,listOf(android.util.SizeF(widget.width/resources.displayMetrics.density,widget.height/resources.displayMetrics.density)))
   else {
    val width=widgetDp(widget.width).coerceAtLeast(1);val height=widgetDp(widget.height).coerceAtLeast(1)
    widget.updateAppWidgetSize(options,width,height,width,height)
   }
   widgetSizes[id]=size;widgetHostErrors.remove(id)
   widget.requestLayout();widget.invalidate()
   // Only retry a real resize if no new provider content arrived; no polling or rebinding.
   if(previous!=null&&view!=null){
    val retry=Runnable{
     widgetRefreshes.remove(id)
     if(WidgetRefreshPolicy.shouldRetry(visibleWidget(widget),widgetSizes[id]==size&&widget.width==size.first&&widget.height==size.second,revision,view.contentRevision)){
      runCatching{
       val current=manager.getAppWidgetOptions(id)
       val resend=Bundle().apply{
        putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        for(key in listOf(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)){
         if(current.containsKey(key))putInt(key,current.getInt(key))
        }
        if(Build.VERSION.SDK_INT>=31)current.getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)?.let{putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES,it)}
       }
       manager.updateAppWidgetOptions(id,resend)
       widget.requestLayout();widget.invalidate()
      }.onFailure{android.util.Log.w("FWWidget","Resize retry failed for "+id,it)}
     }
    }
    widgetRefreshes[id]=retry;mainHandler.postDelayed(retry,400L)
   }
  }.onFailure{error->widgetHostErrors[id]="Widget size reporting failed";android.util.Log.w("FWWidget","Size update failed for "+id,error)}
 }
 private fun refreshWidget(id:Int){
  if(manager.getAppWidgetInfo(id)==null){toast("Widget provider unavailable");return}
  startWidgetListening()
  cancelWidgetRefresh(id)
  widgetViews.remove(id)?.let{(it.parent as? ViewGroup)?.removeView(it)}
  widgetSizes.remove(id);widgetHostErrors.remove(id)
  render()
  toast("Widget reloaded; waiting for provider content")
 }
 private fun widgetStatus(id:Int):String{
  val error=widgetHostErrors[id]
  if(error!=null)return error
  if(!widgetListening)return "Widget host is not receiving updates"
  val view=widgetViews[id] as? FwWidgetView
  return view?.status ?: "Widget not currently displayed"
 }
 private fun widgetDp(px:Int)=kotlin.math.ceil(px/resources.displayMetrics.density.toDouble()).toInt()
 private fun resizeWidget(id:Int){
  if(state.locked){toast("Unlock the layout first");return}
  if(!canResize(id,android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL)&&!canResize(id,android.appwidget.AppWidgetProviderInfo.RESIZE_VERTICAL)){toast("This widget does not support resizing");return}
  selectedWidget=id;syncWidgetOutline()
  toast("Drag the blue handles to resize by grid cells")
 }
 private fun removeWidget(id:Int){
  if(state.locked){toast("Unlock the layout first");return}
  if(widgets.none{it.second==id})return
  widgets.removeAll{it.second==id};widgetHeights.remove(id);widgetWidths.remove(id);widgetPositions.remove(id);borderlessWidgets.remove(id)
  if(selectedWidget==id)selectedWidget=null
  if(save()){
   cancelWidgetRefresh(id)
   widgetViews.remove(id)?.let{(it.parent as? ViewGroup)?.removeView(it)}
   widgetSizes.remove(id);widgetHostErrors.remove(id)
   runCatching{host.deleteAppWidgetId(id)}.onFailure{android.util.Log.w("FWWidget","Widget ID cleanup failed",it)}
   toast("Widget removed")
  }
  render()
 }
 private fun applyWidgetAppearance(id:Int,view:AppWidgetHostView){
  (view as? FwWidgetView)?.setAppearance(prefs.getBoolean("roundedWidgets",true),id !in borderlessWidgets)
 }
 private fun setWidgetBorder(id:Int,enabled:Boolean):Boolean{
  if(state.locked||widgets.none{it.second==id})return false
  if(enabled)borderlessWidgets.remove(id)else borderlessWidgets.add(id)
  val ok=save()
  widgetViews[id]?.let{applyWidgetAppearance(id,it)}
  return ok
 }
 private fun manageWidgets(){
  if(state.locked){toast("Unlock the layout first");return}
  val ids=widgets.filter{it.first==state.page}.map{it.second}
  if(ids.isEmpty()){toast("No widgets on this page");return}
  sheet("Manage widgets","Appearance, resizing and removal on this page"){body,dialog->
   ids.forEach{id->
    val info=manager.getAppWidgetInfo(id)
    val name=info?.loadLabel(packageManager) ?: "Unavailable widget"
    val resizable=info!=null&&info.resizeMode!=0
    body.addView(sectionLabel(name))
    body.addView(detail(widgetStatus(id)))
    body.addView(gap(6))
    body.addView(toggleRow("widgets","FW border",if(prefs.getBoolean("roundedWidgets",true))"Show the blue frame for this widget only" else "Saved for when FW widget styling is enabled",id !in borderlessWidgets){enabled->setWidgetBorder(id,enabled)})
    body.addView(gap(7))
    body.addView(actionRow("refresh","Refresh widget","Reload without removing its binding or position"){dialog.dismiss();refreshWidget(id)})
    body.addView(gap(7))
    body.addView(actionRow("resize","Move on home screen","Drag the widget or its resize handles"){dialog.dismiss();selectedWidget=id;syncWidgetOutline()})
    body.addView(gap(7))
    if(resizable)body.addView(actionRow("resize","Resize","Drag resize handles to snap to grid"){dialog.dismiss();resizeWidget(id)})
    body.addView(gap(7))
    body.addView(actionRow("remove","Remove widget","Remove from this home screen"){
     dialog.dismiss()
     AlertDialog.Builder(this).setTitle("Remove "+name+"?").setNegativeButton("Cancel",null).setPositiveButton("Remove"){_,_->
      removeWidget(id)
     }.show()
    })
   }
  }
 }
 private fun restoreDrawerOrder(){
  drawerSort=runCatching{DrawerSort.valueOf(prefs.getString("drawerSort","ALPHABETICAL") ?: "ALPHABETICAL")}.getOrDefault(DrawerSort.ALPHABETICAL)
  arrangement=runCatching{
   val stored=JSONArray(prefs.getString("drawerGroups","[]") ?: "[]")
   require(stored.length()<=64)
   val groups=MutableList(stored.length()){i->
    val j=stored.getJSONObject(i);val keys=j.getJSONArray("keys")
    require(keys.length()<=10000)
    DrawerGroup(j.getString("name"),MutableList(keys.length()){k->keys.getString(k)})
   }
   DrawerArrangement(groups).also{it.normalize()}
  }.getOrDefault(DrawerArrangement())
  drawerGroup=prefs.getInt("drawerGroup",0).coerceIn(0,arrangement.groups.lastIndex)
 }
 private fun saveDrawerOrder(){
  val data=JSONArray()
  arrangement.groups.forEach{g->data.put(JSONObject().put("name",g.name).put("keys",JSONArray(g.keys)))}
  if(!prefs.edit().putString("drawerSort",drawerSort.name).putString("drawerGroups",data.toString()).putInt("drawerGroup",drawerGroup).commit())toast("Drawer preferences could not be saved")
 }
 private fun sortMenu(refresh:()->Unit){
  sheet("App sorting","Choose how All apps is arranged"){body,dialog->
   val choices=listOf(
    Triple(DrawerSort.ALPHABETICAL,"sort","Traditional A–Z ordering"),
    Triple(DrawerSort.CUSTOM,"folder","Your own groups and app order"),
    Triple(DrawerSort.MOST_USED,"chart","Frequently opened apps first"),
    Triple(DrawerSort.RANDOM,"shuffle","A fresh shuffle every time you open the drawer")
   )
   choices.forEach{(mode,glyph,description)->
    body.addView(actionRow(if(mode==drawerSort)"check" else glyph,mode.title,description+(if(mode==drawerSort)"  •  Selected" else "")){
     if(mode==DrawerSort.RANDOM&&drawerSort!=mode)randomOrder=apps.map{it.key}.shuffled()
     drawerSort=mode;saveDrawerOrder();dialog.dismiss();refresh()
    });body.addView(gap(8))
   }
  }
 }
 private fun groupSettings(){
  sheet("Custom groups","Create and organise your app categories"){body,dialog->
   body.addView(actionRow("plus","New group","Create a category"){dialog.dismiss();groupNameDialog(null){groupSettings()}})
   body.addView(sectionLabel("YOUR GROUPS"))
   val installedKeys=apps.map{it.key}
   arrangement.groups.forEachIndexed{i,g->
    val count=arrangement.keysFor(i,installedKeys).size
    body.addView(actionRow("folder",g.name,"$count "+if(count==1)"app" else "apps"){
     dialog.dismiss();drawerGroup=i;saveDrawerOrder();manageDrawerGroups{groupSettings()}
    });body.addView(gap(7))
   }
  }
 }
 private fun groupNameDialog(index:Int?,refresh:()->Unit){
  val input=EditText(this).apply{hint="Group name";setSingleLine();setText(index?.let{arrangement.groups[it].name}.orEmpty());setSelectAllOnFocus(true)}
  val dialog=AlertDialog.Builder(this).setTitle(if(index==null)"New group" else "Rename group").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create()
  dialog.setOnShowListener{
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
    val name=input.text.toString().trim()
    if(!arrangement.validName(name,index)){input.error="Choose a unique name";return@setOnClickListener}
    if(index==null){if(arrangement.groups.size>=64){toast("Group limit reached");return@setOnClickListener};arrangement.groups.add(DrawerGroup(name));drawerGroup=arrangement.groups.lastIndex}
    else arrangement.groups[index].name=name
    saveDrawerOrder();dialog.dismiss();refresh()
   }
  };dialog.show()
 }
 private fun editGroupMembers(index:Int,refresh:()->Unit){
  val group=arrangement.groups.getOrNull(index) ?: return
  val installed=apps.toList()
  if(installed.isEmpty()){toast("No applications available");return}
  val selected=BooleanArray(installed.size){installed[it].key in group.keys}
  val labels=installed.map{app->
   val owner=arrangement.ownerOf(app.key)
   app.label+(if(owner>0&&owner!=index)"  •  "+arrangement.groups[owner].name else "")
  }.toTypedArray()
  AlertDialog.Builder(this).setTitle("Apps in "+group.name).setMultiChoiceItems(labels,selected){_,i,value->selected[i]=value}
   .setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->
    arrangement.setMembers(index,installed.map{it.key},installed.filterIndexed{i,_->selected[i]}.map{it.key})
    saveDrawerOrder();refresh()
   }.show()
 }
 private fun reorderGroupApps(index:Int,refresh:()->Unit){
  val group=arrangement.groups.getOrNull(index) ?: return
  val keys=arrangement.keysFor(index,apps.map{it.key}).toMutableList()
  if(keys.size<2){toast("Add at least two apps to rearrange");return}
  val layout=col().apply{setPadding(dp(12),dp(8),dp(12),dp(8))}
  layout.addView(detail("Select an app, then move it up or down."))
  val list=ListView(this).apply{choiceMode=AbsListView.CHOICE_MODE_SINGLE}
  val labels=ArrayAdapter(this,android.R.layout.simple_list_item_single_choice,keys.map{label(it)}.toMutableList())
  list.adapter=labels
  layout.addView(list,LinearLayout.LayoutParams(-1,dp(260)))
  var selected=0
  list.setItemChecked(0,true);list.setOnItemClickListener{_,_,position,_->selected=position}
  fun move(delta:Int){
   val next=selected+delta;if(next !in keys.indices)return
   java.util.Collections.swap(keys,selected,next);selected=next
   labels.clear();labels.addAll(keys.map{label(it)});labels.notifyDataSetChanged();list.setItemChecked(selected,true);list.smoothScrollToPosition(selected)
  }
  val controls=row();addEqual(controls,button("Move up"){move(-1)});addEqual(controls,button("Move down"){move(1)});layout.addView(controls)
  AlertDialog.Builder(this).setTitle("Reorder "+group.name).setView(layout).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->
   arrangement.setOrder(index,keys);saveDrawerOrder();refresh()
  }.show()
 }
 private fun manageDrawerGroups(refresh:()->Unit){
  drawerGroup=drawerGroup.coerceIn(0,arrangement.groups.lastIndex)
  val index=drawerGroup
  val group=arrangement.groups[index]
  val options=mutableListOf("New group","Reorder apps in "+group.name)
  if(index>0){options.add("Choose apps");options.add("Rename group");options.add("Move group left");options.add("Move group right");options.add("Delete group")}
  AlertDialog.Builder(this).setTitle("Custom groups").setItems(options.toTypedArray()){_,i->
   when(i){
    0->groupNameDialog(null,refresh)
    1->reorderGroupApps(index,refresh)
    2->editGroupMembers(index,refresh)
    3->groupNameDialog(index,refresh)
    4,5->{val next=index+if(i==4)-1 else 1;if(next in 1..arrangement.groups.lastIndex){java.util.Collections.swap(arrangement.groups,index,next);drawerGroup=next;saveDrawerOrder();refresh()}}
    6->AlertDialog.Builder(this).setTitle("Delete "+group.name+"?").setMessage("Its apps will return to Ungrouped. No apps will be uninstalled.").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->arrangement.groups.removeAt(index);drawerGroup=0;saveDrawerOrder();refresh()}.show()
   }
  }.setNegativeButton("Close",null).show()
 }
 private fun renderDrawer() {
  val bar=row().apply{setPadding(dp(3),dp(6),dp(3),dp(12))}
  bar.addView(brandHeader("Applications","Your apps, your way"),LinearLayout.LayoutParams(0,-2,1f))
  val homeIcon=FwGlyph(this,"home",blue).apply{background=touchSurface(panel,14,line);contentDescription="Return to home";isClickable=true;isFocusable=true;setOnClickListener{closeDrawer()};setPadding(dp(12),dp(12),dp(12),dp(12))}
  bar.addView(homeIcon,LinearLayout.LayoutParams(dp(48),dp(48)))
  root.addView(bar)
  val search=EditText(this).apply{hint="Search applications";setSingleLine();setTextColor(white);setHintTextColor(Color.rgb(169,184,201));background=shape(panel,16,line);setPadding(dp(14),dp(10),dp(14),dp(10));minHeight=dp(48)}
  search.imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_DONE
  search.setOnEditorActionListener{_,action,_->
   if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){hideLauncherKeyboard();true}else false
  }
  root.addView(search)
  val tabs=row().apply{setPadding(0,dp(6),0,dp(6))};root.addView(tabs)
  val groupControls=col();root.addView(groupControls)
  val empty=text("",14f).apply{visibility=View.GONE;setPadding(dp(8),dp(20),dp(8),dp(20))}
  root.addView(empty)
  val grid=GridView(this).apply{numColumns=displayColumns(estimatedWorkspaceWidth());verticalSpacing=dp(4);horizontalSpacing=dp(4);stretchMode=GridView.STRETCH_COLUMN_WIDTH}
  drawerGrid=grid
  root.addView(grid,LinearLayout.LayoutParams(-1,0,1f))
  var visible=listOf<App>()
  val adapter=object:BaseAdapter(){
   override fun getCount()=visible.size
   override fun getItem(position:Int)=visible[position]
   override fun getItemId(position:Int)=position.toLong()
   override fun getView(position:Int,convertView:View?,parent:ViewGroup):View=tile(getItem(position).key,true,recycled=convertView)
  }
  grid.adapter=adapter
  grid.addOnLayoutChangeListener{_,l,_,r,_,ol,_,or,_->
   if(r-l!=or-ol&&r>l){
    val columns=displayColumns(r-l)
    if(grid.numColumns!=columns){val first=grid.firstVisiblePosition;grid.numColumns=columns;grid.setSelection(first.coerceAtLeast(0))}
   }
  }
  fun populate(){
   val q=search.text.toString()
   val filtered=apps.filter{it.label.contains(q,true)}
   val now=System.currentTimeMillis()
   val previous=visible
   visible=when(drawerTab){
    1->filtered.filter{usage.getLong(it.component.packageName,0L)>0}.sortedWith(compareByDescending<App>{usage.getLong(it.component.packageName,0L)}.thenBy{it.label.lowercase()})
    2->filtered.filter{DrawerRules.isRecent(packageDates[it.component.packageName] ?: 0L,now)}.sortedWith(compareByDescending<App>{packageDates[it.component.packageName] ?: 0L}.thenBy{it.label.lowercase()})
    else->when(drawerSort){
     DrawerSort.ALPHABETICAL->filtered
     DrawerSort.MOST_USED->{val counts=usage.all;filtered.sortedWith(compareByDescending<App>{(counts[it.component.packageName] as? Long) ?: 0L}.thenBy{it.label.lowercase()})}
     DrawerSort.CUSTOM->{val keys=arrangement.keysFor(drawerGroup,apps.map{it.key});val byKey=filtered.associateBy{it.key};keys.mapNotNull{byKey[it]}}
     DrawerSort.RANDOM->{randomOrder=DrawerArrangement.sessionOrder(randomOrder,apps.map{it.key});val byKey=filtered.associateBy{it.key};randomOrder.mapNotNull{byKey[it]}}
    }
   }
   empty.text=when(drawerTab){1->"Apps you open from FW Launcher appear here.";2->"No matching apps installed or updated in the past two weeks.";else->if(drawerSort==DrawerSort.CUSTOM&&q.isBlank())"No apps in this group. Edit groups in Launcher settings." else "No matching apps."}
   empty.visibility=if(visible.isEmpty())View.VISIBLE else View.GONE
   if(previous!=visible){adapter.notifyDataSetChanged();grid.setSelection(0)}
  }
  fun showOrder(){
   groupControls.removeAllViews()
   groupControls.visibility=if(drawerTab==0&&drawerSort==DrawerSort.CUSTOM)View.VISIBLE else View.GONE
   if(drawerTab!=0||drawerSort!=DrawerSort.CUSTOM)return
   val chips=row()
   val scroller=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;addView(chips)}
   groupControls.addView(scroller)
   drawerGroup=drawerGroup.coerceIn(0,arrangement.groups.lastIndex)
   arrangement.groups.forEachIndexed{i,g->
    val chip=button(g.name){drawerGroup=i;saveDrawerOrder();showOrder();populate()}.apply{isSelected=i==drawerGroup;if(isSelected){setTextColor(blue);background=touchSurface(Color.rgb(21,57,92),14,blue)}}
    chips.addView(chip,LinearLayout.LayoutParams(-2,-2).apply{marginEnd=dp(6)})
    if(i==drawerGroup)scroller.post{scroller.smoothScrollTo(chip.left,0)}
   }
  }
  fun showTabs(){
   tabs.removeAllViews()
   val choices=mutableListOf(0 to "All apps")
   if(prefs.getBoolean("frequentTab",true))choices.add(1 to "Frequent")
   if(prefs.getBoolean("recentTab",true))choices.add(2 to "New & updated")
   if(choices.none{it.first==drawerTab})drawerTab=0
   choices.forEach{(id,name)->addEqual(tabs,button(name){drawerTab=id;showTabs();showOrder();populate()}.apply{textSize=12f;maxLines=2;isSelected=id==drawerTab;if(id==drawerTab){setTextColor(blue);background=touchSurface(Color.rgb(21,57,92),14,blue)}else{setTextColor(muted);background=touchSurface(Color.TRANSPARENT,14)}})}
  }
  search.addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){populate()}
   override fun afterTextChanged(s:android.text.Editable?){}
  })
  showTabs();showOrder();populate();drawerRefresh={val savedPosition=grid.firstVisiblePosition;populate();adapter.notifyDataSetChanged();if(grid.count>0)grid.setSelection(savedPosition.coerceIn(0,grid.count-1))};root.isFocusableInTouchMode=true;root.requestFocus()
 }
 private fun iconAppearanceMenu(){
  var appearance=iconAppearance()
  sheet("Icon appearance","Choose a shape for home, dock, folders and drawer"){body,dialog->
   val preview=row().apply{gravity=Gravity.CENTER}
   for(key in apps.take(5).map{it.key}){
    val image=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER}
    bindIcon(image,key);preview.addView(image,LinearLayout.LayoutParams(dp(43),dp(43)).apply{setMargins(dp(4),dp(4),dp(4),dp(4))})
   }
   body.addView(preview);body.addView(gap(8))
   body.addView(sectionLabel("ICON SHAPE"))
   for(choice in IconShape.entries){
    val option=row().apply{background=touchSurface(panel,14,line);setPadding(dp(12),dp(8),dp(12),dp(8));minimumHeight=dp(52);isClickable=true;isFocusable=true}
    val sample=object:View(this){
     private val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=blue}
     override fun onDraw(canvas:Canvas){
      super.onDraw(canvas)
      canvas.drawPath(IconRenderer.path(minOf(width,height).toFloat(),appearance.copy(shape=choice)),paint)
     }
    }
    option.addView(sample,LinearLayout.LayoutParams(dp(29),dp(29)).apply{marginEnd=dp(14)})
    option.addView(heading(choice.title,15f),LinearLayout.LayoutParams(0,-2,1f))
    if(choice==appearance.shape)option.addView(FwGlyph(this,"check",blue),LinearLayout.LayoutParams(dp(22),dp(22)))
    option.contentDescription=choice.title+(if(choice==appearance.shape)", selected" else "")
    option.setOnClickListener{
     if(updateIconAppearance(appearance.copy(shape=choice))){dialog.dismiss();iconAppearanceMenu()}
    }
    body.addView(option);body.addView(gap(6))
   }
   if(appearance.shape==IconShape.CUSTOM){
    val radius=detail("Corner radius: "+appearance.cornerPercent+"%")
    body.addView(radius)
    val seek=SeekBar(this).apply{
     max=50;progress=appearance.cornerPercent.coerceIn(0,50);contentDescription="Corner radius"
     setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
      override fun onStartTrackingTouch(seekBar:SeekBar){}
      override fun onProgressChanged(seekBar:SeekBar,progress:Int,fromUser:Boolean){
       if(fromUser){appearance=appearance.copy(cornerPercent=progress);radius.text="Corner radius: "+progress+"%"}
      }
      override fun onStopTrackingTouch(seekBar:SeekBar){
       if(updateIconAppearance(appearance)){dialog.dismiss();iconAppearanceMenu()}
      }
     })
    }
    body.addView(seek)
    body.addView(button("Apply corner radius"){if(updateIconAppearance(appearance)){dialog.dismiss();iconAppearanceMenu()}})
   }
   body.addView(gap(8))
   body.addView(toggleRow("resize","Normalise small icons","Gently enlarge small legacy icons; Original remains unchanged",appearance.normalize){value->
    if(updateIconAppearance(appearance.copy(normalize=value))){appearance=appearance.copy(normalize=value);dialog.dismiss();iconAppearanceMenu();true}else false
   })
   body.addView(gap(6))
   body.addView(detail("Original keeps the app's supplied icon. Other shapes may trim legacy artwork at the corners; transparent artwork stays transparent."))
  }
 }
 private fun resetAllowed()=LayoutReset.allowed(state.locked,pendingWidget,recoveryNeeded,dragging||widgetGesture!=null)
 private fun resetRecoveryMenu(){
  sheet("Reset & recovery","Layout maintenance only"){body,dialog->
   body.addView(detail("Reset clears placements, not installed apps or your preferences. Existing exports and import undo remain available."))
   body.addView(gap(8))
   body.addView(actionRow("trash","Reset home layout","Clear all placements and start with an empty home screen"){dialog.dismiss();confirmLayoutReset()})
   if(validBytes(resetUndo)!=null){
    body.addView(gap(7))
    body.addView(actionRow("history","Undo home layout reset","Restore shortcuts and folders from before reset"){dialog.dismiss();undoLayoutReset()})
   }
  }
 }
 private fun confirmLayoutReset(){
  if(!resetAllowed()){toast("Unlock the layout and finish current changes before resetting");return}
  if(LayoutReset.isEmpty(snapshot())){toast("Home layout is already empty");return}
  AlertDialog.Builder(this).setTitle("Reset home layout?")
   .setMessage("Clear all home pages, dock shortcuts, folders, widgets and Smart Home, leaving one empty home page. Installed apps, grid and appearance settings, launch history and existing export files stay unchanged. An undo copy saves shortcuts and folders only; widgets must be added again.")
   .setNegativeButton("Cancel",null).setPositiveButton("Reset layout"){_,_->
    if(!resetAllowed()){toast("Layout changed; reset cancelled");return@setPositiveButton}
    val original=snapshot()
    if(LayoutReset.isEmpty(original)){toast("Home layout is already empty");return@setPositiveButton}
    val undo=runCatching{LayoutReset.shortcutBackup(original)}.getOrElse{toast("Could not create reset undo; nothing changed");return@setPositiveButton}
    if(runCatching{writeVerified(resetUndo,undo)}.isFailure){toast("Could not save reset undo; nothing changed");return@setPositiveButton}
    val ids=widgets.map{it.second}.distinct()
    val empty=LayoutReset.empty(original)
    closeFolder();endWidgetEditing();cancelWidgetReconnect();cancelWidgetRefreshes()
    applySnapshot(empty)
    if(save()){
     drawer=false
     val recoverySafe=lastCommitted?.let{validBytes(recoveryStore)?.contentEquals(it)}==true
     var cleanupFailed=false
     for(id in ids){
      widgetViews.remove(id)?.let{(it.parent as? ViewGroup)?.removeView(it)}
      widgetSizes.remove(id);widgetHostErrors.remove(id)
      // Keep bindings if recovery still references the old layout.
      if(recoverySafe)runCatching{host.deleteAppWidgetId(id)}.onFailure{cleanupFailed=true;android.util.Log.w("FWWidget","Reset widget cleanup failed",it)}
     }
     toast(if(ids.isNotEmpty()&&(!recoverySafe||cleanupFailed))"Layout reset; some widget bindings retained for safety" else "Home layout reset. Shortcut undo available.")
    }
    render()
   }.show()
 }
 private fun undoLayoutReset(){
  if(!migrationAllowed()){migrationBlocked();return}
  val previous=runCatching{LayoutCodec.decode(requireNotNull(validBytes(resetUndo))).also{PortableLayout.validate(it)}}.getOrElse{toast("No valid reset undo copy");return}
  AlertDialog.Builder(this).setTitle("Undo home layout reset?")
   .setMessage("Restore the home pages, folders, dock and Smart Home from before the last reset. Current placements will be replaced. Removed widgets cannot be restored automatically.")
   .setNegativeButton("Cancel",null).setPositiveButton("Restore"){_,_->
    if(!migrationAllowed()){migrationBlocked();return@setPositiveButton}
    applySnapshot(previous)
    if(save()){resetUndo.delete();drawer=false;toast("Previous shortcuts restored")}
    render()
   }.show()
 }
 private fun migrationAllowed()=!dragging&&widgetGesture==null&&PortableLayout.canReplace(state.locked,widgets.size,pendingWidget,recoveryNeeded)
 private fun migrationBlocked(){
  toast("Unlock the layout and remove or finish existing widgets before replacing shortcuts; recovery must be healthy.")
 }
 private fun confirmLayoutReplacement(value:LayoutSnapshot,description:String){
  if(!migrationAllowed()){migrationBlocked();return}
  val candidate=runCatching{PortableLayout.resolve(value,appsByKey.keys).first}.getOrElse{toast("Layout is not safe to import");return}
  candidate.state.locked=false
  candidate.state.goHome()
  AlertDialog.Builder(this).setTitle("Replace home layout?")
   .setMessage(description+"\n\nExisting pages, folders and dock will be replaced. A private undo copy will be saved first. Widgets and appearance preferences are not imported. Unavailable apps remain as placeholders.")
   .setNegativeButton("Cancel",null).setPositiveButton("Import"){_,_->
    if(!migrationAllowed()){migrationBlocked();return@setPositiveButton}
    val before=runCatching{LayoutCodec.encode(snapshot()).also{PortableLayout.validate(LayoutCodec.decode(it))}}.getOrElse{toast("Current layout cannot be backed up");return@setPositiveButton}
    if(runCatching{writeVerified(migrationUndo,before)}.isFailure){toast("Undo backup failed; import cancelled");return@setPositiveButton}
    applySnapshot(candidate)
    if(save()){drawer=false;state.goHome();toast("Layout imported. Undo is available in settings.")}
    render()
   }.show()
 }
 private fun undoLayoutImport(){
  if(!migrationAllowed()){migrationBlocked();return}
  val bytes=validBytes(migrationUndo)
  if(bytes==null){toast("No verified import undo copy");return}
  val previous=runCatching{LayoutCodec.decode(bytes).also{PortableLayout.validate(it)}}.getOrElse{toast("Undo copy is invalid");return}
  AlertDialog.Builder(this).setTitle("Undo last layout import?")
   .setMessage("Restore the previous home pages, dock and folders. Changes made since the import will be replaced.")
   .setNegativeButton("Cancel",null).setPositiveButton("Restore"){_,_->
    if(!migrationAllowed()){migrationBlocked();return@setPositiveButton}
    applySnapshot(previous)
    if(save()){migrationUndo.delete();drawer=false;toast("Previous layout restored")}
    render()
   }.show()
 }
 private fun chooseLayoutExport(){
  if(recoveryNeeded){toast("Resolve layout recovery before exporting");return}
  AlertDialog.Builder(this).setTitle("Export shortcuts and folders")
   .setMessage("This portable file contains home pages, app positions, folders and dock. Widgets, wallpaper and appearance settings are not included. Website addresses are included; app-issued pinned shortcuts may need to be added again on another device.")
   .setNegativeButton("Cancel",null).setPositiveButton("Choose file"){_,_->
    runCatching{startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"fw-launcher-layout.json"),56)}.onFailure{toast("No document picker available")}
   }.show()
 }
 private fun writeLayoutExport(uri:Uri){
  if(recoveryNeeded){toast("Layout recovery required");return}
  val bytes=runCatching{PortableLayout.encode(snapshot())}.getOrElse{toast("Cannot encode current layout");return}
  if(appWorker.isShutdown)return
  appWorker.execute{
   val result=runCatching{contentResolver.openOutputStream(uri,"wt")?.use{it.write(bytes);it.flush()} ?: error("Cannot open output")}
   runOnUiThread{if(!isDestroyed)toast(if(result.isSuccess)"Shortcut layout exported" else "Export failed")}
  }
 }
 private fun showPortablePreview(value:LayoutSnapshot){
  sheet("FW layout preview","Portable shortcuts and folders"){body,dialog->
   val count=value.state.pages.sumOf{p->p.count{it.isNotBlank()}}
   body.addView(heading("${value.state.pages.size} pages • $count home shortcuts",18f))
   body.addView(detail("${value.folders.size} folders • ${value.state.dock.count{it.isNotBlank()}} dock shortcuts • ${value.state.dockColumns} slots"))
   body.addView(detail("Widgets and appearance settings are not part of this file. App-issued pinned shortcuts may need to be added again on another device."))
   if(migrationAllowed())body.addView(button("Replace home layout"){dialog.dismiss();confirmLayoutReplacement(value,"Import this FW shortcut layout.")})
   else body.addView(detail("Import blocked: unlock layout, finish/remove existing widgets and resolve storage recovery first."))
  }
 }
 private fun chooseNovaPreview(){
  runCatching{
   startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),55)
  }.onFailure{toast("No document picker available")}
 }
 private fun readNovaPreview(uri:Uri){
  if(appWorker.isShutdown)return
  appWorker.execute{
   val result=runCatching{
    val bytes=contentResolver.openInputStream(uri)?.use{input->
     val buffer=ByteArray(8192);val output=java.io.ByteArrayOutputStream()
     while(true){val n=input.read(buffer);if(n<0)break;require(output.size()+n<=NovaArchive.MAX_BYTES){"File too large"};output.write(buffer,0,n)}
     output.toByteArray()
    } ?: error("Cannot read document")
    if(NovaArchive.isZip(bytes))NovaArchiveReader.read(bytes,cacheDir) else when(NovaImport.kind(bytes)){
     "fw-shortcuts"->PortableLayout.decode(bytes)
     "home"->NovaImport.home(bytes)
     "preferences"->NovaImport.settings(bytes)
     else->error("Unsupported Nova JSON export")
    }
   }
   runOnUiThread{
    if(isDestroyed||isFinishing)return@runOnUiThread
    result.onSuccess{preview->
     when(preview){
      is LayoutSnapshot->showPortablePreview(preview)
      is NovaArchive.Preview->showNovaHomePreview(preview.home,preview)
      is NovaImport.HomePreview->showNovaHomePreview(preview)
      is NovaImport.SettingsPreview->showNovaSettingsPreview(preview)
     }
    }.onFailure{toast("Cannot preview this Nova export. Check the file format and grid limits.")}
   }
  }
 }
 private fun showNovaHomePreview(p:NovaImport.HomePreview,archive:NovaArchive.Preview?=null){
  val s=p.layout.state
  sheet("Nova layout preview","Review before replacing shortcuts"){body,dialog->
   body.addView(heading("${s.pages.size} pages • ${s.columns} × ${p.rows} grid",18f))
   body.addView(detail(if(archive==null||archive.defaultKnown)"Default page: ${s.homePage+1}" else "Default page not identified; first page used in preview"))
   if(archive!=null){
    body.addView(detail("Native archive • ${archive.preferenceCount} preferences • ${archive.drawerGroups} drawer folders"))
    body.addView(detail("${archive.widgets} widget records and ${archive.specialShortcuts} special shortcuts are not imported yet."))
    body.addView(detail("${archive.omittedRows} unsupported archive rows omitted; empty page order may be approximate."))
   }
   body.addView(gap(8))
   body.addView(detail("${p.desktopItems} home items • ${p.dockItems} dock items"))
   body.addView(detail("${p.layout.folders.size} folders • ${p.memberCount} folder members"))
   body.addView(sectionLabel("CONVERSION CHECK"))
   body.addView(detail("${p.approximated} half-cell positions approximated; ${p.collisions} conflicting placements not mapped."))
   body.addView(detail("${p.unnamedFolders} unnamed folders assigned unique temporary names."))
   body.addView(detail("${p.skipped} unsupported items or members; ${p.unsupportedProfiles} non-personal profiles."))
   if(p.dockPages>1||!p.dockEnabled)body.addView(detail("Multiple or disabled dock pages are not yet supported."))
   val keys=(s.pages.flatten()+s.dock+p.layout.folders.values.flatten()).filter{it.isNotBlank()&&!it.startsWith("folder:")}.distinct()
   if(appsByKey.isNotEmpty())body.addView(detail("${keys.count{it !in appsByKey}} unique app shortcuts not matched to installed activities (including changed activity names)."))
   body.addView(sectionLabel("PAGE PREVIEW"))
   for((index,slots) in s.pages.withIndex()){
    body.addView(heading("Page "+(index+1)+(if(index==s.homePage&&(archive==null||archive.defaultKnown))" • Default" else ""),15f))
    for(group in slots.chunked(s.columns)){
     val cells=row()
     for(key in group){
      val cell=TextView(this).apply{
       text=if(key.isBlank())"·" else if(key.startsWith("folder:"))key.removePrefix("folder:") else appsByKey[key]?.label ?: key.substringBefore('/').substringAfterLast('.')
       setTextColor(if(key.isBlank())muted else white);textSize=10f;gravity=Gravity.CENTER;maxLines=2;ellipsize=TextUtils.TruncateAt.END;background=shape(panel,8,line)
      }
      cells.addView(cell,LinearLayout.LayoutParams(0,dp(38),1f).apply{setMargins(dp(2),dp(2),dp(2),dp(2))})
     }
     body.addView(cells)
    }
    body.addView(gap(7))
   }
   body.addView(sectionLabel("IMPORT"))
   body.addView(detail("This imports regular-grid shortcuts, folders, fixed home rows and the first dock page only. Nova preferences and widgets are not restored."))
   if(p.collisions>0)body.addView(detail("Import blocked because multiple shortcuts map to the same slot."))
   else if(p.desktopItems+p.dockItems==0)body.addView(detail("No supported shortcuts found; import blocked."))
   else if(!migrationAllowed())body.addView(detail("Import blocked: unlock layout, finish/remove existing widgets and resolve storage recovery first."))
   else body.addView(button("Replace home layout"){dialog.dismiss();confirmLayoutReplacement(p.layout,"Import ${p.desktopItems} desktop and ${p.dockItems} dock items from Nova. Review omitted items and approximated positions above.")})
  }
 }
 private fun showNovaSettingsPreview(p:NovaImport.SettingsPreview){
  sheet("Nova settings preview","Read-only • no preferences changed"){body,_->
   body.addView(heading("${p.count} exported settings",18f))
   for((group,count) in p.groups)body.addView(detail("$group • $count"))
   body.addView(sectionLabel("POTENTIAL MAPPINGS"))
   for((label,value) in p.candidates)body.addView(detail("$label: $value"))
   body.addView(gap(8))
   body.addView(detail("Values are shown as exported, not converted to FW units or applied. Unsupported settings will not be silently enabled."))
  }
 }
 private fun settings(){
  sheet("Launcher settings","Personalise your FW experience"){body,dialog->
   fun open(action:()->Unit){dialog.dismiss();action()}
   fun entry(glyph:String,title:String,subtitle:String,action:()->Unit){
    body.addView(actionRow(glyph,title,subtitle){open(action)});body.addView(gap(7))
   }
   fun toggle(glyph:String,title:String,subtitle:String,value:Boolean,change:(Boolean)->Boolean){
    body.addView(toggleRow(glyph,title,subtitle,value,change));body.addView(gap(7))
   }
   fun preference(key:String,value:Boolean):Boolean{
    val ok=prefs.edit().putBoolean(key,value).commit()
    if(!ok)toast("Preference could not be saved")
    return ok
   }
   body.addView(sectionLabel("HOME SCREEN"))
   entry("home","Default launcher","Choose which Android launcher opens with Home"){
    val rm=requireNotNull(getSystemService(RoleManager::class.java))
    if(!rm.isRoleHeld(RoleManager.ROLE_HOME))startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME),51) else startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
   }
   entry("refresh",if(state.smartPage>=0)"Refresh Smart Home" else "Auto set up home","Preview essential and most-used apps before filling your Smart Home page"){smartHomeMenu()}
   if(state.smartPage>=0)entry("home","Keep Smart Home as ordinary page","Stop managing this page automatically without changing shortcuts"){
    if(state.locked)toast("Unlock the layout first")else{state.smartPage=-1;save();render()}
   }
   entry("plus","Home shortcuts","Add website links or recover missing pinned shortcuts"){shortcutTools()}
   entry("plus","Add home page","Create another space for your apps"){addPage()}
   entry("sort","Manage home pages","Reorder or remove empty pages"){managePages()}
   entry("widgets","Grid columns",state.columns.toString()+" columns"){
    if(state.locked){toast("Unlock the layout first");settings()}
    else AlertDialog.Builder(this).setTitle("Grid columns").setSingleChoiceItems((3..7).map{it.toString()}.toTypedArray(),state.columns-3){d,p->state.columns=p+3;save();render();d.dismiss();settings()}.setNegativeButton("Cancel",null).show()
   }
   entry("widgets","Home grid rows",if(state.fixedRows==0)"Automatic" else state.fixedRows.toString()+" fixed rows"){
    if(state.locked){toast("Unlock the layout first");settings()}
    else{
     val maxRows=(36+state.columns-1)/state.columns
     val values=(0..maxRows).toList()
     AlertDialog.Builder(this).setTitle("Home grid rows").setSingleChoiceItems(values.map{if(it==0)"Automatic" else it.toString()}.toTypedArray(),state.fixedRows){d,i->state.fixedRows=values[i];save();render();d.dismiss();settings()}.setNegativeButton("Cancel",null).show()
    }
   }
   toggle("widgets","Adaptive drawer columns","More app drawer columns on wide screens; home positions stay fixed",responsiveGridEnabled()){value->
    val ok=preference("responsiveWideGrid",value);if(ok)render();ok
   }
   body.addView(sectionLabel("DOCK"))
   entry("apps","Dock slots",state.dockColumns.toString()+" shortcuts across all home pages"){
    if(state.locked){toast("Unlock the layout first");settings()}
    else{
     val sizes=(1..7).toList()
     AlertDialog.Builder(this).setTitle("Dock slots").setSingleChoiceItems(sizes.map{it.toString()}.toTypedArray(),state.dockColumns-1){dialog,index->
      if(!state.resizeDock(sizes[index])){toast("Move or remove shortcuts outside the new dock size first")}
      else if(save()){toast("Dock size saved");render();dialog.dismiss();settings()}
      else{render();dialog.dismiss();settings()}
     }.setNegativeButton("Cancel",null).show()
    }
   }
   toggle("resize","Compact tablet dock","Off spreads the dock across the full screen",prefs.getBoolean("compactWideDock",true)){value->val ok=preference("compactWideDock",value);if(ok)render();ok}
   toggle("apps","Dock labels","Show app names under dock icons",dockLabels()){value->val ok=preference("dockLabels",value);if(ok)render();ok}
   body.addView(sectionLabel("ICON APPEARANCE"))
   toggle("apps","Single-line labels","Use one line of text beneath app icons",singleLineLabels()){value->val ok=preference("singleLineLabels",value);if(ok)render();ok}
   entry("resize","App icon size",iconSizeDp().toString()+" dp • Home and drawer"){
    val sizes=listOf(36,40,45,50,56,64,72,80)
    AlertDialog.Builder(this).setTitle("Icon size").setSingleChoiceItems(sizes.map{it.toString()+" dp"}.toTypedArray(),sizes.indexOf(iconSizeDp())){d,i->prefs.edit().putInt("iconSize",sizes[i]).apply();render();d.dismiss();settings()}.setNegativeButton("Cancel",null).show()
   }
   entry("apps","Icon appearance",iconAppearance().shape.title+" • Home, dock and drawer"){iconAppearanceMenu()}
   toggle("lock","Lock layout","Prevent accidental changes to icons and widgets",state.locked){value->state.locked=value;val ok=save();render();ok}
   entry("widgets","Add widget","Choose a native Android widget"){pickWidget()}
   toggle("widgets","FW widget styling","Rounded corners and optional frames; customise each border in Manage widgets",prefs.getBoolean("roundedWidgets",true)){value->
    val ok=preference("roundedWidgets",value);if(ok)widgetViews.forEach{(id,view)->applyWidgetAppearance(id,view)};ok
   }
   body.addView(sectionLabel("APP DRAWER"))
   entry("sort","App sorting",drawerSort.title){sortMenu{settings()}}
   entry("folder","Manage custom groups","Create categories and arrange their apps"){groupSettings()}
   toggle("chart","Frequent tab","Show apps you frequently open",prefs.getBoolean("frequentTab",true)){preference("frequentTab",it)}
   toggle("clock","New & updated tab","Show recently installed or updated apps",prefs.getBoolean("recentTab",true)){preference("recentTab",it)}
   entry("history","Clear frequent app history","Reset your local usage counts"){
    AlertDialog.Builder(this).setTitle("Clear frequent app history?").setMessage("This clears FW Launcher’s local launch counts only.").setNegativeButton("Cancel",null).setPositiveButton("Clear"){_,_->usage.edit().clear().apply();settings()}.show()
   }
   body.addView(sectionLabel("BACKUP & MIGRATION"))
   entry("folder","Import layout","Preview Nova archives, Nova JSON and FW shortcut files locally"){chooseNovaPreview()}
   entry("folder","Export shortcut layout","Save pages, folders and dock to a portable JSON file"){chooseLayoutExport()}
   if(validBytes(migrationUndo)!=null)entry("history","Undo last layout import","Restore the previous local shortcut arrangement"){undoLayoutImport()}
   entry("settings","Reset & recovery","Layout reset and its separate undo copy"){resetRecoveryMenu()}
   body.addView(sectionLabel("SYSTEM & UPDATES"))
   toggle("refresh","Automatic update checks","Check for newer stable releases",prefs.getBoolean("autoCheck",true)){preference("autoCheck",it)}
   entry("refresh","Check launcher updates",if(updateMessage.isEmpty())"Check for stable releases" else updateMessage){checkUpdates(true)}
   entry("settings","Android settings","Open your device settings"){startActivity(Intent(Settings.ACTION_SETTINGS))}
  }
 }
 private data class WidgetChoice(val info:android.appwidget.AppWidgetProviderInfo,val label:String,val app:String,val searchKey:String)
 private fun pickWidget(){
  if(state.locked){toast("Unlock the layout first");return}
  if(pendingWidget!=-1)return
  val appNames=mutableMapOf<String,String>()
  val providers=manager.installedProviders.map{p->
   val pkg=p.provider.packageName
   val app=appNames.getOrPut(pkg){runCatching{packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg,0)).toString()}.getOrDefault(pkg)}
   val label=p.loadLabel(packageManager)
   WidgetChoice(p,label,app,WidgetSearch.key(label,app,pkg))
  }.sortedWith(compareBy<WidgetChoice>{it.app.lowercase(java.util.Locale.ROOT)}.thenBy{it.label.lowercase(java.util.Locale.ROOT)})
  if(providers.isEmpty()){toast("No available widgets");return}
  val dialog=Dialog(this)
  val surface=col().apply{background=shape(navy,24,line);setPadding(dp(16),dp(12),dp(16),dp(12));isFocusableInTouchMode=true}
  surface.addView(brandHeader("Widgets","Find a widget for your home screen"))
  surface.addView(gap(12))
  val searchRow=row().apply{background=shape(panel,14,line);setPadding(dp(10),0,dp(6),0)}
  val search=EditText(this).apply{
   hint="Search widgets or apps";setSingleLine();setTextColor(white);setHintTextColor(muted)
   background=null;setPadding(dp(6),dp(10),dp(6),dp(10));minHeight=dp(48)
   imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
   contentDescription="Search widgets or applications"
  }
  searchRow.addView(search,LinearLayout.LayoutParams(0,-2,1f))
  val clear=button("Clear"){search.setText("")}.apply{visibility=View.GONE;contentDescription="Clear widget search"}
  searchRow.addView(clear,LinearLayout.LayoutParams(-2,-2))
  surface.addView(searchRow)
  val resultCount=detail("").apply{setPadding(dp(4),dp(9),0,dp(8))}
  surface.addView(resultCount)
  val list=ListView(this).apply{divider=null;dividerHeight=0;isVerticalScrollBarEnabled=true}
  val empty=heading("No matching widgets",15f).apply{gravity=Gravity.CENTER;visibility=View.GONE}
  val results=FrameLayout(this)
  results.addView(list,FrameLayout.LayoutParams(-1,-1))
  results.addView(empty,FrameLayout.LayoutParams(-1,-1))
  surface.addView(results,LinearLayout.LayoutParams(-1,0,1f))
  surface.addView(gap(8));surface.addView(button("Done"){dialog.dismiss()})
  var visible=providers
  val adapter=object:BaseAdapter(){
   override fun getCount()=visible.size
   override fun getItem(position:Int)=visible[position]
   override fun getItemId(position:Int)=position.toLong()
   override fun getView(position:Int,convertView:View?,parent:ViewGroup):View{
    val item=getItem(position)
    val r=(convertView as? LinearLayout) ?: row().apply{
     background=touchSurface(panel,14,line);minimumHeight=dp(64);setPadding(dp(12),dp(8),dp(12),dp(8))
     addView(FwGlyph(this@HomeActivity,"widgets",blue),LinearLayout.LayoutParams(dp(24),dp(24)).apply{marginEnd=dp(12)})
     val labels=col();labels.addView(heading("",15f));labels.addView(detail(""))
     addView(labels,LinearLayout.LayoutParams(0,-2,1f))
     addView(FwGlyph(this@HomeActivity,"chevron",muted),LinearLayout.LayoutParams(dp(18),dp(18)))
    }
    val labels=r.getChildAt(1) as LinearLayout
    (labels.getChildAt(0) as TextView).text=item.label
    (labels.getChildAt(1) as TextView).text=item.app+"  •  "+if(item.info.resizeMode!=0)"Resizable" else "Fixed size"
    r.contentDescription=item.label+", "+item.app
    return r
   }
  }
  list.adapter=adapter
  fun populate(){
   val query=search.text.toString()
   val tokens=WidgetSearch.tokens(query)
   visible=providers.filter{WidgetSearch.matches(it.searchKey,tokens)}
   clear.visibility=if(query.isEmpty())View.GONE else View.VISIBLE
   resultCount.text=visible.size.toString()+if(visible.size==1)" widget" else " widgets"
   list.visibility=if(visible.isEmpty())View.GONE else View.VISIBLE
   empty.visibility=if(visible.isEmpty())View.VISIBLE else View.GONE
   adapter.notifyDataSetChanged();list.setSelection(0)
  }
  list.setOnItemClickListener{_,_,position,_->
   val p=visible.getOrNull(position)?.info ?: return@setOnItemClickListener
   dialog.dismiss()
   runCatching{
    pendingWidget=host.allocateAppWidgetId();pendingPage=state.page
    val options=initialWidgetOptions(p)
    if(manager.bindAppWidgetIdIfAllowed(pendingWidget,p.provider,options))configureWidget()
    else startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
     .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,pendingWidget)
     .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,p.provider)
     .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS,options),52)
   }.onFailure{error->android.util.Log.w("FWWidget","Widget binding failed",error);cancelWidget()}
  }
  search.addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){populate()}
   override fun afterTextChanged(s:android.text.Editable?){}
  })
  search.setOnEditorActionListener{_,action,_->
   if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){
    (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(search.windowToken,0);true
   }else false
  }
  dialog.setContentView(surface)
  dialog.window?.apply{
   setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);setDimAmount(.38f)
   setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
   setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
  }
  populate();surface.requestFocus();dialog.show()
  val screen=resources.displayMetrics
  dialog.window?.setLayout(minOf(screen.widthPixels-dp(16),dp(520)).coerceAtLeast(dp(200)),(screen.heightPixels*.80f).toInt())
 }
 private fun configureWidget(){
  val info=manager.getAppWidgetInfo(pendingWidget)
  if(info==null){cancelWidget();return}
  ensureHomeCategory(pendingWidget)
  if(info.configure!=null)runCatching{host.startAppWidgetConfigureActivityForResult(this,pendingWidget,0,53,null)}.onFailure{cancelWidget()}
  else finishWidget()
 }
 private fun cancelWidget(){if(pendingWidget!=-1)runCatching{host.deleteAppWidgetId(pendingWidget)};pendingWidget=-1;toast("Widget not added")}
 private fun finishWidget(){
  if(pendingWidget==-1)return
  val id=pendingWidget;val page=pendingPage.coerceIn(0,state.pages.lastIndex)
  val info=manager.getAppWidgetInfo(id)
  widgets.add(page to id);pendingWidget=-1
  if(info!=null){
   val size=initialWidgetDimensions(info)
   widgetWidths[id]=size.first
   widgetHeights[id]=size.second
  }
  if(save()){state.page=page;selectedWidget=id}else runCatching{host.deleteAppWidgetId(id)}
  render()
 }
 @Deprecated("Framework activity results for widget hosts")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  when(requestCode){52->if(resultCode==RESULT_OK)configureWidget()else cancelWidget();53->if(resultCode==RESULT_OK)finishWidget()else cancelWidget()
   55->if(resultCode==RESULT_OK)data?.data?.let{readNovaPreview(it)}
   56->if(resultCode==RESULT_OK)data?.data?.let{writeLayoutExport(it)}
   54->if(resultCode==RESULT_OK)data?.data?.let{uri->
    runCatching{val intent=android.app.WallpaperManager.getInstance(this).getCropAndSetWallpaperIntent(uri);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(intent)}.onFailure{toast("Could not open wallpaper editor")}
   }
  }
 }
 private fun openUpdateHub(){
  val intent=packageManager.getLaunchIntentForPackage("nz.co.fordwalls.hub")
  if(intent==null){toast("Install FW Hub from your FW app store to update securely");return}
  runCatching{startActivity(intent)}.onFailure{toast("Could not open FW Hub")}
 }
 private fun showUpdateResult(installed:String,result:LauncherRelease?,message:String){
  sheet("Launcher updates","Stable releases only"){body,dialog->
   body.addView(sectionLabel("INSTALLED"))
   body.addView(heading(installed,18f))
   body.addView(sectionLabel("RELEASE CHECK"))
   body.addView(heading(message,16f))
   if(result!=null){body.addView(gap(6));body.addView(detail(result.tag.removePrefix("v")))}
   body.addView(gap(10))
   body.addView(detail("This checker ignores experimental releases. FW Hub handles installation and verifies the APK signing certificate. You can use Hub separately for development builds."))
   body.addView(gap(12))
   body.addView(actionRow("refresh","Open FW Hub","Manage verified updates in FW Hub"){dialog.dismiss();openUpdateHub()})
  }
 }
 @Suppress("DEPRECATION")
 private fun checkUpdates(manual:Boolean){
  if(checking){if(manual)toast("Already checking");return}
  checking=true
  val installed=packageManager.getPackageInfo(packageName,0)
  val code=installed.longVersionCode
  val version=installed.versionName ?: "Unknown"
  Thread{
   var connection:HttpsURLConnection?=null
   val result=runCatching{
    val c=URL("https://api.github.com/repos/sargteapot/Fw-Launcher/releases/latest").openConnection() as HttpsURLConnection
    connection=c;c.connectTimeout=5000;c.readTimeout=5000;c.instanceFollowRedirects=false
    c.setRequestProperty("Accept","application/vnd.github+json")
    if(c.responseCode==404)return@runCatching null
    require(c.responseCode==200){"Release service unavailable"}
    val body=c.inputStream.bufferedReader().use{reader->
     val buf=CharArray(4096);val out=StringBuilder()
     while(true){val n=reader.read(buf);if(n<0)break;require(out.length+n<=1048576);out.append(buf,0,n)}
     out.toString()
    }
    LauncherReleaseDiscovery.stable(body)
   }
   connection?.disconnect()
   runOnUiThread{
    checking=false
    if(isFinishing||isDestroyed)return@runOnUiThread
    if(result.isSuccess)prefs.edit().putLong("lastCheck",System.currentTimeMillis()).apply()
    else prefs.edit().putLong("lastCheck",System.currentTimeMillis()-82800000L).apply()
    val release=result.getOrNull()
    val message=when{
     result.isFailure->"Release check unavailable"
     release==null->"No stable release available yet"
     release.code>code->"Stable update available"
     release.code==code->"You are up to date"
     else->"Installed version is newer than the stable release"
    }
    updateMessage=message
    if(manual)showUpdateResult(version,release,message)
   }
  }.start()
 }
}
