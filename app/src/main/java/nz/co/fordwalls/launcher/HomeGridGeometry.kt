package nz.co.fordwalls.launcher

data class HomeGridPlan(val rows:Int,val slots:Int,val totalHeight:Int){
 fun rowHeight(index:Int)=totalHeight/rows+if(index<totalHeight%rows)1 else 0
}
object HomeGridGeometry{
 fun plan(viewport:Int,columns:Int,storedSlots:Int,minRow:Int,maxSlots:Int):HomeGridPlan{
  require(columns>0&&minRow>0&&maxSlots>0)
  val capRows=(maxSlots+columns-1)/columns
  val occupiedRows=(storedSlots.coerceIn(0,maxSlots)+columns-1)/columns
  val rows=maxOf(1,occupiedRows,viewport.coerceAtLeast(0)/minRow).coerceAtMost(capRows)
  return HomeGridPlan(rows,minOf(maxSlots,rows*columns),maxOf(viewport,rows*minRow))
 }
}
data class WidgetResizeRange(val min:Int,val max:Int){
 init{require(min<=max)}
 fun clamp(value:Int)=value.coerceIn(min,max)
}
