package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class LayoutStateTest {
 @Test fun wrapsPages() { val s=LayoutState(); s.pages.add(mutableListOf()); s.next(-1); assertEquals(1,s.page); s.next(1); assertEquals(0,s.page) }
 @Test fun lockAndDuplicates() { val s=LayoutState(); assertTrue(s.add("a")); assertFalse(s.add("a")); s.locked=true; assertFalse(s.add("b")); assertFalse(s.add("b",true)) }
 @Test fun clampsCorruptState() { val s=LayoutState(mutableListOf(),columns=99,page=90); s.normalize(); assertEquals(7,s.columns); assertEquals(0,s.page); assertEquals(1,s.pages.size) }
}
