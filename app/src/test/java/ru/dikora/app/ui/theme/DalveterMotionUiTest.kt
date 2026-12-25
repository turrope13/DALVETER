package ru.dikora.app.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceMotion

/** Focused synthetic host; no DALVETER navigation or map content is composed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterMotionUiTest {
    @get:Rule val compose = createComposeRule()
    private val resolver get() = ApplicationProvider.getApplicationContext<Context>().contentResolver
    private var oldScale = 1f

    @Before fun saveScale() {
        oldScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After fun restoreScale() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, oldScale)
    }

    @Test fun systemOffSnapsEntryAndPressedFeedback() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val pressed = mutableStateOf(false)
        var profile: DalveterMotionProfile? = null
        var entry = 0f
        var overlay = -1f
        compose.setContent {
            val chosen = currentDalveterMotionProfile(AppearanceMotion.SYSTEM)
            val renderedEntry = dalveterEntryAlpha(chosen)
            val renderedOverlay = dalveterPressOverlayAlpha(pressed.value, chosen)
            SideEffect { profile = chosen; entry = renderedEntry; overlay = renderedOverlay }
            Box(Modifier.size(64.dp))
        }
        compose.runOnIdle {
            assertEquals(resolveDalveterMotionProfile(AppearanceMotion.SYSTEM, false), profile)
            assertEquals(1f, entry, 0f)
            assertEquals(0f, overlay, 0f)
            pressed.value = true
        }
        compose.runOnIdle {
            assertEquals(1f, entry, 0f)
            assertEquals(requireNotNull(profile).pressedOverlayAlpha, overlay, 0f)
            pressed.value = false
        }
        compose.runOnIdle { assertEquals(0f, overlay, 0f) }
    }

    @Test fun pressAndReleaseProgressUnderClockThenSettleWithoutReplay() {
        assertTrue(Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
        assertEquals(1f, Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f), 0f)
        compose.mainClock.autoAdvance = false
        val pressed = mutableStateOf(false)
        val enabled = mutableStateOf(true)
        val profile = resolveDalveterMotionProfile(AppearanceMotion.SYSTEM, true)
        var overlay = -1f
        compose.setContent {
            val rendered = dalveterPressOverlayAlpha(pressed.value, profile, enabled.value)
            SideEffect { overlay = rendered }
            Box(Modifier.size(64.dp))
        }
        // Advance separate frames and synchronize observations with Compose's UI
        // thread. A bulk clock jump can occur before a new animateFloatAsState
        // target's channel/LaunchedEffect has received its first frame.
        fun samples(frames: Int): List<Float> = List(frames) {
            compose.mainClock.advanceTimeByFrame()
            compose.runOnIdle { overlay }
        }
        fun verifyRamp(label: String, rising: Boolean) {
            val start = compose.mainClock.currentTime
            val values = samples(20)
            val elapsed = compose.mainClock.currentTime - start
            val end = if (rising) profile.pressedOverlayAlpha else 0f
            val diagnostic = "$label elapsed=$elapsed samples=$values target=${profile.pressedOverlayAlpha}"
            assertTrue(diagnostic, elapsed in 300L..380L)
            // Do not accept a snap, a stalled animation, an overshoot or a replay.
            assertTrue(diagnostic, values.any { it > 0f && it < profile.pressedOverlayAlpha })
            assertTrue(diagnostic, values.all { it in 0f..profile.pressedOverlayAlpha })
            assertTrue(diagnostic, values.zipWithNext().all { (before, after) ->
                if (rising) after + 0.0001f >= before else after <= before + 0.0001f
            })
            assertEquals(diagnostic, end, values.last(), 0.0001f)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(0f, overlay, 0f); pressed.value = true }
        verifyRamp("press", rising = true)
        compose.runOnIdle { pressed.value = false }
        verifyRamp("release", rising = false)
        compose.runOnIdle { pressed.value = true }
        val active = samples(8)
        assertTrue("second press must have started before disabling: $active", active.any { it > 0f })
        compose.runOnIdle { enabled.value = false }
        val disabled = samples(2)
        assertEquals("disabled feedback must snap: $disabled", 0f, disabled.last(), 0f)
    }

    @Test fun entryFadesOnceAndModeOrEnabledChangesNeverReplayIt() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        compose.mainClock.autoAdvance = false
        val motion = mutableStateOf(AppearanceMotion.SYSTEM)
        val enabled = mutableStateOf(true)
        var alpha = 1f
        compose.setContent {
            val profile = currentDalveterMotionProfile(motion.value)
            val rendered = dalveterEntryAlpha(profile, enabled.value)
            SideEffect { alpha = rendered }
            Box(Modifier.size(64.dp))
        }
        compose.mainClock.advanceTimeBy(96)
        compose.runOnIdle { assertTrue(alpha >= 0.94f && alpha < 1f) }
        compose.mainClock.advanceTimeBy(320)
        compose.runOnIdle { assertEquals(1f, alpha, 0.0001f); enabled.value = false }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(1f, alpha, 0f); motion.value = AppearanceMotion.REDUCED; enabled.value = true }
        compose.mainClock.advanceTimeBy(96)
        compose.runOnIdle { assertEquals(1f, alpha, 0f); motion.value = AppearanceMotion.OFF }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(1f, alpha, 0f); motion.value = AppearanceMotion.SYSTEM }
        compose.mainClock.advanceTimeBy(96)
        compose.runOnIdle { assertEquals(1f, alpha, 0f) }
    }

    @Test fun realModifiersRetainGeometryAndPhysicalEdgeClickAfterEntryAndPress() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val motion = mutableStateOf(AppearanceMotion.SYSTEM)
        var clicks = 0
        compose.setContent {
            val source = remember { MutableInteractionSource() }
            Box(Modifier
                .size(64.dp)
                .testTag("motion-target")
                .dalveterEntryFade(motion.value)
                .background(Color.White)
                .dalveterPressFeedback(source, Color.Black, motion.value)
                .clickable(interactionSource = source, indication = null) { clicks++ })
        }
        val target = compose.onNodeWithTag("motion-target")
        target.assertIsDisplayed().assertHasClickAction().assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
        val original = target.getUnclippedBoundsInRoot()
        // A 1px-inset edge press would fail if visual feedback shrank hit geometry.
        target.performTouchInput { down(Offset(width - 1f, height - 1f)) }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, clicks) }
        assertEquals(original, target.getUnclippedBoundsInRoot())
        target.performTouchInput { up() }
        compose.runOnIdle { assertEquals(1, clicks); motion.value = AppearanceMotion.REDUCED }
        assertEquals(original, target.getUnclippedBoundsInRoot())
        target.performTouchInput { click(Offset(1f, 1f)) }
        compose.runOnIdle { assertEquals(2, clicks); motion.value = AppearanceMotion.OFF }
        assertEquals(original, target.getUnclippedBoundsInRoot())
        target.performTouchInput { click(Offset(1f, 1f)) }
        compose.runOnIdle { assertEquals(3, clicks) }
        assertEquals(original, target.getUnclippedBoundsInRoot())
    }
}
