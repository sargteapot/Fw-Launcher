package nz.co.fordwalls.launcher

object TrashDrop{
 const val HOLD_MS=600L
 fun confirmed(commit:Boolean,inside:Boolean,armed:Boolean,elapsed:Long)=commit&&inside&&(armed||elapsed>=HOLD_MS)
}
