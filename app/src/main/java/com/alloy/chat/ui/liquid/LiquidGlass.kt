package com.alloy.chat.ui.liquid

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun LiquidGlassScene(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        content = content
    )
}

/**
 * ChatGPT 风格的淡光晕:大范围、低不透明度、扩散柔和的投影。
 * 用一层很淡的 spot/ambient 阴影替代紧贴边缘的硬阴影。
 */
fun Modifier.softGlow(
    shape: Shape,
    elevation: Dp = 4.dp,
    glowAlpha: Float = 0.045f
): Modifier = this.shadow(
    elevation = elevation,
    shape = shape,
    clip = false,
    ambientColor = Color.Black.copy(alpha = glowAlpha),
    spotColor = Color.Black.copy(alpha = glowAlpha)
)

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    accentColor: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.46f))
    ) {
        Column(
            modifier = Modifier
                .background(Color.Transparent)
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LiquidCircleButtonContainer(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    accentColor: Color = Color.Transparent,
    enabled: Boolean = true,
    flat: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.72f),
        label = "circleScale"
    )
    val filled = accentColor.alpha > 0.45f
    // 非扁平悬浮按钮保持接近 ChatGPT 的白色轻阴影外观。
    val glowElevation by animateDpAsState(
        targetValue = if (pressed && enabled) 0.dp else 2.dp,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.85f),
        label = "circleGlow"
    )
    val containerColor = when {
        filled -> accentColor.copy(alpha = accentColor.alpha.coerceAtLeast(0.82f))
        flat -> MaterialTheme.colorScheme.surface.copy(alpha = 0.24f)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    }
    val border = when {
        filled -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.surface.copy(alpha = 0.32f))
        flat -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.10f))
        else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f))
    }
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (flat) Modifier else Modifier.softGlow(CircleShape, elevation = glowElevation, glowAlpha = 0.026f))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(if (flat) 6.dp else 7.dp)
                .background(containerColor.copy(alpha = if (filled) 0.18f else 0.11f))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(containerColor)
                .then(border?.let { Modifier.border(it, CircleShape) } ?: Modifier)
        )
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
fun LiquidPill(
    modifier: Modifier = Modifier,
    accentColor: Color = Color.Transparent,
    shape: Shape = RoundedCornerShape(999.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.72f),
        label = "pillScale"
    )
    val elevation by animateDpAsState(
        targetValue = if (pressed && enabled) 0.dp else 2.dp,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.78f),
        label = "pillElevation"
    )
    val shapeColor = if (accentColor.alpha > 0.01f) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f).copy(
            red = (MaterialTheme.colorScheme.surfaceVariant.red * 0.92f + accentColor.red * 0.08f),
            green = (MaterialTheme.colorScheme.surfaceVariant.green * 0.92f + accentColor.green * 0.08f),
            blue = (MaterialTheme.colorScheme.surfaceVariant.blue * 0.92f + accentColor.blue * 0.08f)
        )
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
    }
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .then(if (elevation > 0.dp) Modifier.softGlow(shape, elevation = 3.dp, glowAlpha = 0.04f) else Modifier),
        shape = shape,
        color = shapeColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f))
    ) {
        Column(
            modifier = Modifier
                .background(Color.Transparent)
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LiquidSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    caption: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LiquidHandle(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(4.dp)
            .fillMaxWidth(0.12f)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            .border(0.dp, Color.Transparent)
    )
}
