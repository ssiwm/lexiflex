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
