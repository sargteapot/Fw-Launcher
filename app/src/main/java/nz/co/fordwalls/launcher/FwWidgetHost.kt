package nz.co.fordwalls.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Path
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
 private val clipPath=Path()
 private fun rebuildClip(){
  val radius=WidgetRefreshPolicy.cornerRadius(20f*resources.displayMetrics.density,width,height)
  clipPath.reset()
  clipPath.addRoundRect(RectF(0f,0f,width.toFloat(),height.toFloat()),radius,radius,Path.Direction.CW)
 }
 override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
  super.onSizeChanged(w,h,oldw,oldh);rebuildClip()
 }
 fun setRoundedCorners(enabled:Boolean){
  rounded=enabled;rebuildClip();invalidate()
 }
 override fun draw(canvas:Canvas){
  if(!rounded||width<=0||height<=0){super.draw(canvas);return}
  val saved=canvas.save()
  try{canvas.clipPath(clipPath);super.draw(canvas)}finally{canvas.restoreToCount(saved)}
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
