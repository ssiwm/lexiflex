package com.engapp.lexiflow.data.local

import com.engapp.lexiflow.domain.PracticeMode
import com.engapp.lexiflow.ui.i18n.AppLang

enum class LevelBand(
    val key: String,
    val badge: String,
    val labelPl: String,
    val labelEn: String
) {
    B1_B2("B1_B2", "B1–B2", "B1–B2", "B1–B2"),
    C1_C2("C1_C2", "C1–C2", "C1–C2", "C1–C2"),
    ALL("ALL", "B1–C2", "Wszystkie", "All B1–C2");

    fun label(lang: AppLang): String = lang.pick(labelPl, labelEn)

    fun matchesCefr(cefrLevel: String): Boolean = when (this) {
        ALL -> true
        B1_B2 -> cefrLevel.contains("B1", ignoreCase = true) || cefrLevel.contains("B2", ignoreCase = true)
        C1_C2 -> cefrLevel.contains("C1", ignoreCase = true) || cefrLevel.contains("C2", ignoreCase = true)
    }

    fun matchesEntry(entry: VocabEntryEntity): Boolean =
        entry.isCustom || matchesCefr(entry.cefrLevel)

    fun matchesTrack(track: TrackEntity): Boolean {
        if (!track.isBuiltIn || this == ALL) return true
        val hasB = track.levelRange.contains("B1", ignoreCase = true) || track.levelRange.contains("B2", ignoreCase = true)
        val hasC = track.levelRange.contains("C1", ignoreCase = true) || track.levelRange.contains("C2", ignoreCase = true)
        return when (this) {
            B1_B2 -> if (hasB || hasC) hasB else track.id.startsWith("b1_b2_")
            C1_C2 -> if (hasB || hasC) hasC else !track.id.startsWith("b1_b2_")
            ALL -> true
        }
    }

    companion object {
        fun fromKey(key: String?): LevelBand? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }

        fun defaultForLevelTarget(levelTarget: String): LevelBand = when (levelTarget.trim().uppercase()) {
            "B1_TO_B2" -> B1_B2
            "B2_TO_C1" -> ALL
            else -> C1_C2
        }
    }
}

data class UserProfile(
    val displayName: String = "",
    val avatarId: String = "monogram",
    val avatarColorKey: String = "purple",
    val levelTarget: String = "C1_TO_C2",
    val activeLevelBand: String = "C1_C2",
    val learningGoal: String = "FLUENCY",
    val focusTrackIds: List<String> = emptyList(),
    val preferredPracticeMode: String = "ADAPTIVE",
    val onboardingCompleted: Boolean = false
) {
    @Suppress("USELESS_ELVIS")
    fun resolvedLevelBand(): LevelBand =
        LevelBand.fromKey(activeLevelBand as String?) ?: LevelBand.defaultForLevelTarget((levelTarget as String?).orEmpty())
}

data class AvatarOption(
    val id: String,
    val label: String,
    val labelEn: String = label
) {
    fun label(lang: AppLang): String = lang.pick(label, labelEn)
}

data class AvatarPalette(
    val key: String,
    val label: String,
    val startHex: Long,
    val endHex: Long,
    val labelEn: String = label
) {
    fun label(lang: AppLang): String = lang.pick(label, labelEn)
}

data class LevelTargetOption(
    val key: String,
    val badge: String,
    val title: String,
    val subtitlePl: String,
    val titleEn: String = title,
    val subtitleEn: String = subtitlePl
) {
    fun title(lang: AppLang): String = lang.pick(title, titleEn)
    fun subtitle(lang: AppLang): String = lang.pick(subtitlePl, subtitleEn)
}

data class LearningGoalOption(
    val key: String,
    val title: String,
    val subtitlePl: String,
    val suggestedTrackIds: List<String>,
    val titleEn: String = title,
    val subtitleEn: String = subtitlePl
) {
    fun title(lang: AppLang, band: LevelBand = LevelBand.C1_C2): String =
        if (key == "EXAMS_CPE") {
            when (band) {
                LevelBand.B1_B2 -> lang.pick("Egzamin B2 First (FCE)", "B2 First (FCE) Exam")
                LevelBand.ALL -> lang.pick("Egzaminy FCE / CAE / CPE", "FCE / CAE / CPE Exams")
                LevelBand.C1_C2 -> lang.pick(title, titleEn)
            }
        } else {
            lang.pick(title, titleEn)
        }

    fun subtitle(lang: AppLang, band: LevelBand = LevelBand.C1_C2): String =
        if (key == "EXAMS_CPE") {
            when (band) {
                LevelBand.B1_B2 -> lang.pick(
                    "Pewne słownictwo B1–B2, kolokacje i pułapki PL",
                    "Solid B1–B2 vocabulary, collocations & common traps"
                )
                LevelBand.ALL -> lang.pick(
                    "Pełny zakres B1–C2: kolokacje, styl i precyzja",
                    "Full B1–C2 range: collocations, style & precision"
                )
                LevelBand.C1_C2 -> lang.pick(subtitlePl, subtitleEn)
            }
        } else {
            lang.pick(subtitlePl, subtitleEn)
        }
}

