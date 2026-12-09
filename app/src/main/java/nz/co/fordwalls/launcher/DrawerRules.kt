package nz.co.fordwalls.launcher

import kotlin.math.abs

object SwipeNavigation {
 /** Dismiss only on a deliberate downward pull which starts and ends at the list top. */
 fun dismissDrawer(dx:Float,dy:Float,threshold:Float,startedAtTop:Boolean,stillAtTop:Boolean):Boolean =
  startedAtTop && stillAtTop && dy>threshold && dy>abs(dx)*1.4f

 /** -1 previous, 1 next, 2 drawer, 0 no action. */
 fun direction(dx:Float,dy:Float,threshold:Float,allowed:Boolean,canScrollDown:Boolean):Int {
  if(!allowed)return 0
  if(abs(dx)>threshold && abs(dx)>abs(dy)*1.4f)return if(dx<0)1 else -1
  if(!canScrollDown && dy< -threshold && abs(dy)>abs(dx)*1.4f)return 2
  return 0
 }
}
object DrawerRules {
 const val RECENT_MS=14L*24*60*60*1000
 fun isRecent(timestamp:Long,now:Long)=timestamp>0 && timestamp<=now && now-timestamp<=RECENT_MS
}
