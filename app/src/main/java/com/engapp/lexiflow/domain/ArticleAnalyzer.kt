package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.wordFamilyItems

data class ArticleWordMatch(
    val start: Int,
    val endExclusive: Int,
    val surfaceText: String,
    val entry: VocabEntryEntity
)

data class ArticleTokenSpan(
    val start: Int,
    val endExclusive: Int,
    val text: String,
    val match: ArticleWordMatch? = null,
    val isTappableUnknownWord: Boolean = false
)

data class ArticleAnalysisResult(
    val originalText: String,
    val matches: List<ArticleWordMatch>,
    val uniqueMatchedEntries: List<VocabEntryEntity>,
    val sentenceByWordId: Map<Long, String>
)

data class SampleArticle(
    val id: String,
    val source: String,
    val title: String,
    val body: String,
    val levelBand: String = "C1–C2"
)

object ArticleAnalyzer {

    private val leadingNoise = Regex("^[\\s\"'‘’“”()\\[\\]{},.;:!?—–-]+")
    private val trailingNoise = Regex("[\\s\"'‘’“”()\\[\\]{},.;:!?—–-]+$")
    private val multiSpace = Regex("\\s+")
    private val wordTokenRegex = Regex("[\\p{L}]+(?:['’\\-][\\p{L}]+)*")
    private val diacriticsRegex = Regex("\\p{M}+")
    private val alwaysAbbrevRegex = Regex("(?:^|[\\s(\\[“\"‘'])(?:Dr|Mr|Mrs|Ms|Prof|St|vs|e\\.g|i\\.e)$", RegexOption.IGNORE_CASE)
    private val trailingEndAbbrevRegex = Regex("(?:^|[\\s(\\[“\"‘'])(?:Inc|Ltd|etc)$", RegexOption.IGNORE_CASE)

