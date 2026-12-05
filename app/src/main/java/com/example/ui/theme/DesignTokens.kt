package com.example.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Centralized spacing tokens on a consistent 4dp/8dp grid.
 */
object FmaSpacing {
    val xxs = 4.dp
    val xs = 6.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val section = 28.dp
    val screenHorizontal = 16.dp
    val cardPadding = 16.dp
    val sheetPadding = 20.dp
    val bottomContentPadding = 96.dp
}

/**
 * Centralized corner radius tokens for cards, inputs, chips, and sheets.
 */
object FmaRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val sheet = 28.dp
}

/**
 * Subtle elevation tokens paired with crisp hairline borders.
 */
object FmaElevation {
    val none = 0.dp
    val subtle = 1.dp
    val card = 2.dp
    val floating = 6.dp
}

/**
 * Accessibility and layout dimensions.
 */
object FmaDimensions {
    val minTouchTarget = 48.dp
    val buttonHeight = 50.dp
    val compactButtonHeight = 40.dp
    val iconTiny = 14.dp
    val iconSmall = 18.dp
    val iconMedium = 22.dp
    val iconLarge = 28.dp
    val avatarSize = 42.dp
    val txIconContainer = 42.dp
    val borderThin = 1.dp
    val borderMedium = 1.5.dp
    val maxContentWidth = 720.dp
    val navRailWidth = 84.dp
}
