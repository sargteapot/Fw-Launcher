package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class TileMetricsTest{
 @Test fun reservesBothLinesAndPadding(){
  val m=TileMetrics(45,16,4,4,3,3)
  assertEquals(38,m.labelHeight)
  assertEquals(91,m.height)
 }
 @Test fun largerIconsAndScaledFontsIncreaseHeight(){
  val small=TileMetrics(36,16,4,4,3,3)
  val large=TileMetrics(64,29,4,4,3,3)
  assertEquals(28+26,large.height-small.height)
  assertEquals(48,large.fitIcon(48))
  assertEquals(64,large.fitIcon(90))
  assertEquals(1,large.fitIcon(0))
 }
}
