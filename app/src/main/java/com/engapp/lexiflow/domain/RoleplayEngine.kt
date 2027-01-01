package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.AppLang
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID
import kotlin.random.Random

data class RoleplayScenario(
    val id: String,
    val title: String,
    val roleTitle: String,
    val registerBadge: String,
    val settingPl: String,
    val settingEn: String,
    val openingLineEn: String,
    val followUpPrompts: List<String>,
    val isCustom: Boolean = false,
    val levelBand: String = "C1–C2"
) {
    fun setting(lang: AppLang): String = lang.pick(settingPl, settingEn)
}

data class RoleplayMessage(
    val id: String = "",
    val fromUser: Boolean = false,
    val text: String = "",
    val microFeedbackPl: String = "",
    val c2Upgrade: String = "",
    val usedTargets: List<String> = emptyList(),
    val turnScore: Int = 0
)

data class RoleplayTurnResult(
    val partnerReplyEn: String,
    val microFeedbackPl: String,
    val c2RewriteSuggestion: String,
    val newlyUsedTargets: List<String>,
    val turnScore: Int,
    val sessionSummaryPl: String = "",
    val providerUsed: String = "OFFLINE_COACH"
)

object RoleplayEngine {

    val scenarios: List<RoleplayScenario> = listOf(
        RoleplayScenario(
            id = "boardroom",
            title = "City of London Boardroom",
            roleTitle = "Finance Director",
            registerBadge = "Executive",
            settingPl = "Zarząd naciska na cięcia kosztów w Q3. Obroń strategiczną inwestycję, używając precyzyjnego języka biznesowego C1–C2.",
            settingEn = "The board is pushing for Q3 cost cuts. Defend a strategic investment using crisp C1–C2 executive language.",
            openingLineEn = "Morning. The board is nervous about Q3 margins, and several non-execs want us to freeze the R&D budget immediately. Why shouldn't we pull the plug today?",
            followUpPrompts = listOf(
                "That's a bold claim, though shareholders will want concrete evidence rather than optimism. How do we frame the risk honestly?",
                "Fair point. If we proceed, what single safeguard keeps this from quietly ballooning over the next two quarters?",
                "Right, I'll take that to the chair this afternoon. Give me a crisp closing pitch I can quote verbatim."
            )
        ),
        RoleplayScenario(
            id = "bbc_interview",
            title = "Live Broadcast Interview",
            roleTitle = "Political Journalist",
            registerBadge = "Journalistic",
            settingPl = "Wywiad radiowy na żywo o regulacji AI i odpowiedzialności firm. Zachowaj chłodną elokwencję pod presją trudnych pytań.",
            settingEn = "Live broadcast interview on AI regulation and corporate accountability. Stay articulate and composed under tough questioning.",
            openingLineEn = "Welcome to the programme. Critics say your new AI framework sounds polished on paper but leaves ordinary citizens exposed. Surely you're just buying time?",
            followUpPrompts = listOf(
                "With respect, listeners have heard promises of oversight before. What happens the moment a major firm misses the deadline?",
                "So you admit the current rules aren't watertight—what stops lobbyists from watering them down further?",
                "We're almost out of time. In one sharp sentence, why should the public trust your roadmap?"
            )
        ),
        RoleplayScenario(
            id = "london_pub",
            title = "London Pub Banter",
            roleTitle = "Witty British Colleague",
            registerBadge = "Native UK",
            settingPl = "Luźna rozmowa po pracy w londyńskim pubie o chaotycznej reorganizacji w firmie. Użyj naturalnych brytyjskich idiomów i phrasali.",
            settingEn = "After-work chat in a London pub about a chaotic company reorganisation. Use natural British idioms and phrasal verbs.",
            openingLineEn = "Pint's on me—you look like you've survived a week from hell. Between us, how badly did the 'agile reorganisation' actually go down in your team?",
            followUpPrompts = listOf(
                "Brilliant, I knew someone would eventually say it out loud. Did management take it on the chin or spin it as a 'learning opportunity'?",
                "Classic Whitehall-grade understatement, that. Are you sticking around or quietly polishing the CV?",
                "Honestly, you've earned a proper weekend off. Any chance next month calms down, or are we bracing for round two?"
            )
        ),
        RoleplayScenario(
            id = "oxford_tutorial",
            title = "University Tutorial Debate",
            roleTitle = "Socratic Don",
            registerBadge = "Academic C2",
            settingPl = "Indywidualny tutorial akademicki — profesor bezlitośnie testuje założenia Twojej tezy. Odpowiadaj z precyzją logiczną C2.",
            settingEn = "One-to-one academic tutorial — your tutor ruthlessly tests the premises of your argument. Respond with C2 logical precision.",
            openingLineEn = "Do sit down. Your essay advances an intriguing thesis, yet paragraph three rests on a remarkably fragile assumption. Defend your premise before we move on.",
            followUpPrompts = listOf(
                "You've sidestepped the counter-example rather gracefully. How would your framework accommodate evidence that plainly contradicts it?",
                "Hmm, eloquent phrasing—still, clarity beats ornament. Distinguish the cause from the mere symptom here.",
                "Splendid sparring today. Offer one nuanced caveat that would make your argument virtually unassailable."
            )
        ),
        RoleplayScenario(
            id = "whitehall_briefing",
            title = "Whitehall Policy Briefing",
            roleTitle = "Permanent Secretary",
            registerBadge = "Diplomacy & Law",
            settingPl = "Poranny briefing kryzysowy przed szczytem handlowym. Przedstaw twardą rekomendację dyplomatyczną w rejestrze formalnym.",
            settingEn = "Early-morning crisis briefing ahead of a trade summit. Deliver a firm diplomatic recommendation in a formal register.",
            openingLineEn = "Thank you for coming in early. Talks stalled overnight over retaliatory tariffs and the Minister needs a briefing note in ten minutes. What's our sharpest move?",
            followUpPrompts = listOf(
                "Understood—and if our counterparts refuse to budge publicly, what discreet concession keeps the channel alive?",
                "Legal counsel worries a unilateral clause invites immediate escalation. How do we balance firmness with restraint?",
                "Very good. Sum up our bottom line for the press briefing without boxing the Minister into a corner."
            )
        ),
        RoleplayScenario(
            id = "b1_b2_london_hotel",
            title = "London Hotel Check-In",
            roleTitle = "Hotel Receptionist",
            registerBadge = "Travel B1–B2",
            levelBand = "B1–B2",
            settingPl = "W Twojej rezerwacji w londyńskim hotelu wkradł się błąd — pokój jest za głośny i brakuje śniadania. Uprzejmie wyjaśnij problem i wynegocjuj rozwiązanie.",
            settingEn = "There is a mix-up with your London hotel booking — the room is noisy and breakfast is missing. Politely explain the issue and arrange a better option.",
            openingLineEn = "Good afternoon, welcome to the Bloomsbury Gate Hotel. I can see your booking here for three nights—is there anything I can help you with before you head up?",
            followUpPrompts = listOf(
                "I'm terribly sorry about that! I can move you to a quieter room on the fourth floor tonight—would you like breakfast included as well?",
                "That sounds completely fair. Would you prefer a late checkout on Sunday or a voucher for our downstairs café?",
                "All sorted—here is your new key card. Just let us know at reception if anything else comes up during your stay."
            )
        ),
        RoleplayScenario(
            id = "b1_b2_team_standup",
            title = "Team Stand-Up Meeting",
            roleTitle = "Project Manager",
            registerBadge = "Workplace B1–B2",
            levelBand = "B1–B2",
            settingPl = "Poranny stand-up projektowy: wyjaśnij, co udało się skończyć, co się opóźnia i jakiej pomocy potrzebujesz od zespołu.",
            settingEn = "Morning project stand-up: share what you finished, explain a small delay, and ask your team for clear support.",
            openingLineEn = "Morning everyone! Let's do a quick check-in before Friday's launch. How are things looking on your side—are we still on track?",
            followUpPrompts = listOf(
                "Thanks for flagging that early. What's the main blocker right now, and who do you need to pair up with today?",
                "Makes sense. If we move that extra task to Monday, can we still hit the core deadline without rushing quality?",
                "Great update, really clear. I'll note that on the board—good luck wrapping it up!"
            )
        ),
        RoleplayScenario(
            id = "b1_b2_job_interview",
            title = "Mid-Level Job Interview",
            roleTitle = "Hiring Manager",
            registerBadge = "Career B2",
            levelBand = "B1–B2",
            settingPl = "Rozmowa o pracę na poziomie B2 w międzynarodowej firmie. Opisz swoje mocne strony, przykład wyzwania z poprzedniej pracy i motywację.",
            settingEn = "B2-level job interview at an international company. Highlight your strengths, describe a past challenge you solved, and explain your motivation.",
            openingLineEn = "Thanks for joining us today. We really liked your CV—could you briefly tell me about a recent project you're proud of and what role you played?",
            followUpPrompts = listOf(
                "That's a strong example. Tell me about a time something didn't go to plan—how did you handle the setback?",
                "Good approach. How do you usually stay organised when you're juggling several tight deadlines at once?",
                "Thanks, it's been lovely chatting with you. Do you have one quick question about the team or how we work?"
            )
        ),
        RoleplayScenario(
            id = "b1_b2_cafe_chat",
            title = "Weekend Catch-Up at a Café",
            roleTitle = "British Friend",
            registerBadge = "Everyday B1–B2",
            levelBand = "B1–B2",
            settingPl = "Swobodna kawa ze znajomym z Wielkiej Brytanii po intensywnym miesiącu. Opowiedz o planach, pracy i ulubionym sposobie na odpoczynek.",
            settingEn = "Relaxed coffee catch-up with a British friend after a busy month. Chat naturally about plans, work, and how you unwind.",
            openingLineEn = "Grab a seat! I've ordered us two flat whites. Feels like ages since we last caught up—how have you been getting on?",
            followUpPrompts = listOf(
                "No way, that sounds hectic! Have you managed to get any proper downtime, or have you been flat out all week?",
                "I've been meaning to try that too. Are you free next weekend if we organise a proper day out?",
                "This was just what I needed—let's definitely not leave it so long next time!"
            )
        )
    )

