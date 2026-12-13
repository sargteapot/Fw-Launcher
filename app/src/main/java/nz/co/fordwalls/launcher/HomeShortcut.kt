package nz.co.fordwalls.launcher

import java.net.URI
import java.util.Base64

/** Store data, not executable serialized intents. Pinned app shortcuts are launched by Android. */
internal object HomeShortcut {
 data class Item(val kind:String,val publisher:String,val target:String,val title:String)
 private fun enc(s:String)=Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray(Charsets.UTF_8))
 private fun dec(s:String)=String(Base64.getUrlDecoder().decode(s),Charsets.UTF_8)
 private fun clean(s:String)=s.trim().filterNot{it.isISOControl()}.take(100)
 private fun packageValid(s:String)=s.length in 1..255&&s.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*"))
 private fun webValid(s:String)=runCatching{
  val u=URI(s)
  s.length<=1300&&u.scheme?.lowercase() in listOf("https","http")&&!u.host.isNullOrBlank()&&u.userInfo==null&&s.none{it.isISOControl()}
 }.getOrDefault(false)
 fun pinned(pkg:String,id:String,title:String):String?{
  if(!packageValid(pkg)||id.isBlank()||id.length>900||id.any{it.isISOControl()})return null
  return ("pin:"+enc(pkg)+":"+enc(id)+":"+enc(clean(title).ifBlank{pkg})).takeIf{it.length<=2048}
 }
 fun redditCommunity(url:String):String?=runCatching{
  val uri=URI(url)
  val host=uri.host?.lowercase(java.util.Locale.ROOT)
  if(host !in setOf("reddit.com","www.reddit.com","old.reddit.com","new.reddit.com","m.reddit.com"))null
  else Regex("^/r/([A-Za-z0-9_]{2,21})(?:/|$)").find(uri.path.orEmpty())?.groupValues?.get(1)
 }.getOrNull()
 fun suggestedTitle(url:String):String=redditCommunity(url)?.let{"r/"+it} ?: runCatching{URI(url).host.orEmpty().removePrefix("www.").take(100)}.getOrDefault("")
 fun web(url:String,title:String):String?{
  val link=url.trim()
  if(!webValid(link))return null
  val name=clean(title).ifBlank{URI(link).host.take(100)}
  return ("web:"+enc(link)+":"+enc(name)).takeIf{it.length<=2048}
 }
 fun parse(key:String):Item?{
  if(key.length>2048)return null
  return runCatching{
   val f=key.split(':')
   when{
    f.size==4&&f[0]=="pin"->{
     val pkg=dec(f[1]);val id=dec(f[2]);val title=dec(f[3])
     if(pinned(pkg,id,title)!=key)null else Item("pin",pkg,id,title)
    }
    f.size==3&&f[0]=="web"->{
     val url=dec(f[1]);val title=dec(f[2])
     if(web(url,title)!=key)null else Item("web","",url,title)
    }
    else->null
   }
  }.getOrNull()
 }
 /** Shared text may contain surrounding prose. Return only one unambiguous valid URL. */
 fun sharedUrl(text:String):String?{
  if(text.length>16384)return null
  val matches=Regex("https?://[^\\s<>\\\"']+",RegexOption.IGNORE_CASE).findAll(text)
   .map{it.value.trimEnd('.',',',';',')',']','}')}
   .filter{webValid(it)}.distinct().take(2).toList()
  return matches.singleOrNull()
 }
 fun isSpecial(key:String)=key.startsWith("pin:")||key.startsWith("web:")
 fun existing(s:LayoutSnapshot,key:String):Boolean{
  val item=parse(key) ?: return false
  val placed=s.state.pages.flatten()+s.state.dock
  val members=placed.filter{it.startsWith("folder:")}.distinct().flatMap{s.folders[it.removePrefix("folder:")].orEmpty()}
  return (placed+members).any{
   val old=parse(it);old!=null&&old.kind==item.kind&&old.publisher==item.publisher&&old.target==item.target
  }
 }
 /** Avoid placing shortcuts over native widgets or into the replaceable Smart Home page. */
 fun place(s:LayoutSnapshot,key:String):Boolean{
  val state=s.state
  if(state.locked||parse(key)==null||existing(s,key))return false
  val capacity=if(state.fixedRows>0)minOf(36,state.columns*state.fixedRows)else 36
  val order=(listOf(state.page,state.homePage)+state.pages.indices).distinct()
  for(i in order){
   if(i==state.smartPage||s.widgets.any{it.first==i})continue
   val slots=state.pages[i]
   val empty=(0 until capacity).firstOrNull{slots.getOrNull(it).isNullOrBlank()} ?: continue
   while(slots.size<=empty)slots.add("")
   slots[empty]=key;state.page=i;return true
  }
  if(state.pages.size>=12)return false
  state.pages.add(mutableListOf(key));state.page=state.pages.lastIndex
  return true
 }
}
