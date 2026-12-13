package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class SmartHomeTest{
 private fun app(pkg:String,n:Long=0,activity:String="Main")=SmartHome.App("$pkg/$pkg.$activity",pkg,n)
 private fun snapshot(s:LayoutState=LayoutState())=LayoutSnapshot(s,mutableMapOf(),mutableListOf(),mutableMapOf())
 @Test fun essentialsAndUsageExcludeDockAndDuplicatePackages(){
  val dialer=app("com.google.android.dialer")
  val camera=app("com.sec.android.app.camera")
  val popular=app("example.popular",30)
  val unused=app("example.unused")
  val list=SmartHome.recommend(listOf(dialer,camera,popular,unused,app("example.popular",1,"Other")),listOf(dialer.key),12)
  assertEquals(listOf(camera.key,popular.key),list)
  assertEquals(emptyList<String>(),SmartHome.recommend(listOf(unused),emptyList(),12))
 }
 @Test fun createAndRefreshNeverTouchOtherPagesOrDock(){
  val s=snapshot(LayoutState(pages=mutableListOf(mutableListOf("existing/app")),dock=mutableListOf("dock/app")))
  assertEquals(1,SmartHome.target(s))
  assertTrue(SmartHome.apply(s,1,listOf("new/app")))
  assertEquals(1,s.state.homePage)
  assertEquals(1,s.state.smartPage)
  assertTrue(SmartHome.apply(s,1,listOf("next/app")))
  assertEquals(listOf("existing/app"),s.state.pages[0])
  assertEquals(listOf("dock/app"),s.state.dock)
  assertEquals(listOf("next/app"),s.state.pages[1])
  assertEquals(1,LayoutCodec.decode(LayoutCodec.encode(s)).state.smartPage)
  assertTrue(LayoutHousekeeping.movePage(s,1,0))
  assertEquals(0,s.state.smartPage)
 }
 @Test fun protectsWidgetsFoldersAndLockedLayout(){
  val s=snapshot()
  assertEquals(0,SmartHome.target(s))
  assertTrue(SmartHome.apply(s,0,listOf("new/app")))
  s.widgets.add(0 to 42)
  assertNull(SmartHome.target(s))
  s.widgets.clear()
  s.state.pages[0].add("folder:Keep")
  assertNull(SmartHome.target(s))
  s.state.pages[0].clear()
  s.state.locked=true
  assertNull(SmartHome.target(s))
  s.state.locked=false
  s.state.pages.add(mutableListOf("other/app"))
  assertTrue(LayoutHousekeeping.deleteEmptyPage(s,0))
  assertEquals(-1,s.state.smartPage)
 }
}
