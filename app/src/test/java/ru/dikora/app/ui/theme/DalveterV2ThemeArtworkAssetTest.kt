package ru.dikora.app.ui.theme

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Test-only characterization of existing assets before a new renderer exists. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterV2ThemeArtworkAssetTest {
    @Test fun exactSevenLocalAssetsDecodeWithinExistingBound() = runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val expected=linkedMapOf(
        "taiga" to "6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",
        "marble" to "de1abb785a1d197b89935d7e86d913cd3d66e2c5cd4ecf1eb6f7d1f9fc20c9e3",
        "aurora" to "f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925",
        "graphite" to "a0ca4be099d627db259bab5e42acfc29337747c13897c11aac0a1283298736bb",
        "wood" to "55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a",
        "lake" to "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965",
        "stone" to "a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4",
        )
        assertEquals(7,expected.size)
        val root="images/dalveter/themes-v2"
        assertEquals(expected.keys.map{"$it.webp"}.toSet(),
            context.assets.list(root).orEmpty().filter{it.endsWith(".webp")}.toSet())
        for((name,sha) in expected) {
            val path="$root/$name.webp"
            val digest=MessageDigest.getInstance("SHA-256")
            context.assets.open(path).use { input ->
                val buffer=ByteArray(8192)
                while(true){val n=input.read(buffer);if(n<0)break;if(n>0)digest.update(buffer,0,n)}
            }
            assertEquals(sha,digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)})
            val key=DikoraAssetBitmapCache.key(path,384)
            DikoraAssetBitmapCache.drop(key)
            val bitmap=requireNotNull(DikoraAssetBitmapCache.prefetch(context,path,384))
            assertEquals(384,bitmap.width);assertEquals(384,bitmap.height)
            assertFalse(bitmap.isRecycled);assertTrue(bitmap.allocationByteCount<=384*384*4)
            assertSame(bitmap,DikoraAssetBitmapCache.get(key))
            println("V2_THEME_ATLAS_ASSET_OK theme=$name dimensions=384x384")
            DikoraAssetBitmapCache.drop(key)
        }
    }
}
