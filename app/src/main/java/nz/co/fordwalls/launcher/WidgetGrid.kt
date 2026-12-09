package nz.co.fordwalls.launcher

import kotlin.math.abs

/** Actual workspace cell boundaries, including remainder pixels in uneven rows. */
internal class WidgetGrid(width:Int,columns:Int,plan:HomeGridPlan){
 val xEdges=List(columns+1){it*width/columns}
 val yEdges=buildList{add(0);for(i in 0 until plan.rows)add(last()+plan.rowHeight(i))}
 private fun axis(edges:List<Int>,start:Int,size:Int,min:Int,max:Int,anchor:Int=0,originalStart:Int=start,originalEnd:Int=start+size,span:Int?=null):Pair<Int,Int>{
  var best:Pair<Int,Int>?=null;var score=Long.MAX_VALUE
  for(i in 0 until edges.lastIndex)for(j in i+1..edges.lastIndex){
   val a=edges[i];val b=edges[j];val length=b-a
   if(length !in min..max||span!=null&&j-i!=span)continue
   if(anchor<0&&b!=originalEnd||anchor>0&&a!=originalStart)continue
   val cost=abs(a.toLong()-start)+abs(b.toLong()-(start+size))
   if(cost<score){score=cost;best=a to length}
  }
  // Providers whose constraints cannot fit whole cells retain a valid unsnapped axis.
  if(best!=null)return best
  if(anchor!=0)return originalStart to (originalEnd-originalStart)
  val length=size.coerceIn(min,max)
  val a=edges.filter{it+length<=edges.last()}.minByOrNull{abs(it-start)} ?: 0
  return a to length
 }
 fun snap(box:WidgetBox,minW:Int,minH:Int,maxW:Int,maxH:Int):WidgetBox{
  val (x,w)=axis(xEdges,box.x,box.width,minW,maxW)
  val (y,h)=axis(yEdges,box.y,box.height,minH,maxH)
  return WidgetBox(x,y,w,h)
 }
 fun initial(box:WidgetBox,minW:Int,minH:Int,maxW:Int,maxH:Int,avoid:List<WidgetBox>):WidgetBox{
  val sized=snap(box,minW,minH,maxW,maxH)
  var best=sized;var score=Long.MAX_VALUE
  val xs=xEdges.indexOf(sized.right)-xEdges.indexOf(sized.x)
  val ys=yEdges.indexOf(sized.bottom)-yEdges.indexOf(sized.y)
  for(i in 0 until xEdges.lastIndex)for(j in 0 until yEdges.lastIndex){
   val x=xEdges[i];val y=yEdges[j]
   val w=if(xs>0&&i+xs<xEdges.size)xEdges[i+xs]-x else sized.width
   val h=if(ys>0&&j+ys<yEdges.size)yEdges[j+ys]-y else sized.height
   if(x+w>xEdges.last()||y+h>yEdges.last()||w !in minW..maxW||h !in minH..maxH)continue
   val candidate=WidgetBox(x,y,w,h)
   val overlap=avoid.sumOf{candidate.overlap(it)}
   if(overlap<score){best=candidate;score=overlap}
  }
  return best
 }
 fun adjust(original:WidgetBox,target:WidgetBox,gx:Int,gy:Int,minW:Int,minH:Int,maxW:Int,maxH:Int):WidgetBox{
  val moving=gx==0&&gy==0
  fun span(edges:List<Int>,a:Int,b:Int):Int?{
   val i=edges.indexOf(a);val j=edges.indexOf(b)
   return if(i>=0&&j>i)j-i else null
  }
  val (x,w)=if(moving)axis(xEdges,target.x,original.width,minW,maxW,span=span(xEdges,original.x,original.right))
   else if(gx==0)original.x to original.width
   else axis(xEdges,target.x,target.width,minW,maxW,gx,original.x,original.right)
  val (y,h)=if(moving)axis(yEdges,target.y,original.height,minH,maxH,span=span(yEdges,original.y,original.bottom))
   else if(gy==0)original.y to original.height
   else axis(yEdges,target.y,target.height,minH,maxH,gy,original.y,original.bottom)
  return WidgetBox(x,y,w,h)
 }
}
