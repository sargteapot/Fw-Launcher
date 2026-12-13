package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class StableLayoutRegressionTest {
 @Test fun novaSmartHomeResetAndPortableRestoreKeepExistingArrangement(){
  val nova="""{"kind":"home","version":1,"columns":5,"rows":6,"pageCount":2,"defaultPage":1,"dockColumns":6,"items":[{"placement":{"kind":"desktop","page":1,"x":0,"y":0},"content":{"kind":"folder","title":"Example","apps":[{"component":"example.member/.Main"}]}},{"placement":{"kind":"dock","page":0,"column":5},"content":{"kind":"app","app":{"component":"example.dock/.Main"}}}]}"""
  val original=NovaImport.home(nova.toByteArray()).layout
  val before=PortableLayout.decode(PortableLayout.encode(original))
  val target=requireNotNull(SmartHome.target(original))
  assertEquals(2,target)
  assertTrue(SmartHome.apply(original,target,listOf("example.frequent/example.frequent.Main")))
  assertEquals(before.state.pages[1],original.state.pages[1])
  assertEquals(before.state.dock,original.state.dock)
  assertEquals(6,original.state.dockColumns)
  assertTrue(LayoutHousekeeping.movePage(original,2,0))
  assertEquals(0,original.state.smartPage)
  val exported=PortableLayout.decode(PortableLayout.encode(original))
  assertEquals(original,exported)
  val undo=LayoutCodec.decode(LayoutReset.shortcutBackup(original))
  val reset=LayoutReset.empty(original)
  assertTrue(LayoutReset.isEmpty(reset))
  assertEquals(6,reset.state.dockColumns)
  assertEquals(6,reset.state.fixedRows)
  assertEquals(exported,undo)
  assertEquals(0,undo.state.smartPage)
  assertTrue(undo.widgets.isEmpty())
  val old=JSONObject(String(LayoutCodec.encode(before))).apply{remove("smartPage");remove("dockColumns");remove("fixedRows")}
  val restored=LayoutCodec.decode(old.toString().toByteArray())
  assertEquals(before.state.pages,restored.state.pages)
  assertEquals(before.state.dock,restored.state.dock)
  assertEquals(6,restored.state.dockColumns)
  assertEquals(-1,restored.state.smartPage)
 }
}
