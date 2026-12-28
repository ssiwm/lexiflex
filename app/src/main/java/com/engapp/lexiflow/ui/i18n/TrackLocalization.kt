package com.engapp.lexiflow.ui.i18n

import com.engapp.lexiflow.data.local.TrackEntity

object TrackLocalization {
    private val descriptionsPl = mapOf(
        "cpe_core" to "Kluczowe słownictwo C1–C2 niezbędne do precyzyjnej wypowiedzi i egzaminów CAE/CPE.",
        "executive_business" to "Strategiczny, dyplomatyczny i analityczny język spotkań zarządu i negocjacji.",
        "academic_rhetoric" to "Precyzja wywodu, argumentacja krytyczna i słownictwo akademickie najwyższego poziomu.",
        "british_culture_media" to "Kwintesencja brytyjskiej prasy, cięty komentarz redakcyjny i literackie niuanse.",
        "psychology_society" to "Trafne pojęcia z psychologii poznawczej, etyki AI i współczesnej debaty społecznej.",
        "native_idioms" to "Autentyczne idiomy C1–C2 ze świadomością brytyjskiego rejestru i kontekstu.",
        "phrasal_mastery" to "Zaawansowane czasowniki frazowe wyróżniające naturalny, płynny angielski C2.",
        "law_diplomacy" to "Słownictwo wysokiej rangi dla prawa, traktatów, polityki i dyplomacji.",
        "literature_style" to "Sugestywne przymiotniki, precyzja retoryczna i kunszt stylu literackiego.",
        "everyday_uk_native" to "Brytyjska płynność na co dzień, subtelny humor i naturalne zwroty native speakerów."
    )

    fun localizedDescription(track: TrackEntity, lang: AppLang): String {
        if (lang == AppLang.EN || !track.isBuiltIn) return track.description
        return descriptionsPl[track.id] ?: track.description
    }
}
