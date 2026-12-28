package com.zen.launcher.data

enum class Palette(val label: String) { BLACK("Black"), CHARCOAL("Charcoal"), WARM("Warm") }

enum class Pattern(val label: String) { PLAIN("Plain"), GRID("Grid"), DOTS("Dots") }

data class ZenTheme(val palette: Palette = Palette.BLACK, val pattern: Pattern = Pattern.PLAIN) {
    companion object {
        /** Version 0.1 stored colour and pattern together under one name, such as WARM_DOTS. */
        fun fromLegacyName(name: String?): ZenTheme {
            if (name == null) return ZenTheme()
            val palette = when {
                name.startsWith("WARM") -> Palette.WARM
                name.startsWith("CHARCOAL") -> Palette.CHARCOAL
                else -> Palette.BLACK
            }
            val pattern = when {
                name.endsWith("_GRID") -> Pattern.GRID
                name.endsWith("_DOTS") -> Pattern.DOTS
                else -> Pattern.PLAIN
            }
            return ZenTheme(palette, pattern)
        }
    }
}

enum class ClockFormat(val label: String) { SYSTEM("Auto"), H12("12h"), H24("24h") }
