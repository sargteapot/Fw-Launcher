package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class DropGeometryTest{
 private val slots=listOf(SlotBounds(10,20,90,100),SlotBounds(100,20,180,100))
 @Test fun exactAndGap(){assertEquals(1,DropGeometry.target(slots,120,50,10));assertEquals(0,DropGeometry.target(slots,94,50,10));assertEquals(1,DropGeometry.target(slots,97,50,10))}
 @Test fun rejectOutside(){assertEquals(-1,DropGeometry.target(slots,200,50,10));assertEquals(-1,DropGeometry.target(slots,94,109,8));assertEquals(-1,DropGeometry.target(emptyList(),50,50,10))}
}
