package com.outdoor.timer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Large-screen layout: a single centered content column whose width is
 * driven by the window size class. Navigation stays in the floating
 * LiquidBottomTabs bar — no sidebar (this app has only 3 low-density
 * categories, so a split pane would create empty space, per HarmonyOS
 * "avoid empty pages for split view" guidance).
 */
@Composable
fun DuoExpandedLayout(
    widthClass: WindowWidthSizeClass,
    foldBottomPadding: Dp = 0.dp,
    foldBookMode: Boolean = false,
    dark: Boolean,
    selectedGroup: Int,
    onSelectGroup: (Int) -> Unit,
    headerTitle: String,
    headerSubtitle: String,
    headerIcon: ImageVector,
    detail: @Composable () -> Unit
) {
    val bg = if (dark) Color(0xFF000000) else Color(0xFFFFFFFF)
    val text = if (dark) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
    val sub = if (dark) Color(0xFF98989F) else Color(0xFF8E8E93)

    // Window-class driven content width (HarmonyOS responsive guidance:
    // give the width increment to structure, not to stretched text lines).
    // Keep text at a readable 45-72 character measure by capping the pane.
    var maxWidth = when (widthClass) {
        WindowWidthSizeClass.Medium -> 640.dp
        WindowWidthSizeClass.Expanded -> 960.dp
        else -> 1100.dp // Large / XL: cap so lines stay readable
    }
    // Book posture (vertical hinge, HALF_OPENED): keep content on one panel
    // rather than spanning the fold — Google's "don't cross the hinge" rule.
    if (foldBookMode) maxWidth = minOf(maxWidth, 480.dp)
    val horizontalPad = when (widthClass) {
        WindowWidthSizeClass.Medium -> 24.dp
        else -> 32.dp
    }

    Box(
        Modifier.fillMaxSize().background(bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(56.dp)) // transparent status bar
            // iPad split-view detail pane occupies ~60-65% of the screen.
            // 720dp left this tablet's content at only 49% width with large
            // empty margins; 960dp brings it in line with the expanded-Duo
            // proportions while keeping a readable line length for the cards.
            Box(Modifier.widthIn(max = maxWidth).fillMaxWidth().padding(horizontal = horizontalPad)) {
                Column {
                    // Title stays a stable 28sp across breakpoints: Material 3
                    // guidance says scale spacing/columns, not type size.
                    // Keep BOLD weight: row titles are Medium, so the page
                    // title needs a heavier weight — not just a larger size —
                    // to preserve hierarchy (iPadOS large-title pattern).
                    Text(headerTitle, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = text)
                    Text(headerSubtitle, fontSize = 14.sp, color = sub,
                        modifier = Modifier.padding(top = 4.dp).widthIn(max = 420.dp))
                    Spacer(Modifier.height(28.dp))
                    detail()
                }
            }
            Spacer(Modifier.height(140.dp + foldBottomPadding)) // room for tab bar + fold hinge
        }
    }
}
