package com.outdoor.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.outdoor.timer.liquid.LiquidButton

/**
 * Duration selector built entirely from Kyant0's OFFICIAL LiquidButton —
 * the same component used in the Backdrop Catalog "Buttons" demo.
 *
 * No hand-drawn press animation, no custom lens, no metaball bridge.
 * Each pill is a real LiquidButton; selection is expressed through the
 * component's official `tint` parameter. The visual fusion / liquid neck
 * is intentionally dropped: LiquidButton has no metaball capability, and
 * the user chose component fidelity over that effect.
 */
@Composable
fun FusedDurationRow(
    backdrop: Backdrop,
    durations: List<Int>,
    selectedMinutes: Int,
    dark: Boolean,
    height: Dp = 48.dp,
    onSelect: (Int) -> Unit,
    labelFor: (Int) -> String = { "$it 分钟" }
) {
    Row(
        Modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        durations.forEach { m ->
            val selected = m == selectedMinutes
            LiquidButton(
                onClick = { onSelect(m) },
                backdrop = backdrop,
                modifier = Modifier.weight(1f),
                tint = if (selected) Color(0xFF0A84FF) else Color.Unspecified,
                surfaceColor = if (selected) Color.Unspecified
                               else ChipColors.unselectedSurface(dark)
            ) {
                Text(
                    labelFor(m),
                    color = if (selected) Color.White
                            else if (dark) Color(0xFFE8EAF0) else Color(0xFF1C2430),
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}
