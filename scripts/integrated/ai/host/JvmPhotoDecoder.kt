package dalveter.ai.engine

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.stream.MemoryCacheImageInputStream

/** Desktop JVM reference only, never include in Android source set. Uses first frame, ignores EXIF orientation.
 * Input stream stays in memory; no ImageIO disk cache. Android decoder must handle orientation separately. */
class JvmPhotoDecoder : PhotoDecoder {
    private fun <T> read(bytes:ByteArray, format:PhotoFormat, block:(ImageReader)->T): T {
        return MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { stream ->
            val readers=ImageIO.getImageReaders(stream)
            require(readers.hasNext())
            val reader=readers.next()
            try {
                val name=reader.formatName.lowercase(java.util.Locale.ROOT)
                require(if(format==PhotoFormat.JPEG) name=="jpeg" || name=="jpg" else name=="png")
                reader.setInput(stream,true,true)
                block(reader)
            } finally { reader.dispose() }
        }
    }
    override fun probe(bytes:ByteArray,format:PhotoFormat)=read(bytes,format) { PhotoInfo(it.getWidth(0),it.getHeight(0),format) }
    override fun decode(bytes:ByteArray,info:PhotoInfo,width:Int,height:Int,budget:RunBudget):VisionPixels=read(bytes,info.format) { reader ->
        budget.check()
        require(reader.getWidth(0)==info.width && reader.getHeight(0)==info.height)
        val sampling=maxOf(1,maxOf(info.width/width,info.height/height))
        val params=reader.defaultReadParam
        params.setSourceSubsampling(sampling,sampling,0,0)
        val image=reader.read(0,params)
        try {
            budget.check()
            val scaled=BufferedImage(width,height,BufferedImage.TYPE_INT_RGB)
            try {
                val g=scaled.createGraphics()
                try {
                    g.color=Color.WHITE; g.fillRect(0,0,width,height)
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                    g.drawImage(image,0,0,width,height,null)
                } finally { g.dispose() }
                val rgb=ByteArray(width*height*3)
                try {
                    for(y in 0 until height) {
                        budget.check()
                        for(x in 0 until width) {
                            val color=scaled.getRGB(x,y); val i=(y*width+x)*3
                            rgb[i]=(color shr 16).toByte(); rgb[i+1]=(color shr 8).toByte(); rgb[i+2]=color.toByte()
                        }
                    }
                    VisionPixels(width,height,rgb)
                } finally { rgb.fill(0) }
            } finally { scaled.flush() }
        } finally { image.flush() }
    }
}
