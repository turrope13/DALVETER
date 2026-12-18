package ru.dikora.app.ui.screens

internal fun plannerDraftScopeKey(planId: String?, creationId: String): String =
    if (planId == null) "new:$creationId" else "edit:$planId"

internal fun plannerDraftStateEnvelope(scope: String, value: Any?): List<Any?> = listOf(scope, value)

internal fun plannerDraftStateMatches(scope: String, envelope: List<Any?>): Boolean =
    envelope.size == 2 && envelope[0] == scope
