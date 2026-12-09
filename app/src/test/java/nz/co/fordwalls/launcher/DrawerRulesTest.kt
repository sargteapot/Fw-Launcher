package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class DrawerRulesTest {
 @Test fun recentBoundaries(){val n=DrawerRules.RECENT_MS*3;assertTrue(DrawerRules.isRecent(n-DrawerRules.RECENT_MS,n));assertFalse(DrawerRules.isRecent(n-DrawerRules.RECENT_MS-1,n));assertFalse(DrawerRules.isRecent(n+1,n));assertFalse(DrawerRules.isRecent(0,n))}
 @Test fun swipeNavigation(){assertEquals(1,SwipeNavigation.direction(-120f,10f,50f,true,false));assertEquals(-1,SwipeNavigation.direction(120f,0f,50f,true,false));assertEquals(2,SwipeNavigation.direction(0f,-120f,50f,true,false));assertEquals(0,SwipeNavigation.direction(0f,-120f,50f,true,true));assertEquals(0,SwipeNavigation.direction(120f,10f,50f,false,false));assertEquals(0,SwipeNavigation.direction(100f,90f,50f,true,false))}
}
