package com.alloy.chat.core.utils

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 动画工具 - 统一的动画参数
 */
object AnimationUtils {
    // 标准动画时长
    const val DURATION_SHORT = 200
    const val DURATION_MEDIUM = 300
    const val DURATION_LONG = 500

    // 缓动函数
    val easeInOut = FastOutSlowInEasing
    val easeOut = FastOutLinearInEasing

    // 渐入动画
    fun fadeIn(duration: Int = DURATION_MEDIUM) = fadeIn(
        animationSpec = tween(duration, easing = easeInOut)
    )

    // 渐出动画
    fun fadeOut(duration: Int = DURATION_MEDIUM) = fadeOut(
        animationSpec = tween(duration, easing = easeInOut)
    )

    // 滑入动画（从上方）
    fun slideInFromTop(duration: Int = DURATION_MEDIUM) = slideInVertically(
        animationSpec = tween(duration, easing = easeOut),
        initialOffsetY = { -it / 2 }
    )

    // 滑出动画（向上）
    fun slideOutToTop(duration: Int = DURATION_MEDIUM) = slideOutVertically(
        animationSpec = tween(duration, easing = easeInOut),
        targetOffsetY = { -it / 2 }
    )

    // 展开动画
    fun expandVertically(duration: Int = DURATION_MEDIUM) = expandVertically(
        animationSpec = tween(duration, easing = easeOut),
        expandFrom = Alignment.Top
    )

    // 收起动画
    fun shrinkVertically(duration: Int = DURATION_MEDIUM) = shrinkVertically(
        animationSpec = tween(duration, easing = easeInOut),
        shrinkTowards = Alignment.Top
    )

    // 组合动画：渐入 + 滑入
    fun fadeInSlideIn(duration: Int = DURATION_MEDIUM) = fadeIn(duration) + slideInFromTop(duration)

    // 组合动画：渐出 + 滑出
    fun fadeOutSlideOut(duration: Int = DURATION_MEDIUM) = fadeOut(duration) + slideOutToTop(duration)

    // 组合动画：展开 + 渐入
    fun expandFadeIn(duration: Int = DURATION_MEDIUM) = expandVertically(duration) + fadeIn(duration)

    // 组合动画：收起 + 渐出
    fun shrinkFadeOut(duration: Int = DURATION_MEDIUM) = shrinkVertically(duration) + fadeOut(duration)

    // 弹簧动画
    fun <T> spring(
        dampingRatio: Float = Spring.DampingRatioMediumBouncy,
        stiffness: Float = Spring.StiffnessLow
    ): SpringSpec<T> = androidx.compose.animation.core.spring(
        dampingRatio = dampingRatio,
        stiffness = stiffness
    )

    // Tween 动画
    fun <T> tween(
        duration: Int = DURATION_MEDIUM,
        delay: Int = 0,
        easing: Easing = easeInOut
    ): TweenSpec<T> = androidx.compose.animation.core.tween(
        durationMillis = duration,
        delayMillis = delay,
        easing = easing
    )
}

