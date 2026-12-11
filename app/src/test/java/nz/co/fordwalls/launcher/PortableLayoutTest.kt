package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test

class PortableLayoutTest {
 private fun layout()=LayoutSnapshot(LayoutState(mutableListOf(mutableListOf("example.app/example.app.Old","folder:Test","")),mutableListOf("example.dock/example.dock.Main")),linkedMapOf("Test" to mutableListOf("example.member/example.member.Main")),mutableListOf(),mutableMapOf())
 @Test fun roundTripAndNoForeignWidgetIds(){
  val original=layout()
  assertEquals(original,PortableLayout.decode(PortableLayout.encode(original)))
  val withWidget=original.copy(widgets=mutableListOf(0 to 42),widgetHeights=mutableMapOf(42 to 100))
  assertTrue(PortableLayout.decode(PortableLayout.encode(withWidget)).widgets.isEmpty())
  assertTrue(runCatching{PortableLayout.validate(withWidget)}.isFailure)
 }
 @Test fun invalidFolderAndIntentRejected(){
  val original=layout()
  original.state.pages[0][1]="folder:Missing"
  assertTrue(runCatching{PortableLayout.encode(original)}.isFailure)
  original.state.pages[0][1]="intent:#Intent;end"
  assertTrue(runCatching{PortableLayout.encode(original)}.isFailure)
 }
 @Test fun replacementGuardAndUniqueActivityFallback(){
  assertTrue(PortableLayout.canReplace(false,0,-1,false))
  assertFalse(PortableLayout.canReplace(true,0,-1,false))
  assertFalse(PortableLayout.canReplace(false,1,-1,false))
  assertFalse(PortableLayout.canReplace(false,0,12,false))
  assertFalse(PortableLayout.canReplace(false,0,-1,true))
  val (resolved,count)=PortableLayout.resolve(layout(),setOf("example.app/example.app.New","example.dock/example.dock.A","example.dock/example.dock.B"))
  assertEquals(1,count)
  assertEquals("example.app/example.app.New",resolved.state.pages[0][0])
  assertEquals("example.dock/example.dock.Main",resolved.state.dock[0])
 }
}
