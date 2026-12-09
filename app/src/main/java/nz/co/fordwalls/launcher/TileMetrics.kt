package nz.co.fordwalls.launcher

/** Pixel geometry shared by home, dock and recycled drawer cells.
 * Scaled text metrics come from Android's actual font, not an assumed dp font size.
 */
data class TileMetrics(
 val iconSize:Int,
 val lineHeight:Int,
 val topPadding:Int,
 val bottomPadding:Int,
 val labelTopPadding:Int,
 val textSafety:Int
){
 val labelHeight:Int get()=lineHeight*2+labelTopPadding+textSafety
 val height:Int get()=iconSize+topPadding+bottomPadding+labelHeight
 fun fitIcon(availableWidth:Int)=minOf(iconSize,availableWidth.coerceAtLeast(1))
}
