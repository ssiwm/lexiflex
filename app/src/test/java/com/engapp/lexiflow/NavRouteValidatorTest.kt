package com.engapp.lexiflow

import com.engapp.lexiflow.domain.NavRouteValidator
import com.engapp.lexiflow.domain.ReminderPlanner
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavRouteValidatorTest {

    @Test
    fun allowsReminderWidgetAndKnownRoutes() {
        assertTrue(NavRouteValidator.isAllowedStartRoute(ReminderPlanner.ROUTE_SRS_DUE))
        assertTrue(NavRouteValidator.isAllowedStartRoute("srs_session?mode=ADAPTIVE"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("srs_session?mode=CLOZE&deck=LEECHES&limit=10&trackId=cpe_core"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("srs_session?mode=ACTIVE_RECALL&deck=DUE_NOW&limit=20&trackId="))
        assertTrue(NavRouteValidator.isAllowedStartRoute("srs_session?mode=SPEAKING&deck=DUE_NOW&limit=10&trackId="))
        assertTrue(NavRouteValidator.isAllowedStartRoute("audio_commute"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("learn"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("idioms"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("phrasals"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("writing"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("quiz_arena"))
        assertTrue(NavRouteValidator.isAllowedStartRoute("quiz_arena?daily=true"))
    }

    @Test
    fun rejectsUnknownOrMalformedRoutes() {
        assertFalse(NavRouteValidator.isAllowedStartRoute(null))
        assertFalse(NavRouteValidator.isAllowedStartRoute(""))
        assertFalse(NavRouteValidator.isAllowedStartRoute("does_not_exist"))
        assertFalse(NavRouteValidator.isAllowedStartRoute("word/999"))
        assertFalse(NavRouteValidator.isAllowedStartRoute("srs_session?mode=evil&foo=bar"))
        assertFalse(NavRouteValidator.isAllowedStartRoute("settings"))
    }
}
