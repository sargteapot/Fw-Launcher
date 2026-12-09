package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class WidgetPlacementTest{
 @Test fun movingClampsToWorkspace(){
  val b=WidgetBox(20,30,100,80)
  assertEquals(WidgetBox(200,0,100,80),WidgetPlacement.adjust(b,500,-500,0,0,300,400,50,50,300,400))
 }
 @Test fun resizeKeepsOppositeEdgeAndRespectsBounds(){
  val b=WidgetBox(50,50,100,100)
  assertEquals(WidgetBox(0,50,150,100),WidgetPlacement.adjust(b,-90,0,-1,0,300,400,60,60,200,300))
  assertEquals(WidgetBox(50,50,60,60),WidgetPlacement.adjust(b,-90,-90,1,1,300,400,60,60,200,300))
 }
 @Test fun placementRoundTripAndBlankSpace(){
  val b=WidgetBox(50,100,100,100)
  assertEquals(b,WidgetPlacement.place(WidgetPlacement.position(b,300,500),100,100,300,500))
  val initial=WidgetPlacement.initial(100,100,300,500,listOf(WidgetBox(0,0,300,100)),20)
  assertEquals(0L,initial.overlap(WidgetBox(0,0,300,100)))
  assertEquals(1 to 0,WidgetPlacement.grip(b,149,150,20,true,false))
 }
 @Test fun layoutRetainsPositionAndOldDefaults(){
  val old=LayoutSnapshot(LayoutState(),mutableMapOf(),mutableListOf(0 to 42),mutableMapOf(42 to 180),mutableMapOf(42 to 200))
  assertTrue(LayoutCodec.decode(LayoutCodec.encode(old)).widgetPositions.isEmpty())
  val new=old.copy(widgetPositions=mutableMapOf(42 to WidgetPosition(5000,7500)))
  assertEquals(new,LayoutCodec.decode(LayoutCodec.encode(new)))
 }
}
