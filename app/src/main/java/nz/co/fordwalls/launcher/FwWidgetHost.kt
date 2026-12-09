package nz.co.fordwalls.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.view.ViewOutlineProvider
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
 private val roundedOutline=object:ViewOutlineProvider(){
  override fun getOutline(view:View,outline:Outline){
   val radius=WidgetRefreshPolicy.cornerRadius(16f*view.resources.displayMetrics.density,view.width,view.height)
   outline.setRoundRect(0,0,view.width,view.height,radius)
  }
 }
 fun setRoundedCorners(enabled:Boolean){
  if(enabled){outlineProvider=roundedOutline;clipToOutline=true}
  else {clipToOutline=false;outlineProvider=ViewOutlineProvider.BACKGROUND}
  invalidateOutline()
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