object ProfileCatalog {
    const val MAX_NAME_LENGTH = 32
    const val MAX_FOCUS_TRACKS = 5

    val avatarOptions = listOf(
        AvatarOption("monogram", "Inicjały", "Initials"),
        AvatarOption("school", "Student", "Scholar"),
        AvatarOption("rocket", "Rakieta", "Rocket"),
        AvatarOption("star", "Gwiazda", "Star"),
        AvatarOption("explore", "Kompas", "Compass"),
        AvatarOption("menu_book", "Księga", "Book"),
        AvatarOption("bolt", "Energia", "Spark"),
        AvatarOption("auto_awesome", "Mistrz", "Master")
    )

    val avatarPalettes = listOf(
        AvatarPalette("purple", "Fiolet", 0xFF7E22CE, 0xFF4338CA, "Purple"),
        AvatarPalette("cyan", "Turkus", 0xFF0E7490, 0xFF1D4ED8, "Cyan"),
        AvatarPalette("gold", "Złoto", 0xFFB45309, 0xFFC2410C, "Gold"),
        AvatarPalette("emerald", "Szmaragd", 0xFF047857, 0xFF0F766E, "Emerald"),
        AvatarPalette("rose", "Koral", 0xFFBE185D, 0xFFBE123C, "Coral"),
        AvatarPalette("indigo", "Indygo", 0xFF4338CA, 0xFF6D28D9, "Indigo")
    )

    val levelOptions = listOf(
        LevelTargetOption("B1_TO_B2", "B1→B2", "Poziom B1→B2", "Pewna komunikacja, praca, podróże i pułapki PL", "B1→B2 Core", "Confident communication, work, travel & PL traps"),
        LevelTargetOption("B2_TO_C1", "B2→C1", "Przeskok na C1", "Naturalna pewność i mocniejsze słownictwo", "Bridge to C1", "Natural confidence & stronger vocabulary"),
        LevelTargetOption("C1_TO_C2", "C1→C2", "Poziom C1→C2", "Precyzja, idiomy i brytyjski styl", "C1→C2 Fluency", "Precision, idioms & British style"),
        LevelTargetOption("C2_MASTERY", "C2 Pro", "Mistrzostwo C2", "Niuanse stylistyczne i poziom native", "C2 Mastery", "Stylistic nuance & native-like range")
    )

    val goalOptions = listOf(
        LearningGoalOption(
            key = "EXAMS_CPE",
            title = "Egzaminy CPE / CAE",
            subtitlePl = "Precyzja leksykalna, kolokacje i struktury akademickie",
            suggestedTrackIds = listOf("cpe_core", "academic_rhetoric", "phrasal_mastery"),
            titleEn = "CPE / CAE Exams",
            subtitleEn = "Lexical precision, collocations & academic rhetoric"
        ),
        LearningGoalOption(
            key = "CAREER_EXEC",
            title = "Praca i biznes",
            subtitlePl = "Spotkania zarządcze, negocjacje i komunikacja premium",
            suggestedTrackIds = listOf("executive_business", "law_diplomacy", "cpe_core"),
            titleEn = "Work & Executive",
            subtitleEn = "Boardroom meetings, negotiation & sharp communication"
        ),
        LearningGoalOption(
            key = "FLUENCY",
            title = "Swobodna rozmowa UK",
            subtitlePl = "Codzienne idiomy, phrasal verbs i naturalny ton",
            suggestedTrackIds = listOf("everyday_uk_native", "native_idioms", "phrasal_mastery"),
            titleEn = "Everyday UK Fluency",
            subtitleEn = "Natural idioms, phrasal verbs & native tone"
        ),
        LearningGoalOption(
            key = "MEDIA_CULTURE",
            title = "Prasa, artykuły i kultura",
            subtitlePl = "Pewne rozumienie prasy, podcastów i debat",
            suggestedTrackIds = listOf("british_culture_media", "psychology_society", "native_idioms"),
            titleEn = "Press, News & Culture",
            subtitleEn = "Effortless reading, podcasts & media debates"
        ),
        LearningGoalOption(
            key = "ACADEMIC_WRITING",
            title = "Pisanie i eseje",
            subtitlePl = "Stylistyka, retoryka i bogatsza ekspresja pisemna",
            suggestedTrackIds = listOf("academic_rhetoric", "literature_style", "cpe_core"),
            titleEn = "Writing & Essays",
            subtitleEn = "Stylistic flair, rhetoric & rich written expression"
        )
    )

    private val validAvatarIds = avatarOptions.map { it.id }.toSet()
    private val validPaletteKeys = avatarPalettes.map { it.key }.toSet()
    private val validLevelKeys = levelOptions.map { it.key }.toSet()
    private val validGoalKeys = goalOptions.map { it.key }.toSet()
    private val validPracticeModes = PracticeMode.entries.map { it.name }.toSet()

