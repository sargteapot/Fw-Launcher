package nz.co.fordwalls.launcher

internal object WidgetRefreshPolicy {
 fun shouldRetry(visible:Boolean,sameSize:Boolean,reportedRevision:Long,currentRevision:Long):Boolean =
  visible&&sameSize&&reportedRevision==currentRevision
 fun shouldReconnect(visible:Boolean,editing:Boolean,closing:Boolean):Boolean = visible&&!editing&&!closing
 fun cornerRadius(requested:Float,width:Int,height:Int):Float =
  minOf(requested.coerceAtLeast(0f),minOf(width,height).coerceAtLeast(0)/2f)
}