    internal fun foldDiacritics(input: String): String =
        java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD)
            .replace(diacriticsRegex, "")
    private val leadingArticleRegex = Regex("^(a|an|the|to)\\s+", RegexOption.IGNORE_CASE)
    private val contractionStems = setOf(
        "you", "we", "she", "he", "who", "they", "it", "i", "that", "there", "here", "what", "one"
    )

    internal val irregularVerbForms: Map<String, List<String>> = mapOf(
        "burn" to listOf("burnt", "burned", "burns", "burning"),
        "sweep" to listOf("swept", "sweeps", "sweeping"),
        "keep" to listOf("kept", "keeps", "keeping"),
        "take" to listOf("took", "taken", "takes", "taking"),
        "bite" to listOf("bit", "bitten", "bites", "biting"),
        "sit" to listOf("sat", "sits", "sitting"),
        "cut" to listOf("cuts", "cutting"),
        "leave" to listOf("left", "leaves", "leaving"),
        "go" to listOf("went", "gone", "goes", "going"),
        "get" to listOf("got", "gotten", "gets", "getting"),
        "throw" to listOf("threw", "thrown", "throws", "throwing"),
        "read" to listOf("reads", "reading"),
        "speak" to listOf("spoke", "spoken", "speaks", "speaking"),
        "hit" to listOf("hits", "hitting"),
        "bring" to listOf("brought", "brings", "bringing"),
        "fall" to listOf("fell", "fallen", "falls", "falling"),
        "hold" to listOf("held", "holds", "holding"),
        "dwell" to listOf("dwelt", "dwelled", "dwells", "dwelling"),
        "bear" to listOf("bore", "borne", "bears", "bearing"),
        "draw" to listOf("drew", "drawn", "draws", "drawing"),
        "come" to listOf("came", "comes", "coming"),
        "run" to listOf("ran", "runs", "running"),
        "stand" to listOf("stood", "stands", "standing"),
        "strike" to listOf("struck", "strikes", "striking"),
        "break" to listOf("broke", "broken", "breaks", "breaking"),
        "bury" to listOf("buried", "buries", "burying"),
        "fly" to listOf("flew", "flown", "flies", "flying"),
        "rise" to listOf("rose", "risen", "rises", "rising"),
        "let" to listOf("lets", "letting"),
        "put" to listOf("puts", "putting"),
        "set" to listOf("sets", "setting"),
        "make" to listOf("made", "makes", "making"),
        "give" to listOf("gave", "given", "gives", "giving"),
        "stick" to listOf("stuck", "sticks", "sticking"),
        "bend" to listOf("bent", "bends", "bending"),
        "sell" to listOf("sold", "sells", "selling"),
        "lose" to listOf("lost", "loses", "losing"),
        "wear" to listOf("wore", "worn", "wears", "wearing"),
        "steal" to listOf("stole", "stolen", "steals", "stealing"),
        "catch" to listOf("caught", "catches", "catching"),
        "lead" to listOf("led", "leads", "leading"),
        "think" to listOf("thought", "thinks", "thinking"),
        "do" to listOf("did", "done", "does", "doing"),
        "buy" to listOf("bought", "buys", "buying"),
        "lay" to listOf("laid", "lays", "laying"),
        "pay" to listOf("paid", "pays", "paying"),
        "wind" to listOf("wound", "winds", "winding"),
        "beat" to listOf("beaten", "beats", "beating"),
        "find" to listOf("found", "finds", "finding"),
        "wake" to listOf("woke", "woken", "wakes", "waking"),
        "shake" to listOf("shook", "shaken", "shakes", "shaking"),
        "write" to listOf("wrote", "written", "writes", "writing"),
        "drive" to listOf("drove", "driven", "drives", "driving"),
        "grow" to listOf("grew", "grown", "grows", "growing"),
        "know" to listOf("knew", "known", "knows", "knowing"),
        "show" to listOf("showed", "shown", "shows", "showing"),
        "pin" to listOf("pinned", "pins", "pinning"),
        "pan" to listOf("panned", "pans", "panning"),
        "map" to listOf("mapped", "maps", "mapping"),
        "opt" to listOf("opted", "opts", "opting"),
        "die" to listOf("died", "dies", "dying"),
        "own" to listOf("owned", "owns", "owning"),
        "beg" to listOf("begged", "begs", "begging"),
        "step" to listOf("stepped", "steps", "stepping"),
        "carry" to listOf("carried", "carries", "carrying"),
        "cast" to listOf("casts", "casting"),
        "cling" to listOf("clung", "clings", "clinging"),
        "cost" to listOf("costs", "costing"),
        "eat" to listOf("ate", "eaten", "eats", "eating"),
        "fight" to listOf("fought", "fights", "fighting"),
        "hang" to listOf("hung", "hanged", "hangs", "hanging"),
        "have" to listOf("had", "has", "having"),
        "ride" to listOf("rode", "ridden", "rides", "riding"),
        "see" to listOf("saw", "seen", "sees", "seeing"),
        "send" to listOf("sent", "sends", "sending"),
        "spell" to listOf("spelt", "spelled", "spells", "spelling"),
        "split" to listOf("splits", "splitting"),
        "light" to listOf("lit", "lights", "lighting"),
        "sleep" to listOf("slept", "sleeps", "sleeping"),
        "lie" to listOf("lay", "lain", "lies", "lying"),
        "speed" to listOf("sped", "speeds", "speeding"),
        "spill" to listOf("spilt", "spilled", "spills", "spilling"),
        "dig" to listOf("dug", "digs", "digging"),
        "lend" to listOf("lent", "lends", "lending"),
        "ring" to listOf("rang", "rung", "rings", "ringing"),
        "build" to listOf("built", "builds", "building"),
        "deal" to listOf("dealt", "deals", "dealing"),
        "learn" to listOf("learnt", "learned", "learns", "learning"),
        "can" to listOf("could"),
        "be" to listOf("am", "is", "are", "was", "were", "been", "being", "isn't", "aren't", "wasn't", "weren't")
    )

    private val commonStopwords: Set<String> = setOf(
        "that", "with", "this", "from", "have", "were", "they", "their", "been",
        "would", "could", "should", "about", "which", "there", "where", "these",
        "those", "into", "also", "than", "then", "when", "what", "more", "some",
        "very", "just", "only", "other", "over", "such", "after", "before", "being",
        "under", "while", "between", "through", "because", "your", "will", "them",
        "here", "both", "each", "even", "most", "much", "many", "still", "like",
        "make", "made", "does", "done", "time", "year", "years", "well", "back",
        "good", "high", "long", "last", "part", "take", "took", "come", "came",
        "said", "says", "want", "need", "know", "look", "give", "find", "must",
        "upon", "onto", "within", "without", "among", "along", "since", "until",
        "once", "every", "never", "often", "again", "against", "during", "however",
        "whether", "though", "although", "rather", "towards", "toward"
    )

    val sampleArticles: List<SampleArticle> = listOf(
        SampleArticle(
            id = "economist_ai",
            source = "Business & Economics",
            title = "Algorithmic Governance & The Accountability Gap",
            body = """
                Across Whitehall and Silicon Valley alike, algorithmic decision-making has become ubiquitous. What began as a pragmatic attempt to iron out administrative bottlenecks now shapes lending, policing, and public procurement. Yet ministers continue to gloss over the elephant in the room: when automated systems misfire, citizens rarely possess a commensurate means of redress.

                Advocates argue that rigorous oversight can ameliorate the worst distortions without halting innovation. Critics remain far less sanguine. They warn that opaque proprietary models deliberately obfuscate accountability, turning routine appeals into a quagmire. Whenever regulators propose binding audits, lobbyists claim compliance will stifle growth—a classic red herring designed to move the goalposts.

                This moment represents a genuine watershed. If policymakers fail to scrutinise how data shapes outcomes, institutional hubris could undermine public trust for decades. The silver lining is that resilient democracies can still phase out reckless automation before it becomes entrenched.
            """.trimIndent()
        ),
        SampleArticle(
            id = "bbc_culture",
            source = "British Editorial",
            title = "British Understatement in Modern Public Life",
            body = """
                To foreign observers, British public debate often feels like a masterclass in understated irony. A minister facing a bruising parliamentary defeat may describe the afternoon as slightly awkward, while commentators dismiss genuine policy missteps as a storm in a teacup. Yet this laconic register serves a subtle diplomatic purpose: it allows rivals to save face while keeping tempers in check.

                In journalism and literature alike, candour frequently wears a wry mask. Seasoned columnists rarely shout; instead, they rely on cogent phrasing and trenchant observations that linger long after the broadcast ends. Of course, politeness can be a double-edged sword. When genuine grievances are buried beneath ritual courtesy, dissent does not vanish—it quietly festers until public patience runs out.

                Even so, the finest British prose retains an enduring verisimilitude. Writers who burn the midnight oil perfecting a single paragraph understand that precision always beats volume.
            """.trimIndent()
        ),
        SampleArticle(
            id = "ft_trade",
            source = "Finance Briefing",
            title = "Navigating Global Trade Headwinds",
            body = """
                European exporters entered the fiscal year facing formidable headwinds. Supply routes once prized for their scalability have proved disconcertingly precarious, forcing boards to bolster inventories and hedge against regulatory shocks. Many CFOs spent the spring burning the midnight oil to renegotiate covenants and divest non-core subsidiaries before borrowing costs climbed further.

                Diplomats attempting to hammer out bilateral trade compromises warn that protectionist rhetoric is easy to spark off but painfully slow to wind down. Even a modest tariff escalation can ripple through tightly coupled manufacturing chains, turning a fragile recovery into an uphill struggle.

                Still, prudent executives resist fatalism. By pairing empirical forecasting with pragmatic contingency planning, resilient firms can circumvent sudden bottlenecks and turn geopolitical volatility into strategic leverage.
            """.trimIndent()
        ),
        SampleArticle(
            id = "guardian_climate",
            source = "Policy & Climate",
            title = "Net Zero Without Losing the Public",
            body = """
                Every green policy eventually collides with household budgets. When ministers gloss over upfront heating costs, voter goodwill evaporates with disconcerting speed. Yet abandoning long-term targets would prove a Pyrrhic victory, leaving cities exposed to relentless climate shocks and escalating insurance premiums.

                The crux of the debate lies in fairness. Wealthy homeowners can readily insulate Victorian terraces and adopt heat pumps, while tenants are left to foot the bill for draughty flats. Pragmatic subsidies must ameliorate that imbalance rather than deepen social resentment or turn decarbonisation into a partisan red herring.

                Ultimately, candour beats wishful thinking. Governments that level with citizens about difficult trade-offs tend to garner far more durable support than those promising painless transitions.
            """.trimIndent()
        ),
        SampleArticle(
            id = "oxford_psych",
            source = "Academic Essay",
            title = "Why Deep Attention Feels Countercultural",
            body = """
                Modern productivity apps promise clarity yet routinely fragment the very concentration they claim to protect. Notifications cultivate an ephemeral sense of urgency, rewarding reflexive multitasking while steadily eroding analytical depth. Over time, shallow skimming becomes so ubiquitous that sustained reading starts to feel quietly subversive.

                Cognitive researchers warn that willpower alone rarely suffices against algorithmically tuned distractions. Relying on grit without redesigning one's environment is an uphill struggle. Far more cogent is the habit of pruning superfluous inputs so the mind can actually zero in on thorny problems without constant interruption.

                There is, happily, an understated silver lining. Readers who deliberately reclaim quiet mornings quickly rediscover the subtle pleasure of wrestling with nuanced prose until intricate ideas finally click into place.
            """.trimIndent()
        ),
        SampleArticle(
            id = "whitehall_law",
            source = "Whitehall Brief",
            title = "Judicial Scrutiny & Emergency Powers",
            body = """
                In moments of acute crisis, ministers invariably argue that speed must supersede consultation. Yet sweeping emergency statutes can quickly turn temporary expedients into entrenched orthodoxy. Once executive discretion widens, persuading departments to relinquish those powers often proves extraordinarily difficult.

                Independent courts exist precisely to scrutinise such claims without deferring blindly to official urgency. Their unassailable mandate is not to obstruct governance, but to corroborate that restrictions remain strictly commensurate with genuine public risk. Even well-intentioned officials become recalcitrant when accountability starts feeling inconvenient.

                Seasoned constitutional scholars therefore prize institutional restraint. Legal guardrails may look pedantic during calm years, but they prevent transient panic from eroding liberties painstakingly won over centuries.
            """.trimIndent()
        ),
        SampleArticle(
            id = "city_markets",
            source = "City Commentary",
            title = "When Easy Money Finally Runs Dry",
            body = """
                For more than a decade, ultra-low borrowing costs masked fragile business models across European boardrooms. Unprofitable ventures that once survived on investor euphoria now face relentless scrutiny from lenders demanding tangible cash flow. Executives who assumed cheap capital was permanent have been forced into a sobering reckoning.

                Seasoned analysts resist panic, however. A disciplined downturn can purge superfluous overhead and reward prudent stewardship over theatrical hype. Companies that quietly divest peripheral units and bolster their balance sheets often emerge with formidable leverage once credit conditions stabilise.

                The lesson for investors is timeless: never confuse a rising tide with genuine resilience. When liquidity recedes, transparent governance and empirical discipline remain far more persuasive than glossy projections.
            """.trimIndent()
        ),
        SampleArticle(
            id = "bbc_media",
            source = "Broadcast Essay",
            title = "The Lost Art of Charitable Disagreement",
            body = """
                Public discourse increasingly rewards caricature over curiosity. On social platforms, nuanced caveats rarely travel as far as trenchant outrage, tempting commentators to reduce complex dilemmas to simplistic slogans. Anyone daring to acknowledge ambiguity risks being dismissed as evasive or hopelessly out of touch.

                Yet democracy thrives on persuasive disagreement rather than ideological echo chambers. Listening carefully to a cogent rival does not mean capitulating; it sharpens one's own premises and exposes blind spots before policies misfire. When interlocutors assume malice by default, meaningful persuasion becomes a moot point.

                Perhaps the bravest posture in modern media is intellectual candour. Acknowledging what we still do not know invites dialogue rather than cynicism and restores a modest measure of civic trust.
            """.trimIndent()
        ),
        SampleArticle(
            id = "lancet_science",
            source = "Science Digest",
            title = "Reproducibility & The Pace of Discovery",
            body = """
                Breakthrough announcements capture headlines overnight, yet meticulous replication rarely attracts comparable applause. Researchers under fierce pressure to publish often face perverse incentives that favour dazzling preliminary claims over painstaking verification. When headline findings later unravel, public scepticism lingers for years.

                Fortunately, open-data registries are beginning to ameliorate these structural flaws. Preregistering hypotheses compels teams to confront inconvenient anomalies honestly rather than obfuscate messy results behind selective statistics. Peer review works best when reviewers can scrutinise raw evidence instead of polished summaries alone.

                True scientific authority has never been about infallibility. Its enduring strength lies in the willingness to discard flawed assumptions promptly whenever empirical reality refuses to cooperate.
            """.trimIndent()
        ),
        SampleArticle(
            id = "literary_london",
            source = "London Literary",
            title = "Rain, Architecture & Urban Serendipity",
            body = """
                Walk through Bloomsbury on a grey Tuesday afternoon and London reveals its quietest charm. Georgian terraces softened by drizzle invite unhurried wandering, where a tucked-away bookshop or narrow courtyard can offer genuine serendipity. Unlike cities engineered purely for spectacle, its beauty prefers understatement to grandeur.

                Still, romantic nostalgia should not gloss over stark urban contradictions. Skyrocketing rents threaten the precarious livelihoods of independent artisans and small publishers who give historic neighbourhoods their authentic texture. Balancing commercial vitality with cultural stewardship remains a formidable civic balancing act.

                Even so, the capital retains an extraordinary knack for reinvention. Somehow, between ancient stone lanes and gleaming glass towers, old literary ghosts and restless newcomers keep striking up unexpected conversations.
            """.trimIndent()
        ),
        SampleArticle(
            id = "b1_b2_remote_work",
            source = "Workplace Guide",
            title = "Making Remote Work Actually Work",
            levelBand = "B1–B2",
            body = """
                Working from home sounds like a piece of cake at first, yet many employees eventually discover that the lack of a clear routine makes it hard to switch off. When your laptop sits on the kitchen table, it is tempting to stay up answering messages long after you meant to call it a day.

                Practical teams agree on simple rules early. They keep meetings brief, confirm priorities in advance, and rely on a shared spreadsheet to keep track of every deadline. Even more importantly, managers give honest feedback instead of letting small misunderstandings turn into a serious argument.

                Once in a blue moon, everyone still needs to meet face to face to rebuild trust and share fresh ideas. With a sensible balance between home focus and office teamwork, hybrid life stops feeling stressful and actually boosts productivity.
            """.trimIndent()
        ),
        SampleArticle(
            id = "b1_b2_uk_travel",
            source = "Travel Notes",
            title = "A Rainy Weekend Across Northern England",
            levelBand = "B1–B2",
            body = """
                When we decided to hit the road on Friday morning, the weather forecast promised nothing better than drizzle and grey skies. Still, our accommodation near the station was convenient, comfortable, and far cheaper than anything in central London. We packed sensibly, brought a spare charger, and set off before rush hour.

                At the station, we had to queue up briefly while passengers collected delayed tickets. Luckily, the staff apologised politely and kept an eye on our luggage while we grabbed coffee from a tiny café around the corner. By lunchtime we had arrived safe and sound at the harbour, ready to explore the narrow streets on foot.

                The highlight was an ordinary-looking pub tucked behind the library, where a friendly chef served generous portions after a long walk. Even with wet shoes, the trip proved that good company matters far more than perfect sunshine.
            """.trimIndent()
        ),
        SampleArticle(
            id = "b1_b2_digital_balance",
            source = "Tech & Habits",
            title = "Taking Back Control of Your Screen Time",
            levelBand = "B1–B2",
            body = """
                Most of us depend on a single device for work, news, banking, and chatting with friends. Unfortunately, constant alerts can easily interrupt your focus and make every evening disappear before you notice. As people say, time flies when you scroll down an endless feed without a clear purpose.

                A few small habits make a dramatic difference. Turn off non-essential notifications by default, back up your photos once a week, and stay alert to phishing messages or any online scam promising instant cash. Keeping strong privacy settings takes five minutes today and saves enormous trouble later.

                Better yet, try to tidy up your home screen and charge your phone outside the bedroom overnight. You will wake up calmer, sleep more deeply, and stop feeling sick and tired of glowing screens before breakfast.
            """.trimIndent()
        ),
        SampleArticle(
            id = "b1_b2_healthy_habits",
            source = "Wellbeing Digest",
            title = "Why Tiny Daily Habits Beat Big Resolutions",
            levelBand = "B1–B2",
            body = """
                Every January, millions promise to transform their lifestyle overnight, only to give up before February arrives. Extreme plans rarely succeed because they ignore how tired we feel after a demanding week. Real change happens little by little through realistic steps you can actually repeat.

                Start with one sensible adjustment at a time. Walk for twenty minutes after lunch, switch off your laptop an hour before bed, and keep healthy snacks nearby if you have a sweet tooth. Whenever you feel slightly under the weather, rest properly instead of pretending endless coffee fixes everything.

                Over several months, consistent effort and patience go hand in hand. Sooner or later, the new routine feels natural rather than painful, and your energy stays steady even during busy periods.
            """.trimIndent()
        ),
        SampleArticle(
            id = "b1_b2_job_interview",
            source = "Career Coach",
            title = "How to Walk Into an Interview Feeling Confident",
            levelBand = "B1–B2",
            body = """
                Even experienced candidates feel slightly nervous before a big interview. Preparation beats guesswork every time: read the job description carefully, research recent company news, and prepare two clear examples showing real evidence of how you solved a tricky issue with a colleague.

                Do not try to learn every answer by heart, because memorised speeches rarely sound genuine. Instead, stay honest about what you know, revise key terms for your field, and ask one thoughtful question about the team's goals for the next quarter. Remember to confirm the address and dress appropriately—casual trainers rarely impress a formal panel.

                Afterwards, jot down a short summary while the details are fresh, and wait politely before sending a brief thank-you note. Even when an offer does not arrive immediately, every conversation sharpens your confidence for the next opportunity.
            """.trimIndent()
        ),
        SampleArticle(
            id = "b1_b2_british_politeness",
            source = "Culture & Language",
            title = "Decoding Polite Phrases in Everyday Britain",
            levelBand = "B1–B2",
            body = """
                Visitors often wonder why British speakers seem to apologise even when someone else bumps into them. In everyday conversation, polite phrases soften direct criticism and help strangers get on well without creating awkward tension. Understanding the subtle tone makes social life much smoother.

                When a colleague says an idea is 'quite interesting', they may actually feel reluctant to disagree openly. Rather than ignoring the hint, it helps to stay sympathetic, ask a calm follow-up question, and clarify what both sides really expect. Honest dialogue and mutual respect matter far more than guessing silently.

                Nobody masters every local expression overnight—and that is completely fine. Listen carefully, borrow natural phrases from everyday chats, and you will soon feel much more comfortable deciding when to keep things formal or relax into casual banter.
            """.trimIndent()
        )
    )

    fun sampleArticlesForBand(band: com.engapp.lexiflow.data.local.LevelBand): List<SampleArticle> = when (band) {
        com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> sampleArticles.filter { it.levelBand == "B1–B2" }.ifEmpty { sampleArticles }
        com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> sampleArticles.filter { it.levelBand == "C1–C2" }.ifEmpty { sampleArticles }
        com.engapp.lexiflow.data.local.LevelBand.ALL -> sampleArticles
    }

    fun splitParagraphs(text: String): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val blocks = trimmed.split(paragraphBreakRx)
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (blocks.size > 1) return blocks
        val singleLines = trimmed.split(singleLineBreakRx)
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return if (singleLines.isNotEmpty()) singleLines else listOf(trimmed)
    }

    fun cleanSelection(raw: String): String {
        return raw
            .replace(leadingNoise, "")
            .replace(trailingNoise, "")
            .replace(multiSpace, " ")
            .trim()
    }

    fun findBestLocalMatch(rawSelection: String, entries: List<VocabEntryEntity>): VocabEntryEntity? {
        if (entries.isEmpty()) return null
        val cleaned = cleanSelection(rawSelection)
        if (cleaned.isBlank()) return null
        fun norm(s: String): String = foldDiacritics(s.trim().lowercase()).replace('’', '\'').replace('‘', '\'')
        val low = norm(cleaned)

        // Priority 1: Exact case-insensitive match (with apostrophe & diacritic folding)
        entries.firstOrNull { norm(it.term) == low }?.let { return it }

        // Priority 2: Strip leading English article or infinitive marker
        val strippedLow = low.replace(leadingArticleRegex, "").trim()
        if (strippedLow.isNotEmpty()) {
            entries.firstOrNull {
                val t = norm(it.term)
                t == strippedLow || t.replace(leadingArticleRegex, "").trim() == strippedLow
            }?.let { return it }
        }

        // Priority 3: Single-word morphological & wordFamily lookup
        if (!strippedLow.contains(' ')) {
            val candidates = generateLemmaCandidates(strippedLow)
            val entriesById = entries.associateBy { it.id }
            val singleWordMap = buildSingleWordIndex(entries)
            for (cand in candidates) {
                singleWordMap[cand]?.let(entriesById::get)?.let { return it }
            }
        }

        return null
    }

    fun analyzeArticle(text: String, entries: List<VocabEntryEntity>): ArticleAnalysisResult {
        if (text.isBlank() || entries.isEmpty()) {
            return ArticleAnalysisResult(text, emptyList(), emptyList(), emptyMap())
        }

        val matches = mutableListOf<ArticleWordMatch>()
        val occupied = BooleanArray(text.length)

        // 1. Multi-word idioms & phrasal verbs (pre-indexed by first token to avoid scanning all multi-word entries on every article)
        val multiWordEntries = entries
            .filter { it.term.trim().contains(' ') }
            .sortedByDescending { it.term.length }

        val firstTokenSet = HashSet<String>()
        wordTokenRegex.findAll(text).forEach { m ->
            val raw = foldDiacritics(m.value.replace('’', '\'').lowercase()).trimEnd('\'')
            firstTokenSet.add(raw)
            if (raw.contains('\'')) {
                firstTokenSet.add(raw.substringBefore('\''))
            }
            firstTokenSet.addAll(generateLemmaCandidates(raw))
        }

        val multiByFirstToken = HashMap<String, MutableList<VocabEntryEntity>>()
        val wildcardMulti = mutableListOf<VocabEntryEntity>()
        fun addMultiKey(key: String, entry: VocabEntryEntity) {
            if (key.isNotEmpty()) multiByFirstToken.getOrPut(key) { mutableListOf() }.add(entry)
        }
        for (entry in multiWordEntries) {
            val cleaned = entry.term.trim().let { t ->
                val s = t.replace(leadingArticleRegex, "").trim()
                if (s.contains(' ')) s else t
            }
            val rawFirst = foldDiacritics(
                cleaned.split(multiSpace).firstOrNull().orEmpty().replace('’', '\'').lowercase()
            )
            val firstTok = rawFirst.trimEnd('\'')
            if (firstTok.isEmpty() ||
                firstTok == "be" ||
                firstTok in setOf("one's", "someone's", "your", "my", "its", "yourself", "oneself", "someone", "something")
            ) {
                wildcardMulti.add(entry)
            } else {
                addMultiKey(firstTok, entry)
                if (firstTok.contains('\'')) {
                    addMultiKey(firstTok.substringBefore('\''), entry)
                }
                irregularVerbForms[firstTok]?.forEach { form -> addMultiKey(form, entry) }
                generateRegularInflections(firstTok).forEach { form -> addMultiKey(form, entry) }
                if (firstTok.endsWith("e") && firstTok.length == 3) {
                    addMultiKey(firstTok + "d", entry)
                    addMultiKey(firstTok.dropLast(1) + "ing", entry)
                }
                // Also handle reverse lookup if firstTok is already an inflected/irregular form or has trailing apostrophe
                if (firstTok.endsWith("y") && firstTok.length > 2) {
                    addMultiKey(firstTok.dropLast(1) + "ies", entry)
                    addMultiKey(firstTok.dropLast(1) + "ied", entry)
                }
            }
        }
        val candidateMulti = (wildcardMulti + firstTokenSet.flatMap { multiByFirstToken[it].orEmpty() })
            .distinctBy { it.id }
            .sortedByDescending { it.term.length }

        for (entry in candidateMulti) {
            val regex = buildPhraseRegex(entry.term) ?: continue
            regex.findAll(text).forEach { m ->
                val start = m.range.first
                val endExcl = m.range.last + 1
                if (start in 0 until text.length && endExcl <= text.length && !anyOccupied(occupied, start, endExcl)) {
                    markOccupied(occupied, start, endExcl)
                    matches.add(
                        ArticleWordMatch(
                            start = start,
                            endExclusive = endExcl,
                            surfaceText = text.substring(start, endExcl),
                            entry = entry
                        )
                    )
                }
            }
        }

        // 2. Single-word catalog entries (including wordFamily + inflections)
        val entriesById = entries.associateBy { it.id }
        val singleWordMap = buildSingleWordIndex(entries)
        wordTokenRegex.findAll(text).forEach { m ->
            val start = m.range.first
            val endExcl = m.range.last + 1
            if (start in 0 until text.length && endExcl <= text.length && !anyOccupied(occupied, start, endExcl)) {
                val rawTok = foldDiacritics(m.value.replace('’', '\'').lowercase())
                val candidates = generateLemmaCandidates(rawTok)
                val hit = candidates.firstNotNullOfOrNull { singleWordMap[it]?.let(entriesById::get) }
                if (hit != null) {
                    markOccupied(occupied, start, endExcl)
                    matches.add(
                        ArticleWordMatch(
                            start = start,
                            endExclusive = endExcl,
                            surfaceText = text.substring(start, endExcl),
                            entry = hit
                        )
                    )
                }
            }
        }

        matches.sortBy { it.start }

        val uniqueEntries = mutableListOf<VocabEntryEntity>()
        val seenIds = mutableSetOf<Long>()
        val sentenceMap = mutableMapOf<Long, String>()

        for (match in matches) {
            if (seenIds.add(match.entry.id)) {
                uniqueEntries.add(match.entry)
                sentenceMap[match.entry.id] = extractSentenceAt(text, match.start, match.endExclusive)
            }
        }

        return ArticleAnalysisResult(
            originalText = text,
            matches = matches,
            uniqueMatchedEntries = uniqueEntries,
            sentenceByWordId = sentenceMap
        )
    }

    fun extractSentenceAt(text: String, start: Int, endExclusive: Int): String {
        if (text.isBlank()) return ""
        val safeStart = start.coerceIn(0, text.length)
        val safeEnd = endExclusive.coerceIn(safeStart, text.length)

        var s = safeStart
        while (s > 0) {
            val ch = text[s - 1]
            if (ch == '\n') break
            if (ch in ".!?") {
                var afterPunct = s
                while (afterPunct < text.length && text[afterPunct] in "\"'”’)]") {
                    afterPunct++
                }
                val isPrevBoundary = afterPunct >= text.length || text[afterPunct].isWhitespace()
                if (isPrevBoundary) {
                    if (ch == '.') {
                        val beforeDot = text.substring(0, s - 1)
                        var nextWordIdx = afterPunct
                        while (nextWordIdx < text.length && (text[nextWordIdx].isWhitespace() || text[nextWordIdx] in "\"'“‘([")) {
                            nextWordIdx++
                        }
                        val afterStartsCap = nextWordIdx < text.length && text[nextWordIdx].isUpperCase() &&
                            (nextWordIdx + 1 >= text.length || text[nextWordIdx + 1] != '.')
                        val isAlwaysAbbrev = alwaysAbbrevRegex.containsMatchIn(beforeDot)
                        val isTrailingEndAbbrev = trailingEndAbbrevRegex.containsMatchIn(beforeDot) && !afterStartsCap
                        val isInitial = s >= 2 && text[s - 2].isUpperCase() &&
                            (s - 2 == 0 || text[s - 3] in " .([") &&
                            !(s >= 3 && text[s - 3] == '.' && afterStartsCap)
                        if (isAlwaysAbbrev || isTrailingEndAbbrev || isInitial) {
                            s--
                            continue
                        }
                    }
                    s = afterPunct
                    break
                }
            }
            s--
        }

        var e = safeEnd
        while (e < text.length) {
            val ch = text[e]
            if (ch == '\n') break
            if (ch in ".!?") {
                val nextIdx = e + 1
                val isBoundary = ch != '.' ||
                    nextIdx >= text.length ||
                    text[nextIdx].isWhitespace() ||
                    text[nextIdx] in "\"'”’)]"
                if (isBoundary) {
                    e++
                    // Avoid breaking inside abbreviations like "U.S.", "Dr.", "Mr.", "Mrs.", "Ms.", "Prof.", "St."
                    if (ch == '.') {
                        val beforeDot = text.substring(0, e - 1)
                        val isAlwaysAbbrev = Regex("(?:^|[\\s(\\[“\"‘'])(?:Dr|Mr|Mrs|Ms|Prof|St|vs|e\\.g|i\\.e)$", RegexOption.IGNORE_CASE)
                            .containsMatchIn(beforeDot)
                        val isTrailingEndAbbrev = Regex("(?:^|[\\s(\\[“\"‘'])(?:Inc|Ltd|etc)$", RegexOption.IGNORE_CASE)
                            .containsMatchIn(beforeDot) &&
                            e < text.length && text[e].isWhitespace() &&
                            Regex("^\\s+[a-z]").containsMatchIn(text.substring(e))
                        val isFollowedByLower = e < text.length && text[e].isWhitespace() &&
                            e + 1 < text.length && text[e + 1].isLowerCase()
                        val isFollowedByCapWord = e < text.length && text[e].isWhitespace() &&
                            e + 1 < text.length && text[e + 1].isUpperCase() &&
                            (e + 2 >= text.length || text[e + 2] != '.')
                        val isInitialSeq = e >= 2 && text[e - 2].isUpperCase() &&
                            (e - 2 == 0 || text[e - 3] in " .([") &&
                            (isFollowedByLower || (e >= 3 && text[e - 3] == '.' && !isFollowedByCapWord))
                        val isSpacedInitial = e >= 2 && text[e - 2].isUpperCase() && (e - 2 == 0 || text[e - 3] in " .([") &&
                            e < text.length && text[e].isWhitespace() &&
                            e + 1 < text.length && text[e + 1].isUpperCase() &&
                            e + 2 < text.length && text[e + 2] == '.'
                        if (isAlwaysAbbrev || isTrailingEndAbbrev || isInitialSeq || isSpacedInitial) {
                            continue
                        }
                    }
                    while (e < text.length && text[e] in "\"'”’)]") {
                        e++
                    }
                    break
                }
            }
            e++
        }

        val sentence = text.substring(s, e).replace(multiSpace, " ").trim()
        return if (sentence.length > 280) sentence.take(277).trimEnd() + "..." else sentence
    }

    fun tokenizeForDisplay(text: String, matches: List<ArticleWordMatch>): List<ArticleTokenSpan> {
        if (text.isEmpty()) return emptyList()
        val sortedMatches = matches.sortedBy { it.start }
        val result = mutableListOf<ArticleTokenSpan>()
        var cursor = 0

        for (m in sortedMatches) {
            if (m.start < cursor || m.start >= text.length) continue
            if (m.start > cursor) {
                emitUnmatchedSegment(text, cursor, m.start, result)
            }
            val endExcl = m.endExclusive.coerceAtMost(text.length)
            result.add(
                ArticleTokenSpan(
                    start = m.start,
                    endExclusive = endExcl,
                    text = text.substring(m.start, endExcl),
                    match = m,
                    isTappableUnknownWord = false
                )
            )
            cursor = endExcl
        }
        if (cursor < text.length) {
            emitUnmatchedSegment(text, cursor, text.length, result)
        }
        return result
    }

    private fun emitUnmatchedSegment(
        text: String,
        segStart: Int,
        segEnd: Int,
        out: MutableList<ArticleTokenSpan>
    ) {
        val slice = text.substring(segStart, segEnd)
        var localCursor = 0
        wordTokenRegex.findAll(slice).forEach { m ->
            val wStart = m.range.first
            val wEnd = m.range.last + 1
            if (wStart > localCursor) {
                out.add(
                    ArticleTokenSpan(
                        start = segStart + localCursor,
                        endExclusive = segStart + wStart,
                        text = slice.substring(localCursor, wStart)
                    )
                )
            }
            val word = m.value
            val lowWord = word.lowercase().replace('’', '\'')
            val contractionStem = lowWord.substringBefore("'")
            val isCommonContraction = contractionRx.matches(lowWord) &&
                (contractionStem in commonStopwords || contractionStem in contractionStems || lowWord == "one's" || lowWord.endsWith("n't"))
            val pureAlpha = word.replace(nonLetterRx, "")
            val isTappable = pureAlpha.length >= 4 && lowWord !in commonStopwords && !isCommonContraction
            out.add(
                ArticleTokenSpan(
                    start = segStart + wStart,
                    endExclusive = segStart + wEnd,
                    text = word,
                    isTappableUnknownWord = isTappable
                )
            )
            localCursor = wEnd
        }
        if (localCursor < slice.length) {
            out.add(
                ArticleTokenSpan(
                    start = segStart + localCursor,
                    endExclusive = segEnd,
                    text = slice.substring(localCursor)
                )
            )
        }
    }

    private val contractionRx = Regex("^[a-z]+(?:n't|'re|'ve|'ll|'d|'m|'s)$")
    private val nonLetterRx = Regex("[^\\p{L}]")
    private val paragraphBreakRx = Regex("\\r?\\n\\s*\\r?\\n")
    private val singleLineBreakRx = Regex("\\r?\\n")

    private data class CachedWordIndex(
        val size: Int,
        val fingerprint: Int,
        val map: Map<String, Long>
    )

    @Volatile
    private var cachedIndex: CachedWordIndex? = null

    private fun buildSingleWordIndex(entries: List<VocabEntryEntity>): Map<String, Long> {
        var fp = entries.size
        for (e in entries) {
            fp = 31 * fp + e.id.hashCode()
            fp = 31 * fp + e.term.hashCode()
            fp = 31 * fp + e.wordFamily.hashCode()
        }
        cachedIndex?.let { c ->
            if (c.size == entries.size && c.fingerprint == fp) return c.map
        }
        val map = LinkedHashMap<String, Long>(entries.size * 4)

        // Exact single-word terms get highest priority
        for (entry in entries) {
            val clean = foldDiacritics(entry.term.trim().lowercase())
            if (!clean.contains(' ') && clean.length >= 3) {
                map.putIfAbsent(clean, entry.id)
            }
        }

        val familySentinels = setOf(
            "none", "n/a", "noun", "verb", "adj", "adv", "adjective", "adverb",
            "idiom", "phrase", "occasionally", "rare", "formal", "informal", "literal",
            "true", "false", "cause", "line", "type", "binding", "promise", "acute", "probation",
            "protect", "restore", "appeal", "constitutional", "treat", "object"
        )
        // Inflected, irregular & wordFamily forms get secondary priority
        for (entry in entries) {
            val clean = foldDiacritics(entry.term.trim().lowercase())
            if (!clean.contains(' ') && clean.length >= 3) {
                for (form in generateRegularInflections(clean)) {
                    map.putIfAbsent(form, entry.id)
                }
                irregularVerbForms[clean]?.forEach { form ->
                    map.putIfAbsent(form, entry.id)
                }
            }
            for (fam in entry.wordFamilyItems()) {
                val base = foldDiacritics(fam.substringBefore("(").trim().lowercase())
                if (base.length >= 5 && !base.contains(' ') && base !in familySentinels && !base.startsWith("none")) {
                    // Ensure genuine morphological kinship with non-negated root
                    val termRoot = clean.removePrefix("non-").removePrefix("un-").removePrefix("dis-")
                    if (!clean.contains(' ') && termRoot.length >= 4 && !clean.startsWith("non-")) {
                        val minPrefix = if (termRoot.length >= 6 && base.length >= 6) 5 else 4
                        val sharedPrefix = minOf(minPrefix, termRoot.length, base.length)
                        if (base.startsWith(termRoot.take(sharedPrefix))) {
                            map.putIfAbsent(base, entry.id)
                        }
                    }
                }
            }
        }
        if (entries.size >= 10) {
            cachedIndex = CachedWordIndex(entries.size, fp, map)
        }
        return map
    }

    private val phraseRegexCache = java.util.concurrent.ConcurrentHashMap<String, Regex>()

    private fun generateLemmaCandidates(word: String): List<String> {
        val w = word.trim().lowercase().trimEnd('\'', '’')
        if (w.length < 3) return listOf(w)
        val out = LinkedHashSet<String>()
        out.add(w)
        if (w.contains('-')) {
            w.split('-').filter { it.length >= 3 }.forEach { out.add(it) }
        }
        if (w.endsWith("'s") || w.endsWith("’s")) {
            out.add(w.dropLast(2))
        }
        if (w.endsWith("ies") && w.length > 4) out.add(w.dropLast(3) + "y")
        if (w.endsWith("ied") && w.length > 4) out.add(w.dropLast(3) + "y")
        if (w.endsWith("ically") && w.length > 7) {
            out.add(w.dropLast(4)) // e.g. dramatically -> dramatic, paradoxically -> paradox? -> ic
        }
        if (w.endsWith("ally") && w.length > 5) out.add(w.dropLast(2))
        if (w.endsWith("ly") && w.length > 4) out.add(w.dropLast(2))
        if (w.endsWith("ing") && w.length > 5) {
            val stem = w.dropLast(3)
            out.add(stem)
            out.add(stem + "e")
            if (stem.length >= 2 && stem[stem.length - 1] == stem[stem.length - 2]) {
                out.add(stem.dropLast(1))
            }
        }
        if (w.endsWith("ed") && w.length > 4) {
            val stem = w.dropLast(2)
            out.add(stem)
            out.add(stem + "e")
            if (stem.length >= 2 && stem[stem.length - 1] == stem[stem.length - 2]) {
                out.add(stem.dropLast(1))
            }
        }
        if (w.endsWith("es") && w.length > 4) {
            out.add(w.dropLast(2))
            out.add(w.dropLast(1))
        }
        if (w.endsWith("s") && !w.endsWith("ss") && w.length > 3) {
            out.add(w.dropLast(1))
        }
        if (w.endsWith("er") && w.length > 5) {
            out.add(w.dropLast(2))
            out.add(w.dropLast(1))
        }
        if (w.endsWith("est") && w.length > 5) {
            out.add(w.dropLast(3))
            out.add(w.dropLast(2))
        }
        // Symmetric UK/US spelling fold (scrutinize <-> scrutinise, organization <-> organisation, analyze <-> analyse)
        out.toList().forEach { cand ->
            if (cand.endsWith("ization")) out.add(cand.dropLast(7) + "isation")
            if (cand.endsWith("isation")) out.add(cand.dropLast(7) + "ization")
            if (cand.endsWith("ize")) out.add(cand.dropLast(3) + "ise")
            if (cand.endsWith("ise")) out.add(cand.dropLast(3) + "ize")
            if (cand.endsWith("ized")) out.add(cand.dropLast(4) + "ised")
            if (cand.endsWith("ised")) out.add(cand.dropLast(4) + "ized")
            if (cand.endsWith("izing")) out.add(cand.dropLast(5) + "ising")
            if (cand.endsWith("ising")) out.add(cand.dropLast(5) + "izing")
            if (cand.endsWith("yze")) out.add(cand.dropLast(3) + "yse")
            if (cand.endsWith("yse")) out.add(cand.dropLast(3) + "yze")
            if (cand.endsWith("or") && cand.length > 4) out.add(cand.dropLast(2) + "our")
            if (cand.endsWith("our") && cand.length > 5) out.add(cand.dropLast(3) + "or")
        }
        return out.toList()
    }

    private fun generateRegularInflections(base: String): List<String> {
        val forms = mutableListOf(base + "s", base + "es", base + "ed", base + "ing", base + "ly")
        if (base.endsWith("e") && base.length > 3) {
            forms.add(base + "d")
            forms.add(base.dropLast(1) + "ing")
        }
        if (base.endsWith("y") && base.length > 3) {
            forms.add(base.dropLast(1) + "ies")
            forms.add(base.dropLast(1) + "ied")
        }
        return forms
    }

    private fun buildPhraseRegex(rawTerm: String): Regex? {
        val trimmed = rawTerm.trim()
        val stripped = trimmed.replace(leadingArticleRegex, "").trim()
        // Keep 2-word terms starting with a/an/the/to (e.g. "a must", "to hand", "the ropes") intact
        val cleaned = if (stripped.contains(' ')) stripped else trimmed
        if (cleaned.isEmpty() || !cleaned.contains(' ')) return null
        phraseRegexCache[cleaned.lowercase()]?.let { return it }

        val tokens = cleaned.split(multiSpace).filter { it.isNotBlank() }
        if (tokens.size < 2) return null

        val parts = tokens.mapIndexed { idx, token ->
            val low = token.lowercase().replace('’', '\'')
            when {
                low == "one's" || low == "someone's" || low == "your" || low == "my" || low == "its" ->
                    "(?:my|your|his|her|its|our|their|one['’]s|[A-Za-z]+['’]s)"
                low == "yourself" || low == "oneself" ->
                    "(?:myself|yourself|himself|herself|itself|ourselves|yourselves|themselves|oneself)"
                low == "someone" || low == "something" -> "[A-Za-z'’-]+(?:\\s+[A-Za-z'’-]+){0,2}"
                idx == 0 -> firstWordPattern(low)
                else -> low.split('\'').joinToString("['’]") { Regex.escape(it) }
            }
        }
        val particles = setOf(
            "up", "down", "out", "off", "over", "away", "back",
            "through", "across", "apart", "aside", "forth", "in"
        )
        val lightVerbs = setOf("do", "draw", "go", "get", "make", "take", "set", "put")
        val gapWord = "(?!(?:to|and|or|that|which|who|when|while|if|because)\\b)[\\p{L}'’-]+"
        val pattern = if (tokens.size == 2 && tokens[1].lowercase() in particles) {
            val maxGap = if (tokens[0].lowercase() in lightVerbs) 1 else 3
            "(?<![\\p{L}\\p{N}])" + parts[0] + "(?:[ \\t]+$gapWord){0,$maxGap}[ \\t]+" + parts[1] + "(?![\\p{L}\\p{N}])"
        } else if (tokens.size == 2 && tokens[1].lowercase() == "on") {
            "(?<![\\p{L}\\p{N}])" + parts[0] + "(?:[ \\t]+(?:it|them|him|her|me|us|you|this|that))?[ \\t]+" + parts[1] + "(?![\\p{L}\\p{N}])"
        } else {
            "(?<![\\p{L}\\p{N}])" + parts.joinToString("[ \\t]+") + "(?![\\p{L}\\p{N}])"
        }
        val compiled = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull() ?: return null
        if (phraseRegexCache.size < 1000) {
            phraseRegexCache[cleaned.lowercase()] = compiled
        }
        return compiled
    }

    private fun escapeApostrophe(s: String): String =
        s.replace('’', '\'').split('\'').joinToString("['’]") { Regex.escape(it) }

    private fun firstWordPattern(word: String): String {
        if (word == "be") {
            return "(?:be|am|is|are|was|were|been|being|isn['’]t|aren['’]t|wasn['’]t|weren['’]t|(?:i['’]m|you['’]re|we['’]re|they['’]re|he['’]s|she['’]s|it['’]s))"
        }
        val irregulars = irregularVerbForms[word]
        if (irregulars != null) {
            val all = (listOf(word) + irregulars).distinct().joinToString("|") { escapeApostrophe(it) }
            return "(?:$all)"
        }
        if (word.length >= 3 && word.all { it.isLetter() }) {
            val stem = if (word.endsWith("e") && word.length >= 3) word.dropLast(1) else word
            val extra = mutableListOf(
                "${Regex.escape(stem)}(?:e|es|s|ed|ing)?"
            )
            if (word.endsWith("y") && word.length >= 3) {
                extra.add("${Regex.escape(word.dropLast(1))}(?:ies|ied|ying)")
            }
            if (word.length in 3..5 || (word.length >= 5 && word.endsWith("el"))) {
                val last = word.last()
                extra.add("${Regex.escape(word + last)}(?:ed|ing)")
            }
            return "(?:${extra.joinToString("|")})"
        }
        return escapeApostrophe(word)
    }

    private fun anyOccupied(occupied: BooleanArray, start: Int, endExclusive: Int): Boolean {
        for (i in start until endExclusive) {
            if (occupied[i]) return true
        }
        return false
    }

    private fun markOccupied(occupied: BooleanArray, start: Int, endExclusive: Int) {
        for (i in start until endExclusive) {
            occupied[i] = true
        }
    }
}
