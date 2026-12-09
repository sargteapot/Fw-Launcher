package nz.co.fordwalls.launcher
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Non-intercepting editing chrome; the activity owns the edit gesture. */
class WidgetEditOutline(context:Context,color:Int,private val radius:Float,private val cornerRadius:Float=radius):View(context){
 private var box:WidgetBox?=null
 private var horizontal=false
 private var vertical=false
 private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;strokeWidth=radius/3f}
 init{isClickable=false;isFocusable=false;importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}
 fun update(value:WidgetBox?,h:Boolean,v:Boolean){box=value;horizontal=h;vertical=v;invalidate()}
 override fun onDraw(c:Canvas){
  super.onDraw(c)
  val b=box ?: return
  val l=b.x.toFloat();val t=b.y.toFloat();val r=b.right.toFloat();val bot=b.bottom.toFloat()
  val cx=(l+r)/2;val cy=(t+bot)/2
  p.style=Paint.Style.STROKE;c.drawRoundRect(l+1,t+1,r-1,bot-1,cornerRadius,cornerRadius,p)
  p.style=Paint.Style.FILL
  if(horizontal){c.drawCircle(l+radius,cy,radius,p);c.drawCircle(r-radius,cy,radius,p)}
  if(vertical){c.drawCircle(cx,t+radius,radius,p);c.drawCircle(cx,bot-radius,radius,p)}
  if(horizontal&&vertical){for(x in listOf(l+radius,r-radius))for(y in listOf(t+radius,bot-radius))c.drawCircle(x,y,radius,p)}
 }
}
