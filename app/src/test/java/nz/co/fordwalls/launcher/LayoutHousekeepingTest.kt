package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class LayoutHousekeepingTest {
 private fun sample()=LayoutSnapshot(
  LayoutState(mutableListOf(mutableListOf("a"),mutableListOf("",""),mutableListOf("folder:f")),mutableListOf("folder:f"),page=2,homePage=0),
  mutableMapOf("f" to mutableListOf("b","c")),mutableListOf(0 to 10,2 to 20),mutableMapOf(10 to 100,20 to 200))
 @Test fun reorderPreservesIdentityAndWidgets(){
  val s=sample()
  assertTrue(LayoutHousekeeping.movePage(s,0,2))
  assertEquals(listOf("","folder:f","a"),s.state.pages.map{it.first()})
  assertEquals(2,s.state.homePage);assertEquals(1,s.state.page)
  assertEquals(listOf(2 to 10,1 to 20),s.widgets)
  assertEquals(100,s.widgetHeights[10])
  assertTrue(LayoutHousekeeping.movePage(s,2,0))
  assertEquals(listOf(0 to 10,2 to 20),s.widgets)
 }
 @Test fun onlyEmptyPagesMayBeDeleted(){
  val s=sample()
  assertFalse(LayoutHousekeeping.deleteEmptyPage(s,0))
  assertFalse(LayoutHousekeeping.deleteEmptyPage(s,2))
  s.widgets.add(1 to 30);assertFalse(LayoutHousekeeping.deleteEmptyPage(s,1));s.widgets.removeAt(2)
  assertTrue(LayoutHousekeeping.deleteEmptyPage(s,1))
  assertEquals(1,s.state.page);assertEquals(listOf(0 to 10,1 to 20),s.widgets)
  assertFalse(LayoutHousekeeping.deleteEmptyPage(s,1))
 }
 @Test fun deletingDefaultAndLastPageProtection(){
  val s=sample();s.state.homePage=1
  assertTrue(LayoutHousekeeping.deleteEmptyPage(s,1));assertEquals(1,s.state.homePage)
  val only=sample();only.state.pages.clear();only.state.pages.add(mutableListOf());only.widgets.clear()
  assertFalse(LayoutHousekeeping.deleteEmptyPage(only,0))
 }
 @Test fun memberMovesAndEmptyFolderReferencesAreRemoved(){
  val s=sample()
  assertTrue(LayoutHousekeeping.moveMember(s,"f","b",1))
  assertEquals(listOf("b",""),s.state.pages[1]);assertEquals(listOf("c"),s.folders["f"])
  assertTrue(LayoutHousekeeping.moveMember(s,"f","c",1))
  assertFalse(s.folders.containsKey("f"));assertEquals(listOf(""),s.state.pages[2]);assertEquals(listOf(""),s.state.dock)
 }
 @Test fun fullPageOrLockedLayoutDoesNotLoseMember(){
  val s=sample();s.state.pages[1]=MutableList(36){"app$it"}
  assertFalse(LayoutHousekeeping.moveMember(s,"f","b",1));assertEquals(listOf("b","c"),s.folders["f"])
  s.state.pages[1][0]="b";assertTrue(LayoutHousekeeping.moveMember(s,"f","b",1));assertEquals(36,s.state.pages[1].size)
  s.state.locked=true
  assertFalse(LayoutHousekeeping.moveMember(s,"f","c",0));assertFalse(LayoutHousekeeping.movePage(s,0,1));assertFalse(LayoutHousekeeping.deleteEmptyPage(s,1))
 }
}
