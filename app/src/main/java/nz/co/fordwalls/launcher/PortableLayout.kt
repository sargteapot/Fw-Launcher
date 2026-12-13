package nz.co.fordwalls.launcher

import org.json.JSONObject

/** Portable shortcuts/folders only. Never accept or transfer another launcher's widget IDs. */
internal object PortableLayout {
 const val MAX_BYTES=1048576
 fun encode(value:LayoutSnapshot):ByteArray{
  val stripped=LayoutSnapshot(value.state,value.folders,mutableListOf(),mutableMapOf())
  val bytes=JSONObject().put("kind","fw-shortcuts").put("version",1)
   .put("layout",JSONObject(String(LayoutCodec.encode(stripped),Charsets.UTF_8))).toString().toByteArray(Charsets.UTF_8)
  decode(bytes)
  return bytes
 }
 fun decode(bytes:ByteArray):LayoutSnapshot{
  require(bytes.size in 1..MAX_BYTES)
  val root=JSONObject(String(bytes,Charsets.UTF_8))
  require(root.getString("kind")=="fw-shortcuts"&&root.getInt("version")==1)
  val layout=root.getJSONObject("layout")
  require(layout.getInt("columns") in 3..7)
  require(layout.getJSONArray("widgets").length()==0)
  val value=LayoutCodec.decode(layout.toString().toByteArray(Charsets.UTF_8))
  validate(value)
  return value
 }
 fun validate(value:LayoutSnapshot){
  require(value.widgets.isEmpty()&&value.widgetHeights.isEmpty()&&value.widgetWidths.isEmpty()&&value.widgetPositions.isEmpty()&&value.borderlessWidgets.isEmpty())
  fun app(key:String):Boolean{
   if(HomeShortcut.isSpecial(key))return HomeShortcut.parse(key)!=null
   val slash=key.indexOf('/')
   return key.length in 3..1024&&slash>0&&slash<key.lastIndex&&key.indexOf('/',slash+1)<0&&
    key.substring(0,slash).matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*"))&&key.substring(slash+1).matches(Regex("[A-Za-z0-9_.$]+"))
  }
  require(value.folders.all{(name,members)->name.isNotBlank()&&name.length<=128&&name.none{it.isISOControl()}&&members.isNotEmpty()&&members.all(::app)})
  val keys=value.state.pages.flatten()+value.state.dock
  require(keys.all{it.isEmpty()||if(it.startsWith("folder:"))it.removePrefix("folder:") in value.folders else app(it)})
 }
 fun canReplace(locked:Boolean,widgets:Int,pendingWidget:Int,recoveryNeeded:Boolean):Boolean=
  !locked&&widgets==0&&pendingWidget<0&&!recoveryNeeded
 /** Resolve an obsolete activity only if exactly one installed activity matches its package. */
 fun resolve(value:LayoutSnapshot,installed:Set<String>):Pair<LayoutSnapshot,Int>{
  validate(value)
  val copy=decode(encode(value))
  val packages=installed.groupBy{it.substringBefore('/')}
  var changed=0
  fun resolveKey(key:String):String{
   if(key.isBlank()||key.startsWith("folder:")||HomeShortcut.isSpecial(key)||key in installed)return key
   val match=packages[key.substringBefore('/')]?.singleOrNull() ?: return key
   changed++;return match
  }
  for(page in copy.state.pages)for(i in page.indices)page[i]=resolveKey(page[i])
  for(i in copy.state.dock.indices)copy.state.dock[i]=resolveKey(copy.state.dock[i])
  for(members in copy.folders.values)for(i in members.indices)members[i]=resolveKey(members[i])
  validate(copy)
  return copy to changed
 }
}
