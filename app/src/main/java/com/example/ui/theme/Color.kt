package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Unified Sky-Cobalt Palette (Harmonized across the entire app with the Hero Wave Cards)
val PrimaryBlue = Color(0xFF2B6CEE)
val PrimaryBlueDark = Color(0xFF1E4FD6)
val PrimaryBlueLight = Color(0xFF5A98FF)
val PrimaryContainerSoft = Color(0xFFDCEBFF)
val OnPrimaryContainerSoft = Color(0xFF13347D)

val SecondaryTeal = Color(0xFF0EA5E9)
val SecondaryContainerSoft = Color(0xFFD8EEFF)
val OnSecondaryContainerSoft = Color(0xFF0C4A6E)

val BackgroundLight = Color(0xFFDFECFF)
val SurfaceLight = Color(0xFFF7FAFF)
val SurfaceVariantLight = Color(0xFFDCEBFF)
val OutlineLight = Color(0xFFAECBFF)
val CardBorderSky = Color(0xFFB5D0FF)
val MutedTextLight = Color(0xFF53698B)

val AppCanvasBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFDCEBFF),
        Color(0xFFEAF2FF),
        Color(0xFFD5E6FF)
    )
)

// Dark Theme Colors
val BackgroundDark = Color(0xFF0F172A)
val SurfaceDark = Color(0xFF1E293B)
val SurfaceVariantDark = Color(0xFF334155)

// Progress & Semantic Finance Colors (on Light Cards & Surfaces)
val ProgressGreen = Color(0xFF10B981)
val ProgressBlue = Color(0xFF2B6CEE)
val IncomeGreen = Color(0xFF15803D)
val IncomeSoftBg = Color(0xFFECFDF5)
val ExpenseRed = Color(0xFFDC2626)
val ExpenseSoftBg = Color(0xFFFEF2F2)

// Hero Wave Card & Foreground Tokens (Sky-Cobalt Wave Background)
val HeroGradientColors = listOf(
    Color(0xFF5695FF),
    Color(0xFF3978FA),
    Color(0xFF2866EC)
)
val HeroCardBrush = Brush.linearGradient(colors = HeroGradientColors)
val HeroCardBorder = Color(0xFF84B8FF).copy(alpha = 0.65f)
val HeroCardTrack = Color.White.copy(alpha = 0.24f)
val HeroGlassBg = Color.White.copy(alpha = 0.22f)
val HeroGlassBorder = Color.White.copy(alpha = 0.38f)
val HeroOnSurface = Color.White
val HeroOnSurfaceMuted = Color(0xFFE6F0FF)
val HeroIncomeAccent = Color(0xFFA7F3D0)
val HeroExpenseAccent = Color(0xFFFECACA)

// Primary Cobalt FAB & Soft Sky Tonal Pill Tokens
val FabContainerColor = PrimaryBlue
val FabContentColor = Color.White
val FabBorderColor = Color(0xFF84B8FF)

val SoftFabContainer = Color(0xFFDCEBFF)
val SoftFabContent = Color(0xFF1D4ED8)
val SoftFabBorder = Color(0xFF9EC2FF)

// Category Pastel Background & Icon Colors
val PastelFoodBg = Color(0xFFFDE8DB)
val PastelFoodIcon = Color(0xFFD97706)
val PastelTransportBg = Color(0xFFEAE4F8)
val PastelTransportIcon = Color(0xFF7C3AED)
val PastelShoppingBg = Color(0xFFDCEDF9)
val PastelShoppingIcon = Color(0xFF0284C7)
val PastelBillsBg = Color(0xFFE0F2FE)
val PastelBillsIcon = Color(0xFF0369A1)

val CategoryColors = listOf(
    Color(0xFF2B6CEE), // Cobalt Blue
    Color(0xFF0EA5E9), // Sky Blue
    Color(0xFF10B981), // Emerald
    Color(0xFFF59E0B), // Amber
    Color(0xFFEC4899), // Pink
    Color(0xFF8B5CF6), // Purple
    Color(0xFF06B6D4), // Cyan
    Color(0xFF64748B)  // Slate
)
