package com.souvikdutta.expensetracker.ui.theme

import androidx.compose.ui.graphics.Color

// Brand tokens. Screens must use MaterialTheme or AppColors, never raw colours.

// Dark surfaces
val Ink = Color(0xFF0B0B0F)
val Charcoal = Color(0xFF16161D)
val CharcoalHigh = Color(0xFF1F1F28)
val CharcoalHighest = Color(0xFF2A2A35)
val OutlineDark = Color(0x33FFFFFF)

// Light surfaces
val Paper = Color(0xFFF6F5F2)
val PaperRaised = Color(0xFFFFFFFF)
val PaperHigh = Color(0xFFEDEBE6)
val OutlineLight = Color(0x1F000000)

// Accent: warm gold
val Gold = Color(0xFFE8C170)
val GoldDeep = Color(0xFF8A6A1F)
val OnGold = Color(0xFF241A00)

// Text
val TextHigh = Color(0xFFF2F2F5)
val TextMuted = Color(0xFF9A9AA8)
val TextHighLight = Color(0xFF14141A)
val TextMutedLight = Color(0xFF5E5E6B)

// Chart palette. Each colour keeps at least 3:1 contrast against the card surface of its theme.
// Order matters: the donut uses them in sequence, and slices are also labelled in a legend.
val ChartDark = listOf(Gold, Color(0xFFA78BFA), Color(0xFF4FD1C5), Color(0xFFFF8A80), Color(0xFF60A5FA), Color(0xFFF472B6))
val ChartLight = listOf(GoldDeep, Color(0xFF6D4AD8), Color(0xFF0F766E), Color(0xFFC2410C), Color(0xFF1D4ED8), Color(0xFFBE185D))
val ChartOthersDark = Color(0xFF8A8A99)
val ChartOthersLight = Color(0xFF6B6B78)

// Semantic
val Positive = Color(0xFF4CD08A)
val PositiveLight = Color(0xFF16794A)
val Caution = Color(0xFFF2B450)
val CautionLight = Color(0xFF8A5A00)
val Negative = Color(0xFFFF6B6B)
val NegativeLight = Color(0xFFB3261E)