    fun monogramFor(displayName: String): String {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return "LF"
        val first = parts[0].firstOrNull()?.uppercaseChar() ?: return "LF"
        if (parts.size == 1) return first.toString()
        val second = parts[1].firstOrNull()?.uppercaseChar()
        return if (second != null) "$first$second" else first.toString()
    }

    @Suppress("USELESS_ELVIS", "UNCHECKED_CAST")
    fun sanitizeProfile(profile: UserProfile): UserProfile {
        val cleanName = (profile.displayName as String?).orEmpty().trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)
        val rawAvatar = (profile.avatarId as String?).orEmpty()
        val rawColor = (profile.avatarColorKey as String?).orEmpty()
        val rawLevel = (profile.levelTarget as String?).orEmpty()
        val rawBand = (profile.activeLevelBand as String?)
        val rawGoal = (profile.learningGoal as String?).orEmpty()
        val rawMode = (profile.preferredPracticeMode as String?).orEmpty()
        val cleanAvatar = if (rawAvatar in validAvatarIds) rawAvatar else "monogram"
        val cleanColor = if (rawColor in validPaletteKeys) rawColor else "purple"
        val cleanLevel = if (rawLevel in validLevelKeys) rawLevel else "C1_TO_C2"
        val cleanBand = LevelBand.fromKey(rawBand)?.key ?: LevelBand.defaultForLevelTarget(cleanLevel).key
        val cleanGoal = if (rawGoal in validGoalKeys) rawGoal else "FLUENCY"
        val cleanMode = if (rawMode in validPracticeModes) rawMode else "ADAPTIVE"
        val cleanTracks = ((profile.focusTrackIds as List<String?>?) ?: emptyList())
            .filterNotNull()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_FOCUS_TRACKS)
        return profile.copy(
            displayName = cleanName,
            avatarId = cleanAvatar,
            avatarColorKey = cleanColor,
            levelTarget = cleanLevel,
            activeLevelBand = cleanBand,
            learningGoal = cleanGoal,
            focusTrackIds = cleanTracks,
            preferredPracticeMode = cleanMode
        )
    }

    fun suggestedTrackIdsFor(goalKey: String, band: LevelBand): List<String> = when (band) {
        LevelBand.B1_B2 -> when (goalKey) {
            "EXAMS_CPE" -> listOf("b1_b2_education_exams", "b1_b2_core", "b1_b2_phrasals")
            "CAREER_EXEC" -> listOf("b1_b2_work_career", "b1_b2_opinions_debate", "b1_b2_core")
            "FLUENCY" -> listOf("b1_b2_everyday_life", "b1_b2_idioms", "b1_b2_phrasals")
            "MEDIA_CULTURE" -> listOf("b1_b2_media_tech", "b1_b2_people_mind", "b1_b2_idioms")
            "ACADEMIC_WRITING" -> listOf("b1_b2_education_exams", "b1_b2_opinions_debate", "b1_b2_polish_traps")
            else -> listOf("b1_b2_core", "b1_b2_everyday_life", "b1_b2_polish_traps")
        }
        LevelBand.ALL -> when (goalKey) {
            "EXAMS_CPE" -> listOf("b1_b2_education_exams", "cpe_core", "academic_rhetoric")
            "CAREER_EXEC" -> listOf("b1_b2_work_career", "executive_business", "b1_b2_opinions_debate")
            "FLUENCY" -> listOf("b1_b2_everyday_life", "everyday_uk_native", "b1_b2_phrasals")
            "MEDIA_CULTURE" -> listOf("b1_b2_media_tech", "british_culture_media", "b1_b2_people_mind")
            "ACADEMIC_WRITING" -> listOf("b1_b2_opinions_debate", "academic_rhetoric", "literature_style")
            else -> listOf("b1_b2_core", "cpe_core", "b1_b2_polish_traps")
        }
        LevelBand.C1_C2 -> goalByKey(goalKey).suggestedTrackIds
    }

    fun prioritizeTracks(
        tracks: List<TrackWithProgress>,
        focusTrackIds: List<String>
    ): List<TrackWithProgress> {
        if (focusTrackIds.isEmpty()) return tracks
        val rankMap = focusTrackIds.withIndex().associate { it.value to it.index }
        return tracks.sortedWith(
            compareBy<TrackWithProgress> { rankMap[it.track.id] ?: Int.MAX_VALUE }
        )
    }

    fun paletteByKey(key: String): AvatarPalette =
        avatarPalettes.firstOrNull { it.key == key } ?: avatarPalettes.first()

    fun levelByKey(key: String): LevelTargetOption =
        levelOptions.firstOrNull { it.key == key }
            ?: levelOptions.firstOrNull { it.key == "C1_TO_C2" }
            ?: levelOptions.first()

    fun goalByKey(key: String): LearningGoalOption =
        goalOptions.firstOrNull { it.key == key } ?: goalOptions[2]
}
