package nz.co.fordwalls.launcher

data class HomeGridPlan(val rows:Int,val slots:Int,val totalHeight:Int){
 fun rowHeight(index:Int)=totalHeight/rows+if(index<totalHeight%rows)1 else 0
}
object HomeGridGeometry{
 /** Display-only column count: never change the stored linear slot list on rotation. */
 fun responsiveColumns(widthDp:Int,preferred:Int,iconDp:Int,enabled:Boolean):Int{
  val base=preferred.coerceIn(3,7)
  if(!enabled||widthDp<600)return base
  return maxOf(base,widthDp/maxOf(96,iconDp+32)).coerceAtMost(10)
 }
 fun dockWidth(available:Int,slots:Int,maxCell:Int,enabled:Boolean):Int =
  if(enabled)minOf(available,slots*maxCell).coerceAtLeast(1)else available.coerceAtLeast(1)
 fun shadowWidth(sourceWidth:Int,iconWidth:Int,padding:Int):Int = minOf(sourceWidth.coerceAtLeast(1),(iconWidth+padding).coerceAtLeast(1))
 fun plan(viewport:Int,columns:Int,storedSlots:Int,minRow:Int,maxSlots:Int,fixedRows:Int=0):HomeGridPlan{
  require(columns>0&&minRow>0&&maxSlots>0)
  val capRows=(maxSlots+columns-1)/columns
  val occupiedRows=(storedSlots.coerceIn(0,maxSlots)+columns-1)/columns
  val rows=maxOf(1,occupiedRows,if(fixedRows>0)fixedRows else viewport.coerceAtLeast(0)/minRow).coerceAtMost(capRows)
  return HomeGridPlan(rows,minOf(maxSlots,rows*columns),maxOf(viewport,rows*minRow))
 }
}
data class WidgetResizeRange(val min:Int,val max:Int){
 init{require(min<=max)}
 fun clamp(value:Int)=value.coerceIn(min,max)
}
