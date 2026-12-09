package nz.co.fordwalls.launcher
import org.junit.Assert.*
import org.junit.Test
class WidgetSearchTest {
 @Test fun matchesAppNameAndWidgetLabel(){
  val key=WidgetSearch.key("Digital clock","Samsung Clock","com.sec.android.app.clockpackage")
  assertTrue(WidgetSearch.matches(key,WidgetSearch.tokens("Samsung digital")))
  assertTrue(WidgetSearch.matches(key,WidgetSearch.tokens("  CLOCK  ")))
  assertTrue(WidgetSearch.matches(key,WidgetSearch.tokens("com.sec")))
  assertFalse(WidgetSearch.matches(key,WidgetSearch.tokens("weather")))
  assertTrue(WidgetSearch.matches(key,WidgetSearch.tokens(" ")))
 }
}
