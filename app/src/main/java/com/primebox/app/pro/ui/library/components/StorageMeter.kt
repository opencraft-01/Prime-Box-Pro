package com.primebox.app.pro.ui.library.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import com.primebox.app.pro.ui.library.LibraryColors
import com.primebox.app.pro.ui.library.LibraryDimens
import com.primebox.app.pro.ui.library.LibraryTypography
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.tabularNumbers

/**
 * Editorial storage meter (deprecated compatibility component) using GPU-only scaling.
 */
@Deprecated("Deprecated in favor of unified Library shared components")
@Composable
fun StorageMeter(
    downloadedFraction: Float,
    inProgressFraction: Float,
    readyCount: Int,
    downloadingCount: Int,
    freeSpaceText: String,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val whiteAnim = remember { Animatable(if (reduceMotion) downloadedFraction else 0f) }
    val crimsonAnim = remember { Animatable(if (reduceMotion) inProgressFraction else 0f) }

    LaunchedEffect(downloadedFraction, inProgressFraction, reduceMotion) {
        if (reduceMotion) {
            whiteAnim.snapTo(downloadedFraction.coerceIn(0f, 1f))
            crimsonAnim.snapTo(inProgressFraction.coerceIn(0f, 1f))
        } else {
            whiteAnim.animateTo(
                targetValue = downloadedFraction.coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = Motion.DurationSheetEnter, easing = Motion.EaseOutQuint)
            )
            crimsonAnim.animateTo(
                targetValue = inProgressFraction.coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint)
            )
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(LibraryDimens.storageMeterHeight)
                .clip(CircleShape)
                .background(LibraryColors.Hairline)
        ) {
            val readyScale = whiteAnim.value.coerceIn(0f, 1f)
            val totalScale = (readyScale + crimsonAnim.value.coerceIn(0f, 1f)).coerceIn(0f, 1f)

            if (totalScale > readyScale) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = totalScale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(CircleShape)
                        .background(LibraryColors.Crimson)
                )
            }
            if (readyScale > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = readyScale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(CircleShape)
                        .background(LibraryColors.TextWhite)
                )
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing8))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val captionLeft = buildString {
                append("$readyCount title${if (readyCount != 1) "s" else ""} ready")
                if (downloadingCount > 0) {
                    append(" · $downloadingCount downloading")
                }
            }
            Text(
                text = captionLeft,
                style = LibraryTypography.sectionLabel.tabularNumbers(),
                color = LibraryColors.TextMutedReadable,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )

            Text(
                text = freeSpaceText,
                style = LibraryTypography.sectionLabel.tabularNumbers(),
                color = LibraryColors.TextMutedReadable,
                maxLines = 1
            )
        }
    }
}
