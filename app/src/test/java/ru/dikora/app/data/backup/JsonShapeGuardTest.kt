package ru.dikora.app.data.backup

import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JsonShapeGuardTest {
    @Test
    fun missingOptionalFieldsAreAllowed() {
        requireSameObjectShape(JSONObject("""{"items":[{"id":"a"}]}"""),
            JSONObject("""{"items":[{"id":"a","note":null}],"version":1}"""))
    }

    @Test
    fun unknownNestedFieldsAreRejected() {
        val canonical = JSONObject("""{"items":[{"id":"a"}]}""")
        for (raw in listOf(
            """{"items":[{"id":"a","future":42}]}""",
            """{"items":[{"id":"a"}],"future":true}""",
            """{"items":[{"id":{"future":1}}]}""",
            """{"items":[{"id":"a"},{"id":"b"}]}""",
            """{"items":null}"""
        )) {
            assertTrue(runCatching { requireSameObjectShape(JSONObject(raw), canonical) }.isFailure)
        }
    }

    @Test
    fun strictGuardRejectsDuplicateAndTrailingContent() {
        for (raw in listOf("""{"a":1,"a":2}""", """{"a":1} trailing""")) {
            assertTrue(runCatching { guardBackupJson(raw, '{') }.isFailure)
        }
    }
}
