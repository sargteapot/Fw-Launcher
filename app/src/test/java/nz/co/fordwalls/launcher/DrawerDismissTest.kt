package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class DrawerDismissTest{
 @Test fun deliberateDownwardSwipeAtTopCloses(){
  assertTrue(SwipeNavigation.dismissDrawer(12f,100f,55f,true,true))
 }
 @Test fun normalScrollingAndOtherGesturesDoNotClose(){
  assertFalse(SwipeNavigation.dismissDrawer(0f,100f,55f,false,true))
  assertFalse(SwipeNavigation.dismissDrawer(0f,100f,55f,true,false))
  assertFalse(SwipeNavigation.dismissDrawer(80f,100f,55f,true,true))
  assertFalse(SwipeNavigation.dismissDrawer(0f,-100f,55f,true,true))
  assertFalse(SwipeNavigation.dismissDrawer(0f,20f,55f,true,true))
 }
}
