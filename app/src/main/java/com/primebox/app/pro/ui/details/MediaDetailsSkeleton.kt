package com.primebox.app.pro.ui.details

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.data.preferences.MediaDetailsLayoutStyle
import com.primebox.app.pro.ui.theme.LocalReduceMotion

/**
 * How far down the header artwork reaches on a phone, for every details design and its skeleton.
 * The details content starts right under it. Change the fraction here to move that line.
 */
internal fun detailsHeroHeight(screenHeightDp: Int): Dp =
    (screenHeightDp * 0.46f).coerceIn(320f, 520f).dp

/** Gentle pulse shared by every placeholder; read only while drawing, so nothing recomposes. */
@Composable
private fun rememberPulse(): State<Float> {
    if (LocalReduceMotion.current) return remember { mutableFloatStateOf(0.08f) }
    return rememberInfiniteTransition(label = "detailsSkeleton").animateFloat(
        initialValue = 0.05f,
        targetValue = 0.11f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "detailsSkeletonPulse"
    )
}

@Composable
private fun Bone(pulse: State<Float>, modifier: Modifier, radius: Dp = 8.dp) {
    Box(
        modifier.drawBehind {
            drawRoundRect(Color.White.copy(alpha = pulse.value), cornerRadius = CornerRadius(radius.toPx()))
        }
    )
}

@Composable
private fun Line(pulse: State<Float>, fraction: Float, height: Dp = 12.dp) {
    Bone(pulse, Modifier.fillMaxWidth(fraction).height(height), height / 3)
}

@Composable
private fun Button(pulse: State<Float>, modifier: Modifier = Modifier.fillMaxWidth()) {
    Bone(pulse, modifier.height(50.dp), 25.dp)
}

/** [count] equal tiles in a row: the action buttons under Play. */
@Composable
private fun Tiles(pulse: State<Float>, count: Int, height: Dp) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) { Bone(pulse, Modifier.weight(1f).height(height), 14.dp) }
    }
}

@Composable
private fun Synopsis(pulse: State<Float>) {
    Line(pulse, 1f)
    Line(pulse, 0.94f)
    Line(pulse, 0.62f)
}

@Composable
private fun Rail(pulse: State<Float>) {
    Spacer(Modifier.height(4.dp))
    Line(pulse, 0.26f, 18.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(2) { Bone(pulse, Modifier.width(220.dp).aspectRatio(16f / 9f), 12.dp) }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) { content() }
}

/** The placeholder page, shaped like the details design chosen in Settings. */
@Composable
internal fun MediaDetailsSkeleton(style: MediaDetailsLayoutStyle, isWide: Boolean) {
    val pulse = rememberPulse()
    val screenHeight = LocalConfiguration.current.screenHeightDp

    if (isWide) {
        Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(0.44f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Bone(pulse, Modifier.fillMaxWidth().aspectRatio(16f / 9f), 16.dp)
                Line(pulse, 0.6f, 30.dp)
                Line(pulse, 0.45f)
                Button(pulse)
                Synopsis(pulse)
            }
            Column(Modifier.weight(0.56f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Spacer(Modifier.height(40.dp))
                Rail(pulse)
                Rail(pulse)
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        // header art, the same height in every design
        Bone(pulse, Modifier.fillMaxWidth().height(detailsHeroHeight(screenHeight)), 0.dp)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (style) {
                MediaDetailsLayoutStyle.CLASSIC -> {
                    Line(pulse, 0.55f, 34.dp)
                    Line(pulse, 0.7f)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) { Bone(pulse, Modifier.width(52.dp).height(24.dp)) }
                    }
                    Button(pulse)
                    Tiles(pulse, 5, 56.dp)
                    Synopsis(pulse)
                }

                MediaDetailsLayoutStyle.MONOGRAPH -> {
                    Centered {
                        Line(pulse, 0.62f, 40.dp)
                        Line(pulse, 0.5f)
                        Line(pulse, 0.18f)
                    }
                    Button(pulse)
                    Tiles(pulse, 4, 42.dp)
                    Synopsis(pulse)
                }

                MediaDetailsLayoutStyle.POSTER_LEDGER -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Bone(pulse, Modifier.width(92.dp).aspectRatio(2f / 3f), 12.dp)
                        Column(
                            Modifier.weight(1f).padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Line(pulse, 0.7f, 36.dp)
                            Line(pulse, 0.4f)
                            Line(pulse, 0.66f)
                            Line(pulse, 0.2f)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(pulse, Modifier.weight(1f))
                        Bone(pulse, Modifier.width(50.dp).height(50.dp), 14.dp)
                        Bone(pulse, Modifier.width(50.dp).height(50.dp), 14.dp)
                    }
                    Bone(pulse, Modifier.fillMaxWidth().height(44.dp), 14.dp)
                    Synopsis(pulse)
                }

                MediaDetailsLayoutStyle.SCREENING_ROOM -> {
                    Line(pulse, 0.58f, 34.dp)
                    Line(pulse, 0.55f)
                    Synopsis(pulse)
                    Button(pulse)
                    Button(pulse)
                    Tiles(pulse, 3, 40.dp)
                }

                MediaDetailsLayoutStyle.KEY_ART_STAGE -> {
                    Button(pulse)
                    Tiles(pulse, 4, 42.dp)
                    Synopsis(pulse)
                }
            }
            Rail(pulse)
        }
    }
}
