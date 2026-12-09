package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class DrawerArrangementTest{
 @Test fun groupsAreExclusiveAndNewAppsUngrouped(){
  val a=DrawerArrangement();a.groups.add(DrawerGroup("Games"));a.groups.add(DrawerGroup("Work"))
  val apps=listOf("a","b","c","d")
  a.setMembers(1,apps,listOf("a","b"));a.setMembers(2,apps,listOf("b","c"))
  assertEquals(listOf("a"),a.keysFor(1,apps));assertEquals(listOf("b","c"),a.keysFor(2,apps));assertEquals(listOf("d","e"),a.keysFor(0,apps+"e"))
  a.setMembers(2,apps,listOf("c"));assertEquals(listOf("b","d"),a.keysFor(0,apps))
 }
 @Test fun customOrderAndGroupDeletion(){
  val a=DrawerArrangement();a.groups.add(DrawerGroup("Work",mutableListOf("a","b")))
  a.setOrder(1,listOf("b","a"));assertEquals(listOf("b","a"),a.keysFor(1,listOf("a","b","c")))
  a.groups.removeAt(1);assertEquals(listOf("a","b","c"),a.keysFor(0,listOf("a","b","c")))
  assertFalse(a.validName("ungrouped"))
 }
 @Test fun randomOrderStaysStableWithinSession(){
  val first=listOf("c","a","b")
  assertEquals(first,DrawerArrangement.sessionOrder(first,listOf("a","b","c")))
  assertEquals(listOf("c","a","d"),DrawerArrangement.sessionOrder(first,listOf("a","c","d")))
 }
}
