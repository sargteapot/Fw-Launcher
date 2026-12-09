package nz.co.fordwalls.launcher
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Lightweight local line icons; no font or network dependencies. */
class FwGlyph(context:Context,private val kind:String,private val tint:Int):View(context){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint;style=Paint.Style.STROKE;strokeWidth=1.8f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
 override fun onDraw(c:Canvas){
  super.onDraw(c)
  val availableW=(width-paddingLeft-paddingRight).coerceAtLeast(1)
  val availableH=(height-paddingTop-paddingBottom).coerceAtLeast(1)
  val side=minOf(availableW,availableH).toFloat()
  c.save();c.translate(paddingLeft+(availableW-side)/2,paddingTop+(availableH-side)/2);c.scale(side/24f,side/24f)
  fun line(x:Float,y:Float,x2:Float,y2:Float)=c.drawLine(x,y,x2,y2,p)
  fun rect(l:Float,t:Float,r:Float,b:Float)=c.drawRoundRect(l,t,r,b,2f,2f,p)
  fun path(vararg xy:Float){val q=Path();q.moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)q.lineTo(xy[i],xy[i+1]);c.drawPath(q,p)}
  when(kind){
   "home"->{path(3f,11f,12f,3f,21f,11f);path(5f,10f,5f,21f,10f,21f,10f,15f,14f,15f,14f,21f,19f,21f,19f,10f)}
   "wallpaper"->{rect(3f,3f,21f,21f);c.drawCircle(8f,8f,2f,p);path(4f,18f,10f,12f,14f,16f,17f,13f,20f,16f)}
   "widgets"->{rect(3f,3f,10f,10f);rect(14f,3f,21f,10f);rect(3f,14f,10f,21f);rect(14f,14f,21f,21f)}
   "apps"->{for(y in 0..2)for(x in 0..2)c.drawCircle(5f+x*7,5f+y*7,1.5f,p)}
   "settings"->{c.drawCircle(12f,12f,6f,p);c.drawCircle(12f,12f,2.3f,p);for(i in 0..7){val a=i*Math.PI/4;line((12+6*kotlin.math.cos(a)).toFloat(),(12+6*kotlin.math.sin(a)).toFloat(),(12+9*kotlin.math.cos(a)).toFloat(),(12+9*kotlin.math.sin(a)).toFloat())}}
   "plus"->{rect(3f,3f,21f,21f);line(7f,12f,17f,12f);line(12f,7f,12f,17f)}
   "lock","unlock"->{rect(5f,10f,19f,21f);if(kind=="lock")c.drawArc(8f,3f,16f,13f,180f,180f,false,p)else c.drawArc(11f,3f,19f,13f,180f,180f,false,p);c.drawCircle(12f,15f,1f,p);line(12f,16f,12f,18f)}
   "sort"->{line(4f,6f,16f,6f);line(4f,12f,13f,12f);line(4f,18f,10f,18f);line(20f,4f,20f,19f);path(17f,16f,20f,19f,23f,16f)}
   "folder"->{path(3f,8f,3f,5f,10f,5f,13f,8f,21f,8f,21f,20f,3f,20f,3f,8f)}
   "chart"->{line(4f,20f,21f,20f);line(7f,17f,7f,12f);line(12f,17f,12f,8f);line(17f,17f,17f,4f)}
   "shuffle"->{path(3f,6f,7f,6f,17f,18f,21f,18f);path(17f,14f,21f,18f,17f,22f);path(3f,18f,7f,18f,10f,14f);path(14f,9f,17f,6f,21f,6f);path(17f,2f,21f,6f,17f,10f)}
   "check"->path(4f,12f,9f,17f,20f,6f)
   "resize"->{rect(5f,5f,19f,19f);path(8f,16f,16f,8f);path(12f,8f,16f,8f,16f,12f);path(8f,12f,8f,16f,12f,16f)}
   "clock","history"->{c.drawCircle(12f,12f,9f,p);path(12f,6f,12f,12f,16f,14f)}
   "refresh"->{c.drawArc(4f,4f,20f,20f,40f,270f,false,p);path(15f,4f,20f,4f,20f,9f)}
   "trash"->{line(3f,6f,21f,6f);path(9f,6f,9f,3f,15f,3f,15f,6f);path(5f,6f,6f,21f,18f,21f,19f,6f);line(10f,10f,10f,17f);line(14f,10f,14f,17f)}
   "remove"->{c.drawCircle(12f,12f,9f,p);line(7f,12f,17f,12f)}
   "info"->{c.drawCircle(12f,12f,9f,p);line(12f,10f,12f,17f);c.drawCircle(12f,7f,.7f,p)}
   else->path(9f,6f,15f,12f,9f,18f)
  }
  c.restore()
 }
}
