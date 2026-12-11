package nz.co.fordwalls.launcher

import org.junit.Assert.*
import org.junit.Test

class IconAppearanceTest{
 @Test fun defaultsAndUnknownValuesUseSquircle(){
  assertEquals(IconShape.SQUIRCLE,IconShape.read(null))
  assertEquals(IconShape.SQUIRCLE,IconShape.read("unknown"))
  for(shape in IconShape.entries)assertEquals(shape,IconShape.read(shape.name))
 }
 @Test fun customRadiusIsBounded(){
  assertEquals(0f,IconAppearance(IconShape.CUSTOM,-9).radiusFraction,0f)
  assertEquals(.5f,IconAppearance(IconShape.CUSTOM,99).radiusFraction,0f)
  assertEquals(.24f,IconAppearance(IconShape.CUSTOM,24).radiusFraction,.0001f)
 }
 @Test fun normalizationIsOptionalAndBounded(){
  assertEquals(1f,IconAppearance(IconShape.SQUIRCLE).legacyScale(.4f),0f)
  assertEquals(1.2f,IconAppearance(IconShape.SQUIRCLE,normalize=true).legacyScale(.4f),.0001f)
  assertEquals(1f,IconAppearance(IconShape.ORIGINAL,normalize=true).legacyScale(.4f),0f)
  assertEquals(1f,IconAppearance(IconShape.CIRCLE,normalize=true).legacyScale(1f),0f)
 }
}
