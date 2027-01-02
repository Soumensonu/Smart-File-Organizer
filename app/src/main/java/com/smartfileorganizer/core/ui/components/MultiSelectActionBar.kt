package com.smartfileorganizer.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Fixed 5-action bottom bar displayed during multi-select mode in Explorer and Category screens:
 * `Copy`, `Cut`, `Delete`, `Rename`, and `More`.
 */
@Composable
fun ProMultiSelectActionBar(
    selectedCount: Int,
    canRename: Boolean = selectedCount == 1,
    testTag: String = "multi_select_action_bar",
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onMore: () -> Unit
) {
    Surface(
        tonalElevation = 10.dp,
        shadowElevation = 14.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MultiSelectBarAction(
                icon = Icons.Default.ContentCopy,
                label = "Copy",
                tint = MaterialTheme.colorScheme.onSurface,
                enabled = selectedCount > 0,
                testTag = "${testTag}_copy",
                onClick = onCopy,
                modifier = Modifier.weight(1f)
            )
            MultiSelectBarAction(
                icon = Icons.Default.ContentCut,
                label = "Cut",
                tint = MaterialTheme.colorScheme.primary,
                enabled = selectedCount > 0,
                testTag = "${testTag}_cut",
                onClick = onCut,
                modifier = Modifier.weight(1f)
            )
            MultiSelectBarAction(
                icon = Icons.Default.DeleteOutline,
                label = "Delete",
                tint = MaterialTheme.colorScheme.error,
                enabled = selectedCount > 0,
                testTag = "${testTag}_delete",
                onClick = onDelete,
                modifier = Modifier.weight(1f)
            )
            MultiSelectBarAction(
                icon = Icons.Default.Edit,
                label = "Rename",
                tint = MaterialTheme.colorScheme.onSurface,
                enabled = canRename,
                testTag = "${testTag}_rename",
                onClick = onRename,
                modifier = Modifier.weight(1f)
            )
            MultiSelectBarAction(
                icon = Icons.Default.MoreHoriz,
                label = "More",
                tint = MaterialTheme.colorScheme.onSurface,
                enabled = selectedCount > 0,
                testTag = "${testTag}_more",
                onClick = onMore,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MultiSelectBarAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
