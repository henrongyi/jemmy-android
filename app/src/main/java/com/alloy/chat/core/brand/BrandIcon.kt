package com.alloy.chat.core.brand

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BrandIcon(
    brand: ModelBrand,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cherryIconName = cherryIconName(brand.brandId)
    val cherryResId = if (cherryIconName != null) {
        context.resources.getIdentifier(
            "llm_${if (isDark) "dark" else "light"}_$cherryIconName",
            "drawable",
            context.packageName
        )
    } else 0

    if (cherryResId != 0) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = cherryResId),
                contentDescription = brand.displayName,
                modifier = Modifier.size(size * 0.76f)
            )
        }
    } else if (brand.iconResId != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = brand.iconResId),
                contentDescription = brand.displayName,
                modifier = Modifier.size(size * 0.72f).padding(1.dp),
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(brand.color),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = brand.shortName.take(2),
                color = Color.White,
                fontSize = (size.value * 0.35f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun cherryIconName(brandId: String): String? = when (brandId) {
    "openai" -> "openai"
    "anthropic" -> "claude"
    "deepseek" -> "deepseek"
    "google" -> "gemini"
    "meta" -> "meta"
    "mistralai" -> "mistral"
    "nvidia" -> "nvidia"
    "microsoft" -> "microsoft"
    "perplexity" -> "perplexity"
    "cohere" -> "commanda"
    "ai21" -> "ai21"
    "x-ai" -> "grok"
    "amazon" -> "bedrock"
    "alibaba" -> "qwen"
    "moonshotai" -> "moonshot"
    "zhipu" -> "zhipu"
    "baichuan" -> "baichuan"
    "lingyi" -> "yi"
    "stepfun" -> "stepfun"
    "minimax" -> "minimax"
    "tencent" -> "hunyuan"
    "baidu" -> "baidu"
    "bytedance" -> "doubao"
    "openrouter" -> "openrouter"
    "ollama" -> "ollama"
    else -> null
}
