package com.ghostteam.findetect.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Палитра FinDetect (Figma: FinDetect / Primitives, режим Light).
 * Тёмной темы нет
 */
@Immutable
data class FinColors(
    val navy: Color,    // основной текст, иконки, активная вкладка, точки PIN
    val yellow: Color,  // главная кнопка, акцент, тумблер ВКЛ, прогресс
    val paper: Color,   // фон экранов, фон панели с плавающей кнопкой
    val white: Color,   // карточки, поля, шторки, нижняя навигация
    val muted: Color,   // второстепенный текст, неактивные вкладки
    val line: Color,    // обводки, линии сетки, выключенный тумблер
    val cream: Color,   // плашки-подсказки, иконки-плитки, чипы, диапазон в календаре
    val slate: Color,   // ручка шторки, выключенный радио
    val green: Color,   // доходы (+)
    val red: Color,     // удаление, ошибки
    val streakBlue: Color, // пламя серии от 30 активных дней
    val categoryCoral: Color,
    val categoryLilac: Color,
    val categoryTurquoise: Color,
    val scrim: Color,   // затемнение под шторкой (navy 40%)
)

val LightFinColors = FinColors(
    navy = Color(0xFF1E2E47),
    yellow = Color(0xFFFFDB46),
    paper = Color(0xFFF8F8F4),
    white = Color(0xFFFFFFFF),
    muted = Color(0xFF6E7784),
    line = Color(0xFFE5E6E5),
    cream = Color(0xFFFFF7D7),
    slate = Color(0xFF9DAAC0),
    green = Color(0xFF16835D),
    red = Color(0xFFD94040),
    streakBlue = Color(0xFF2B66B1),
    categoryCoral = Color(0xFFE8694A),
    categoryLilac = Color(0xFF7C6FD6),
    categoryTurquoise = Color(0xFF2A9D9A),
    scrim = Color(0x661E2E47), // 0x66 = 40% альфа
)

internal val ReadableFinColors = LightFinColors.copy(
    muted = Color(0xFF49566A),
    slate = Color(0xFF69788C),
    green = Color(0xFF106044),
    red = Color(0xFFA42B31),
)

val LocalFinColors = staticCompositionLocalOf { LightFinColors }
