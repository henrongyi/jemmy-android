package com.alloy.chat.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.ui.liquid.LiquidCircleButtonContainer
import com.alloy.chat.ui.liquid.LiquidGlassScene
import com.alloy.chat.ui.liquid.LiquidPill
import com.alloy.chat.ui.liquid.LiquidSectionTitle
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.*

@Composable
fun ProviderListScreen(
    onBack: () -> Unit,
    onProviderClick: (String) -> Unit,
    onAddCustom: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val providers by viewModel.providers.collectAsState()
    val customProviders by viewModel.customProviders.collectAsState()
    val haptic = LocalHapticFeedback.current
    val sourceItems = remember(providers, customProviders) {
        (
            customProviders.map {
                ProviderListItem(
                    id = it.providerId,
                    title = it.displayName,
                    subtitle = if (it.isConfigured) it.baseUrl.take(50) else "未配置",
                    displayOrder = it.displayOrder
                )
            } + providers.map {
                ProviderListItem(
                    id = it.provider.name,
                    title = it.provider.displayName,
                    subtitle = when {
                        it.isConfigured -> it.baseUrl.take(50)
                        else -> "未配置"
                    },
                    displayOrder = it.displayOrder
                )
            }
        ).distinctBy { it.id }.sortedBy { it.displayOrder }
    }
    var orderedItems by remember { mutableStateOf(sourceItems) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }

    LaunchedEffect(sourceItems) {
        if (draggingId == null) orderedItems = sourceItems
    }

    fun moveItem(from: Int, to: Int) {
        if (from == to || from !in orderedItems.indices || to !in orderedItems.indices) return
        orderedItems = orderedItems.toMutableList().apply {
            add(to, removeAt(from))
        }
    }

    fun finishDrag() {
        draggingId = null
        dragOffset = 0f
        viewModel.updateProviderOrder(orderedItems.map { it.id })
    }

    LiquidGlassScene {
        Scaffold(
            containerColor = Color.Transparent
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidCircleButtonContainer(modifier = Modifier.clickable(onClick = onBack)) {
                            Icon(HugeIcons.ArrowLeft01, "返回", modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        LiquidSectionTitle(title = "模型供应商", caption = "拖动调整优先级，点击编辑 Key 和接口")
                    }
                }
                items(orderedItems, key = { it.id }) { p ->
                    ProviderRow(
                        title = p.title,
                        subtitle = p.subtitle,
                        providerKey = p.id,
                        onClick = { onProviderClick(p.id) },
                        dragHandleModifier = Modifier.pointerInput(p.id, orderedItems) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingId = p.id
                                    dragOffset = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onDragEnd = { finishDrag() },
                                onDragCancel = { finishDrag() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val currentIndex = orderedItems.indexOfFirst { it.id == p.id }
                                    if (currentIndex == -1) return@detectDragGesturesAfterLongPress
                                    dragOffset += dragAmount.y
                                    val threshold = 56f
                                    when {
                                        dragOffset > threshold && currentIndex < orderedItems.lastIndex -> {
                                            moveItem(currentIndex, currentIndex + 1)
                                            dragOffset = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        dragOffset < -threshold && currentIndex > 0 -> {
                                            moveItem(currentIndex, currentIndex - 1)
                                            dragOffset = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            )
                        }
                    )
                }
                item {
                    LiquidPill(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onAddCustom),
                        accentColor = Color.Transparent
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(HugeIcons.Add01, null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text("添加自定义提供商", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderRow(
    title: String,
    subtitle: String,
    providerKey: String,
    onClick: () -> Unit,
    dragHandleModifier: Modifier = Modifier
) {
    val brand = ModelBrandRegistry.resolve(providerKey, provider = providerKey.lowercase())
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                BrandIcon(brand, size = 30.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                HugeIcons.Menu01,
                "拖动排序",
                modifier = dragHandleModifier
                    .size(34.dp)
                    .padding(8.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
        }
    }
}

private data class ProviderListItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val displayOrder: Int
)
