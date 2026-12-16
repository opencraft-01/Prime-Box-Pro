package com.primebox.app.pro.ui.splash

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.R
import kotlinx.coroutines.delay

/**
 * PrimeBox launch screen: the logo alone, fading and easing in, nothing else.
 *
 * The wordmark animation that shipped before is not used here — this is deliberately one
 * object on a plain background, so it reads as a smooth, quiet start.
 */
@Composable
fun PrimeBoxSplash(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(false) }

    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "logoAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.88f,
        animationSpec = tween(durationMillis = 900),
        label = "logoScale"
    )

    LaunchedEffect(Unit) {
        shown = true
        delay(1500)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0B0B0F), Color(0xFF15151C)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(
                painter = painterResource(id = R.drawable.primebox_logo),
                contentDescription = "PrimeBox",
                modifier = Modifier
                    .size(132.dp)
                    .scale(scale)
                    .alpha(alpha)
            )
        }
    }
}
