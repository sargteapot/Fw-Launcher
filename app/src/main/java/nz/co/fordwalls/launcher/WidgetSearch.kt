package nz.co.fordwalls.launcher
import java.util.Locale

object WidgetSearch {
 fun key(vararg parts:String)=parts.joinToString(" ").lowercase(Locale.ROOT)
 fun tokens(query:String)=query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter{it.isNotEmpty()}
 fun matches(key:String,tokens:List<String>)=tokens.all{key.contains(it)}
}
