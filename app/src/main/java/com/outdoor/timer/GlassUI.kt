package com.outdoor.timer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.tanh
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.effects.vibrancy
import com.kyant.capsule.ContinuousRoundedRectangle

/**
 * Real liquid glass backed by Kyant0/AndroidLiquidGlass (AGSL refraction,
 * dispersion, blur, vibrancy) and Kyant0/Capsule G2 continuous-curvature
 * corners.
 *
 * IMPORTANT (Apple HIG): glass elements must share ONE backdrop source and be
 * placed in a common container so sampling is consistent. Highlights appear
 * ONLY on press — there is no permanent looping "shimmer".
 */
@Composable
fun rememberGlassBackdrop(): LayerBackdrop = rememberLayerBackdrop()

/** G2 continuous-curvature shape for any surface that needs Apple-style rounding. */
fun g2Shape(corner: Dp): Shape = ContinuousRoundedRectangle(corner)

/** The backdrop source layer: content behind glass that gets refracted. */
@Composable
fun GlassBackdropHost(
    backdrop: LayerBackdrop,
    ambientDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier) {
        // Plain solid backdrop: white in light mode, black in dark mode.
        // No decorative washes — the glass simply tints over a clean canvas.
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(backdrop)
                .background(if (ambientDark) Color(0xFF000000) else Color(0xFFFFFFFF))
        )
        content()
    }
}

/** Large glass surface — G2 corners + real refraction. */
@Composable
fun LiquidGlassCard(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    corner: Dp = 40.dp,
    tint: Color = Color.White,
    tintAlpha: Float = 0.12f,
    content: @Composable () -> Unit
) {
    val shape: Shape = ContinuousRoundedRectangle(corner)
    Box(
        modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                // EXACT Backdrop Catalog ScrollContainer recipe — nothing more.
                vibrancy()
                lens(16.dp.toPx(), 32.dp.toPx())
            }
        ),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Small glass control with a press-following highlight (interactive lens). */
