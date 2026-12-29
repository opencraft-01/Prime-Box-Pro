package com.primebox.app.pro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.primebox.app.pro.ui.icons.LucideIcons
import com.primebox.app.pro.ui.theme.*

/**
 * Standard text input field styled with SurfaceMid, ShapeM, hairline Outline border,
 * focus/error states, and optional paste & clear actions.
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    showPasteButton: Boolean = false,
    showClearButton: Boolean = true,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var isFocused by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    val borderColor = when {
        isError -> Error
        isFocused -> TextSecondary
        else -> EuthopiarColors.HairlineBorder
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.buttonHeight)
                .clip(ShapeM)
                .background(SurfaceMid)
                .border(Dimens.HairlineWidth, borderColor, ShapeM)
                .tvFocusable(shape = ShapeM, focusedScale = 1.0f)
                .padding(horizontal = Dimens.spacing12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null, // decorative - input field purpose conveyed by placeholder/label
                    tint = TextSecondary,
                    modifier = Modifier
                        .padding(end = Dimens.spacing8)
                        .size(Dimens.iconM)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = AppTypography.bodyMedium,
                        color = TextTertiary,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused },
                    enabled = enabled,
                    singleLine = singleLine,
                    visualTransformation = visualTransformation,
                    textStyle = AppTypography.bodyMedium.copy(color = TextPrimary),
                    cursorBrush = SolidColor(Accent),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions
                )
            }

            if (showClearButton && value.isNotEmpty()) {
                AppIconButton(
                    imageVector = LucideIcons.Close,
                    contentDescription = "Clear text",
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(Dimens.buttonHeight),
                    tint = TextSecondary,
                    iconSize = Dimens.iconS
                )
            }

            if (showPasteButton) {
                AppIconButton(
                    imageVector = LucideIcons.Clipboard,
                    contentDescription = "Paste from clipboard",
                    onClick = {
                        val clipText = clipboardManager.getText()?.text
                        if (!clipText.isNullOrBlank()) {
                            onValueChange(clipText)
                        }
                    },
                    modifier = Modifier.size(Dimens.buttonHeight),
                    tint = TextSecondary,
                    iconSize = Dimens.iconS
                )
            }
        }

        if (isError && !errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(Dimens.spacing4))
            Text(
                text = errorMessage,
                style = AppTypography.labelSmall,
                color = Error,
                modifier = Modifier.padding(start = Dimens.spacing4)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0B0F)
@Composable
private fun AppTextFieldPreview() {
    AppTextField(
        value = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ5JT8yEA0+cj4xMk8TPiwycDUTDjU="),
        onValueChange = {},
        placeholder = "Enter URL...",
        showPasteButton = true
    )
}
