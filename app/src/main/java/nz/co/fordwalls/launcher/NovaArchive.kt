package nz.co.fordwalls.launcher

import org.json.JSONObject
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

internal object NovaArchive {
 const val MAX_BYTES=8*1024*1024
 data class Parts(val database:ByteArray,val preferences:ByteArray?)
 data class Record(val id:Long,val container:Long?,val screen:Int,val x:Double,val y:Double,val w:Double,val h:Double,val type:Int,val rank:Int,val profile:Long,val title:String,val intent:String)
 data class Preview(val home:NovaImport.HomePreview,val sourcePages:List<Int>,val widgets:Int,val specialShortcuts:Int,val drawerGroups:Int,val preferenceCount:Int,val defaultKnown:Boolean,val omittedRows:Int)
 fun isZip(bytes:ByteArray)=bytes.size>=4&&bytes[0]==80.toByte()&&bytes[1]==75.toByte()&&bytes[2]==3.toByte()&&bytes[3]==4.toByte()
 fun unpack(bytes:ByteArray):Parts{
  require(bytes.size in 1..MAX_BYTES&&isZip(bytes))
  var db:ByteArray?=null;var xml:ByteArray?=null;var total=0;var count=0
  ZipInputStream(ByteArrayInputStream(bytes)).use{zip->
   val buffer=ByteArray(8192)
   while(true){
    val entry=zip.nextEntry ?: break
    require(++count<=64){"Too many archive entries"}
    val wanted=entry.name=="nova.db"||entry.name=="nova.xml"
    val out=if(wanted)ByteArrayOutputStream()else null
    var size=0
    while(true){
     val n=zip.read(buffer);if(n<0)break
     size+=n;total+=n
     require(total<=16*1024*1024&&size<=MAX_BYTES){"Archive exceeds size limits"}
     if(entry.name=="nova.xml")require(size<=1024*1024)
     out?.write(buffer,0,n)
    }
    if(entry.name=="nova.db"){require(db==null);db=out!!.toByteArray()}
    if(entry.name=="nova.xml"){require(xml==null);xml=out!!.toByteArray()}
    zip.closeEntry()
   }
  }
  val database=requireNotNull(db){"Nova database missing"}
  require(database.size>=100&&String(database,0,16,Charsets.US_ASCII)=="SQLite format 3\u0000"){"Invalid SQLite header"}
  return Parts(database,xml)
 }
 /** Extract only explicit launcher components; never deserialize or execute imported intents. */
 private fun app(r:Record):JSONObject?{
  if(r.type!=0||r.intent.length>8192||!r.intent.startsWith("#Intent;"))return null
  val fields=r.intent.split(';')
  if("action=android.intent.action.MAIN" !in fields||"category=android.intent.category.LAUNCHER" !in fields)return null
  val components=fields.filter{it.startsWith("component=")}
  if(components.size!=1)return null
  val component=runCatching{java.net.URLDecoder.decode(components.single().removePrefix("component="),"UTF-8")}.getOrNull() ?: return null
  return JSONObject().put("component",component).put("profile",if(r.profile==-1L)"personal" else "unknown")
 }
 fun convert(records:List<Record>,preferences:Map<String,String>,drawerGroups:Int):Preview{
  require(records.size<=2048&&records.map{it.id}.distinct().size==records.size)
  val meta=records.singleOrNull{it.id==-1L&&it.container==null&&it.type==-1}
  val desktop=records.filter{it.container==-100L}
  val dock=records.filter{it.container==-101L}
  val pages=desktop.map{it.screen}.distinct().sorted().ifEmpty{listOf(0)}
  val grid=Regex("(\\d+)x(\\d+)").find(preferences["desktop_grid"].orEmpty())
  val columns=meta?.w?.takeIf{it.isFinite()&&it%1==0.0}?.toInt() ?: grid?.groupValues?.get(2)?.toIntOrNull() ?: error("Desktop grid unavailable")
  val rows=meta?.h?.takeIf{it.isFinite()&&it%1==0.0}?.toInt() ?: grid?.groupValues?.get(1)?.toIntOrNull() ?: error("Desktop grid unavailable")
  require(columns in 3..7&&rows in 1..12&&columns*rows<=36&&pages.size in 1..12)
  val declaredPages=preferences["workspace_screen_count"]?.toIntOrNull()
  val count=maxOf(pages.size,declaredPages?:pages.size);require(count in 1..12)
  val dockCols=preferences["dock_grid_cols"]?.toIntOrNull() ?: 5
  require(dockCols in 1..7)
  val items=JSONArray();var omitted=0
  val consumed=mutableSetOf<Long>()
  fun half(v:Double,max:Int):Int?{
   if(!v.isFinite()||v<0||v>=max||v*2%1!=0.0)return null
   return (v*2).toInt()
  }
  for(r in (desktop+dock).sortedBy{it.id}){
   val placement=if(r.container==-100L){
    val x=half(r.x,columns);val y=half(r.y,rows)
    if(x==null||y==null){omitted++;continue}
    JSONObject().put("kind","desktop").put("page",pages.indexOf(r.screen)).put("x",x).put("y",y)
   }else{
    val x=half(r.x,dockCols)
    if(x==null||x%2!=0||r.screen<0){omitted++;continue}
    JSONObject().put("kind","dock").put("page",r.screen).put("column",x/2)
   }
   val content=when(r.type){
    0->app(r)?.let{JSONObject().put("kind","app").put("app",it)}
    2->{
     val members=JSONArray()
     for(m in records.filter{it.container==r.id}.sortedWith(compareBy<Record>{it.rank}.thenBy{it.id})){
      consumed.add(m.id);val a=app(m);if(a!=null)members.put(a)else omitted++
     }
     JSONObject().put("kind","folder").put("title",r.title.take(64)).put("apps",members)
    }
    else->null
   }
   if(content==null){omitted++;continue}
   items.put(JSONObject().put("placement",placement).put("content",content))
  }
  omitted+=records.count{it.container!=null&&it.container!!>0&&it.id !in consumed}
  val root=JSONObject().put("kind","home").put("version",1).put("columns",columns).put("rows",rows)
   .put("subgrid",true).put("pageCount",count).put("defaultPage",0).put("dockEnabled",true)
   .put("dockColumns",dockCols).put("dockPages",(dock.maxOfOrNull{it.screen}?.plus(1)?:1).coerceIn(1,12)).put("items",items)
  return Preview(NovaImport.home(root.toString().toByteArray()),pages,desktop.count{it.type==4},(desktop+dock).count{it.type==6},drawerGroups,preferences.size,false,omitted)
 }
}
