package com.alloy.chat.ui.components.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class TableData(
    val headers: List<String>,
    val rows: List<List<String>>,
    val alignments: List<TextAlign> = List(headers.size) { TextAlign.Start }
)

@Composable
fun DataTable(
    data: TableData,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .border(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        // Header row
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .fillMaxWidth()
        ) {
            data.headers.forEachIndexed { index, header ->
                TableCell(
                    text = header,
                    isHeader = true,
                    alignment = data.alignments.getOrNull(index) ?: TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Data rows
        data.rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { index, cell ->
                    TableCell(
                        text = cell,
                        isHeader = false,
                        alignment = data.alignments.getOrNull(index) ?: TextAlign.Start,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    isHeader: Boolean,
    alignment: TextAlign,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            .padding(8.dp),
        contentAlignment = when (alignment) {
            TextAlign.Center -> Alignment.Center
            TextAlign.End -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = if (isHeader) 13.sp else 12.sp,
            textAlign = alignment,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
