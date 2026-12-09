package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class HomeGridGeometryTest{
 @Test fun tallWorkspaceUsesMoreThanFiveRows(){
  val p=HomeGridGeometry.plan(675,4,0,90,36)
  assertEquals(7,p.rows);assertEquals(28,p.slots)
  assertEquals(675,(0 until p.rows).sumOf{p.rowHeight(it)})
  assertTrue((0 until p.rows).all{p.rowHeight(it)>=90})
 }
 @Test fun smallWorkspaceRetainsStoredSlots(){
  val p=HomeGridGeometry.plan(300,4,29,90,36)
  assertEquals(8,p.rows);assertEquals(32,p.slots);assertEquals(720,p.totalHeight)
 }
 @Test fun narrowLandscapeAndCapacity(){
  assertEquals(1,HomeGridGeometry.plan(50,4,0,90,36).rows)
  val p=HomeGridGeometry.plan(2000,7,35,90,36)
  assertEquals(6,p.rows);assertEquals(36,p.slots);assertEquals(2000,(0 until p.rows).sumOf{p.rowHeight(it)})
 }
 @Test fun resizeRangesAndWidthPersistence(){
  val range=WidgetResizeRange(100,300)
  assertEquals(100,range.clamp(50));assertEquals(300,range.clamp(400))
  val old=LayoutSnapshot(LayoutState(),mutableMapOf(),mutableListOf(0 to 42),mutableMapOf(42 to 180))
  assertEquals(emptyMap<Int,Int>(),LayoutCodec.decode(LayoutCodec.encode(old)).widgetWidths)
  val sized=old.copy(widgetWidths=mutableMapOf(42 to 210))
  assertEquals(sized,LayoutCodec.decode(LayoutCodec.encode(sized)))
 }
}
