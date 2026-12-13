package com.outdoor.timer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.outdoor.timer.liquid.LiquidBottomTabs
import com.outdoor.timer.liquid.LiquidBottomTab

/**
 * App navigation using Kyant0's OFFICIAL LiquidBottomTabs component (ported
 * into liquid/). A floating glass capsule bar with a sliding glass selection
 * pill, elastic drag deformation and touch-following highlight — the exact
 * component shown in the Backdrop Catalog demo.
 */
@Composable
fun AppBottomTabs(
    backdrop: Backdrop,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val icons = listOf(
        Icons.Filled.PowerSettingsNew,
        Icons.Filled.Info,
        Icons.Filled.Settings
    )
    val labels = listOf("控制", "状态", "关于")

    // Sit just above the system navigation bar / gesture area instead of a
    // hardcoded offset. edge-to-edge is enabled, so navigationBars insets
    // report the real gesture-bar height; add a small breathing gap.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barBottomGap = navBottom + 16.dp

    Box(
        modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(bottom = barBottomGap)
        ) {
            LiquidBottomTabs(
                selectedTabIndex = { selected },
                onTabSelected = onSelect,
                backdrop = backdrop,
                tabsCount = 3,
                modifier = Modifier.fillMaxWidth()
            ) {
                icons.forEachIndexed { i, icon ->
                    LiquidBottomTab(onClick = { onSelect(i) }) {
                        Icon(
                            icon,
                            labels[i],
                            tint = if (i == selected) Color(0xFF0A84FF) else Color(0xFF8E8E93)
                        )
                    }
                }
            }
        }
    }
}