    fun scenariosForBand(band: com.engapp.lexiflow.data.local.LevelBand): List<RoleplayScenario> = when (band) {
        com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> scenarios.filter { it.levelBand == "B1–B2" }.ifEmpty { scenarios }
        com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> scenarios.filter { it.levelBand == "C1–C2" }.ifEmpty { scenarios }
        com.engapp.lexiflow.data.local.LevelBand.ALL -> scenarios
    }

    fun pickMissionWords(
        toLearn: List<VocabEntryEntity>,
        allEntries: List<VocabEntryEntity>,
        scenario: RoleplayScenario,
        count: Int = 4,
        seed: Int = 0
    ): List<VocabEntryEntity> {
        val rng = Random(seed * 41 + scenario.id.hashCode())
        val prioritised = (
            toLearn.shuffled(rng) +
                allEntries.sortedBy { it.frequencyRank }.take(120).shuffled(rng) +
                allEntries.shuffled(rng)
            )
            .distinctBy { it.id }
        return prioritised.take(count.coerceAtLeast(1))
    }

    fun detectUsedTargets(userText: String, missionWords: List<VocabEntryEntity>): List<String> {
        if (userText.isBlank() || missionWords.isEmpty()) return emptyList()
        val analyzed = ArticleAnalyzer.analyzeArticle(userText, missionWords)
            .uniqueMatchedEntries
            .map { it.term }
            .toMutableSet()

        // Extra light stem safety net for partial idiom citations or inflections (diacritic-folded, Unicode boundaries)
        val low = ArticleAnalyzer.foldDiacritics(userText.lowercase())
        missionWords.forEach { w ->
            val term = w.term.trim()
            if (term !in analyzed && !term.contains(' ') && term.length >= 5) {
                val lowTerm = ArticleAnalyzer.foldDiacritics(term.lowercase())
                val alternatives = mutableListOf(
                    "${Regex.escape(lowTerm)}(?:s|es|ed|ing|er|est|ly)?"
                )
                if (lowTerm.endsWith("e") && !lowTerm.endsWith("ee")) {
                    val eStem = lowTerm.dropLast(1)
                    alternatives.add("${Regex.escape(eStem)}(?:ing|ed|er|est|en)")
                } else if (lowTerm.endsWith("y") && lowTerm[lowTerm.length - 2] !in setOf('a', 'e', 'i', 'o', 'u')) {
                    val yStem = lowTerm.dropLast(1)
                    alternatives.add("${Regex.escape(yStem)}(?:ies|ied|ier|iest|ily)")
                }
                val matchRx = Regex("(?<![\\p{L}\\p{N}])(?:${alternatives.joinToString("|")})(?![\\p{L}\\p{N}])")
                if (matchRx.containsMatchIn(low)) {
                    analyzed.add(term)
                }
            }
        }
        return analyzed.toList()
    }

