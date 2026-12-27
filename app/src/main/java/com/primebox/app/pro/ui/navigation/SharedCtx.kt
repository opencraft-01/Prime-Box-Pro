package com.primebox.app.pro.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.compositionLocalOf

/**
 * Holder so a screen can take part in the shared element transition: the thumbnail grows
 * into the details page and shrinks back on the way home.
 */
class SharedCtx(
    val st: SharedTransitionScope,
    val av: AnimatedVisibilityScope,
    /** False where cards must not morph (no card-to-page animation on this screen). */
    val cardsCanMorph: Boolean = true
)

/** Null outside a shared transition, so every call site degrades to a plain modifier. */
val LocalSharedCtx = compositionLocalOf<SharedCtx?> { null }
