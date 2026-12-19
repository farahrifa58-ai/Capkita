package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Green (Hijau Muda) & Neutral Gray Border Palette — Light Mode
val MintPrimaryLight = Color(0xFF22C55E)      // Hijau muda segar & kontras baik
val MintPrimaryContainerLight = Color(0xFFDCFCE7)
val OnMintContainerLight = Color(0xFF14532D)

val MintSecondaryLight = Color(0xFF16A34A)
val MintSecondaryContainerLight = Color(0xFFBBF7D0)
val OnMintSecondaryContainerLight = Color(0xFF064E3B)

val AmberTertiary = Color(0xFFD97706)
val AmberContainer = Color(0xFFFEF3C7)
val OnAmberContainer = Color(0xFF78350F)

val LightBackground = Color(0xFFF8FAFC)
val PaperSurface = Color(0xFFFFFFFF)
val SoftGraySurfaceVariant = Color(0xFFF1F5F9)
val SoftGraySurfaceHigh = Color(0xFFE2E8F0)
val CharcoalInk = Color(0xFF0F172A)
val SlateMuted = Color(0xFF475569)
val GrayOutlineLight = Color(0xFFCBD5E1)       // Garis pinggir abu-abu kartu & header
val GrayOutlineVariantLight = Color(0xFFDCE3EC)

val ErrorBrick = Color(0xFFDC2626)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

// Light Green (Hijau Muda) & Neutral Gray Border Palette — Dark Mode
val DarkBackground = Color(0xFF0F1419)
val DarkSurface = Color(0xFF171E26)
val DarkSurfaceVariant = Color(0xFF222B35)
val DarkSurfaceHigh = Color(0xFF2C3744)
val DarkPrimary = Color(0xFF86EFAC)           // Hijau muda pastel cerah di mode gelap
val DarkOnPrimary = Color(0xFF052E16)
val DarkPrimaryContainer = Color(0xFF14532D)
val DarkOnPrimaryContainer = Color(0xFFDCFCE7)
val DarkSecondary = Color(0xFF4ADE80)
val DarkOnSecondary = Color(0xFF052E16)
val DarkSecondaryContainer = Color(0xFF166534)
val DarkOnSecondaryContainer = Color(0xFFDCFCE7)
val DarkTertiary = Color(0xFFFBBF24)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextMuted = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF64748B)           // Garis pinggir abu-abu tegas di mode gelap
val DarkOutlineVariant = Color(0xFF475569)

// Curated WhatsApp Brand Accent
val WhatsAppGreen = Color(0xFF16A34A)
val WhatsAppGreenDark = Color(0xFF15803D)

data class CardThemePalette(
    val key: String,
    val label: String,
    val start: Color,
    val end: Color,
    val accent: Color,
    val ink: Color,
    val surface: Color,
    val isLightHeader: Boolean = false
)

val CardThemes = listOf(
    CardThemePalette(
        key = "sage",
        label = "Hijau Muda",
        start = Color(0xFF86EFAC),
        end = Color(0xFF4ADE80),
        accent = Color(0xFF064E3B),
        ink = Color(0xFF15803D),
        surface = Color(0xFFF0FDF4),
        isLightHeader = true
    ),
    CardThemePalette(
        key = "terracotta",
        label = "Terakota",
        start = Color(0xFFC2410C),
        end = Color(0xFF9A3412),
        accent = Color(0xFFFED7AA),
        ink = Color(0xFFC2410C),
        surface = Color(0xFFFFF7ED)
    ),
    CardThemePalette(
        key = "emerald",
        label = "Zamrud",
        start = Color(0xFF047857),
        end = Color(0xFF064E3B),
        accent = Color(0xFFA7F3D0),
        ink = Color(0xFF047857),
        surface = Color(0xFFECFDF5)
    ),
    CardThemePalette(
        key = "indigo",
        label = "Indigo Kopi",
        start = Color(0xFF3730A3),
        end = Color(0xFF1E1B4B),
        accent = Color(0xFFC7D2FE),
        ink = Color(0xFF3730A3),
        surface = Color(0xFFEEF2FF)
    ),
    CardThemePalette(
        key = "amber",
        label = "Kuning Madu",
        start = Color(0xFFB45309),
        end = Color(0xFF78350F),
        accent = Color(0xFFFDE68A),
        ink = Color(0xFFB45309),
        surface = Color(0xFFFFFBEB)
    ),
    CardThemePalette(
        key = "berry",
        label = "Berry Manis",
        start = Color(0xFF9D174D),
        end = Color(0xFF831843),
        accent = Color(0xFFFBCFE8),
        ink = Color(0xFF9D174D),
        surface = Color(0xFFFDF2F8)
    ),
    CardThemePalette(
        key = "slate",
        label = "Abu Elegan",
        start = Color(0xFF475569),
        end = Color(0xFF1E293B),
        accent = Color(0xFFE2E8F0),
        ink = Color(0xFF334155),
        surface = Color(0xFFF1F5F9)
    ),
    CardThemePalette(
        key = "coral",
        label = "Koral Cerah",
        start = Color(0xFFE11D48),
        end = Color(0xFFBE123C),
        accent = Color(0xFFFECDD3),
        ink = Color(0xFFE11D48),
        surface = Color(0xFFFFF1F2)
    )
)

fun cardThemeForKey(key: String): CardThemePalette =
    CardThemes.firstOrNull { it.key == key } ?: CardThemes.first()
