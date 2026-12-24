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
    val listEnd: androidx.compose.ui.unit.Dp
        @Composable get() = if (com.portalpasazera.ui.theme.PortalTheme.isGlass)
            100.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 16.dp
    val radius = 20.dp
}

@Composable
fun PageHeading(icon: ImageVector, title: Int, headline: Int, detail: Int) {
    val palette = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides palette.onSurface) {
        val glass = com.portalpasazera.ui.theme.PortalTheme.isGlass
        Row(Modifier.fillMaxWidth().padding(horizontal = Grid.edge, vertical = if (glass) 18.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(if (glass) 50.dp else 40.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(if (glass) 18.dp else 9.dp))
                .background(palette.primary).padding(10.dp), tint = palette.onPrimary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(title), style = if (glass) MaterialTheme.typography.headlineMedium
                    else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(detail), style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
            }
        }
    }
    Spacer(Modifier.height(4.dp))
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
