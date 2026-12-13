package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test

class ShortcutConvenienceTest{
 @Test fun titlesUseOnlyRecognizedRedditHosts(){
  assertEquals("r/example",HomeShortcut.suggestedTitle("https://www.reddit.com/r/example/?x=1"))
  assertEquals("r/example",HomeShortcut.suggestedTitle("https://old.reddit.com/r/example/comments/abc"))
  assertNull(HomeShortcut.redditCommunity("https://reddit.com.example.org/r/example/"))
  assertNull(HomeShortcut.redditCommunity("https://reddit.com/r/example!"))
  assertEquals("example.org",HomeShortcut.suggestedTitle("https://www.example.org"))
 }
 @Test fun orphanFolderDoesNotBlockShortcutPlacement(){
  val key=requireNotNull(HomeShortcut.web("https://example.org","Example"))
  val s=LayoutSnapshot(LayoutState(),mutableMapOf("Old" to mutableListOf(key)),mutableListOf(),mutableMapOf())
  assertFalse(HomeShortcut.existing(s,key))
  s.state.dock.add("folder:Old")
  assertTrue(HomeShortcut.existing(s,key))
 }
}
