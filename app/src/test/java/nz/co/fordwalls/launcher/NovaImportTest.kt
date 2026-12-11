package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test

class NovaImportTest{
 private fun fixture(items:String,subgrid:Boolean=true)=
  """{"kind":"home","version":1,"columns":4,"rows":5,"subgrid":$subgrid,"pageCount":2,"defaultPage":1,"dockEnabled":true,"dockColumns":5,"dockPages":1,"items":[$items]}""".toByteArray()
 private fun app(x:Int,y:Int,component:String="example.app/.Main",profile:String="personal")=
  """{"placement":{"kind":"desktop","page":1,"x":$x,"y":$y},"content":{"kind":"app","app":{"component":"$component","profile":"$profile"}}}"""
 @Test fun subgridAndCollisionAccounting(){
  val p=NovaImport.home(fixture(listOf(app(1,2),app(0,2,"example.other/.Main"),app(6,8),app(4,4,profile="work")).joinToString(",")))
  assertEquals(1,p.layout.state.homePage)
  assertEquals(2,p.desktopItems);assertEquals(1,p.approximated);assertEquals(1,p.collisions);assertEquals(1,p.unsupportedProfiles)
  assertEquals("example.app/example.app.Main",p.layout.state.pages[1][4])
  assertEquals("example.app/example.app.Main",p.layout.state.pages[1][19])
  assertEquals(1,p.skipped)
 }
 @Test fun foldersAndDockKeepOrderAndUniqueNames(){
  val folder="""{"placement":{"kind":"desktop","page":0,"x":0,"y":0},"content":{"kind":"folder","title":"","apps":[{"component":"example.a/.A"},{"component":"example.b/.B"}]}}"""
  val dock="""{"placement":{"kind":"dock","page":0,"column":4},"content":{"kind":"app","app":{"component":"example.c/.C"}}}"""
  val p=NovaImport.home(fixture(listOf(folder,folder.replace("\"x\":0","\"x\":2"),dock).joinToString(",")))
  assertEquals(2,p.unnamedFolders);assertEquals(4,p.memberCount);assertEquals(1,p.dockItems)
  assertEquals(listOf("Folder","Folder (2)"),p.layout.folders.keys.toList())
  assertEquals("example.c/example.c.C",p.layout.state.dock[4])
  assertEquals(p.layout,LayoutCodec.decode(LayoutCodec.encode(p.layout)))
 }
 @Test fun rejectsBadVersionOrCoordinates(){
  assertTrue(runCatching{NovaImport.home(fixture(app(8,2)))}.isFailure)
  assertTrue(runCatching{NovaImport.home("""{"kind":"home","version":9}""".toByteArray())}.isFailure)
 }
 @Test fun settingsArePreviewedNotApplied(){
  val p=NovaImport.settings("""{"kind":"preferences","version":1,"values":{"icons.desktop.size":125,"icons.dock.label.visible":false,"other.test":true}}""".toByteArray())
  assertEquals(3,p.count);assertEquals(2,p.groups["icons"]);assertEquals(listOf("Home icon scale" to "125","Dock labels" to "false"),p.candidates)
 }
}
