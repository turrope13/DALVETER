#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Host double for the two Android classes used by the preview loader.
cat > "$scratch/Bitmap.kt" <<'KT'
package android.graphics
class Bitmap(val width:Int,val height:Int) {
    enum class Config { RGB_565 }
    var recycled=false
    fun recycle() { recycled=true }
}
object BitmapFactory {
    class Options {
        var inJustDecodeBounds=false
        var outWidth=0
        var outHeight=0
        var inSampleSize=1
        var inScaled=true
        var inPreferredConfig:Bitmap.Config?=null
    }
    var width=4096
    var height=3072
    var last:Bitmap?=null
    var options:Options?=null
    var calls=0
    var ignoreSample=false
    var fail=false
    fun decodeFile(path:String,opts:Options):Bitmap? {
        check(java.io.File(path).isFile)
        calls++
        if(opts.inJustDecodeBounds) {
            opts.outWidth=width
            opts.outHeight=height
            return null
        }
        options=opts
        if(fail)return null
        val scale=if(ignoreSample) 1 else opts.inSampleSize
        return Bitmap(width/scale,height/scale).also { last=it }
    }
}
KT
kotlinc -jvm-target 17 "$src/data/core/PreviewSizing.kt" "$src/ui/screens/LocalPhotoPreview.kt" "$scratch/Bitmap.kt" "$root/scripts/local/Cycle068Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar" "$scratch"
