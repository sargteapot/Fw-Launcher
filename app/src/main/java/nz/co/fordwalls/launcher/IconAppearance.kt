package nz.co.fordwalls.launcher

internal enum class IconShape(val title:String){
 SQUIRCLE("Squircle"), ORIGINAL("Original"), ROUNDED("Rounded square"), CIRCLE("Circle"), SQUARE("Square"), CUSTOM("Custom corners");
 companion object{
  fun read(value:String?):IconShape=entries.firstOrNull{it.name==value} ?: SQUIRCLE
 }
}
internal data class IconAppearance(val shape:IconShape,val cornerPercent:Int=24,val normalize:Boolean=false){
 val radiusFraction get()=when(shape){
  IconShape.CIRCLE->.5f
  IconShape.ROUNDED->.20f
  IconShape.CUSTOM->cornerPercent.coerceIn(0,50)/100f
  else->0f
 }
 /** Only modestly enlarge small legacy artwork; never stretch or shrink a full icon. */
 fun legacyScale(visibleFraction:Float):Float=
  if(!normalize||shape==IconShape.ORIGINAL||visibleFraction<=0f)1f
  else (.88f/visibleFraction).coerceIn(1f,1.20f)
}
