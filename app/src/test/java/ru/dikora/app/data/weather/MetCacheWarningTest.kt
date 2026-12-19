package ru.dikora.app.data.weather

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetCacheWarningTest {
    @Test fun futureFetchAndExpiredCacheAreDistinct() {
        assertNull(MetCacheWarning.describe(100L, 200L, 150L))
        val future = MetCacheWarning.describe(200L, 300L, 100L)
        assertNotNull(future)
        assertTrue(future!!.contains("будущем"))
        val stale = MetCacheWarning.describe(100L, 150L, 200L)
        assertNotNull(stale)
        assertTrue(stale!!.contains("устарел"))
        assertNull(MetCacheWarning.describe(100L, 50L, 200L))
        assertNull(MetCacheWarning.describe(0L, 200L, 100L))
    }
}
