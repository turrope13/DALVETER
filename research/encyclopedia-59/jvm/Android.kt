package android.content
class Context(val old:Boolean=false) {
 val applicationContext get()=this
 val assets get()=this
 fun open(path:String)=java.io.File(if(old) System.getenv("R58_FILE") else "app/src/main/assets/"+path).inputStream()
 private val data=mutableMapOf<String,SharedPreferences>()
 fun getSharedPreferences(n:String,m:Int)=data.getOrPut(n){SharedPreferences()}
 companion object { const val MODE_PRIVATE=0 }
}
class SharedPreferences {
 val d=mutableMapOf<String,String>()
 fun getString(k:String,v:String?)=d[k]?:v
 fun edit()=this
 fun putString(k:String,v:String)=apply{d[k]=v}
 fun commit()=true
}
