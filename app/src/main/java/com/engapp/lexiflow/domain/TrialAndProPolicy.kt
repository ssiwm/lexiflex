package com.engapp.lexiflow.domain

sealed class ProAccessState {
    data object ProUnlocked : ProAccessState()
    data class TrialActive(
        val daysRemaining: Int,
        val hoursRemaining: Int,
        val trialEndsAtMs: Long
    ) : ProAccessState()
    data class TrialExpired(
        val trialEndedAtMs: Long
    ) : ProAccessState()
}

object TrialAndProPolicy {
    const val PRO_PRODUCT_ID = "lexiflow_pro_unlock"
    const val DEFAULT_PRICE_LABEL_PL = "19,99 zł"
    const val DEFAULT_PRICE_LABEL_EN = "19.99 PLN"
    const val TRIAL_DURATION_DAYS = 7
    const val TRIAL_DURATION_MS = 7L * 24L * 60L * 60L * 1000L

    private val freeRoutesAfterTrial = setOf(
        "learn",
        "dictionary",
        "word",
        "settings",
        "profile",
        "onboarding",
        "pro_unlock"
    )

    fun evaluate(
        isProUnlocked: Boolean,
        trialStartedAtMs: Long,
        lastSeenAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): ProAccessState {
        if (isProUnlocked) return ProAccessState.ProUnlocked
        if (trialStartedAtMs <= 0L) {
            return ProAccessState.TrialActive(
                daysRemaining = TRIAL_DURATION_DAYS,
                hoursRemaining = TRIAL_DURATION_DAYS * 24,
                trialEndsAtMs = nowMs + TRIAL_DURATION_MS
            )
        }
        // Guard against clock rewind by never moving effective time backwards below lastSeenAtMs
        val effectiveNow = maxOf(nowMs, lastSeenAtMs, trialStartedAtMs)
        val endsAt = trialStartedAtMs + TRIAL_DURATION_MS
        val remainingMs = endsAt - effectiveNow
        if (remainingMs > 0L) {
            val hoursRemaining = ((remainingMs + 3_599_999L) / 3_600_000L).toInt().coerceAtLeast(1)
            val daysRemaining = ((remainingMs + 86_399_999L) / 86_400_000L).toInt().coerceIn(1, TRIAL_DURATION_DAYS)
            return ProAccessState.TrialActive(
                daysRemaining = daysRemaining,
                hoursRemaining = hoursRemaining,
                trialEndsAtMs = endsAt
            )
        }
        return ProAccessState.TrialExpired(trialEndedAtMs = endsAt)
    }

    fun hasFullAccess(state: ProAccessState): Boolean = state !is ProAccessState.TrialExpired

    fun isRouteFreeAfterTrial(baseRoute: String): Boolean {
        val clean = baseRoute.substringBefore("?").substringBefore("/").trim().lowercase()
        return clean in freeRoutesAfterTrial
    }
}
