package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class WidgetGridTest {
 private val grid=WidgetGrid(401,4,HomeGridPlan(5,20,503))
 @Test fun edgesMatchActualIconGrid(){
  assertEquals(listOf(0,100,200,300,401),grid.xEdges)
  assertEquals(listOf(0,101,202,303,403,503),grid.yEdges)
  assertEquals(WidgetBox(100,202,200,201),grid.snap(WidgetBox(97,199,205,206),1,1,401,503))
 }
 @Test fun resizeAnchorsOppositeEdgeAndPreservesOtherAxis(){
  val original=WidgetBox(100,101,100,101)
  assertEquals(WidgetBox(100,101,300,101).copy(width=301),grid.adjust(original,WidgetBox(100,101,295,101),1,0,1,1,401,503))
  assertEquals(WidgetBox(0,101,200,101),grid.adjust(original,WidgetBox(4,101,196,101),-1,0,1,1,401,503))
 }
 @Test fun movingPreservesCellSpan(){
  val original=WidgetBox(0,0,200,202)
  assertEquals(WidgetBox(200,303,201,200),grid.adjust(original,WidgetBox(199,300,200,202),0,0,1,1,401,503))
 }
 @Test fun providerBoundsAreRespectedAndImpossibleSpanFallsBack(){
  val original=WidgetBox(100,101,100,101)
  assertEquals(original,grid.adjust(original,WidgetBox(100,101,290,101),1,0,90,90,150,150))
  val box=grid.snap(WidgetBox(96,100,65,101),60,90,70,150)
  assertEquals(65,box.width);assertEquals(100,box.x)
 }
 @Test fun initialPlacementAvoidsOccupiedCell(){
  val box=grid.initial(WidgetBox(0,0,100,101),1,1,401,503,listOf(WidgetBox(0,0,100,101)))
  assertEquals(0L,box.overlap(WidgetBox(0,0,100,101)))
 }
}
