package com.passforge.app.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.passforge.app.data.UiStyle
import kotlin.math.cos
import kotlin.math.sin

val LocalBottomDockPadding = compositionLocalOf { 0.dp }

data class GlassNavDestination(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
)

/**
 * Root Material Design 3 surface container providing clean tonal hierarchy and
 * bottom navigation clearance without blur overhead.
 */
@Composable
fun LiquidGlassRoot(
    modifier: Modifier = Modifier,
    bottomDockPadding: Dp = 0.dp,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalBottomDockPadding provides bottomDockPadding,
        LocalContentColor provides MaterialTheme.colorScheme.onBackground
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()
                overlay?.invoke(this)
            }
        }
    }
}

private val TESSERACT_VERTICES: List<FloatArray> = buildList {
    for (x in intArrayOf(-1, 1)) {
        for (y in intArrayOf(-1, 1)) {
            for (z in intArrayOf(-1, 1)) {
                for (w in intArrayOf(-1, 1)) {
                    add(floatArrayOf(x.toFloat(), y.toFloat(), z.toFloat(), w.toFloat()))
                }
            }
        }
    }
}

private val TESSERACT_EDGES: List<Pair<Int, Int>> = buildList {
    for (i in TESSERACT_VERTICES.indices) {
        for (j in i + 1 until TESSERACT_VERTICES.size) {
            val a = TESSERACT_VERTICES[i]
            val b = TESSERACT_VERTICES[j]
            var diff = 0
            for (k in 0..3) if (a[k] != b[k]) diff++
            if (diff == 1) add(i to j)
        }
    }
}

private fun DrawScope.drawTesseractHypercube(
    center: Offset,
    radius: Float,
    angleXW: Float,
    angleZW: Float,
    edgeColor: Color,
    alphaScale: Float,
    strokeWidthPx: Float
) {
    val cosXW = cos(angleXW)
    val sinXW = sin(angleXW)
    val cosZW = cos(angleZW)
    val sinZW = sin(angleZW)
    val cosY = cos(0.55f)
    val sinY = sin(0.55f)
    val cosX = cos(0.38f)
    val sinX = sin(0.38f)

    val projected = Array(16) { Offset.Zero }
    val depths = FloatArray(16)

    for (i in TESSERACT_VERTICES.indices) {
        val v = TESSERACT_VERTICES[i]
        val x1 = v[0] * cosXW - v[3] * sinXW
        val w1 = v[0] * sinXW + v[3] * cosXW
        val y1 = v[1]
        val z1 = v[2]

        val z2 = z1 * cosZW - w1 * sinZW
        val w2 = z1 * sinZW + w1 * cosZW

        val persp4 = 1f / (3.2f - w2)
        val x3 = x1 * persp4
        val y3 = y1 * persp4
        val z3 = z2 * persp4

        val rx = x3 * cosY + z3 * sinY
        val rz = -x3 * sinY + z3 * cosY
        val ry = y3 * cosX - rz * sinX
        val rz2 = y3 * sinX + rz * cosX

        val persp3 = 1f / (2.6f - rz2)
        projected[i] = Offset(
            center.x + rx * persp3 * radius * 3.0f,
            center.y + ry * persp3 * radius * 3.0f
        )
        depths[i] = ((w2 + 1.5f) / 3f).coerceIn(0f, 1f)
    }

    val sortedEdges = TESSERACT_EDGES.sortedBy { (a, b) -> (depths[a] + depths[b]) * 0.5f }
    for ((a, b) in sortedEdges) {
        val depth = (depths[a] + depths[b]) * 0.5f
        drawLine(
            color = edgeColor.copy(alpha = (0.30f + 0.70f * depth) * alphaScale),
            start = projected[a],
            end = projected[b],
            strokeWidth = strokeWidthPx * (0.75f + 0.5f * depth),
            cap = StrokeCap.Round
        )
    }
    for (i in projected.indices) {
        val d = depths[i]
        drawCircle(
            color = edgeColor.copy(alpha = (0.35f + 0.65f * d) * alphaScale),
            radius = strokeWidthPx * (1.0f + 0.85f * d),
            center = projected[i]
        )
    }
}

/**
 * Tesseract geometric emblem rendered with the active Material 3 primary accent.
 */
