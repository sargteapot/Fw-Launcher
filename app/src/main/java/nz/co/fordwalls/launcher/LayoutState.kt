package nz.co.fordwalls.launcher

/** Fixed-slot alpha model. Component names, not labels, are persistent identifiers. */
data class LayoutState(
 val pages: MutableList<MutableList<String>> = mutableListOf(mutableListOf()),
 val dock: MutableList<String> = mutableListOf(),
 var columns: Int = 4,
 var page: Int = 0,
 var locked: Boolean = false,
 var homePage: Int = 0,
 var fixedRows: Int = 0,
 var dockColumns: Int = maxOf(5,dock.size).coerceAtMost(7),
 var smartPage: Int = -1
) {
 fun normalize() {
  if (pages.isEmpty()) pages.add(mutableListOf())
  columns = columns.coerceIn(3, 7)
  fixedRows = fixedRows.coerceIn(0, (36+columns-1)/columns)
  dockColumns = maxOf(dockColumns.coerceIn(1,7),dock.indexOfLast{it.isNotBlank()}+1).coerceAtMost(7)
  while(dock.size>dockColumns&&dock.last().isBlank())dock.removeAt(dock.lastIndex)
  if(smartPage !in pages.indices)smartPage=-1
  page = page.coerceIn(0, pages.lastIndex)
  homePage = homePage.coerceIn(0, pages.lastIndex)
 }
 fun goHome(){normalize();page=homePage}
 fun next(delta: Int) { normalize(); page = (page + delta).mod(pages.size) }
 /** Never discard an occupied slot while reducing capacity. */
 fun resizeDock(count:Int):Boolean{
  if(locked||count !in 1..7||dock.drop(count).any{it.isNotBlank()})return false
  dockColumns=count
  while(dock.size>count)dock.removeAt(dock.lastIndex)
  return true
 }
 fun add(value: String, toDock: Boolean = false): Boolean {
  if (locked || value.isBlank()) return false
  normalize()
  val list = if (toDock) dock else pages[page]
  if (value in list) return false
  val empty = list.indexOf("")
  if (empty >= 0) { list[empty] = value; return true }
  if (list.size >= (if (toDock) dockColumns else 36)) return false
  return list.add(value)
 }
}
