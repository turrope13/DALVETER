package ru.dikora.app.data.weather

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CancellationException

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class V294DynamicalAdmissionTest {
    private val now=1798769430143L
    private fun context(): Context {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences(DynamicalRequestGate.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        return ctx
    }

    @Test fun reservationIsDurableBeforeNetworkAndBlocksRapidRegionSwitch() {
        val ctx=context()
        assertEquals("V294_DURABLE_ADMISSION",DynamicalAdmission.Allowed,DynamicalRequestGate(ctx).reserve("RU-KIR",now,{}))
        val gate=DynamicalRequestGate(ctx)
        assertEquals(DynamicalAdmission.Wait(299),gate.reserve("RU-KIR",now+1_000,{}))
        assertEquals(DynamicalAdmission.Wait(14),gate.reserve("RU-PRI",now+1_000,{}))
        assertEquals(DynamicalAdmission.Allowed,gate.reserve("RU-PRI",now+15_000,{}))
        assertEquals(DynamicalAdmission.Allowed,gate.reserve("RU-KIR",now+300_000,{}))
    }

    @Test fun retryAfterAffectsAllRegionsAndSurvivesReopening() {
        val ctx=context()
        val gate=DynamicalRequestGate(ctx)
        assertEquals("V294_RETRY_ADMISSION",DynamicalAdmission.Allowed,gate.reserve("RU-KIR",now,{}))
        assertTrue(gate.defer("RU-KIR",now+1_000,"900"))
        val reopened=DynamicalRequestGate(ctx)
        assertEquals(DynamicalAdmission.Wait(899),reopened.reserve("RU-PRI",now+2_000,{}))
        assertEquals(DynamicalAdmission.Wait(1),reopened.reserve("RU-KIR",now+900_000,{}))
        assertEquals(DynamicalAdmission.Allowed,reopened.reserve("RU-KIR",now+901_000,{}))
    }

    @Test fun cancellationAndUnknownRegionDoNotConsumeReservation() {
        val ctx=context()
        val gate=DynamicalRequestGate(ctx)
        assertTrue(runCatching { gate.reserve("RU-KIR",now,{throw CancellationException("consent revoked")}) }.exceptionOrNull() is CancellationException)
        assertEquals(DynamicalAdmission.Unavailable,gate.reserve("APP-CRIMEA",now,{}))
        assertEquals("V294_CANCELLATION_NO_WRITE",DynamicalAdmission.Allowed,gate.reserve("RU-KIR",now,{}))
    }

    @Test fun malformedDurableStateFailsClosedWithoutOverwriting() {
        val ctx=context()
        val prefs=ctx.getSharedPreferences(DynamicalRequestGate.PREFERENCES_NAME,Context.MODE_PRIVATE)
        assertTrue(prefs.edit().putString("globalNextAllowedAt","invalid").commit())
        assertEquals(DynamicalAdmission.Unavailable,DynamicalRequestGate(ctx).reserve("RU-KIR",now,{}))
        assertEquals("invalid",prefs.getString("globalNextAllowedAt",null))
        assertEquals(DynamicalAdmission.Unavailable,DynamicalRequestGate(ctx).reserve("RU-KIR",0L,{}))
    }
}
