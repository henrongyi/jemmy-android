package com.alloy.chat.core.brand

import androidx.compose.ui.graphics.Color

data class ModelBrand(
    val brandId: String,
    val displayName: String,
    val shortName: String,
    val color: Color,
    val keywords: List<String>,
    val iconResId: Int? = null
)
