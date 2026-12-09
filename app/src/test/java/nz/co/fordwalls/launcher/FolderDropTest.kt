package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class FolderDropTest{
 @Test fun holdCreatesFolderWithoutDuplicateShortcut(){
  val page=mutableListOf("a","b")
  val folders=mutableMapOf<String,MutableList<String>>()
  assertTrue(FolderDrop.merge("a","b",page,1,page,0,folders))
  assertEquals(listOf("","folder:Folder"),page)
  assertEquals(listOf("b","a"),folders["Folder"])
 }
 @Test fun crossPageAndExistingFolder(){
  val source=mutableListOf("a")
  val dest=mutableListOf("folder:Work")
  val folders=mutableMapOf("Work" to mutableListOf("b"))
  assertTrue(FolderDrop.merge("a","folder:Work",dest,0,source,0,folders))
  assertEquals(listOf(""),source)
  assertEquals(listOf("b","a"),folders["Work"])
  assertFalse(FolderDrop.merge("a","folder:Work",dest,0,null,-1,folders))
 }
 @Test fun drawerAndInvalidTargets(){
  val dest=mutableListOf("b")
  val folders=mutableMapOf<String,MutableList<String>>()
  assertFalse(FolderDrop.canGroup("a","a"))
  assertFalse(FolderDrop.canGroup("folder:Work","b"))
  assertFalse(FolderDrop.ready(false,499))
  assertTrue(FolderDrop.ready(false,500))
  assertTrue(FolderDrop.merge("a","b",dest,0,null,-1,folders))
  assertEquals(listOf("b","a"),folders["Folder"])
 }
}
