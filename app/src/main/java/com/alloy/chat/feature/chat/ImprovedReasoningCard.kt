package com.alloy.chat.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alloy.chat.core.utils.extractThinkingSummary
import com.alloy.chat.core.utils.extractThinkingTitle
import com.alloy.chat.domain.model.MessagePart
import com.alloy.chat.ui.liquid.LiquidGlassCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/**
 * 思考卡片状态
 */
enum class ThinkingCardState {
    Collapsed,  // 折叠：仅显示标题
    Preview,    // 预览：显示前 100dp 内容
    Expanded    // 展开：显示完整内容
}

/**
 * 改进的思考过程卡片 - 支持流式更新和三态切换
 */
@Composable
fun ImprovedReasoningCard(
    reasoning: MessagePart.Reasoning,
    modifier: Modifier = Modifier,
    autoCloseWhenFinished: Boolean = false,
    showContentWhileGenerating: Boolean = true
) {
    val isGenerating = !reasoning.text.endsWith("</thinking>") // 简化判断
    var cardState by remember { mutableStateOf(ThinkingCardState.Collapsed) }
    var duration by remember { mutableStateOf(0.milliseconds) }
    val scrollState = rememberScrollState()

    // 动态更新耗时
    LaunchedEffect(isGenerating) {
        if (isGenerating) {
            while (isActive) {
                duration += 50.milliseconds
                delay(50)
            }
        }
    }

    // 自动展开预览
    LaunchedEffect(reasoning.text, isGenerating) {
        if (isGenerating && cardState == ThinkingCardState.Collapsed && showContentWhileGenerating) {
            cardState = ThinkingCardState.Preview
        }
        // 生成完成后自动滚动到底部
        if (isGenerating) {
            scrollState.animateScrollTo(scrollState.maxValue)
        } else if (autoCloseWhenFinished && cardState != ThinkingCardState.Collapsed) {
            // 生成完成后自动关闭
            delay(1000)
            cardState = ThinkingCardState.Collapsed
        }
    }

    val rotationAngle by animateFloatAsState(
        targetValue = when (cardState) {
            ThinkingCardState.Collapsed -> 0f
            ThinkingCardState.Preview -> 90f
            ThinkingCardState.Expanded -> 180f
        },
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "expandIconRotation"
    )

    val thinkingTitle = reasoning.text.extractThinkingTitle()
    val thinkingSummary = reasoning.text.extractThinkingSummary()

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        accentColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 标题栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        cardState = when (cardState) {
                            ThinkingCardState.Collapsed -> if (isGenerating) ThinkingCardState.Preview else ThinkingCardState.Expanded
                            ThinkingCardState.Preview -> ThinkingCardState.Expanded
                            ThinkingCardState.Expanded -> ThinkingCardState.Collapsed
                        }
                    }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                        modifier = Modifier.size(32.dp),
                        contentColor = MaterialTheme.colorScheme.tertiary
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "🤔",
                                fontSize = 18.sp
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        // 显示标题或摘要
                        AnimatedVisibility(
                            visible = thinkingTitle != null && isGenerating,
                            enter = fadeIn() + expandVertically()
                        ) {
                            if (thinkingTitle != null) {
                                Text(
                                    text = thinkingTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        // 显示耗时
                        Text(
                            text = if (isGenerating) {
                                "思考中... ${duration.toDouble(DurationUnit.SECONDS)}s"
                            } else {
                                "思考完成 · ${duration.toDouble(DurationUnit.SECONDS)}s"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = when (cardState) {
                        ThinkingCardState.Collapsed -> "展开预览"
                        ThinkingCardState.Preview -> "完全展开"
                        ThinkingCardState.Expanded -> "收起"
                    },
                    modifier = Modifier
                        .size(24.dp)
                        .rotate(rotationAngle),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 内容区域
            AnimatedVisibility(
                visible = cardState != ThinkingCardState.Collapsed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val isPreview = cardState == ThinkingCardState.Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { baseModifier ->
                            if (isPreview) {
                                baseModifier
                                    .heightIn(max = 100.dp)
                                    .graphicsLayer { alpha = 0.99f }
                                    .drawWithCache {
                                        val fadeHeight = 64f
                                        val brush = Brush.verticalGradient(
                                            startY = 0f,
                                            endY = size.height,
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                (fadeHeight / size.height) to Color.Black,
                                                (1 - fadeHeight / size.height) to Color.Black,
                                                1.0f to Color.Transparent
                                            )
                                        )
                                        onDrawWithContent {
                                            drawContent()
                                            drawRect(
                                                brush = brush,
                                                size = Size(size.width, size.height),
                                                blendMode = BlendMode.DstIn,
                                            )
                                        }
                                    }
                            } else {
                                baseModifier.heightIn(max = 400.dp)
                            }
                        }
                        .verticalScroll(scrollState)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = reasoning.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}
