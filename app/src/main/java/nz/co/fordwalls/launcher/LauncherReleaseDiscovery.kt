package nz.co.fordwalls.launcher

import org.json.JSONArray

data class LauncherRelease(val tag:String,val code:Long)
object LauncherReleaseDiscovery {
 private val tagPattern=Regex("v[0-9]+\\.[0-9]+\\.[0-9]+-alpha(\\.[0-9]+)?")
 private val apkPattern=Regex("FW-Launcher-([1-9][0-9]*)\\.apk")
 fun latest(json:String):LauncherRelease?{
  val releases=JSONArray(json)
  var latest:LauncherRelease?=null
  for(i in 0 until releases.length()){
   val r=releases.getJSONObject(i)
   if(r.optBoolean("draft",true)||!r.optBoolean("prerelease",false))continue
   val tag=r.optString("tag_name")
   if(!tagPattern.matches(tag))continue
   val assets=r.optJSONArray("assets") ?: continue
   val names=(0 until assets.length()).mapNotNull{j->
    val a=assets.optJSONObject(j) ?: return@mapNotNull null
    if(a.optString("state")!="uploaded"||a.optLong("size",0)<=0)return@mapNotNull null
    a.optString("name")
   }
   val apks=names.filter{apkPattern.matches(it)}
   if(apks.size!=1||apks.single()+".sha256" !in names)continue
   val code=apkPattern.matchEntire(apks.single())?.groupValues?.get(1)?.toLongOrNull() ?: continue
   if(code>Int.MAX_VALUE)continue
   if(code>(latest?.code ?: 0L))latest=LauncherRelease(tag,code)
  }
  return latest
 }
}
