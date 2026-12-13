package nz.co.fordwalls.launcher

import org.json.JSONObject

/** Read-only conversion of Nova structured JSON exports. No intent execution or external access. */
internal object NovaImport {
 const val MAX_BYTES=1024*1024
 data class HomePreview(
  val layout:LayoutSnapshot,val rows:Int,val desktopItems:Int,val dockItems:Int,
  val memberCount:Int,val approximated:Int,val collisions:Int,val unnamedFolders:Int,
  val skipped:Int,val unsupportedProfiles:Int,val dockEnabled:Boolean,val dockPages:Int
 )
 data class SettingsPreview(val count:Int,val groups:Map<String,Int>,val candidates:List<Pair<String,String>>)
 private fun root(bytes:ByteArray):JSONObject{
  require(bytes.size in 1..MAX_BYTES){"File is empty or too large"}
  return JSONObject(String(bytes,Charsets.UTF_8)).also{require(it.getInt("version")==1){"Unsupported export version"}}
 }
 fun kind(bytes:ByteArray):String=root(bytes).getString("kind")
 fun home(bytes:ByteArray):HomePreview{
  val j=root(bytes)
  require(j.getString("kind")=="home")
  val columns=j.getInt("columns");val rows=j.getInt("rows");val count=j.getInt("pageCount")
  val home=j.getInt("defaultPage")
  require(columns in 3..7&&rows in 1..12&&columns*rows<=36&&count in 1..12&&home in 0 until count){"Grid or page count exceeds current FW limits"}
  val subgrid=j.optBoolean("subgrid")
  val dockEnabled=j.optBoolean("dockEnabled",true)
  val dockColumns=j.optInt("dockColumns",5);val dockPages=j.optInt("dockPages",1)
  require(dockColumns in 1..7&&dockPages in 1..12){"Unsupported dock dimensions"}
  val state=LayoutState(MutableList(count){MutableList(columns*rows){""}},MutableList(dockColumns){""},columns,home,false,home,rows,dockColumns)
  val folders=linkedMapOf<String,MutableList<String>>()
  val items=j.getJSONArray("items");require(items.length()<=512){"Too many items"}
  var desktop=0;var dock=0;var members=0;var approximated=0;var collisions=0;var unnamed=0;var skipped=0;var profiles=0
  fun component(app:JSONObject):String?{
   if(app.optString("profile","personal")!="personal"){profiles++;return null}
   val key=app.optString("component")
   if(key.length>1024||key.any{it.isWhitespace()||it.isISOControl()})return null
   val slash=key.indexOf('/')
   if(slash<=0||slash==key.lastIndex||key.indexOf('/',slash+1)>=0)return null
   val pkg=key.substring(0,slash);val cls=key.substring(slash+1)
   if(!pkg.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*"))||!cls.matches(Regex("[A-Za-z0-9_.$]+")))return null
   return pkg+"/"+if(cls.startsWith("."))pkg+cls else cls
  }
  for(i in 0 until items.length()){
   val item=items.getJSONObject(i)
   val placement=item.getJSONObject("placement");val content=item.getJSONObject("content")
   val page=placement.getInt("page")
   var half=false
   val dest:MutableList<String>;val index:Int;val onDock:Boolean
   when(placement.getString("kind")){
    "desktop"->{
     require(page in 0 until count){"Invalid desktop page"}
     val rawX=placement.getInt("x");val rawY=placement.getInt("y")
     val unit=if(subgrid)2 else 1
     require(rawX in 0 until columns*unit&&rawY in 0 until rows*unit){"Invalid desktop coordinates"}
     half=subgrid&&(rawX%2!=0||rawY%2!=0)
     dest=state.pages[page];index=(rawY/unit)*columns+rawX/unit;onDock=false
    }
    "dock"->{
     if(!dockEnabled||page!=0){skipped++;continue}
     index=placement.getInt("column");require(index in 0 until dockColumns){"Invalid dock column"}
     dest=state.dock;onDock=true
    }
    else->{skipped++;continue}
   }
   if(dest[index].isNotEmpty()){collisions++;continue}
   val key=when(content.getString("kind")){
    "app"->component(content.getJSONObject("app"))
    "folder"->{
     val apps=content.getJSONArray("apps");require(apps.length()<=512)
     val keys=mutableListOf<String>()
     for(k in 0 until apps.length()){
      val member=component(apps.getJSONObject(k))
      if(member==null){skipped++;continue}
      keys.add(member)
     }
     if(keys.isEmpty()){skipped++;continue}
     val original=content.optString("title").trim()
     val base=original.take(56).ifBlank{"Folder"}
     if(original.isBlank())unnamed++
     var name=base;var suffix=2
     while(name in folders){name=base+" ("+suffix++ +")"}
     folders[name]=keys;members+=keys.size
     "folder:"+name
    }
    else->null
   }
   if(key==null){skipped++;continue}
   dest[index]=key
   if(half)approximated++
   if(onDock)dock++ else desktop++
  }
  val snapshot=LayoutSnapshot(state,folders,mutableListOf(),mutableMapOf())
  LayoutCodec.decode(LayoutCodec.encode(snapshot))
  return HomePreview(snapshot,rows,desktop,dock,members,approximated,collisions,unnamed,skipped,profiles,dockEnabled,dockPages)
 }
 fun settings(bytes:ByteArray):SettingsPreview{
  val j=root(bytes);require(j.getString("kind")=="preferences")
  val values=j.getJSONObject("values");require(values.length()<=2048)
  val groups=sortedMapOf<String,Int>()
  values.keys().forEach{key->val group=key.substringBefore('.').take(80);groups[group]=(groups[group]?:0)+1}
  val names=linkedMapOf(
   "icons.desktop.size" to "Home icon scale",
   "icons.dock.label.visible" to "Dock labels",
   "icons.desktop.label.single_line" to "Single-line labels",
   "drawer.grid.portrait.columns" to "Portrait drawer columns",
   "drawer.grid.landscape.columns" to "Landscape drawer columns",
   "desktop.widgets.corner_radius" to "Widget corner radius",
   "folder.window.grid.columns" to "Folder columns",
   "lookfeel.icons.shape" to "Icon shape",
   "lookfeel.animations.disabled" to "Disable animations",
   "lookfeel.status_bar.visible" to "Status bar visibility"
  )
  val candidates=names.mapNotNull{(key,label)->if(values.has(key))label to values.get(key).toString().take(80)else null}
  return SettingsPreview(values.length(),groups,candidates)
 }
}
