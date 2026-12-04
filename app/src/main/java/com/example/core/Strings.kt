package com.example.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppLanguage = staticCompositionLocalOf { "en" }

@Composable
fun tr(en: String, hi: String): String {
    return if (LocalAppLanguage.current == "hi") hi else en
}

fun trLang(lang: String, en: String, hi: String): String {
    return if (lang == "hi") hi else en
}
