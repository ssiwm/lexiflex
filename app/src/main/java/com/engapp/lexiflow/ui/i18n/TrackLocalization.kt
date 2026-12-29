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
        "everyday_uk_native" to "Brytyjska płynność na co dzień, subtelny humor i naturalne zwroty native speakerów.",
        "b1_b2_core" to "Kluczowe słownictwo B1–B2 do swobodnej komunikacji codziennej i zawodowej.",
        "b1_b2_everyday_life" to "Praktyczne słowa i zwroty na zakupy, w podróży, w domu i w codziennych rozmowach.",
        "b1_b2_work_career" to "Naturalny język spotkań, maili, rozmów rekrutacyjnych i pracy zespołowej.",
        "b1_b2_education_exams" to "Słownictwo, kolokacje i zwroty przydatne w nauce, esejach i egzaminie B2 First.",
        "b1_b2_media_tech" to "Współczesny angielski do rozmów o aplikacjach, bezpieczeństwie online, mediach i technologii.",
        "b1_b2_people_mind" to "Emocje, cechy charakteru, nawyki, relacje, zdrowie i codzienne tematy społeczne.",
        "b1_b2_idioms" to "Praktyczne idiomy B1–B2 często używane w rozmowach, pracy i brytyjskich serialach.",
        "b1_b2_phrasals" to "Najważniejsze czasowniki frazowe, dzięki którym mówisz bardziej naturalnie.",
        "b1_b2_opinions_debate" to "Czasowniki, przymiotniki i łączniki do wyrażania opinii i uprzejmego argumentowania.",
        "b1_b2_polish_traps" to "Fałszywi przyjaciele, przyimki i najczęstsze pułapki Polaków na poziomie B1–B2."
    )

    fun localizedDescription(track: TrackEntity, lang: AppLang): String {
        if (lang == AppLang.EN || !track.isBuiltIn) return track.description
        return descriptionsPl[track.id] ?: track.description
    }
}
