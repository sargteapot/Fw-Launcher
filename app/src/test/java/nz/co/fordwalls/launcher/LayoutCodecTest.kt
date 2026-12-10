package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class LayoutCodecTest {
 @Test fun migrateOldLayout(){
  val old="""{"schema":1,"columns":4,"page":1,"locked":false,"pages":[["app/a","","folder:Work"],["app/b"]],"dock":["app/c"],"folders":{"Work":["app/d"]},"widgets":[[1,42]],"widgetHeights":{"42":180}}"""
  val a=LayoutCodec.decode(old.toByteArray())
  assertEquals(0,a.state.homePage)
  assertEquals(listOf("app/a","","folder:Work"),a.state.pages[0])
  assertEquals(listOf("app/c"),a.state.dock)
  assertEquals(listOf("app/d"),a.folders["Work"])
  assertEquals(listOf(1 to 42),a.widgets)
  assertEquals(180,a.widgetHeights[42])
  assertTrue(a.borderlessWidgets.isEmpty())
  a.state.homePage=1
  val b=LayoutCodec.decode(LayoutCodec.encode(a))
  assertEquals(a,b)
  b.state.page=0;b.state.goHome();assertEquals(1,b.state.page)
 }
 @Test fun widgetBorderOverridesRoundTripIndependently(){
  val s=LayoutSnapshot(LayoutState(),mutableMapOf(),mutableListOf(0 to 41,0 to 42),mutableMapOf())
  s.borderlessWidgets.add(42)
  val restored=LayoutCodec.decode(LayoutCodec.encode(s))
  assertEquals(setOf(42),restored.borderlessWidgets)
  assertFalse(41 in restored.borderlessWidgets)
  assertEquals(s,restored)
  restored.borderlessWidgets.remove(42)
  assertTrue(LayoutCodec.decode(LayoutCodec.encode(restored)).borderlessWidgets.isEmpty())
 }
 @Test fun ignoreStaleWidgetBorderIds(){
  val s=LayoutSnapshot(LayoutState(),mutableMapOf(),mutableListOf(0 to 42),mutableMapOf(),borderlessWidgets=mutableSetOf(42,99))
  assertEquals(setOf(42),LayoutCodec.decode(LayoutCodec.encode(s)).borderlessWidgets)
 }
 @Test fun rejectInvalidLayout(){
  assertTrue(runCatching{LayoutCodec.decode("{}".toByteArray())}.isFailure)
  assertTrue(runCatching{LayoutCodec.decode("""{"schema":99}""".toByteArray())}.isFailure)
 }
}
