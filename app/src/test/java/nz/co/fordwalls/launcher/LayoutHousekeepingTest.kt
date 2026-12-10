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
 @Test fun dragMemberToExactSlotAndKeepOtherMembers(){
  val s=sample()
  assertTrue(LayoutHousekeeping.dropMember(s,"f","b",s.state.pages[1],3,36,false))
  assertEquals(listOf("","","","b"),s.state.pages[1])
  assertEquals(listOf("c"),s.folders["f"])
  assertTrue(LayoutHousekeeping.dropMember(s,"f","c",s.state.dock,2,7,false))
  assertEquals(listOf("","","c"),s.state.dock)
  assertFalse("f" in s.folders)
 }
 @Test fun invalidFolderDropPreservesMembersAndDestination(){
  val s=sample()
  val before=LayoutCodec.encode(s)
  assertFalse(LayoutHousekeeping.dropMember(s,"f","b",s.state.pages[0],0,36,false))
  assertFalse(LayoutHousekeeping.dropMember(s,"f","b",s.state.pages[2],0,36,true))
  assertFalse(LayoutHousekeeping.dropMember(s,"f","b",s.state.dock,7,7,false))
  assertArrayEquals(before,LayoutCodec.encode(s))
 }
 @Test fun deliberateGroupingMovesMemberOnlyAfterSuccess(){
  val s=sample()
  assertTrue(LayoutHousekeeping.dropMember(s,"f","b",s.state.pages[0],0,36,true))
  val target=s.state.pages[0][0].removePrefix("folder:")
  assertEquals(listOf("a","b"),s.folders[target])
  assertEquals(listOf("c"),s.folders["f"])
 }
}
