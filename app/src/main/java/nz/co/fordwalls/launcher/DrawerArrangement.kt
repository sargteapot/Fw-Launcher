package nz.co.fordwalls.launcher

enum class DrawerSort(val title:String){
 ALPHABETICAL("Alphabetical"),CUSTOM("Custom groups"),MOST_USED("Most used"),RANDOM("Random")
}
data class DrawerGroup(var name:String,val keys:MutableList<String> = mutableListOf())
class DrawerArrangement(val groups:MutableList<DrawerGroup> = mutableListOf(DrawerGroup("Ungrouped"))){
 fun normalize(){
  if(groups.isEmpty()||groups[0].name!="Ungrouped")groups.add(0,DrawerGroup("Ungrouped"))
  val names=mutableSetOf("ungrouped")
  val assigned=mutableSetOf<String>()
  val it=groups.listIterator(1)
  while(it.hasNext()){
   val group=it.next()
   if(group.name.isBlank()||group.name.length>40||!names.add(group.name.lowercase())){it.remove();continue}
   val clean=group.keys.filter{it.isNotBlank()&&assigned.add(it)}
   group.keys.clear();group.keys.addAll(clean)
  }
  val clean=groups[0].keys.filter{it.isNotBlank()&&it !in assigned}.distinct()
  groups[0].keys.clear();groups[0].keys.addAll(clean)
 }
 fun validName(name:String,except:Int?=null)=name.isNotBlank()&&name.length<=40&&groups.indices.none{it!=except&&groups[it].name.equals(name,true)}
 fun ownerOf(key:String)=groups.indices.firstOrNull{it>0&&key in groups[it].keys} ?: 0
 fun keysFor(index:Int,installed:List<String>):List<String>{
  val group=groups.getOrNull(index) ?: return emptyList()
  val allowed=if(index==0)installed.filter{ownerOf(it)==0} else installed.filter{it in group.keys}
  val set=allowed.toHashSet()
  val saved=group.keys.filter{it in set}.distinct()
  return saved+allowed.filter{it !in saved}
 }
 fun setMembers(index:Int,installed:List<String>,selected:List<String>){
  if(index<=0||index>=groups.size)return
  val installedSet=installed.toHashSet()
  val chosen=selected.filter{it in installedSet}.distinct()
  val chosenSet=chosen.toHashSet()
  groups.forEachIndexed{i,g->if(i!=index)g.keys.removeAll(chosenSet)}
  val group=groups[index]
  val retained=group.keys.filter{it !in installedSet||it in chosenSet}
  group.keys.clear();group.keys.addAll(retained+chosen.filter{it !in retained})
  normalize()
 }
 fun setOrder(index:Int,keys:List<String>){
  val group=groups.getOrNull(index) ?: return
  val requested=keys.distinct()
  val remaining=group.keys.filter{it !in requested}
  group.keys.clear();group.keys.addAll(requested+remaining)
  normalize()
 }
 companion object{
  fun sessionOrder(previous:List<String>,installed:List<String>):List<String>{
   val valid=installed.toHashSet()
   val kept=previous.filter{it in valid}.distinct()
   val seen=kept.toHashSet()
   return kept+installed.filter{it !in seen}.distinct().shuffled()
  }
 }
}
