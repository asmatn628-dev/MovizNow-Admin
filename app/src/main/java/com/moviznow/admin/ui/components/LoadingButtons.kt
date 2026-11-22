package com.moviznow.admin.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LoadingButton(
    onClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loadingText: String? = null,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    spinnerSize: Dp = 15.dp,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = { if (!isLoading) onClick() },
        modifier = modifier,
        enabled = enabled && !isLoading,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(spinnerSize),
                strokeWidth = 2.dp,
                color = LocalContentColor.current
            )
            if (!loadingText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(loadingText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            content()
        }
    }
}

@Composable
fun LoadingOutlinedButton(
    onClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loadingText: String? = null,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled = enabled && !isLoading),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    spinnerSize: Dp = 14.dp,
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = { if (!isLoading) onClick() },
        modifier = modifier,
        enabled = enabled && !isLoading,
        shape = shape,
        colors = colors,
        border = border,
        contentPadding = contentPadding
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(spinnerSize),
                strokeWidth = 2.dp,
                color = LocalContentColor.current
            )
            if (!loadingText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(loadingText, fontSize = 11.sp)
            }
        } else {
            content()
        }
    }
}

@Composable
fun LoadingTextButton(
    onClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loadingText: String? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    spinnerSize: Dp = 14.dp,
    content: @Composable RowScope.() -> Unit
) {
    TextButton(
        onClick = { if (!isLoading) onClick() },
        modifier = modifier,
        enabled = enabled && !isLoading,
        contentPadding = contentPadding
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(spinnerSize),
                strokeWidth = 2.dp,
                color = LocalContentColor.current
            )
            if (!loadingText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(loadingText, fontSize = 11.sp)
            }
        } else {
            content()
        }
    }
}

@Composable
fun LoadingIconButton(
    onClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    spinnerSize: Dp = 16.dp,
    spinnerColor: Color = Color.Unspecified,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = { if (!isLoading) onClick() },
        modifier = modifier,
        enabled = enabled && !isLoading
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(spinnerSize),
                strokeWidth = 2.dp,
                color = if (spinnerColor == Color.Unspecified) LocalContentColor.current else spinnerColor
            )
        } else {
            content()
        }
    }
}
