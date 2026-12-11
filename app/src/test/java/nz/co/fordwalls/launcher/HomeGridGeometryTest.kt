package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class HomeGridGeometryTest{
 @Test fun responsiveGridPreservesPhoneAndAdaptsWideWindows(){
  assertEquals(4,HomeGridGeometry.responsiveColumns(390,4,45,true))
  assertEquals(7,HomeGridGeometry.responsiveColumns(740,4,45,true))
  assertEquals(10,HomeGridGeometry.responsiveColumns(1200,4,45,true))
  assertEquals(4,HomeGridGeometry.responsiveColumns(1200,4,45,false))
  assertEquals(7,HomeGridGeometry.responsiveColumns(600,7,64,true))
  val p=HomeGridGeometry.plan(420,10,35,90,36)
  assertEquals(36,p.slots);assertEquals(4,p.rows)
 }
 @Test fun compactDockAndDragShadow(){
  assertEquals(400,HomeGridGeometry.dockWidth(1200,4,100,true))
  assertEquals(390,HomeGridGeometry.dockWidth(390,4,100,true))
  assertEquals(1200,HomeGridGeometry.dockWidth(1200,4,100,false))
  assertEquals(77,HomeGridGeometry.shadowWidth(290,45,32))
  assertEquals(45,HomeGridGeometry.shadowWidth(45,45,32))
 }
 @Test fun fixedRowsAndColumnsRetainSlotGeometry(){
  val portrait=HomeGridGeometry.plan(900,5,30,44,36,6)
  val landscape=HomeGridGeometry.plan(400,5,30,44,36,6)
  assertEquals(6,portrait.rows);assertEquals(6,landscape.rows)
  assertEquals(30,portrait.slots);assertEquals(30,landscape.slots)
  assertEquals(400,landscape.totalHeight)
  val s=LayoutSnapshot(LayoutState(columns=5,fixedRows=6),mutableMapOf(),mutableListOf(),mutableMapOf())
  assertEquals(6,LayoutCodec.decode(LayoutCodec.encode(s)).state.fixedRows)
  val legacy=org.json.JSONObject(String(LayoutCodec.encode(s))).apply{remove("fixedRows")}
  assertEquals(0,LayoutCodec.decode(legacy.toString().toByteArray()).state.fixedRows)
  assertEquals(7,HomeGridGeometry.plan(400,5,35,44,36,6).rows)
 }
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
