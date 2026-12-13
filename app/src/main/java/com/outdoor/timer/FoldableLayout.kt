package com.outdoor.timer

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foldable posture support following Google's large-screen / foldable guidance.
 *
 * Google's model (developer.android.com/large-screens/foldables):
 *  - FoldingFeature.State: FLAT (fully open) or HALF_OPENED (folded at an angle)
 *  - FoldingFeature.orientation: HORIZONTAL (tabletop) or VERTICAL (book)
 *  - isSeparating: the hinge splits the window into two logical areas
 *  - occlusionType: NONE or FULL (hinge covers part of the screen)
 *
 * Postures relevant to a settings app:
 *  - FLAT        -> normal layout, no hinge padding
 *  - HALF_OPENED -> tabletop/book: keep key content off the fold line.
 *
 * Configuration continuity: fold/unfold recreates the Activity. The selected
 * tab is held in rememberSaveable in MainActivity so it survives — matching
 * Google's "save state in rememberSaveable / ViewModel" requirement.
 */
data class FoldPosture(
    val isSeparating: Boolean = false,
    val isHalfOpened: Boolean = false,
    val isHorizontalHinge: Boolean = false,
    /** Region occupied by the fold/hinge, in window coordinates (px). */
    val foldBounds: android.graphics.Rect? = null
) {
    val isTabletop: Boolean get() = isHalfOpened && isHorizontalHinge && isSeparating
    val isBook: Boolean get() = isHalfOpened && !isHorizontalHinge && isSeparating
    val hasFold: Boolean get() = isSeparating && foldBounds != null
}

/**
 * Collects FoldingFeature from WindowInfoTracker and exposes it as Compose
 * state. Uses repeatOnLifecycle(STARTED) — Google's recommended pattern so
 * the flow is collected only while the Activity is active, avoiding work
 * while backgrounded or stopped.
 */
@Composable
fun rememberFoldPosture(): FoldPosture {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var posture by remember { mutableStateOf(FoldPosture()) }

    DisposableEffect(context, lifecycleOwner) {
        val activity = context as? Activity
        var job: Job? = null
        if (activity != null) {
            job = lifecycleOwner.lifecycleScope.launch {
                lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    WindowInfoTracker.getOrCreate(activity)
                        .windowLayoutInfo(activity)
                        .map { info ->
                            info.displayFeatures
                                .filterIsInstance<FoldingFeature>()
                                .firstOrNull()
                        }
                        .collect { feature ->
                            posture = if (feature == null) {
                                FoldPosture()
                            } else {
                                FoldPosture(
                                    isSeparating = feature.isSeparating,
                                    isHalfOpened = feature.state == FoldingFeature.State.HALF_OPENED,
                                    isHorizontalHinge = feature.orientation == FoldingFeature.Orientation.HORIZONTAL,
                                    foldBounds = feature.bounds
                                )
                            }
                        }
                }
            }
        }
        onDispose { job?.cancel() }
    }
    return posture
}
