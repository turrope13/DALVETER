package ru.dikora.app.ui.theme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.R
import ru.dikora.app.data.appearance.AppearanceIconStyle

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DalveterStyledIconMappingTest {
    @Test fun bothStylesCoverAll25KeysWithoutPlaceholdersOrDuplicates() {
        val keys = DalveterIconKey.entries
        val resources = ApplicationProvider.getApplicationContext<Context>().resources
        assertEquals(25, keys.size)
        assertEquals(listOf(AppearanceIconStyle.OUTLINE, AppearanceIconStyle.ROUNDED), AppearanceIconStyle.entries)
        val outlines = keys.map { key ->
            val artwork = resolveDalveterIconArtwork(key, AppearanceIconStyle.OUTLINE) as DalveterIconArtwork.Outline
            assertEquals("drawable", resources.getResourceTypeName(artwork.resource))
            artwork.resource
        }
        val rounded = keys.map { key ->
            val artwork = resolveDalveterIconArtwork(key, AppearanceIconStyle.ROUNDED) as DalveterIconArtwork.Rounded
            assertTrue("missing vector geometry for $key", artwork.vector.defaultWidth.value > 0f && artwork.vector.defaultHeight.value > 0f)
            artwork.vector
        }
        assertEquals(keys.size, outlines.distinct().size)
        assertEquals(keys.size, rounded.distinct().size)
    }

    @Test fun defaultOutlineNavigationKeepsExactCurrentDrawableIds() {
        val existing = mapOf(
            DalveterIconKey.NAV_HOME to R.drawable.dv_rework_home,
            DalveterIconKey.NAV_MAP to R.drawable.dv_rework_map,
            DalveterIconKey.NAV_OUTING to R.drawable.dv_rework_backpack,
            DalveterIconKey.NAV_TOOLS to R.drawable.dv_rework_tools,
            DalveterIconKey.NAV_MORE to R.drawable.dv_rework_more,
        )
        existing.forEach { (key, resource) ->
            assertEquals(DalveterIconArtwork.Outline(resource), resolveDalveterIconArtwork(key, AppearanceIconStyle.OUTLINE))
        }
    }
}