    fun offlinePartnerTurn(
        scenario: RoleplayScenario,
        missionWords: List<VocabEntryEntity>,
        alreadyUsedTerms: Set<String>,
        userMessage: String,
        turnNumber: Int,
        maxTurns: Int,
        lang: AppLang = AppLang.PL
    ): RoleplayTurnResult {
        val newlyUsed = detectUsedTargets(userMessage, missionWords)
            .filter { it !in alreadyUsedTerms }
        val allUsedNow = alreadyUsedTerms + newlyUsed
        val remaining = missionWords.filter { it.term !in allUsedNow }
        val wordCount = userMessage.trim().split(Regex("\\s+")).count { it.isNotBlank() }

        val score = (
            6 +
                (if (wordCount >= 12) 1 else 0) +
                (if (newlyUsed.isNotEmpty()) 2 else 0) +
                (if (userMessage.trim().endsWith(".") || userMessage.trim().endsWith("?") || userMessage.trim().endsWith("!")) 1 else 0)
            ).coerceIn(4, 10)

        val feedback = buildString {
            append(
                lang.pick(
                    "Tryb offline coach (dodaj klucz AI w Ustawieniach, aby włączyć pełny dialog LLM). ",
                    "Offline coach mode (add an AI key in Settings to unlock full LLM dialogue). "
                )
            )
            if (newlyUsed.isNotEmpty()) {
                append(
                    lang.pick(
                        "Świetnie! Wpleciono wyrażenie misji: ${newlyUsed.joinToString(", ")}. ",
                        "Great! You worked in mission expression(s): ${newlyUsed.joinToString(", ")}. "
                    )
                )
            } else if (remaining.isNotEmpty()) {
                append(
                    lang.pick(
                        "Spróbuj w kolejnej turze użyć np. „${remaining.first().term}”. ",
                        "Next turn, try weaving in “${remaining.first().term}”. "
                    )
                )
            }
            if (wordCount < 10) {
                append(
                    lang.pick(
                        "Warto rozbudować wypowiedź do min. 12–18 słów dla płynności ${scenario.levelBand}.",
                        "Aim for at least 12–18 words to build ${scenario.levelBand} fluency."
                    )
                )
            }
        }.trim()

        val baseFollowUp = if (scenario.followUpPrompts.isEmpty()) {
            "That's an interesting angle — could you expand on that with one concrete example?"
        } else {
            val nextIdx = (turnNumber - 1).coerceIn(0, scenario.followUpPrompts.lastIndex)
            scenario.followUpPrompts[nextIdx]
        }
        val reply = if (turnNumber >= maxTurns) {
            "Good session—thank you for holding your ground so articulately. We'll pick this up after the briefing."
        } else if (remaining.isNotEmpty()) {
            "$baseFollowUp (Hint: try weaving in “${remaining.first().term}”.)"
        } else {
            baseFollowUp
        }

        val summary = if (turnNumber >= maxTurns) {
            lang.pick(
                "Ukończono misję w scenariuszu „${scenario.title}”! Użyto ${allUsedNow.size} / ${missionWords.size} docelowych wyrażeń ${scenario.levelBand}.",
                "Completed the “${scenario.title}” mission! Used ${allUsedNow.size} / ${missionWords.size} target ${scenario.levelBand} expressions."
            )
        } else ""

        return RoleplayTurnResult(
            partnerReplyEn = reply,
            microFeedbackPl = feedback,
            c2RewriteSuggestion = "",
            newlyUsedTargets = newlyUsed,
            turnScore = score,
            sessionSummaryPl = summary,
            providerUsed = "OFFLINE_COACH"
        )
    }

