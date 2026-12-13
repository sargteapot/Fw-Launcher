package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class DockCapacityTest {
 private fun snapshot(state:LayoutState)=LayoutSnapshot(state,mutableMapOf(),mutableListOf(),mutableMapOf())
 @Test fun defaultFiveAndEnforcedCapacity(){
  val s=LayoutState()
  assertEquals(5,s.dockColumns)
  repeat(5){assertTrue(s.add("example.app/.A"+it,true))}
  assertFalse(s.add("example.app/.Overflow",true))
  assertEquals(5,s.dock.size)
  assertTrue(s.add("example.app/.Home"))
 }
 @Test fun resizeNeverDiscardsOccupiedSlots(){
  val s=LayoutState(dock=mutableListOf("a","","","","","b"))
  assertEquals(6,s.dockColumns)
  assertFalse(s.resizeDock(5))
  assertEquals("b",s.dock[5])
  s.dock[5]=""
  assertTrue(s.resizeDock(5))
  assertEquals(5,s.dockColumns)
  assertEquals(5,s.dock.size)
  assertEquals("a",s.dock[0])
  assertTrue(s.resizeDock(7))
  s.locked=true
  assertFalse(s.resizeDock(5))
 }
 @Test fun legacyAndPortableRoundtrip(){
  val s=LayoutState(dock=mutableListOf("example.app/example.app.Main","","","","",""),dockColumns=6)
  val old=JSONObject(String(LayoutCodec.encode(snapshot(s)))).apply{remove("dockColumns")}
  assertEquals(6,LayoutCodec.decode(old.toString().toByteArray()).state.dockColumns)
  assertTrue(s.resizeDock(3))
  val restored=PortableLayout.decode(PortableLayout.encode(snapshot(s))).state
  assertEquals(3,restored.dockColumns)
  assertEquals(s.dock,restored.dock)
  assertEquals(5,LayoutCodec.decode(JSONObject(String(LayoutCodec.encode(snapshot(LayoutState())))).apply{remove("dockColumns")}.toString().toByteArray()).state.dockColumns)
 }
 @Test fun importedNovaDockCapacity(){
  val raw="""{"kind":"home","version":1,"columns":4,"rows":5,"pageCount":1,"defaultPage":0,"dockColumns":6,"items":[]}"""
  val s=NovaImport.home(raw.toByteArray()).layout.state
  assertEquals(6,s.dockColumns)
  assertEquals(6,s.dock.size)
 }
}
