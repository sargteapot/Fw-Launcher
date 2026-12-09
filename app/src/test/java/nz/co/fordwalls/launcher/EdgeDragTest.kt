package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class EdgeDragTest{
 @Test fun edgesAndCenter(){
  assertEquals(-1,EdgeDrag.direction(10f,300,30))
  assertEquals(1,EdgeDrag.direction(290f,300,30))
  assertEquals(0,EdgeDrag.direction(150f,300,30))
  assertEquals(0,EdgeDrag.direction(-1f,300,30))
 }
 @Test fun existingPagesBeforePreview(){
  assertEquals(EdgePage(1,0),EdgeDrag.next(0,3,0,1,12))
  assertEquals(EdgePage(3,1),EdgeDrag.next(2,3,0,1,12))
  assertEquals(EdgePage(3,-1),EdgeDrag.next(0,3,0,-1,12))
 }
 @Test fun provisionalPageDoesNotMultiply(){
  assertNull(EdgeDrag.next(3,3,1,1,12))
  assertEquals(EdgePage(2,0),EdgeDrag.next(3,3,1,-1,12))
  assertEquals(EdgePage(0,0),EdgeDrag.next(3,3,-1,1,12))
  assertNull(EdgeDrag.next(11,12,0,1,12))
 }
}
