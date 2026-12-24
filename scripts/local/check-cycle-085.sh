#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/ui/map"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
cat > "$scratch/Bitmap.kt" <<'KT'
package android.graphics
class Bitmap(val width:Int,val height:Int,val allocationByteCount:Int) {
    enum class Config { ARGB_8888 }
    var recycled=false
    fun recycle(){recycled=true}
}
object BitmapFactory {
    class Options {
        var inJustDecodeBounds=false
        var outMimeType:String?=null
        var outWidth=0
        var outHeight=0
        var inPreferredConfig:Bitmap.Config?=null
        var inScaled=true
    }
    var calls=0
    var last:Bitmap?=null
    fun decodeByteArray(bytes:ByteArray, offset:Int, len:Int, options:Options):Bitmap? {
        check(offset==0 && len==bytes.size)
        val mode=bytes.first().toInt()
        calls++
        if(options.inJustDecodeBounds){
            options.outMimeType=when(mode){1->"image/gif";6->"image/jpeg";7->"image/webp";else->"image/png"}
            options.outWidth=if(mode==2)512 else 256
            options.outHeight=256
            return null
        }
        check(!options.inScaled && options.inPreferredConfig==Bitmap.Config.ARGB_8888)
        if(mode==3)return null
        return Bitmap(256,if(mode==4)512 else 256,if(mode==5)262145 else 262144).also{last=it}
    }
}
KT
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
kotlinc -jvm-target 17 -cp "$coroutines" "$src/"{OnlineTileCoordinates,OnlineMapProjection,OnlineTileLayout,RasterPolicy,RasterDecoder}.kt "$scratch/Bitmap.kt" "$root/scripts/local/Cycle085Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar:$coroutines" ru.dikora.app.ui.map.Cycle085ChecksKt
