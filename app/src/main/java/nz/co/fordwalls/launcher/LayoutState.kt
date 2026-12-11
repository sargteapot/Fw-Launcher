package nz.co.fordwalls.launcher

/** Fixed-slot alpha model. Component names, not labels, are persistent identifiers. */
data class LayoutState(
 val pages: MutableList<MutableList<String>> = mutableListOf(mutableListOf()),
 val dock: MutableList<String> = mutableListOf(),
 var columns: Int = 4,
 var page: Int = 0,
 var locked: Boolean = false,
 var homePage: Int = 0,
 var fixedRows: Int = 0
) {
 fun normalize() {
  if (pages.isEmpty()) pages.add(mutableListOf())
  columns = columns.coerceIn(3, 7)
  fixedRows = fixedRows.coerceIn(0, (36+columns-1)/columns)
  page = page.coerceIn(0, pages.lastIndex)
  homePage = homePage.coerceIn(0, pages.lastIndex)
 }
 fun goHome(){normalize();page=homePage}
 fun next(delta: Int) { normalize(); page = (page + delta).mod(pages.size) }
 fun add(value: String, toDock: Boolean = false): Boolean {
  if (locked || value.isBlank()) return false
  normalize()
  val list = if (toDock) dock else pages[page]
  if (value in list) return false
  val empty = list.indexOf("")
  if (empty >= 0) { list[empty] = value; return true }
  if (list.size >= (if (toDock) 7 else 36)) return false
  return list.add(value)
 }
}
