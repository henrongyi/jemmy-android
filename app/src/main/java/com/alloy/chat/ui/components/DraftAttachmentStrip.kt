package com.alloy.chat.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.alloy.chat.util.resolveChatAttachmentMime
import com.alloy.chat.util.resolveChatAttachmentName
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.File02

@Composable
fun DraftAttachmentStrip(
    attachments: List<String>,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
    thumbnailSize: Dp = 64.dp,
    onImageClick: ((String) -> Unit)? = null
) {
    AnimatedVisibility(
        visible = attachments.isNotEmpty(),
        enter = fadeIn(tween(160, easing = FastOutSlowInEasing)) + expandVertically(tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(110, easing = FastOutSlowInEasing)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing)),
        modifier = modifier
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(attachments, key = { it }) { uriStr ->
                DraftAttachmentItem(
                    uriStr = uriStr,
                    size = thumbnailSize,
                    onRemove = { onRemove(uriStr) },
                    onImageClick = onImageClick
                )
            }
        }
    }
}

@Composable
private fun DraftAttachmentItem(
    uriStr: String,
    size: Dp,
    onRemove: () -> Unit,
    onImageClick: ((String) -> Unit)?
) {
    val context = LocalContext.current
    val uri = remember(uriStr) { Uri.parse(uriStr) }
    val fileName = remember(uriStr) { context.resolveChatAttachmentName(uri) }
    val mimeType = remember(uriStr, fileName) { context.resolveChatAttachmentMime(uri, fileName) }
    val isImage = mimeType.startsWith("image/")

    Box {
        if (isImage) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(17.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.68f))
                    .clickable(enabled = onImageClick != null) { onImageClick?.invoke(uriStr) },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = uriStr,
                    contentDescription = null,
                    modifier = Modifier.size(size),
                    contentScale = ContentScale.Crop
                )
            }
        } else {
            Surface(
                modifier = Modifier
                    .height(size)
                    .widthIn(min = 176.dp, max = 260.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(start = 13.dp, end = 34.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        HugeIcons.File02,
                        contentDescription = null,
                        modifier = Modifier.size(23.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        fileName,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(25.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
        ) {
            Icon(
                HugeIcons.Cancel01,
                contentDescription = "移除附件",
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}
