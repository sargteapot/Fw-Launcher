package nz.co.fordwalls.launcher
data class SlotBounds(val left:Int,val top:Int,val right:Int,val bottom:Int)
object DropGeometry{
 fun target(slots:List<SlotBounds>,x:Int,y:Int,slop:Int):Int{
  val direct=slots.indexOfFirst{x>=it.left&&x<it.right&&y>=it.top&&y<it.bottom}
  if(direct>=0)return direct
  var best=-1;var score=Long.MAX_VALUE
  slots.forEachIndexed{i,r->
   val dx=maxOf(r.left-x,0,x-r.right);val dy=maxOf(r.top-y,0,y-r.bottom)
   if(dx<=slop&&dy<=slop){
    val distance=dx.toLong()*dx+dy.toLong()*dy
    if(distance<=slop.toLong()*slop&&distance<score){score=distance;best=i}
   }
  }
  return best
 }
}
