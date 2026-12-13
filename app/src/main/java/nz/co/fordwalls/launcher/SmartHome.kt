package nz.co.fordwalls.launcher

/** Local, deterministic recommendations; no usage access or external services. */
internal object SmartHome {
 data class App(val key:String,val label:String,val launches:Long){
  val pkg get()=key.substringBefore('/')
 }
 private val essentials=listOf(
  listOf("com.google.android.dialer","com.samsung.android.dialer","com.android.dialer"),
  listOf("com.google.android.apps.messaging","com.samsung.android.messaging","com.android.messaging"),
  listOf("com.android.chrome","com.sec.android.app.sbrowser","org.mozilla.firefox","com.opera.gx","com.opera.browser"),
  listOf("com.sec.android.app.camera","com.google.android.GoogleCamera","com.android.camera2","com.android.camera"),
  listOf("com.google.android.apps.maps","com.here.app.maps","com.waze"),
  listOf("com.google.android.gm","com.samsung.android.email.provider","com.microsoft.office.outlook"),
  listOf("com.google.android.calendar","com.samsung.android.calendar","com.android.calendar"),
  listOf("com.google.android.contacts","com.samsung.android.app.contacts","com.android.contacts"),
  listOf("com.android.settings"),
  listOf("com.google.android.apps.photos","com.sec.android.gallery3d")
 )
 fun recommend(apps:List<App>,dock:List<String>,limit:Int):List<String>{
  val occupied=dock.filter{it.isNotBlank()&&!it.startsWith("folder:")}.map{it.substringBefore('/')}.toSet()
  val sorted=apps.sortedWith(compareByDescending<App>{it.launches}.thenBy{it.label.lowercase()}.thenBy{it.key})
  val selected=linkedMapOf<String,App>()
  val capacity=limit.coerceIn(0,36)
  fun add(a:App){if(selected.size<capacity&&a.pkg !in occupied)selected.putIfAbsent(a.pkg,a)}
  // Reserve room for frequently launched apps, rather than letting every basic category fill the page.
  val basicBudget=minOf(essentials.size,(capacity+1)/2)
  for(group in essentials){
   if(selected.size>=basicBudget)break
   if(group.any{it in occupied})continue
   val choice=sorted.firstOrNull{it.pkg in group}
   if(choice!=null)add(choice)
  }
  sorted.filter{it.launches>0}.forEach(::add)
  for(group in essentials){
   if(group.any{it in occupied||it in selected})continue
   sorted.firstOrNull{it.pkg in group}?.let(::add)
  }
  // No arbitrary alphabetical filler when there is no launch history.
  return selected.values.map{it.key}
 }
 fun target(s:LayoutSnapshot):Int?{
  val state=s.state
  if(state.locked)return null
  if(state.smartPage in state.pages.indices){
   val i=state.smartPage
   // Never replace a folder or a page containing a bound widget.
   return i.takeIf{s.widgets.none{w->w.first==i}&&state.pages[i].none{it.startsWith("folder:")||HomeShortcut.isSpecial(it)}}
  }
  if(state.pages[state.homePage].all{it.isBlank()}&&s.widgets.none{it.first==state.homePage})return state.homePage
  return state.pages.size.takeIf{it<12}
 }
 fun apply(s:LayoutSnapshot,target:Int,keys:List<String>):Boolean{
  if(target(s)!=target||keys.isEmpty()||keys.size>36||keys.any{it.isBlank()||it.startsWith("folder:")}||keys.distinct().size!=keys.size)return false
  val state=s.state
  if(target==state.pages.size)state.pages.add(mutableListOf())
  state.pages[target].clear();state.pages[target].addAll(keys)
  state.smartPage=target;state.homePage=target;state.page=target
  return true
 }
}
