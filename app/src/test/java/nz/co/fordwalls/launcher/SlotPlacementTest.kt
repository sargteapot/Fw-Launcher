package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class SlotPlacementTest {
 @Test fun fillGapWithoutMovingOtherIcons(){
  val state=LayoutState(mutableListOf(mutableListOf("a","","c")))
  assertTrue(state.add("b"))
  assertEquals(listOf("a","b","c"),state.pages[0])
  assertFalse(state.add("c"))
 }
 @Test fun lockedCannotFillGap(){
  val state=LayoutState(mutableListOf(mutableListOf("")),locked=true)
  assertFalse(state.add("a"))
  assertEquals(listOf(""),state.pages[0])
 }
}
