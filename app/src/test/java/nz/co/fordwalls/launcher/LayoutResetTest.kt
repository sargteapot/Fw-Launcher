package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test

class LayoutResetTest {
 private fun example()=LayoutSnapshot(
  LayoutState(pages=mutableListOf(mutableListOf("folder:Test"),mutableListOf("example.app/example.app.Main")),dock=mutableListOf("example.dock/example.dock.Main"),columns=5,page=1,homePage=1,fixedRows=6,dockColumns=6,smartPage=1),
  linkedMapOf("Test" to mutableListOf("example.member/example.member.Main")),mutableListOf(1 to 42),mutableMapOf(42 to 100),mutableMapOf(42 to 120),mutableMapOf(),mutableSetOf(42))
 @Test fun resetClearsPlacementsAndPreservesGrid(){
  val original=example()
  val empty=LayoutReset.empty(original)
  assertTrue(LayoutReset.isEmpty(empty))
  assertEquals(1,empty.state.pages.size)
  assertEquals(0,empty.state.homePage)
  assertEquals(-1,empty.state.smartPage)
  assertEquals(5,empty.state.columns)
  assertEquals(6,empty.state.fixedRows)
  assertEquals(6,empty.state.dockColumns)
  assertTrue(empty.widgetHeights.isEmpty())
  assertTrue(empty.widgetWidths.isEmpty())
  assertTrue(empty.borderlessWidgets.isEmpty())
  assertEquals(2,original.state.pages.size)
  assertEquals(listOf(1 to 42),original.widgets)
 }
 @Test fun undoContainsShortcutsButNeverReleasedWidgetIds(){
  val original=example()
  val undo=LayoutCodec.decode(LayoutReset.shortcutBackup(original))
  assertEquals(original.state,undo.state)
  assertEquals(original.folders,undo.folders)
  assertTrue(undo.widgets.isEmpty())
  assertTrue(undo.widgetHeights.isEmpty())
  assertTrue(undo.widgetWidths.isEmpty())
  assertTrue(undo.borderlessWidgets.isEmpty())
  PortableLayout.validate(undo)
 }
 @Test fun protectedReset(){
  assertTrue(LayoutReset.allowed(false,-1,false,false))
  assertFalse(LayoutReset.allowed(true,-1,false,false))
  assertFalse(LayoutReset.allowed(false,42,false,false))
  assertFalse(LayoutReset.allowed(false,-1,true,false))
  assertFalse(LayoutReset.allowed(false,-1,false,true))
 }
}
