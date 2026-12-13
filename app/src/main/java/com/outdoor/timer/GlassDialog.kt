package com.outdoor.timer


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.capsule.ContinuousRoundedRectangle

/**
 * Liquid-glass dialog using the EXACT recipe from Kyant0's Backdrop Catalog
 * DialogContent: colorControls + blur + lens(depthEffect) + Highlight.Plain.
 */
@Composable
fun GlassCustomTimeDialog(
    backdrop: Backdrop?,
    dark: Boolean,
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var input by remember { mutableStateOf(initial.toString()) }
    val mins = input.toIntOrNull()
    val valid = mins != null && mins in 1..1440
    val text = if (dark) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
    val sub = if (dark) Color(0xFF98989F) else Color(0xFF6E6E73)
    val surface = if (dark) Color(0xFF1C1C1E).copy(0.72f) else Color(0xFFF2F2F7).copy(0.78f)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(if (dark) 0.56f else 0.23f))
            .clickable(indication = null,
                interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource()) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
            val shape = ContinuousRoundedRectangle(34.dp)
            val glassMod = if (backdrop != null) {
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        colorControls(
                            brightness = if (!dark) 0.2f else 0f,
                            saturation = 1.5f
                        )
                        blur(if (!dark) 16.dp.toPx() else 8.dp.toPx())
                        lens(24.dp.toPx(), 48.dp.toPx(), depthEffect = true)
                    },
                    highlight = { Highlight.Plain },
                    onDrawSurface = { drawRect(surface) }
                )
            } else {
                Modifier.background(surface)
            }
            Column(
                glassMod
                    .clickable(indication = null,
                        interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource()) {}
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text("自定义时长", fontSize = 21.sp, fontWeight = FontWeight.SemiBold, color = text)
                Spacer(Modifier.height(8.dp))
                Text("请输入 1 – 1440 分钟", fontSize = 13.sp, color = sub)
                Spacer(Modifier.height(16.dp))

                TextField(
                    value = input,
                    onValueChange = { v -> input = v.filter { it.isDigit() }.take(4) },
                    singleLine = true,
                    shape = ContinuousRoundedRectangle(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 20.sp, color = text),
                    label = { Text("分钟") },
                    isError = input.isNotEmpty() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color(0xFF0A84FF),
                        unfocusedIndicatorColor = sub.copy(0.5f)
                    )
                )
                if (valid) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            mins!! >= 60 && mins % 60 == 0 -> "= ${mins / 60} 小时"
                            mins >= 60 -> "= ${mins / 60} 小时 ${mins % 60} 分钟"
                            else -> "$mins 分钟"
                        },
                        fontSize = 13.sp, color = Color(0xFF0A84FF)
                    )
                }
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.weight(1f).height(44.dp)
                            .clip(ContinuousRoundedRectangle(22.dp))
                            .background(sub.copy(0.18f))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) { Text("取消", color = text, fontWeight = FontWeight.Medium) }
                    Box(
                        Modifier.weight(1f).height(44.dp)
                            .clip(ContinuousRoundedRectangle(22.dp))
                            .background(if (valid) Color(0xFF0A84FF) else sub.copy(0.15f))
                            .clickable(enabled = valid) { onConfirm(mins!!) },
                        contentAlignment = Alignment.Center
                    ) { Text("确定", color = if (valid) Color.White else sub, fontWeight = FontWeight.Medium) }
                }
            }
    }
}
