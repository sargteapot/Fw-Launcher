package nz.co.fordwalls.launcher
import org.json.JSONArray
import org.json.JSONObject

data class LayoutSnapshot(val state:LayoutState,val folders:MutableMap<String,MutableList<String>>,val widgets:MutableList<Pair<Int,Int>>,val widgetHeights:MutableMap<Int,Int>,val widgetWidths:MutableMap<Int,Int> = mutableMapOf(),val widgetPositions:MutableMap<Int,WidgetPosition> = mutableMapOf(),val borderlessWidgets:MutableSet<Int> = mutableSetOf())
object LayoutCodec {
 fun encode(snapshot:LayoutSnapshot):ByteArray {
  val s=snapshot.state
  val f=JSONObject()
  snapshot.folders.forEach{(name,keys)->f.put(name,JSONArray(keys))}
  val h=JSONObject()
  snapshot.widgetHeights.forEach{(id,height)->h.put(id.toString(),height)}
  val widths=JSONObject();snapshot.widgetWidths.forEach{(id,width)->widths.put(id.toString(),width)}
  val positions=JSONObject();snapshot.widgetPositions.forEach{(id,pos)->positions.put(id.toString(),JSONArray(listOf(pos.x,pos.y)))}
  val pages=JSONArray();s.pages.forEach{pages.put(JSONArray(it))}
  val widgets=JSONArray();snapshot.widgets.forEach{widgets.put(JSONArray(listOf(it.first,it.second)))}
  return JSONObject().put("schema",2).put("columns",s.columns).put("page",s.page).put("homePage",s.homePage).put("locked",s.locked).put("fixedRows",s.fixedRows).put("dockColumns",s.dockColumns).put("smartPage",s.smartPage)
   .put("pages",pages).put("dock",JSONArray(s.dock)).put("folders",f).put("widgets",widgets)
   .put("widgetHeights",h).put("widgetWidths",widths).put("widgetPositions",positions).put("borderlessWidgets",JSONArray(snapshot.borderlessWidgets.sorted())).toString().toByteArray(Charsets.UTF_8)
 }
 fun decode(bytes:ByteArray):LayoutSnapshot {
  require(bytes.size in 1..1048576)
  val j=JSONObject(String(bytes,Charsets.UTF_8))
  val schema=j.getInt("schema");require(schema==1||schema==2)
  fun strings(a:JSONArray,limit:Int):MutableList<String>{
   require(a.length()<=limit)
   return MutableList(a.length()){i->(a.get(i) as String).also{require(it.length<=2048)}}
  }
  val p=j.getJSONArray("pages");require(p.length() in 1..12)
  val dock=strings(j.getJSONArray("dock"),7)
  val s=LayoutState(MutableList(p.length()){strings(p.getJSONArray(it),36)},dock,j.getInt("columns"),j.optInt("page"),j.optBoolean("locked"),if(schema==2)j.getInt("homePage") else 0,j.optInt("fixedRows",0),j.optInt("dockColumns",maxOf(5,dock.size)),j.optInt("smartPage",-1))
  require(s.columns in 3..7);s.normalize()
  val f=j.getJSONObject("folders");require(f.length()<=512)
  val folders=linkedMapOf<String,MutableList<String>>()
  f.keys().forEach{folders[it]=strings(f.getJSONArray(it),512)}
  val w=j.getJSONArray("widgets");require(w.length()<=512)
  val widgets=MutableList(w.length()){i->val a=w.getJSONArray(i);require(a.length()==2);val page=a.getInt(0);val id=a.getInt(1);require(page in s.pages.indices&&id>0);page to id}
  require(widgets.map{it.second}.distinct().size==widgets.size)
  val heights=mutableMapOf<Int,Int>()
  j.optJSONObject("widgetHeights")?.let{h->h.keys().forEach{k->k.toIntOrNull()?.let{id->heights[id]=h.getInt(k).coerceIn(48,1000)}}}
  val widths=mutableMapOf<Int,Int>()
  j.optJSONObject("widgetWidths")?.let{w->w.keys().forEach{k->k.toIntOrNull()?.let{id->widths[id]=w.getInt(k).coerceIn(48,1000)}}}
  val positions=mutableMapOf<Int,WidgetPosition>()
  j.optJSONObject("widgetPositions")?.let{p->p.keys().forEach{k->k.toIntOrNull()?.let{id->val a=p.getJSONArray(k);require(a.length()==2);positions[id]=WidgetPosition(a.getInt(0).coerceIn(0,10000),a.getInt(1).coerceIn(0,10000))}}}
  val borderless=mutableSetOf<Int>()
  val ids=widgets.map{it.second}.toSet()
  j.optJSONArray("borderlessWidgets")?.let{a->require(a.length()<=512);for(i in 0 until a.length()){val id=a.getInt(i);if(id in ids)borderless.add(id)}}
  return LayoutSnapshot(s,folders,widgets,heights,widths,positions,borderless)
 }
}
