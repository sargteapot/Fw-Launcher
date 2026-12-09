package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class LauncherReleaseDiscoveryTest {
 private fun release(code:Int,tag:String="v1.0.0",draft:Boolean=false,prerelease:Boolean=false,complete:Boolean=true):String{
  return """{"draft":$draft,"prerelease":$prerelease,"tag_name":"$tag","assets":[{"name":"FW-Launcher-$code.apk","state":"uploaded","size":123}${if(complete) """,{"name":"FW-Launcher-$code.apk.sha256","state":"uploaded","size":84}""" else ""}]}"""
 }
 @Test fun acceptsCompleteStable(){
  assertEquals(LauncherRelease("v1.0.0",100L),LauncherReleaseDiscovery.stable(release(100)))
 }
 @Test fun rejectsExperimentalDraftAndIncomplete(){
  assertNull(LauncherReleaseDiscovery.stable(release(99,"v0.19.0-alpha",prerelease=true)))
  assertNull(LauncherReleaseDiscovery.stable(release(99,"v0.19.0-alpha")))
  assertNull(LauncherReleaseDiscovery.stable(release(100,prerelease=true)))
  assertNull(LauncherReleaseDiscovery.stable(release(100,draft=true)))
  assertNull(LauncherReleaseDiscovery.stable(release(100,complete=false)))
 }
}
