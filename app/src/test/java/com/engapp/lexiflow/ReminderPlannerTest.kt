package com.engapp.lexiflow

import com.engapp.lexiflow.domain.ReminderPlanner
import com.engapp.lexiflow.domain.ReminderSnapshot
import com.engapp.lexiflow.ui.i18n.AppLang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderPlannerTest {

    private val warsaw: ZoneId = ZoneId.of("Europe/Warsaw")

    @Test
    fun computeNextReminder_sameDayFuture_schedulesToday() {
        val now = ZonedDateTime.of(2026, 12, 27, 18, 30, 0, 0, warsaw)
        val next = ReminderPlanner.computeNextReminder(now, hour = 20, minute = 0)
        assertTrue(next.isToday)
        assertEquals("20:00", next.formattedTime)
        assertEquals(90 * 60 * 1000L, next.delayMillis)
    }

    @Test
    fun computeNextReminder_pastTime_rollsToTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 27, 23, 10, 0, 0, warsaw)
        val next = ReminderPlanner.computeNextReminder(now, hour = 20, minute = 0)
        assertFalse(next.isToday)
        assertEquals("20:00", next.formattedTime)
        assertEquals((20 * 60 + 50) * 60 * 1000L, next.delayMillis)
    }

    @Test
    fun computeNextReminder_withinMinLead_rollsToTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 27, 19, 59, 30, 0, warsaw)
        val next = ReminderPlanner.computeNextReminder(now, hour = 20, minute = 0, minLeadSeconds = 60L)
        assertFalse(next.isToday)
        assertEquals(86_430_000L, next.delayMillis)
    }

    @Test
    fun computeNextReminder_rescheduleGuardPreventsSameEveningDoubleFire() {
        // Worker ran 15s early at 19:59:45 for 20:00 slot; 1h guard must push to tomorrow
        val now = ZonedDateTime.of(2026, 12, 27, 19, 59, 45, 0, warsaw)
        val next = ReminderPlanner.computeNextReminder(now, hour = 20, minute = 0, minLeadSeconds = 3600L)
        assertFalse(next.isToday)
        assertTrue(next.delayMillis > 23 * 3600 * 1000L)
    }

    @Test
    fun formatTime_clampsOutOfRangeValues() {
        assertEquals("00:00", ReminderPlanner.formatTime(-5, -1))
        assertEquals("23:59", ReminderPlanner.formatTime(99, 75))
        assertEquals("08:05", ReminderPlanner.formatTime(8, 5))
    }

    @Test
    fun pluralCardsPl_handlesPolishDeclension() {
        assertEquals("0 kart", ReminderPlanner.pluralCardsPl(0))
        assertEquals("1 kartę", ReminderPlanner.pluralCardsPl(1))
        assertEquals("2 karty", ReminderPlanner.pluralCardsPl(2))
        assertEquals("4 karty", ReminderPlanner.pluralCardsPl(4))
        assertEquals("5 kart", ReminderPlanner.pluralCardsPl(5))
        assertEquals("12 kart", ReminderPlanner.pluralCardsPl(12))
        assertEquals("14 kart", ReminderPlanner.pluralCardsPl(14))
        assertEquals("22 karty", ReminderPlanner.pluralCardsPl(22))
    }

    @Test
    fun evaluate_smartModeSkipsWhenNoDueAndGoalMet() {
        val snapshot = ReminderSnapshot(
            dueNow = 0,
            toLearnTotal = 10,
            todayReviews = 20,
            todayPoints = 180,
            dailyCardGoal = 15,
            dailyPointGoal = 150,
            streakDays = 4,
            displayName = "macvv"
        )
        val decision = ReminderPlanner.evaluate(snapshot, smartMode = true, lang = AppLang.PL)
        assertFalse(decision.shouldNotify)
        assertEquals("goal_met_and_no_due", decision.skipReason)
    }

    @Test
    fun evaluate_firesWhenSmartModeOffOrTestForced() {
        val snapshot = ReminderSnapshot(
            dueNow = 0,
            toLearnTotal = 10,
            todayReviews = 20,
            todayPoints = 180,
            dailyCardGoal = 15,
            dailyPointGoal = 150,
            streakDays = 4,
            displayName = "macvv"
        )
        val nonSmart = ReminderPlanner.evaluate(snapshot, smartMode = false, lang = AppLang.EN)
        assertTrue(nonSmart.shouldNotify)
        assertEquals(ReminderPlanner.ROUTE_REVIEWS_HUB, nonSmart.deepLinkRoute)

        val forced = ReminderPlanner.evaluate(snapshot, smartMode = true, lang = AppLang.PL, forceForTest = true)
        assertTrue(forced.shouldNotify)
        assertTrue(forced.title.contains("Test"))
        assertTrue(forced.body.contains("macvv"))
    }

    @Test
    fun evaluate_dueCardsAndStreakAtRisk_localizesPlAndEnWithSrsRoute() {
        val snapshot = ReminderSnapshot(
            dueNow = 5,
            toLearnTotal = 12,
            todayReviews = 0,
            todayPoints = 0,
            dailyCardGoal = 15,
            dailyPointGoal = 150,
            streakDays = 7,
            displayName = "macvv",
            sampleDueTerm = "ameliorate"
        )
        val pl = ReminderPlanner.evaluate(snapshot, smartMode = true, lang = AppLang.PL)
        assertTrue(pl.shouldNotify)
        assertEquals(ReminderPlanner.ROUTE_SRS_DUE, pl.deepLinkRoute)
        assertEquals(ReminderPlanner.ROUTE_REVIEWS_HUB, pl.secondaryRoute)
        assertNotNull(pl.secondaryActionLabel)
        assertTrue(pl.title.contains("7 dni"))
        assertTrue(pl.title.contains("5 kart"))
        assertTrue(pl.body.contains("macvv"))
        assertTrue(pl.body.contains("ameliorate"))

        val en = ReminderPlanner.evaluate(snapshot, smartMode = true, lang = AppLang.EN)
        assertTrue(en.shouldNotify)
        assertEquals(ReminderPlanner.ROUTE_SRS_DUE, en.deepLinkRoute)
        assertTrue(en.title.contains("7-day streak"))
        assertTrue(en.title.contains("5 cards"))
        assertTrue(en.body.contains("ameliorate"))
    }

    @Test
    fun computeNextReminder_springForwardDst_doesNotDriftByOneHour() {
        // 2026-03-29 in Europe/Warsaw jumps 02:00 -> 03:00
        val afterJump = ZonedDateTime.of(2026, 3, 29, 4, 0, 0, 0, warsaw)
        val next = ReminderPlanner.computeNextReminder(afterJump, hour = 2, minute = 30)
        assertFalse(next.isToday)
        assertEquals("02:30", next.formattedTime)
        val expectedTomorrow = ZonedDateTime.of(2026, 3, 30, 2, 30, 0, 0, warsaw)
        assertEquals(java.time.Duration.between(afterJump, expectedTomorrow).toMillis(), next.delayMillis)
    }

    @Test
    fun evaluate_singularPolishAndEnglishGrammar() {
        val oneDue = ReminderSnapshot(
            dueNow = 1,
            toLearnTotal = 1,
            todayReviews = 0,
            todayPoints = 0,
            dailyCardGoal = 10,
            dailyPointGoal = 100,
            streakDays = 1,
            displayName = "macvv",
            sampleDueTerm = "cogent"
        )
        val plOne = ReminderPlanner.evaluate(oneDue, smartMode = true, lang = AppLang.PL)
        assertTrue(plOne.title.contains("1 dzień"))
        assertTrue(plOne.title.contains("1 karta czeka"))
        assertTrue(plOne.bigText.contains("1 karta czeka"))

        val plNoStreak = ReminderPlanner.evaluate(oneDue.copy(streakDays = 0), smartMode = true, lang = AppLang.PL)
        assertTrue(plNoStreak.title.contains("1 karta do zrobienia"))

        val testForced = ReminderPlanner.evaluate(
            oneDue.copy(dueNow = 0, todayReviews = 10, todayPoints = 100, streakDays = 1),
            smartMode = true,
            lang = AppLang.PL,
            forceForTest = true
        )
        assertTrue(testForced.bigText.contains("seria: 1 dzień"))
        val testForcedEn = ReminderPlanner.evaluate(
            oneDue.copy(dueNow = 0, todayReviews = 10, todayPoints = 100, streakDays = 1),
            smartMode = true,
            lang = AppLang.EN,
            forceForTest = true
        )
        assertTrue(testForcedEn.bigText.contains("streak: 1 day,"))
    }

    @Test
    fun evaluate_zeroDueAndStreakAtRisk_warnsAndLinksToReviewsHub() {
        val snapshot = ReminderSnapshot(
            dueNow = 0,
            toLearnTotal = 6,
            todayReviews = 0,
            todayPoints = 0,
            dailyCardGoal = 15,
            dailyPointGoal = 150,
            streakDays = 3,
            displayName = "macvv"
        )
        val pl = ReminderPlanner.evaluate(snapshot, smartMode = true, lang = AppLang.PL)
        assertTrue(pl.shouldNotify)
        assertEquals(ReminderPlanner.ROUTE_REVIEWS_HUB, pl.deepLinkRoute)
        assertNull(pl.secondaryRoute)
        assertTrue(pl.title.contains("3 dni"))
    }

    @Test
    fun nextScheduleCaption_localizesTodayAndTomorrow() {
        val today = ReminderPlanner.computeNextReminder(
            ZonedDateTime.of(2026, 12, 27, 10, 0, 0, 0, warsaw), 20, 0
        )
        val tomorrow = ReminderPlanner.computeNextReminder(
            ZonedDateTime.of(2026, 12, 27, 22, 0, 0, 0, warsaw), 20, 0
        )
        assertEquals("Następne przypomnienie: dziś o 20:00", ReminderPlanner.nextScheduleCaption(today, AppLang.PL))
        assertEquals("Następne przypomnienie: jutro o 20:00", ReminderPlanner.nextScheduleCaption(tomorrow, AppLang.PL))
        assertEquals("Next reminder: today at 20:00", ReminderPlanner.nextScheduleCaption(today, AppLang.EN))
        assertEquals("Next reminder: tomorrow at 20:00", ReminderPlanner.nextScheduleCaption(tomorrow, AppLang.EN))
    }
}
