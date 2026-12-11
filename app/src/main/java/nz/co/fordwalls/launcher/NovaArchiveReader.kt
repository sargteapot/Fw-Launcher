package nz.co.fordwalls.launcher

import android.database.sqlite.SQLiteDatabase
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.StringReader

/** Private temporary DB, read-only, explicit columns and bounded results. */
internal object NovaArchiveReader{
 fun read(bytes:ByteArray,cache:File):NovaArchive.Preview{
  val parts=NovaArchive.unpack(bytes)
  val prefs=linkedMapOf<String,String>()
  parts.preferences?.let{xml->
   val value=String(xml,Charsets.UTF_8)
   require(!value.contains("<!DOCTYPE",true)&&!value.contains("<!ENTITY",true))
   val parser=Xml.newPullParser()
   parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false)
   parser.setInput(StringReader(value))
   while(parser.eventType!=XmlPullParser.END_DOCUMENT){
    if(parser.eventType==XmlPullParser.START_TAG&&parser.depth==2){
     val key=parser.getAttributeValue(null,"name")
     if(key!=null&&key.length<=128){
      require(prefs.size<2048)
      val item=if(parser.name=="string")parser.nextText()else parser.getAttributeValue(null,"value") ?: ""
      prefs[key]=item.take(1024)
     }
    }
    parser.next()
   }
  }
  val file=File.createTempFile("nova-preview-",".db",cache)
  try{
   file.writeBytes(parts.database)
   SQLiteDatabase.openDatabase(file.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use{db->
    fun table(name:String):Boolean=db.rawQuery("SELECT type,sql FROM sqlite_master WHERE name=?",arrayOf(name)).use{c->
     c.moveToFirst()&&c.getString(0)=="table"&&c.getString(1).trimStart().startsWith("CREATE TABLE ",true)
    }
    require(table("favorites")){"Unsupported Nova database"}
    val records=mutableListOf<NovaArchive.Record>()
    db.rawQuery("SELECT _id,container,screen,cellX,cellY,spanX,spanY,itemType,rank,profileId,substr(title,1,64),substr(intent,1,8193) FROM favorites LIMIT 2049",null).use{c->
     while(c.moveToNext()){
      require(records.size<2048)
      records.add(NovaArchive.Record(c.getLong(0),if(c.isNull(1))null else c.getLong(1),c.getInt(2),c.getDouble(3),c.getDouble(4),c.getDouble(5),c.getDouble(6),c.getInt(7),c.getInt(8),c.getLong(9),c.getString(10)?:"",c.getString(11)?:""))
     }
    }
    val groups=if(table("drawer_groups"))db.rawQuery("SELECT count(*) FROM drawer_groups WHERE groupType='FOLDER_APP_GROUP'",null).use{c->if(c.moveToFirst())c.getInt(0)else 0}else 0
    return NovaArchive.convert(records,prefs,groups)
   }
  }finally{
   file.delete()
   File(file.path+"-wal").delete();File(file.path+"-shm").delete();File(file.path+"-journal").delete()
  }
 }
}
