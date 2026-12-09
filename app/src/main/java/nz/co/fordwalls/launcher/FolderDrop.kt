package nz.co.fordwalls.launcher

object FolderDrop{
 const val HOLD_MS=500L
 fun ready(armed:Boolean,elapsed:Long)=armed||elapsed>=HOLD_MS
 fun canGroup(source:String,target:String)=source.isNotBlank()&&target.isNotBlank()&&source!=target&&!source.startsWith("folder:")
 fun merge(key:String,target:String,dest:MutableList<String>,index:Int,source:MutableList<String>?,sourceIndex:Int,folders:MutableMap<String,MutableList<String>>):Boolean{
  if(!canGroup(key,target)||dest.getOrNull(index)!=target)return false
  if(source!=null&&source.getOrNull(sourceIndex)!=key)return false
  if(target.startsWith("folder:")){
   val members=folders[target.removePrefix("folder:")] ?: return false
   if(key !in members)members.add(key)
   else if(source==null)return false
  }else{
   if(folders.size>=512)return false
   var name="Folder";var suffix=2
   while(name in folders){name="Folder "+suffix;suffix++}
   folders[name]=mutableListOf(target,key)
   dest[index]="folder:"+name
  }
  if(source!=null)source[sourceIndex]=""
  return true
 }
}
