package ru.dikora.app.data.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFollowUpPolicyTest {
    @Test fun mapAndQuietAreNotPronounFollowUps() {
        assertFalse(AiFollowUpPolicy.isFollowUp("карта"))
        assertFalse(AiFollowUpPolicy.isFollowUp("тихо"))
        assertFalse(AiFollowUpPolicy.isFollowUp("покажи маршрут"))
        assertTrue(AiFollowUpPolicy.isFollowUp("подробнее"))
        assertNull(AiFollowUpPolicy.previousTopic("карта", listOf("Где ночевать у Байкала?")))
    }

    @Test fun longTextIsNotAFollowUp() {
        assertFalse(AiFollowUpPolicy.isFollowUp("подробнее " + "слово ".repeat(40)))
    }
}
