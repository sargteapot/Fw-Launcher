package nz.co.fordwalls.launcher

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable

/** Rasterise once on the existing icon worker. Native app artwork is never modified on disk. */
internal object IconRenderer{
 fun path(size:Float,appearance:IconAppearance):Path=Path().apply{
  val rect=RectF(0f,0f,size,size)
  when(appearance.shape){
   IconShape.SQUIRCLE->{
    val s=size
    moveTo(.5f*s,0f)
    cubicTo(.94f*s,0f,s,.06f*s,s,.5f*s)
    cubicTo(s,.94f*s,.94f*s,s,.5f*s,s)
    cubicTo(.06f*s,s,0f,.94f*s,0f,.5f*s)
    cubicTo(0f,.06f*s,.06f*s,0f,.5f*s,0f)
    close()
   }
   IconShape.CIRCLE->addCircle(size/2f,size/2f,size/2f,Path.Direction.CW)
   IconShape.ROUNDED,IconShape.CUSTOM->addRoundRect(rect,size*appearance.radiusFraction,size*appearance.radiusFraction,Path.Direction.CW)
   else->addRect(rect,Path.Direction.CW)
  }
 }
 fun render(drawable:Drawable,pixels:Int,appearance:IconAppearance):Bitmap{
  val source=Bitmap.createBitmap(pixels,pixels,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(source)
  val adaptive=drawable as? AdaptiveIconDrawable
  if(adaptive!=null&&appearance.shape!=IconShape.ORIGINAL){
   val inset=(pixels*AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
   for(layer in listOfNotNull(adaptive.background,adaptive.foreground)){
    layer.setBounds(-inset,-inset,pixels+inset,pixels+inset);layer.draw(canvas)
   }
  }else{
   drawable.setBounds(0,0,pixels,pixels);drawable.draw(canvas)
  }
  if(appearance.shape==IconShape.ORIGINAL)return source
  val output=Bitmap.createBitmap(pixels,pixels,Bitmap.Config.ARGB_8888)
  val shader=BitmapShader(source,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)
  if(adaptive==null&&appearance.normalize){
   val colors=IntArray(pixels*pixels)
   source.getPixels(colors,0,pixels,0,0,pixels,pixels)
   var left=pixels;var top=pixels;var right=-1;var bottom=-1
   for(y in 0 until pixels)for(x in 0 until pixels){
    if(Color.alpha(colors[y*pixels+x])>24){left=minOf(left,x);right=maxOf(right,x);top=minOf(top,y);bottom=maxOf(bottom,y)}
   }
   if(right>=left&&bottom>=top){
    val fraction=maxOf(right-left+1,bottom-top+1).toFloat()/pixels
    val scale=appearance.legacyScale(fraction)
    if(scale>1f)shader.setLocalMatrix(Matrix().apply{setScale(scale,scale,pixels/2f,pixels/2f)})
   }
  }
  val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{this.shader=shader}
  Canvas(output).drawPath(path(pixels.toFloat(),appearance),paint)
  return output
 }
}
