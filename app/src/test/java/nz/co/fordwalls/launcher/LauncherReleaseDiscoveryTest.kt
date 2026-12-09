package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class LauncherReleaseDiscoveryTest{
 private fun release(code:Int,draft:Boolean=false,complete:Boolean=true,alpha:Boolean=true):String{
  val suffix=if(alpha)"-alpha"else ""
  return """{"draft":$draft,"prerelease":$alpha,"tag_name":"v0.$code.0$suffix","assets":[{"name":"FW-Launcher-$code.apk","state":"uploaded","size":123}${if(complete) """,{"name":"FW-Launcher-$code.apk.sha256","state":"uploaded","size":84}""" else ""}]}"""
 }
 @Test fun selectsHighestCodeNotLexicalTag(){
  val result=LauncherReleaseDiscovery.latest(listOf(release(9),release(17),release(18,true),release(19,complete=false),release(20,alpha=false)).joinToString(",","[","]"))
  assertEquals(LauncherRelease("v0.17.0-alpha",17L),result)
 }
 @Test fun noEligibleRelease(){
  assertNull(LauncherReleaseDiscovery.latest("[]"))
  assertNull(LauncherReleaseDiscovery.latest("[${release(99,complete=false)}]"))
 }
}
