package nz.co.fordwalls.launcher

data class WidgetPosition(val x:Int,val y:Int)
data class WidgetBox(val x:Int,val y:Int,val width:Int,val height:Int){
 val right get()=x+width
 val bottom get()=y+height
 fun contains(px:Int,py:Int,margin:Int=0)=px>=x-margin&&px<=right+margin&&py>=y-margin&&py<=bottom+margin
 fun overlap(other:WidgetBox):Long=maxOf(0,minOf(right,other.right)-maxOf(x,other.x)).toLong()*maxOf(0,minOf(bottom,other.bottom)-maxOf(y,other.y))
}
object WidgetPlacement{
 private const val SCALE=10000
 fun place(pos:WidgetPosition,width:Int,height:Int,areaW:Int,areaH:Int):WidgetBox{
  val w=width.coerceIn(1,areaW.coerceAtLeast(1));val h=height.coerceIn(1,areaH.coerceAtLeast(1))
  return WidgetBox(((areaW-w).coerceAtLeast(0).toLong()*pos.x.coerceIn(0,SCALE)/SCALE).toInt(),((areaH-h).coerceAtLeast(0).toLong()*pos.y.coerceIn(0,SCALE)/SCALE).toInt(),w,h)
 }
 fun position(box:WidgetBox,areaW:Int,areaH:Int):WidgetPosition{
  fun fraction(p:Int,range:Int)=if(range<=0)0 else ((p.coerceIn(0,range).toLong()*SCALE+range/2)/range).toInt()
  return WidgetPosition(fraction(box.x,areaW-box.width),fraction(box.y,areaH-box.height))
 }
 fun initial(width:Int,height:Int,areaW:Int,areaH:Int,avoid:List<WidgetBox>,step:Int):WidgetBox{
  val w=width.coerceIn(1,areaW.coerceAtLeast(1));val h=height.coerceIn(1,areaH.coerceAtLeast(1))
  val maxX=(areaW-w).coerceAtLeast(0);val maxY=(areaH-h).coerceAtLeast(0)
  val xs=((0..maxX step step.coerceAtLeast(1)).toList()+maxX+avoid.map{it.right.coerceIn(0,maxX)}).distinct().sorted()
  val ys=((0..maxY step step.coerceAtLeast(1)).toList()+maxY+avoid.map{it.bottom.coerceIn(0,maxY)}).distinct().sorted()
  var best=WidgetBox(0,0,w,h);var score=Long.MAX_VALUE
  for(y in ys)for(x in xs){
   val box=WidgetBox(x,y,w,h);val overlap=avoid.sumOf{box.overlap(it)}
   if(overlap==0L)return box
   if(overlap<score){score=overlap;best=box}
  }
  return best
 }
 fun grip(box:WidgetBox,x:Int,y:Int,zone:Int,horizontal:Boolean,vertical:Boolean):Pair<Int,Int>{
  val zx=zone.coerceAtMost(box.width/3);val zy=zone.coerceAtMost(box.height/3)
  val gx=if(!horizontal)0 else if(x<=box.x+zx)-1 else if(x>=box.right-zx)1 else 0
  val gy=if(!vertical)0 else if(y<=box.y+zy)-1 else if(y>=box.bottom-zy)1 else 0
  return gx to gy
 }
 fun adjust(box:WidgetBox,dx:Int,dy:Int,gx:Int,gy:Int,areaW:Int,areaH:Int,minW:Int,minH:Int,maxW:Int,maxH:Int):WidgetBox{
  if(gx==0&&gy==0)return box.copy(x=(box.x+dx).coerceIn(0,(areaW-box.width).coerceAtLeast(0)),y=(box.y+dy).coerceIn(0,(areaH-box.height).coerceAtLeast(0)))
  fun axis(start:Int,size:Int,delta:Int,grip:Int,area:Int,min:Int,max:Int):Pair<Int,Int>{
   if(grip==0)return start to size
   val end=start+size
   val space=(if(grip<0)end else area-start).coerceAtLeast(1)
   val upper=max.coerceIn(1,space)
   val lower=min.coerceIn(1,upper)
   val newSize=(size+delta*grip).coerceIn(lower,upper)
   return (if(grip<0)end-newSize else start) to newSize
  }
  val (x,w)=axis(box.x,box.width,dx,gx,areaW,minW,maxW)
  val (y,h)=axis(box.y,box.height,dy,gy,areaH,minH,maxH)
  return WidgetBox(x,y,w,h)
 }
}
