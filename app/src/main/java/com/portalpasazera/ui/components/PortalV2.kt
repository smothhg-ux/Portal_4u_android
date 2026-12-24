package com.portalpasazera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Grid {
    val edge = 16.dp
    val listEnd = 16.dp
    val radius = 20.dp
}

@Composable
fun PageHeading(icon: ImageVector, title: Int, headline: Int, detail: Int) {
    val palette = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides palette.onSurface) {
        Column(Modifier.fillMaxWidth().portalHaze(LocalHazeState.current, tint = palette.surface)
            .padding(Grid.edge), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, Modifier.size(32.dp).clip(CircleShape).background(palette.primaryContainer)
                    .padding(6.dp), tint = palette.onPrimaryContainer)
                Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = palette.primary)
            }
            Text(stringResource(headline), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = palette.onSurfaceVariant)
        }
    }
    Spacer(Modifier.height(Grid.edge))
}

@Composable
fun DockLabel(label: String, selected: Boolean) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 0.sp,
        lineHeight = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        val width = measurer.measure(label, style, maxLines = 1, softWrap = false).size.width
        val factor = ((constraints.maxWidth - 2).coerceAtLeast(1).toFloat() / width.coerceAtLeast(1)).coerceAtMost(1f)
        Text(label, style = style.copy(fontSize = (11f * factor).sp), maxLines = 1, softWrap = false,
            overflow = TextOverflow.Ellipsis, color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