    private val transcriptGson = Gson()
    private val msgListType = object : TypeToken<List<RoleplayMessage>>() {}.type

    fun encodeTranscript(messages: List<RoleplayMessage>): String =
        transcriptGson.toJson(messages)

    @Suppress("USELESS_ELVIS")
    fun decodeTranscript(json: String): List<RoleplayMessage> {
        val seenIds = mutableSetOf<String>()
        return runCatching {
            transcriptGson.fromJson<List<RoleplayMessage?>>(json, msgListType)
                .orEmpty()
                .filterNotNull()
                .mapIndexedNotNull { idx, m ->
                    val text = (m.text as String?).orEmpty()
                    if (text.isBlank()) return@mapIndexedNotNull null
                    val rawId = (m.id as String?).orEmpty().trim().ifBlank { "msg_$idx" }
                    var uniqueId = rawId
                    var suffix = idx
                    while (!seenIds.add(uniqueId)) {
                        uniqueId = "${rawId}_${suffix++}"
                    }
                    RoleplayMessage(
                        id = uniqueId,
                        fromUser = m.fromUser,
                        text = text,
                        microFeedbackPl = (m.microFeedbackPl as String?).orEmpty(),
                        c2Upgrade = (m.c2Upgrade as String?).orEmpty(),
                        usedTargets = ((m.usedTargets as List<String?>?) ?: emptyList()).filterNotNull(),
                        turnScore = m.turnScore.coerceIn(0, 10)
                    )
                }
        }.getOrDefault(emptyList())
    }

