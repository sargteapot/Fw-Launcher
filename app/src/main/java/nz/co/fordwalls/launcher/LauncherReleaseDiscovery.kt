package nz.co.fordwalls.launcher

import org.json.JSONObject

data class LauncherRelease(val tag:String,val code:Long)
object LauncherReleaseDiscovery {
 private val tagPattern=Regex("v[0-9]+\\.[0-9]+\\.[0-9]+")
 private val apkPattern=Regex("FW-Launcher-([1-9][0-9]*)\\.apk")
 fun stable(json:String):LauncherRelease?{
  val r=JSONObject(json)
  if(r.optBoolean("draft",true)||r.optBoolean("prerelease",true))return null
  val tag=r.optString("tag_name")
  if(!tagPattern.matches(tag))return null
  val assets=r.optJSONArray("assets") ?: return null
  val names=(0 until assets.length()).mapNotNull{j->
   val a=assets.optJSONObject(j) ?: return@mapNotNull null
   if(a.optString("state")!="uploaded"||a.optLong("size",0)<=0)return@mapNotNull null
   a.optString("name")
  }
  val apks=names.filter{apkPattern.matches(it)}
  if(apks.size!=1||apks.single()+".sha256" !in names)return null
  val code=apkPattern.matchEntire(apks.single())?.groupValues?.get(1)?.toLongOrNull() ?: return null
  if(code>Int.MAX_VALUE)return null
  return LauncherRelease(tag,code)
 }
}
