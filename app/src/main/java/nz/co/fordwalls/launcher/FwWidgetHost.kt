package nz.co.fordwalls.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import android.widget.TextView

/** Keep Android's native RemoteViews rendering; surface its fallback/error state. */
class FwWidgetHost(context:Context,hostId:Int):AppWidgetHost(context,hostId){
 override fun onCreateView(context:Context,appWidgetId:Int,appWidget:AppWidgetProviderInfo):AppWidgetHostView=FwWidgetView(context)
}
class FwWidgetView(context:Context):AppWidgetHostView(context){
 var status:String="Waiting for widget content"
  private set
 override fun updateAppWidget(remoteViews:RemoteViews?){
  status=if(remoteViews==null)"Provider default layout; waiting for live content" else "Provider supplied widget content"
  super.updateAppWidget(remoteViews)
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
