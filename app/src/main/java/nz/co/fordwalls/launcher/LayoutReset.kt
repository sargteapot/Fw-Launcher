package nz.co.fordwalls.launcher

/** Placement reset only. Preserve grid and dock preferences, never carry widget IDs into undo. */
internal object LayoutReset {
 fun allowed(locked:Boolean,pendingWidget:Int,recoveryNeeded:Boolean,busy:Boolean)=
  !locked&&pendingWidget<0&&!recoveryNeeded&&!busy
 fun isEmpty(s:LayoutSnapshot):Boolean =
  s.state.pages.size==1&&s.state.pages[0].all{it.isBlank()}&&s.state.dock.all{it.isBlank()}&&
   s.folders.isEmpty()&&s.widgets.isEmpty()&&s.state.smartPage<0
 fun empty(s:LayoutSnapshot):LayoutSnapshot =
  LayoutSnapshot(LayoutState(columns=s.state.columns,fixedRows=s.state.fixedRows,dockColumns=s.state.dockColumns),
   mutableMapOf(),mutableListOf(),mutableMapOf())
 fun shortcutBackup(s:LayoutSnapshot):ByteArray =
  LayoutCodec.encode(PortableLayout.decode(PortableLayout.encode(s)))
}
