package com.engapp.lexiflow.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLang(val code: String, val nativeLabel: String) {
    PL("PL", "Polski"),
    EN("EN", "English");

    fun pick(pl: String, en: String): String = if (this == PL) pl else en

    companion object {
        fun fromCode(code: String?): AppLang =
            if (code.equals("EN", ignoreCase = true)) EN else PL
    }
}

val LocalAppLang = staticCompositionLocalOf { AppLang.PL }

@Composable
fun tr(pl: String, en: String): String = LocalAppLang.current.pick(pl, en)

fun plPlural(n: Int, one: String, few: String, many: String): String {
    val abs = kotlin.math.abs(n)
    val mod10 = abs % 10
    val mod100 = abs % 100
    return when {
        abs == 1 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}
