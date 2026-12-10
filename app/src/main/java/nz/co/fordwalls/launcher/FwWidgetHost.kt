package nz.co.fordwalls.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import android.widget.TextView

/** Keep Android's native RemoteViews rendering; surface its fallback/error state. */
class FwWidgetHost(context:Context,hostId:Int):AppWidgetHost(context,hostId){
 override fun onCreateView(context:Context,appWidgetId:Int,appWidget:AppWidgetProviderInfo):AppWidgetHostView=FwWidgetView(context)
}
class FwWidgetView(context:Context):AppWidgetHostView(context){
 var contentRevision=0L
  private set
 private var rounded=true
 private var border=true
 private val clipPath=Path()
 private val surface=RectF()
 private val nextSurface=RectF()
 private val frame=Paint(Paint.ANTI_ALIAS_FLAG).apply{
  style=Paint.Style.STROKE;color=Color.argb(190,128,186,255)
 }
 private var radius=0f
 private fun updateSurface():Boolean{
  // AppWidgetHostView supplies framework padding; the visible RemoteViews root
  // may be inset from the host. Style that root, not the invisible outer bounds.
  val child=getChildAt(0)
  if(child==null||child.width<=0||child.height<=0)return false
  nextSurface.set(maxOf(0,child.left).toFloat(),maxOf(0,child.top).toFloat(),
   minOf(width,child.right).toFloat(),minOf(height,child.bottom).toFloat())
  if(nextSurface.isEmpty)return false
  if(surface!=nextSurface){
   surface.set(nextSurface)
   radius=WidgetRefreshPolicy.cornerRadius(18f*resources.displayMetrics.density,surface.width().toInt(),surface.height().toInt())
   clipPath.reset();clipPath.addRoundRect(surface,radius,radius,Path.Direction.CW)
  }
  return true
 }
 fun setAppearance(roundedCorners:Boolean,showBorder:Boolean){
  rounded=roundedCorners;border=showBorder;surface.setEmpty();invalidate()
 }
 override fun dispatchDraw(canvas:Canvas){
  if(!rounded||!updateSurface()){super.dispatchDraw(canvas);return}
  val saved=canvas.save()
  try{canvas.clipPath(clipPath);super.dispatchDraw(canvas)}finally{canvas.restoreToCount(saved)}
  if(!border)return
  // Inset the thin accent so the entire stroke stays inside the widget bounds.
  val stroke=1.5f*resources.displayMetrics.density
  frame.strokeWidth=stroke
  nextSurface.set(surface);nextSurface.inset(stroke/2f,stroke/2f)
  if(!nextSurface.isEmpty)canvas.drawRoundRect(nextSurface,(radius-stroke/2f).coerceAtLeast(0f),(radius-stroke/2f).coerceAtLeast(0f),frame)
 }
 var status:String="Waiting for widget content"
  private set
 override fun updateAppWidget(remoteViews:RemoteViews?){
  status=if(remoteViews==null)"Provider default layout; waiting for live content" else "Provider supplied widget content"
  super.updateAppWidget(remoteViews)
  if(remoteViews!=null)contentRevision++
 }
 override fun getDefaultView():View{
  status="Provider default layout; waiting for live content"
  return super.getDefaultView()
 }
 override fun getErrorView():View{
  status="Android could not render this widget"
  return TextView(context).apply{
   text="Widget unavailable\nHold to edit or refresh in Manage widgets"
   setTextColor(Color.rgb(243,245,248));setBackgroundColor(Color.rgb(23,36,49))
   gravity=Gravity.CENTER;textSize=12f;maxLines=3
  }
 }
}
