package ru.dikora.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.appearance.AppearanceMotion

class DalveterMotionProfileTest {
    @Test fun allModesRespectSystemDisabledAndOffSnaps() {
        for (motion in AppearanceMotion.entries) {
            val disabled = resolveDalveterMotionProfile(motion, systemAnimationsEnabled = false)
            assertEquals(0, disabled.pressInMillis)
            assertEquals(0, disabled.pressOutMillis)
            assertEquals(0, disabled.entryMillis)
            assertEquals(1f, disabled.entryStartAlpha, 0f)
            assertTrue(disabled.pressedOverlayAlpha > 0f)
        }
        assertEquals(resolveDalveterMotionProfile(AppearanceMotion.OFF, false),
            resolveDalveterMotionProfile(AppearanceMotion.OFF, true))
    }

    @Test fun systemAndReducedUseOnlyBoundedFiniteOpacityDurations() {
        val system = resolveDalveterMotionProfile(AppearanceMotion.SYSTEM, true)
        val reduced = resolveDalveterMotionProfile(AppearanceMotion.REDUCED, true)
        assertEquals(listOf(160, 180, 220), listOf(system.pressInMillis, system.pressOutMillis, system.entryMillis))
        assertEquals(listOf(120, 120, 120), listOf(reduced.pressInMillis, reduced.pressOutMillis, reduced.entryMillis))
        for (profile in listOf(system, reduced)) {
            assertTrue(listOf(profile.pressInMillis, profile.pressOutMillis, profile.entryMillis).all { it in 120..250 })
            assertTrue(profile.pressedOverlayAlpha > 0f && profile.pressedOverlayAlpha <= 0.08f)
            assertTrue(profile.entryStartAlpha in 0.94f..1f)
        }
        assertTrue(reduced.pressedOverlayAlpha < system.pressedOverlayAlpha)
        assertTrue(reduced.entryStartAlpha > system.entryStartAlpha)
    }
}
