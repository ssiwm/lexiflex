package com.engapp.lexiflow.domain

import com.engapp.lexiflow.ui.i18n.AppLang
import java.time.Duration
import java.time.ZonedDateTime
import java.util.Locale

data class ReminderSnapshot(
    val dueNow: Int,
    val toLearnTotal: Int,
    val todayReviews: Int,
    val todayPoints: Int,
    val dailyCardGoal: Int,
    val dailyPointGoal: Int,
    val streakDays: Int,
    val displayName: String = "",
    val sampleDueTerm: String = ""
)

data class ReminderDecision(
    val shouldNotify: Boolean,
    val title: String,
    val body: String,
    val bigText: String,
    val actionLabel: String,
    val secondaryActionLabel: String?,
    val deepLinkRoute: String,
    val secondaryRoute: String?,
    val skipReason: String = ""
)

data class NextReminderInfo(
    val delayMillis: Long,
    val isToday: Boolean,
    val formattedTime: String
)

object ReminderPlanner {
    const val ROUTE_SRS_DUE = "srs_session?mode=ADAPTIVE&deck=DUE_NOW&limit=20&trackId="
    const val ROUTE_REVIEWS_HUB = "reviews"

    fun formatTime(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun computeNextReminder(
        now: ZonedDateTime,
        hour: Int,
        minute: Int,
        minLeadSeconds: Long = 60L
    ): NextReminderInfo {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        // Build from LocalDate so spring-forward DST never drifts tomorrow's reminder by +1h
        val todayTarget = now.toLocalDate().atTime(h, m).atZone(now.zone)
        val secondsUntilToday = Duration.between(now, todayTarget).seconds
        val isToday = secondsUntilToday >= minLeadSeconds
        val target = if (isToday) todayTarget else now.toLocalDate().plusDays(1).atTime(h, m).atZone(now.zone)
        val delayMillis = Duration.between(now, target).toMillis().coerceAtLeast(1_000L)
        return NextReminderInfo(
            delayMillis = delayMillis,
            isToday = isToday,
            formattedTime = formatTime(h, m)
        )
    }

    fun nextScheduleCaption(info: NextReminderInfo, lang: AppLang): String =
        if (info.isToday) {
            lang.pick(
                "Następne przypomnienie: dziś o ${info.formattedTime}",
                "Next reminder: today at ${info.formattedTime}"
            )
        } else {
            lang.pick(
                "Następne przypomnienie: jutro o ${info.formattedTime}",
                "Next reminder: tomorrow at ${info.formattedTime}"
            )
        }

    fun pluralCardsPl(count: Int): String {
        val n = count.coerceAtLeast(0)
        val mod10 = n % 10
        val mod100 = n % 100
        val noun = when {
            n == 1 -> "kartę"
            mod10 in 2..4 && mod100 !in 12..14 -> "karty"
            else -> "kart"
        }
        return "$n $noun"
    }

    fun pluralDaysPl(count: Int): String {
        val n = count.coerceAtLeast(0)
        return if (n == 1) "1 dzień" else "$n dni"
    }

    fun pluralCardsWaitingPl(count: Int): String {
        val n = count.coerceAtLeast(0)
        val mod10 = n % 10
        val mod100 = n % 100
        return when {
            n == 1 -> "1 karta czeka"
            mod10 in 2..4 && mod100 !in 12..14 -> "$n karty czekają"
            else -> "$n kart czeka"
        }
    }

    fun pluralCardsNomPl(count: Int): String {
        val n = count.coerceAtLeast(0)
        val mod10 = n % 10
        val mod100 = n % 100
        val noun = when {
            n == 1 -> "karta"
            mod10 in 2..4 && mod100 !in 12..14 -> "karty"
            else -> "kart"
        }
        return "$n $noun"
    }

    fun pluralDaysEn(count: Int): String =
        if (count == 1) "1 day" else "$count days"

    fun pluralCardsEn(count: Int): String =
        if (count == 1) "1 card" else "$count cards"

    fun evaluate(
        snapshot: ReminderSnapshot,
        smartMode: Boolean,
        lang: AppLang,
        forceForTest: Boolean = false
    ): ReminderDecision {
        val cardGoal = snapshot.dailyCardGoal.coerceAtLeast(1)
        val pointGoal = snapshot.dailyPointGoal.coerceAtLeast(1)
        val goalMet = snapshot.todayReviews >= cardGoal || snapshot.todayPoints >= pointGoal
        val streakAtRisk = snapshot.streakDays > 0 && snapshot.todayReviews == 0 && snapshot.todayPoints == 0

        if (!forceForTest && smartMode && snapshot.dueNow == 0 && goalMet) {
            return ReminderDecision(
                shouldNotify = false,
                title = "",
                body = "",
                bigText = "",
                actionLabel = "",
                secondaryActionLabel = null,
                deepLinkRoute = ROUTE_REVIEWS_HUB,
                secondaryRoute = null,
                skipReason = "goal_met_and_no_due"
            )
        }

        val name = snapshot.displayName.trim().take(24)
        val namePrefix = if (name.isNotBlank()) "$name, " else ""
        val term = snapshot.sampleDueTerm.trim()
        val samplePl = if (term.isNotBlank()) " (np. „$term”)" else ""
        val sampleEn = if (term.isNotBlank()) " (e.g. \"$term\")" else ""
        val streakDays = snapshot.streakDays

        return when {
            snapshot.dueNow > 0 && streakAtRisk -> {
                val cardsPl = pluralCardsPl(snapshot.dueNow)
                val cardsWaitPl = pluralCardsWaitingPl(snapshot.dueNow)
                val daysPl = pluralDaysPl(streakDays)
                val cardsEn = pluralCardsEn(snapshot.dueNow)
                val title = lang.pick(
                    "Chroń serię $daysPl • $cardsWaitPl",
                    "Protect your $streakDays-day streak • $cardsEn due"
                )
                val body = lang.pick(
                    "${namePrefix}zrób szybką powtórkę$samplePl, żeby nie przerwać serii.",
                    "${namePrefix}do a quick review$sampleEn to keep your streak alive."
                )
                val bigText = lang.pick(
                    "${namePrefix}dzisiaj masz jeszcze 0 pkt, a w kolejce SRS $cardsWaitPl$samplePl. Wystarczy 2–3 minuty, aby utrzymać serię $daysPl.",
                    "${namePrefix}you have 0 pts so far today and $cardsEn waiting in SRS$sampleEn. Just 2–3 minutes will protect your $streakDays-day streak."
                )
                ReminderDecision(
                    shouldNotify = true,
                    title = title,
                    body = body,
                    bigText = bigText,
                    actionLabel = lang.pick("Powtórz teraz", "Review now"),
                    secondaryActionLabel = lang.pick("Panel powtórek", "Reviews Hub"),
                    deepLinkRoute = ROUTE_SRS_DUE,
                    secondaryRoute = ROUTE_REVIEWS_HUB
                )
            }

            snapshot.dueNow > 0 -> {
                val cardsNomPl = pluralCardsNomPl(snapshot.dueNow)
                val cardsWaitPl = pluralCardsWaitingPl(snapshot.dueNow)
                val cardsEn = pluralCardsEn(snapshot.dueNow)
                val title = lang.pick(
                    "Czas na powtórkę • $cardsNomPl do zrobienia",
                    "Review time • $cardsEn due"
                )
                val body = lang.pick(
                    "${namePrefix}wróć do kart SRS$samplePl • dziś ${snapshot.todayPoints}/$pointGoal pkt.",
                    "${namePrefix}revisit your SRS cards$sampleEn • today ${snapshot.todayPoints}/$pointGoal pts."
                )
                val bigText = lang.pick(
                    "${namePrefix}w kolejce SRS $cardsWaitPl$samplePl. Dzisiejszy wynik: ${snapshot.todayPoints}/$pointGoal pkt i ${snapshot.todayReviews}/$cardGoal powtórek.",
                    "${namePrefix}you have $cardsEn ready in your SRS queue$sampleEn. Today's progress: ${snapshot.todayPoints}/$pointGoal pts and ${snapshot.todayReviews}/$cardGoal reviews."
                )
                ReminderDecision(
                    shouldNotify = true,
                    title = title,
                    body = body,
                    bigText = bigText,
                    actionLabel = lang.pick("Powtórz teraz", "Review now"),
                    secondaryActionLabel = lang.pick("Panel powtórek", "Reviews Hub"),
                    deepLinkRoute = ROUTE_SRS_DUE,
                    secondaryRoute = ROUTE_REVIEWS_HUB
                )
            }

            forceForTest && goalMet -> {
                val title = lang.pick(
                    "Test powiadomienia LexiFlow",
                    "LexiFlow test notification"
                )
                val body = lang.pick(
                    "${namePrefix}powiadomienia działają! Dziś ${snapshot.todayPoints}/$pointGoal pkt (tryb inteligentny pominąłby przypomnienie).",
                    "${namePrefix}notifications work! Today ${snapshot.todayPoints}/$pointGoal pts (smart mode would skip this reminder)."
                )
                val bigText = lang.pick(
                    "${namePrefix}powiadomienia działają poprawnie! Zaległe karty: 0, seria: ${pluralDaysPl(streakDays)}, wynik dziś: ${snapshot.todayPoints}/$pointGoal pkt. Tryb inteligentny nie wysłałby dziś prawdziwego alertu.",
                    "${namePrefix}notifications are working properly! Due cards: 0, streak: ${pluralDaysEn(streakDays)}, today: ${snapshot.todayPoints}/$pointGoal pts. Smart mode would stay quiet when you're all caught up."
                )
                ReminderDecision(
                    shouldNotify = true,
                    title = title,
                    body = body,
                    bigText = bigText,
                    actionLabel = lang.pick("Otwórz Powtórki", "Open Reviews"),
                    secondaryActionLabel = null,
                    deepLinkRoute = ROUTE_REVIEWS_HUB,
                    secondaryRoute = null
                )
            }

            streakAtRisk -> {
                val daysPl = pluralDaysPl(streakDays)
                val title = lang.pick(
                    "Utrzymaj serię $daysPl w LexiFlow",
                    "Keep your $streakDays-day streak in LexiFlow"
                )
                val body = lang.pick(
                    "${namePrefix}0 pkt dzisiaj — krótka sesja C1–C2 zabezpieczy Twoją serię.",
                    "${namePrefix}0 pts today — a quick C1–C2 session keeps your streak alive."
                )
                val bigText = lang.pick(
                    "${namePrefix}nie masz jeszcze żadnej aktywności dzisiaj (0/$pointGoal pkt). Otwórz Powtórki, aby zrobić szybki quiz lub utrwalić słówka z listy.",
                    "${namePrefix}no activity logged yet today (0/$pointGoal pts). Open Reviews for a fast quiz or vocab refresh to keep your $streakDays-day streak."
                )
                ReminderDecision(
                    shouldNotify = true,
                    title = title,
                    body = body,
                    bigText = bigText,
                    actionLabel = lang.pick("Otwórz Powtórki", "Open Reviews"),
                    secondaryActionLabel = null,
                    deepLinkRoute = ROUTE_REVIEWS_HUB,
                    secondaryRoute = null
                )
            }

            else -> {
                val title = lang.pick(
                    "Codzienna dawka C1–C2",
                    "Your daily C1–C2 boost"
                )
                val body = lang.pick(
                    "${namePrefix}brak zaległych kart • dziś ${snapshot.todayPoints}/$pointGoal pkt. Czas na krótki quiz?",
                    "${namePrefix}no overdue cards • today ${snapshot.todayPoints}/$pointGoal pts. Ready for a quick quiz?"
                )
                val bigText = lang.pick(
                    "${namePrefix}masz 0 zaległych kart SRS (${snapshot.toLearnTotal} w nauce). Dzisiejszy postęp: ${snapshot.todayPoints}/$pointGoal pkt. Wybierz quiz lub szybkie odsłuchanie UK.",
                    "${namePrefix}you have 0 overdue SRS cards (${snapshot.toLearnTotal} learning). Today's progress: ${snapshot.todayPoints}/$pointGoal pts. Jump into a quiz or UK listening session."
                )
                ReminderDecision(
                    shouldNotify = true,
                    title = title,
                    body = body,
                    bigText = bigText,
                    actionLabel = lang.pick("Otwórz Powtórki", "Open Reviews"),
                    secondaryActionLabel = null,
                    deepLinkRoute = ROUTE_REVIEWS_HUB,
                    secondaryRoute = null
                )
            }
        }
    }
}
