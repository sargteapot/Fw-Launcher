package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class NovaArchiveTest{
 private fun row(id:Long,container:Long?,screen:Int,x:Double,y:Double,type:Int,w:Double=1.0,h:Double=1.0,rank:Int=0)=
  NovaArchive.Record(id,container,screen,x,y,w,h,type,rank,-1,"","#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;component=example.app/.Main;end")
 @Test fun nonconsecutiveScreensAndGridMetadata(){
  val rows=listOf(row(-1,null,6,0.0,0.0,-1,5.0,6.0),row(2,-100,1,.5,5.0,2),row(3,2,0,0.0,0.0,0),row(4,-100,4,3.5,3.0,0),row(5,-100,1,.5,1.0,4),row(6,-101,0,5.0,0.0,0),row(7,-100,4,0.0,0.0,6))
  val p=NovaArchive.convert(rows,mapOf("desktop_grid" to "6x5 subgrid","dock_grid_cols" to "6"),7)
  assertEquals(listOf(1,4),p.sourcePages);assertEquals(5,p.home.layout.state.columns);assertEquals(6,p.home.rows)
  assertEquals(2,p.home.desktopItems);assertEquals(1,p.home.dockItems);assertEquals(1,p.widgets)
  assertEquals(1,p.specialShortcuts);assertEquals(7,p.drawerGroups);assertFalse(p.defaultKnown)
  assertEquals(2,p.home.approximated);assertEquals(1,p.home.memberCount)
 }
 @Test fun percentEncodedActivityComponentIsDecodedOnce(){
  val app=row(1,-100,0,0.0,0.0,0).copy(intent="#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;component=example.app/.Outer%24Inner;end")
  val p=NovaArchive.convert(listOf(row(-1,null,0,0.0,0.0,-1,5.0,6.0),app),emptyMap(),0)
  assertEquals("example.app/example.app.Outer\$Inner",p.home.layout.state.pages[0][0])
  assertEquals(0,p.home.skipped)
  assertEquals(6,p.home.layout.state.fixedRows)
 }
 @Test fun zipExtractionRequiresExactDatabaseNameAndHeader(){
  fun archive(name:String,data:ByteArray):ByteArray{
   val out=ByteArrayOutputStream()
   ZipOutputStream(out).use{z->z.putNextEntry(ZipEntry(name));z.write(data);z.closeEntry()}
   return out.toByteArray()
  }
  val db=ByteArray(100); "SQLite format 3\u0000".toByteArray().copyInto(db)
  assertArrayEquals(db,NovaArchive.unpack(archive("nova.db",db)).database)
  assertTrue(runCatching{NovaArchive.unpack(archive("../nova.db",db))}.isFailure)
  assertTrue(runCatching{NovaArchive.unpack(archive("nova.db",ByteArray(100)))}.isFailure)
 }
}