    fun createCustomScenario(
        title: String,
        roleTitle: String,
        registerBadge: String,
        setting: String,
        levelBand: String = "B1–C2"
    ): RoleplayScenario {
        val cleanTitle = title.trim().ifBlank { "Custom $levelBand Dialogue" }.take(60)
        val cleanRole = roleTitle.trim().ifBlank { "British Counterpart" }.take(48)
        val cleanRegister = registerBadge.trim().ifBlank { "Executive" }.take(24)
        val cleanSetting = setting.trim().ifBlank {
            "Professional British English conversation requiring clear $levelBand vocabulary and natural phrasing."
        }.take(240)
        return RoleplayScenario(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            roleTitle = cleanRole,
            registerBadge = cleanRegister,
            settingPl = cleanSetting,
            settingEn = cleanSetting,
            openingLineEn = "Thanks for making time today—I'm stepping in as the $cleanRole for our discussion on \"$cleanTitle\". To kick us off, how would you frame the core challenge right now?",
            followUpPrompts = listOf(
                "That's a thoughtful opening. What concrete trade-off worries you most if we act on that today?",
                "Fair point—push back slightly if I play devil's advocate: how would a sceptical stakeholder react?",
                "Very clear. Give me a crisp, memorable takeaway we can put at the top of the summary note."
            ),
            isCustom = true,
            levelBand = levelBand
        )
    }
}
