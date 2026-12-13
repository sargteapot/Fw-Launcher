package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class HomeShortcutTest {
 private fun snap(s:LayoutState=LayoutState())=LayoutSnapshot(s,mutableMapOf(),mutableListOf(),mutableMapOf())
 @Test fun dataRoundTripAndStrictWebScheme(){
  val pin=requireNotNull(HomeShortcut.pinned("example.browser","https://example.org/path?x=1","Example"))
  assertEquals("https://example.org/path?x=1",HomeShortcut.parse(pin)?.target)
  val web=requireNotNull(HomeShortcut.web("https://example.org/path?q=test","Example page"))
  assertEquals("Example page",HomeShortcut.parse(web)?.title)
  assertNull(HomeShortcut.web("intent://example.org","Bad"))
  assertNull(HomeShortcut.web("javascript:alert(1)","Bad"))
  assertNull(HomeShortcut.web("file:///private","Bad"))
  assertNull(HomeShortcut.web("https://user@example.org","Bad"))
  assertNull(HomeShortcut.parse("pin:invalid"))
  assertNull(HomeShortcut.pinned("bad/package","id","Bad"))
 }
 @Test fun placementProtectsWidgetsSmartHomeAndDuplicateIds(){
  val s=snap(LayoutState(pages=mutableListOf(mutableListOf("example.app/.Main"),mutableListOf()),smartPage=0))
  s.widgets.add(1 to 42)
  val key=requireNotNull(HomeShortcut.pinned("example.browser","id","Website"))
  assertTrue(HomeShortcut.place(s,key));assertEquals(2,s.state.page)
  assertEquals(listOf(key),s.state.pages[2])
  assertFalse(HomeShortcut.place(s,requireNotNull(HomeShortcut.pinned("example.browser","id","Renamed"))))
  assertEquals(listOf("example.app/.Main"),s.state.pages[0])
  s.state.locked=true
  assertFalse(HomeShortcut.place(s,requireNotNull(HomeShortcut.web("https://example.org","Test"))))
 }
 @Test fun portableAndResetUndoPreserveLinkData(){
  val s=snap()
  val key=requireNotNull(HomeShortcut.web("https://example.org","Test"))
  val pin=requireNotNull(HomeShortcut.pinned("example.browser","test","Pinned"))
  s.state.pages[0].addAll(listOf(key,"folder:Links"))
  s.folders["Links"]=mutableListOf(pin)
  assertEquals(s,PortableLayout.decode(PortableLayout.encode(s)))
  assertEquals(s,PortableLayout.resolve(s,setOf("example.browser/.Main")).first)
  assertEquals(s,LayoutCodec.decode(LayoutReset.shortcutBackup(s)))
  assertTrue(LayoutReset.isEmpty(LayoutReset.empty(s)))
  s.state.smartPage=0
  assertNull(SmartHome.target(s))
 }
}
