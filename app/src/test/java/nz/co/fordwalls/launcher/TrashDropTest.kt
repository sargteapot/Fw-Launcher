package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class TrashDropTest{
 @Test fun deliberateReleaseOnly(){
  assertFalse(TrashDrop.confirmed(true,true,false,599L))
  assertTrue(TrashDrop.confirmed(true,true,false,600L))
  assertTrue(TrashDrop.confirmed(true,true,true,600L))
  assertFalse(TrashDrop.confirmed(false,true,true,900L))
  assertFalse(TrashDrop.confirmed(true,false,true,900L))
 }
}
