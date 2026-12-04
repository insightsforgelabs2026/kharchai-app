package com.insightsforgelabs.kharchai.ui.theme

import androidx.compose.ui.graphics.Color

// ---- Light theme (brand) ----
val EmeraldPrimary = Color(0xFF0B5D3B)
val EmeraldPrimaryContainer = Color(0xFFD6EFE0)
val EmeraldOnPrimary = Color(0xFFFFFFFF)
val EmeraldOnPrimaryContainer = Color(0xFF0B5D3B)

val GoldSecondary = Color(0xFFC9A227)
val GoldSecondaryContainer = Color(0xFFF3E9C8)
val GoldOnSecondary = Color(0xFF1C1B1F)
val GoldOnSecondaryContainer = Color(0xFF6B5410)

val LightBackground = Color(0xFFFAF7F0)
val LightSurface = Color(0xFFFFFFFF)
val LightOnBackground = Color(0xFF1C1B1F)
val LightOnSurface = Color(0xFF1C1B1F)

// ---- Dark theme (readability-tuned) ----
// Dark emerald #0B5D3B on near-black fails contrast badly (the reported bug).
// Dark theme uses a bright mint emerald that keeps brand identity but passes WCAG AA.
val DarkEmeraldPrimary = Color(0xFF6FCF9B)
val DarkEmeraldOnPrimary = Color(0xFF06301C)
val DarkEmeraldPrimaryContainer = Color(0xFF14532D)
val DarkEmeraldOnPrimaryContainer = Color(0xFFC9F2DA)

val DarkGoldSecondary = Color(0xFFE3C04A)
val DarkGoldOnSecondary = Color(0xFF3A2E05)
val DarkGoldSecondaryContainer = Color(0xFF5A4712)
val DarkGoldOnSecondaryContainer = Color(0xFFF6E7B8)

val DarkBackground = Color(0xFF161817)
val DarkSurface = Color(0xFF222625)
val DarkOnBackground = Color(0xFFE8E6E1)
val DarkOnSurface = Color(0xFFE8E6E1)

val ErrorRed = Color(0xFFB3261E)
val DarkErrorRed = Color(0xFFF2B8B5)
val SuccessGreen = Color(0xFF2E7D32)
