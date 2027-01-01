package com.example.ui.base

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.components.IcynigmaLogoMark
import com.example.ui.components.subtleNeonGlow
import com.example.ui.theme.LocalIcynigmaGlassTokens

data class ObsidianNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Core Obsidian & Liquid Glass 3D base UI shell.
 * Renders the active theme's backdrop gradient with subtle ambient glow,
 * safe-drawing WindowInsets handling, and adaptive Compact (NavigationBar) vs Medium/Expanded (NavigationRail).
 */
@Composable
fun ObsidianShellScaffold(
    destinations: List<ObsidianNavDestination>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    showNavigation: Boolean = true,
    content: @Composable () -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val accentColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(glassTokens.backdropBrush)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (glassTokens.isLight) 0.12f else 0.07f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.maxDimension * 0.45f
                    ),
                    radius = size.maxDimension * 0.45f,
                    center = Offset(size.width * 0.12f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tertiaryColor.copy(alpha = if (glassTokens.isLight) 0.10f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.82f),
                        radius = size.maxDimension * 0.42f
                    ),
                    radius = size.maxDimension * 0.42f,
                    center = Offset(size.width * 0.88f, size.height * 0.82f)
                )
            }
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showNavigation && !useNavigationRail) {
                    NavigationBar(
                        containerColor = glassTokens.panelContainerColor.copy(alpha = 0.95f),
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onNavigate(dest.route) },
                                icon = {
                                    Box(
                                        modifier = Modifier.subtleNeonGlow(
                                            glowColor = accentColor,
                                            cornerRadius = 14.dp,
                                            enabled = selected,
                                            maxSpreadDp = 5.dp,
                                            minAlpha = 0.10f,
                                            maxAlpha = 0.30f,
                                            durationMs = 2000
                                        ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = accentColor,
                                    selectedTextColor = accentColor,
                                    indicatorColor = accentColor.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showNavigation && useNavigationRail) {
                    NavigationRail(
                        containerColor = glassTokens.panelContainerColor.copy(alpha = 0.95f),
                        header = {
                            IcynigmaLogoMark(
                                modifier = Modifier
                                    .padding(vertical = 14.dp)
                                    .size(32.dp)
                            )
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onNavigate(dest.route) },
                                icon = {
                                    Box(
                                        modifier = Modifier.subtleNeonGlow(
                                            glowColor = accentColor,
                                            cornerRadius = 14.dp,
                                            enabled = selected,
                                            maxSpreadDp = 5.dp,
                                            minAlpha = 0.10f,
                                            maxAlpha = 0.30f,
                                            durationMs = 2000
                                        ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = accentColor,
                                    selectedTextColor = accentColor,
                                    indicatorColor = accentColor.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * Standard elevated container surface supporting 3D Liquid Glass specular borders and responsive max-width constraint.
 */
@Composable
fun ObsidianPanel(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    containerColor: Color = LocalIcynigmaGlassTokens.current.panelContainerColor,
    maxWidth: Dp = 760.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val glassTokens = LocalIcynigmaGlassTokens.current
    val resolvedBorder = if (borderColor != null) {
        BorderStroke(1.dp, borderColor)
    } else {
        BorderStroke(1.dp, glassTokens.specularBorderBrush)
    }
    val widthModifier = if (maxWidth != Dp.Unspecified) {
        Modifier.widthIn(max = maxWidth)
    } else {
        Modifier
    }
    Surface(
        color = containerColor,
        border = resolvedBorder,
        shadowElevation = if (glassTokens.isLight) 6.dp else 2.dp,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .then(widthModifier)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

inline fun LazyListScope.adaptiveItemPair(
    isWide: Boolean,
    keyPrefix: String,
    crossinline first: @Composable () -> Unit,
    crossinline second: @Composable () -> Unit
) {
    if (isWide) {
        item(key = "${keyPrefix}_pair") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(modifier = Modifier.weight(1f)) { first() }
                Box(modifier = Modifier.weight(1f)) { second() }
            }
        }
    } else {
        item(key = "${keyPrefix}_a") { first() }
        item(key = "${keyPrefix}_b") { second() }
    }
}

inline fun <T> LazyListScope.adaptiveGridItems(
    itemsList: List<T>,
    isWide: Boolean,
    crossinline keySelector: (T) -> Any,
    crossinline itemContent: @Composable (T) -> Unit
) {
    if (isWide) {
        val rows = itemsList.chunked(2)
        items(
            count = rows.size,
            key = { rowIndex -> "row_${keySelector(rows[rowIndex].first())}" }
        ) { rowIndex ->
            val pair = rows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(modifier = Modifier.weight(1f)) { itemContent(pair[0]) }
                if (pair.size > 1) {
                    Box(modifier = Modifier.weight(1f)) { itemContent(pair[1]) }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    } else {
        items(itemsList, key = { keySelector(it) }) { item ->
            itemContent(item)
        }
    }
}

@Composable
fun ObsidianSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
