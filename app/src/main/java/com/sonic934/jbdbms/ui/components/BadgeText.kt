package com.sonic934.jbdbms.ui.components

/**
 * Длинные значения круглых бейджей («8 ч 27 мин») переносятся на две строки,
 * чтобы текст не обрезался внутри круга.
 */
object BadgeText {
    fun wrap(value: String): String {
        val parts = value.trim().split(Regex("\\s+"))
        if (parts.size == 4 && parts[1] == "ч" && parts[3] == "мин") {
            return "${parts[0]} ч\n${parts[2]} мин"
        }
        return value
    }

    fun fontSp(wrapped: String, circleDp: Float = 80f): Float {
        val longest = wrapped.lines().maxOf { it.length }
        val base = when {
            wrapped.contains('\n') -> 14f
            longest >= 6 -> 15f
            else -> 18f
        }
        return if (circleDp < 72f) (base - 2f).coerceAtLeast(11f) else base
    }
}