@Composable
fun TesseractGlyph(
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalIsDarkTheme.current
) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        drawTesseractHypercube(
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.minDimension * 0.44f,
            angleXW = 0.52f,
            angleZW = 0.34f,
            edgeColor = accent,
            alphaScale = if (isDark) 0.95f else 0.92f,
            strokeWidthPx = (size.minDimension * 0.044f).coerceAtLeast(1.1f)
        )
    }
}

@Composable
fun PassForgeBackdrop(
    isDark: Boolean,
    uiStyle: UiStyle,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(MaterialTheme.colorScheme.background))
}

/**
 * Material 3 circular progress ring using tonal track and spring-animated sweep.
 */
@Composable
fun InkdayTickDial(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    tickCount: Int = 60,
    content: @Composable BoxScope.() -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "m3RingProgress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = (size.minDimension * 0.068f).coerceIn(3.5.dp.toPx(), 10.dp.toPx())
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0.002f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

/**
 * Smooth vertical digit transition for metrics and KPI counters.
 */
@Composable
fun OdometerCounter(
    value: Int,
    style: TextStyle = MaterialTheme.typography.headlineLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
    suffix: String = ""
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val goingUp = targetState >= initialState
            (slideInVertically(tween(240)) { if (goingUp) it / 2 else -it / 2 } + fadeIn(tween(200)))
                .togetherWith(slideOutVertically(tween(200)) { if (goingUp) -it / 2 else it / 2 } + fadeOut(tween(150)))
                .using(SizeTransform(clip = false))
        },
        label = "odometerCounter"
    ) { target ->
        Text(
            text = "$target$suffix",
            style = style,
            color = color,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Native Material 3 tonal card using surfaceContainerLow elevation instead of fake glass.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape? = null,
    accentColor: Color? = null,
    useLiveBlur: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedShape = shape ?: RoundedCornerShape(16.dp)
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if ((onClick != null || onLongClick != null) && isPressed) 0.988f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "m3CardScale"
    )

    val containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    val border = if (accentColor != null) {
        BorderStroke(1.dp, accentColor.copy(alpha = 0.40f))
    } else {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    }
    val rippleIndication = ripple(bounded = true)

    Surface(
        shape = resolvedShape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = border,
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(resolvedShape)
            .then(
                when {
                    onLongClick != null -> Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = rippleIndication,
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick
                    )
                    onClick != null -> Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = rippleIndication,
                        onClick = onClick
                    )
                    else -> Modifier
                }
            )
    ) {
        Column(content = content)
    }
}

/**
 * Material 3 tonal icon badge.
 */
@Composable
fun GlassIconOrb(
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    shape: Shape = RoundedCornerShape(14.dp)
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = if (isDark) 0.22f else 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDark) Color.White.copy(alpha = 0.92f) else accent,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Standard Android Material 3 bottom NavigationBar with active secondaryContainer pill indicator.
 */
@Composable
fun FloatingGlassDock(
    destinations: List<GlassNavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedProgress: Float? = null
) {
    NavigationBar(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        windowInsets = NavigationBarDefaults.windowInsets
    ) {
        destinations.forEachIndexed { idx, dest ->
            val selected = idx == selectedIndex
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(idx) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                        contentDescription = dest.label
                    )
                },
                label = {
                    Text(
                        text = dest.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

/**
 * Adaptive Material 3 NavigationRail for medium and expanded window size classes (width >= 600dp).
 */
@Composable
fun AdaptiveNavigationRail(
    destinations: List<GlassNavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        destinations.forEachIndexed { idx, dest ->
            val selected = idx == selectedIndex
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(idx) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                        contentDescription = dest.label
                    )
                },
                label = {
                    Text(
                        text = dest.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

/**
 * Material 3 FloatingActionButton using the prominent primary role for clear hierarchy.
 */
@Composable
fun FloatingGlassFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = 3.dp,
            pressedElevation = 6.dp
        ),
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.surface,
    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun glassTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    disabledTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f),
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
)

@Composable
fun glassChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
)

/**
 * Material 3 tonal alert banner.
 */
@Composable
fun GlassBanner(
    text: String,
    accent: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (LocalIsDarkTheme.current) 0.18f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

