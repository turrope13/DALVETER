package ru.dikora.app.data.knowledge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exact R58 public asset decode; does not establish author, license, or species identity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeR58PhotoDecodeTest {
    private val expected = """
amphibians-oriental-fire-bellied	d76cf82edf6662799844a5bd3383a18b4d96c835a7b09d57ec7cbe155d181cc8	172064	1200	973
bird-great-spotted-woodpecker	5b21fa6a5ac3d6f04127382827a991185460002dbbc0971132bbdb90503cdb56	130718	1200	799
bird-harlequin-duck	fb46f90cfff5aa42825b5b55c8174f3f577b36abe831a0decdc956719fb5e19a	276020	1088	1088
bird-king-eider	629962abd216269bdd659381a7458a30e538c3461533e77a8d3d2cfb7054fd02	121416	1101	734
bird-little-bustard	eae4ddd890524161cfaf0881adda0d54eadf7c4159ca469ded8c35c814cd93f2	157464	1200	800
bird-siberian-crane	251d4491cb0cd1078e9b303212c22aaf98f909a369cbe0f95b708f14009aa070	94508	900	1200
bird-snowy-owl	6cb4206f71622b6045a4160b50d19e8bdeda1b648868c105a817ce0ceaf419d4	24488	1200	675
fish-amur-sleeper	90f52a6672cdec1d023266f1c3ecf3b9e155abd16e28f92f13a1e7326f1e03fb	98002	1200	800
fish-arctic-char	121c4d52f07b5e58df1c3b1ace01b8a14cf5359e52739d88ca79204920728857	143962	1200	788
fish-bream	d6b405b350f4750e8cd7c1303c4f05e2afc30ace6d27355db1bc519245770d31	378688	1100	1100
fish-chub	ba23d57d64daec2ec366cb603fc8d47882fd76bac34737e24fb3a1f7812a1be8	198240	900	1200
fish-greenland-halibut	e9bea008e2147668e278a9b6e6aea30325fa2169896cd913be4c3d3e847d2cfb	66866	1200	900
fish-herring	1cca549f086e90c33aed6e953f526a5539cea5b7d2029efe26ee3cbe9f26e616	365910	1200	800
fish-peled	35cc571be2d62e7c2a187dab0886813d8a79ac153e93a0cc1e6b1886d3974bfd	71566	1200	720
fungi-austrian-cup	04c8948f973face53ad343f5a852504ed2c77171a806e3a9c09403d9cf2b777f	298812	1200	900
fungi-brown-rollrim	0ab3598baca4f17517b40428f80e3f41ae9947479f31adc57e657940afbd390b	347000	1200	900
fungi-coral-tooth	c1c4da81fdb0de436f92019affe1d398ab8e4166611deab7eb99039389e52251	183728	1200	900
fungi-puffball	1e5eef506bf0d4976362514ebf48a8868d55d4b58317cd919c48ac86d1f28e3c	253938	900	1200
fungi-red-cage	6a08af873d0b976272a7c5433ff5eb5ff616d6d39d377c885fdcddd35ed3661a	329876	1200	900
mammal-manul	bbc8dc181f942481018192633fb5c8c03ab62864792c512cdfa73afcb80aa667	170128	1200	800
plant-dwarf-lily	48f92fdb97dcfc4d09a27a91d04736fe738520becf1227e6eeea9dc5ef902c10	98032	1024	768
plant-lady-slipper	b878ea8a736c65bc86e912590c29dd7f6293403a2731c70ccad9312c67723d1f	73354	1200	900
plant-large-slipper	8859feb5a9e5fb1f21849a1d5c558d1faad9ccfa2f44f6cec196a1e106782fb2	124954	1200	900
plant-maryin-root	1395d68c5722cd9042a8e90ac78c3bb3b4dd9ce90aa9b979c36b450182b1e10e	213906	714	1200
plants-lime	04f0f16198d94187eae151054f4b078598a08d3f873530843f31fac90130e435	104920	1200	900
plants-nettle	61e39aa9de577a840feb4c505cffdfe4c19749518bd0c46171270656cd313693	253264	800	1200
reptiles-amur-ratsnake	c115914e370c1068e3f353614d692e5bf8016543a1dbf313987ffcc21c96a848	390994	900	1200
""".trimIndent()

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun allChangedR58PhotosDecodeNativePixelsAndMatchPinnedManifest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("1d369e8e7fbf313cd6664aac85cc4390284ba78b9d91a696dede9201e4c90dc4",
            sha(expected.toByteArray(Charsets.UTF_8)))
        val catalogBytes = context.assets.open(AssetKnowledgeCatalogProvider.CATALOG_ASSET).use { it.readBytes() }
        assertEquals(2_073_673, catalogBytes.size)
        assertEquals("54bad6cb2a879648d4d81584fa5c14e499c42fff8e877007900f0c84ee81c19f", sha(catalogBytes))
        val creditBytes = context.assets.open("knowledge/photo-credits.json").use { it.readBytes() }
        assertEquals(487_278, creditBytes.size)
        assertEquals("8187acd6e8207f757b5cdae736fcb1cf50982ebb455fe8b439e6b1345f4e901b", sha(creditBytes))

        val catalogue = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        assertEquals(58, catalogue.revision)
        assertEquals(1000, catalogue.articles.size)
        val credits = JSONObject(creditBytes.toString(Charsets.UTF_8))
        val ids = mutableSetOf<String>()
        val digests = mutableSetOf<String>()
        var bytes = 0L
        var decoded = 0
        var pixelSamples = 0
        var nonzeroOpaquePhotos = 0
        var multicolorPhotos = 0
        for (line in expected.lines()) {
            val fields = line.split('\t')
            assertEquals(5, fields.size)
            val (id, hash, byteText, widthText, heightText) = fields
            assertTrue(id, ids.add(id))
            assertTrue(id, digests.add(hash))
            assertTrue(id, hash.matches(Regex("[a-f0-9]{64}")))
            val size = byteText.toInt()
            val width = widthText.toInt()
            val height = heightText.toInt()
            assertTrue(id, size in 1..500_000 && width in 1..1200 && height in 1..1200)
            val path = "knowledge/photos/$hash.webp"
            val article = catalogue.articles.single { it.id == id }
            assertEquals(id, path, article.imageAssetPath)
            val credit = credits.getJSONObject(id)
            assertEquals(id, path, credit.getString("assetPath"))
            assertEquals(id, hash, credit.getString("sha256"))
            val raw = context.assets.open(path).use { it.readBytes() }
            assertEquals(id, size, raw.size)
            assertEquals(id, hash, sha(raw))
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                inScaled = false
            }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
            assertEquals(id, width, bounds.outWidth)
            assertEquals(id, height, bounds.outHeight)

            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val bitmap = requireNotNull(BitmapFactory.decodeByteArray(raw, 0, raw.size, options)) {
                "Native decode returned null: $id"
            }
            try {
                assertEquals(id, width, bitmap.width)
                assertEquals(id, height, bitmap.height)
                val colors = mutableSetOf<Int>()
                var hasNonzeroOpaque = false
                for (gy in 0..6) {
                    for (gx in 0..6) {
                        val pixel = bitmap.getPixel((width - 1) * gx / 6, (height - 1) * gy / 6)
                        assertEquals(id, 255, Color.alpha(pixel))
                        if ((pixel and 0x00ffffff) != 0) hasNonzeroOpaque = true
                        colors.add(pixel)
                        pixelSamples++
                    }
                }
                assertTrue("No sampled visible nonzero opaque data: $id", hasNonzeroOpaque)
                assertTrue("No sampled pixel variation: $id", colors.size >= 2)
                nonzeroOpaquePhotos++
                multicolorPhotos++
                decoded++
                bytes += raw.size.toLong()
            } finally {
                bitmap.recycle()
            }
        }
        assertEquals(27, ids.size)
        assertEquals(27, digests.size)
        assertEquals(27, decoded)
        assertEquals(5_142_818L, bytes)
        assertEquals(1323, pixelSamples)
        assertEquals(27, nonzeroOpaquePhotos)
        assertEquals(27, multicolorPhotos)
        println("R58_NATIVE_WEBP_DECODE photos=$decoded bytes=$bytes pixel_samples=$pixelSamples " +
            "nonzero_opaque_photos=$nonzeroOpaquePhotos multicolor_photos=$multicolorPhotos " +
            "dimensions_match=true source_provenance=NOT_TESTED")
    }
}
