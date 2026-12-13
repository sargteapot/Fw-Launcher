package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class SharedShortcutTest {
 @Test fun acceptsSingleLinkFromSharedProse(){
  assertEquals("https://www.reddit.com/r/example/",HomeShortcut.sharedUrl("Look at this community! https://www.reddit.com/r/example/"))
  assertEquals("https://example.org",HomeShortcut.sharedUrl("https://example.org"))
  assertNull(HomeShortcut.sharedUrl("https://example.org https://other.example.org"))
  assertNull(HomeShortcut.sharedUrl("javascript:alert(1)"))
  assertNull(HomeShortcut.sharedUrl("https://user@example.org"))
  assertNull(HomeShortcut.sharedUrl("a".repeat(17000)))
 }
}
