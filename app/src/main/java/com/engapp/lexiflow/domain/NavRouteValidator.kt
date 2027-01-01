package com.engapp.lexiflow.domain

object NavRouteValidator {

    private val exactAllowedRoutes = setOf(
        "learn",
        "reviews",
        "dictionary",
        "tracks",
        "writing",
        "audio_commute",
        "idioms",
        "phrasals",
        "quiz_arena",
        "quiz_arena?daily=true",
        "polish_traps_quiz",
        "roleplay",
        ReminderPlanner.ROUTE_SRS_DUE
    )

    private val srsSessionRegex = Regex(
        "^srs_session\\?mode=[A-Z_]+(&deck=[A-Z0-9_]+)?(&limit=\\d{1,3})?(&trackId=[a-zA-Z0-9_-]*)?$"
    )

    fun isAllowedStartRoute(route: String?): Boolean {
        val clean = route?.trim().orEmpty()
        if (clean.isEmpty()) return false
        return clean in exactAllowedRoutes || srsSessionRegex.matches(clean)
    }
}
