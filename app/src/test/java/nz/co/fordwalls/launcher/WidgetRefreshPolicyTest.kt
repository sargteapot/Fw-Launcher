package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test

class WidgetRefreshPolicyTest {
 @Test fun retryOnlyVisibleUnchangedWidgetWithoutNewContent(){
  assertTrue(WidgetRefreshPolicy.shouldRetry(true,true,3,3))
  assertFalse(WidgetRefreshPolicy.shouldRetry(false,true,3,3))
  assertFalse(WidgetRefreshPolicy.shouldRetry(true,false,3,3))
  assertFalse(WidgetRefreshPolicy.shouldRetry(true,true,3,4))
 }
 @Test fun reconnectOnlyWhenVisibleAndNotEditingOrClosing(){
  assertTrue(WidgetRefreshPolicy.shouldReconnect(true,false,false))
  assertFalse(WidgetRefreshPolicy.shouldReconnect(false,false,false))
  assertFalse(WidgetRefreshPolicy.shouldReconnect(true,true,false))
  assertFalse(WidgetRefreshPolicy.shouldReconnect(true,false,true))
 }
 @Test fun radiusFitsSmallWidgets(){
  assertEquals(16f,WidgetRefreshPolicy.cornerRadius(16f,100,80),0f)
  assertEquals(5f,WidgetRefreshPolicy.cornerRadius(16f,10,100),0f)
  assertEquals(0f,WidgetRefreshPolicy.cornerRadius(16f,0,100),0f)
 }
}
