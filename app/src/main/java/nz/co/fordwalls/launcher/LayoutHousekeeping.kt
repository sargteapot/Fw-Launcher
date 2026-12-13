package nz.co.fordwalls.launcher

/** Page and folder edits retain all unrelated layout data. */
object LayoutHousekeeping {
 fun movePage(s:LayoutSnapshot,from:Int,to:Int):Boolean {
  val state=s.state
  if(state.locked||from !in state.pages.indices||to !in state.pages.indices||from==to)return false
  fun remap(i:Int):Int=when {
   i==from->to
   from<to&&i in (from+1)..to->i-1
   to<from&&i in to until from->i+1
   else->i
  }
  state.pages.add(to,state.pages.removeAt(from))
  state.page=remap(state.page);state.homePage=remap(state.homePage)
  if(state.smartPage>=0)state.smartPage=remap(state.smartPage)
  for(i in s.widgets.indices){val (page,id)=s.widgets[i];s.widgets[i]=remap(page) to id}
  return true
 }
 fun canDeletePage(s:LayoutSnapshot,index:Int):Boolean =
  !s.state.locked&&s.state.pages.size>1&&index in s.state.pages.indices&&
   s.state.pages[index].all{it.isBlank()}&&s.widgets.none{it.first==index}
 fun deleteEmptyPage(s:LayoutSnapshot,index:Int):Boolean {
  if(!canDeletePage(s,index))return false
  val state=s.state
  state.pages.removeAt(index)
  fun remap(i:Int):Int=when {
   i>index->i-1
   i==index->index.coerceAtMost(state.pages.lastIndex)
   else->i
  }
  state.page=remap(state.page);state.homePage=remap(state.homePage)
  if(state.smartPage>=0)state.smartPage=if(state.smartPage==index)-1 else remap(state.smartPage)
  for(i in s.widgets.indices){val (page,id)=s.widgets[i];s.widgets[i]=remap(page) to id}
  return true
 }
 fun moveMember(s:LayoutSnapshot,name:String,key:String,page:Int):Boolean {
  val state=s.state
  if(state.locked||page !in state.pages.indices||key.isBlank()||key.startsWith("folder:"))return false
  val members=s.folders[name] ?: return false
  if(key !in members)return false
  val slots=state.pages[page]
  if(key !in slots){
   val empty=slots.indexOfFirst{it.isBlank()}
   if(empty>=0)slots[empty]=key
   else if(slots.size<36)slots.add(key)
   else return false
  }
  return removeMember(s,name,key)
 }
 fun removeMember(s:LayoutSnapshot,name:String,key:String):Boolean{
  if(s.state.locked)return false
  val members=s.folders[name] ?: return false
  if(!members.removeAll{it==key})return false
  val state=s.state
  if(members.isEmpty()){
   s.folders.remove(name)
   (state.pages+listOf(state.dock)).forEach{row->for(i in row.indices)if(row[i]=="folder:"+name)row[i]=""}
  }
  return true
 }
 /** A folder drag commits only into an empty slot or explicitly armed group. */
 fun dropMember(s:LayoutSnapshot,name:String,key:String,dest:MutableList<String>,index:Int,capacity:Int,group:Boolean):Boolean{
  if(s.state.locked||index !in 0 until capacity||key.isBlank()||key.startsWith("folder:")||key !in s.folders[name].orEmpty()||key in dest)return false
  val target=dest.getOrNull(index).orEmpty()
  if(target=="folder:"+name)return false
  if(target.isNotBlank()){
   if(!group||!FolderDrop.merge(key,target,dest,index,null,-1,s.folders))return false
  }else{
   while(dest.size<=index)dest.add("")
   dest[index]=key
  }
  return removeMember(s,name,key)
 }
}
