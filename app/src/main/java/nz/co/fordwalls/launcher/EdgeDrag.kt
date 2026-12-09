package nz.co.fordwalls.launcher

/** Edge drag does not wrap. One temporary page can exist, always stored at the end
 * until the user commits the drop. A left preview is moved to the front at commit.
 */
data class EdgePage(val page:Int,val previewSide:Int)
object EdgeDrag{
 fun direction(x:Float,width:Int,zone:Int):Int {
  if(width<=0||x<0||x>width)return 0
  val band=zone.coerceIn(0,width/3)
  return when{ x<=band->-1;x>=width-band->1;else->0 }
 }
 fun next(page:Int,count:Int,previewSide:Int,side:Int,limit:Int):EdgePage?{
  if(count<1||side !in listOf(-1,1))return null
  if(previewSide!=0){
   if(side==previewSide)return null
   return EdgePage(if(previewSide<0)0 else count-1,0)
  }
  val next=page+side
  if(next in 0 until count)return EdgePage(next,0)
  return if(count<limit)EdgePage(count,side)else null
 }
}
