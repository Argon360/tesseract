package com.passforge.app.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.passforge.app.data.UiStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalGlassBackdropHaze = compositionLocalOf<HazeState?> { null }
val LocalGlassContentHaze = compositionLocalOf<HazeState?> { null }
val LocalBottomDockPadding = compositionLocalOf { 0.dp }

data class GlassNavDestination(
    val label: String,
    val icon: ImageVector
)

/**
 * Root Inkday canvas + Haze frosting orchestration for dock and glass surfaces.
 */
@Composable
fun LiquidGlassRoot(
    modifier: Modifier = Modifier,
    bottomDockPadding: Dp = 0.dp,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val backdropHaze = rememberHazeState()
    val contentHaze = rememberHazeState()
    val isDark = LocalIsDarkTheme.current
    val uiStyle = LocalUiStyle.current

    CompositionLocalProvider(
        LocalGlassBackdropHaze provides backdropHaze,
        LocalGlassContentHaze provides contentHaze,
        LocalBottomDockPadding provides bottomDockPadding,
        LocalContentColor provides MaterialTheme.colorScheme.onBackground
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = contentHaze)
            ) {
                PassForgeBackdrop(
                    isDark = isDark,
                    uiStyle = uiStyle,
                    modifier = Modifier
                        .matchParentSize()
                        .hazeSource(state = backdropHaze)
                )
                content()
            }
            overlay?.invoke(this)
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
            color = edgeColor.copy(alpha = (0.28f + 0.72f * depth) * alphaScale),
            start = projected[a],
            end = projected[b],
            strokeWidth = strokeWidthPx * (0.72f + 0.52f * depth),
            cap = StrokeCap.Round
        )
    }
    for (i in projected.indices) {
        val d = depths[i]
        drawCircle(
            color = edgeColor.copy(alpha = (0.35f + 0.65f * d) * alphaScale),
            radius = strokeWidthPx * (1.0f + 0.9f * d),
            center = projected[i]
        )
    }
}

/**
 * Clean monochrome Tesseract hypercube emblem styled for Inkday.
 */
@Composable
fun TesseractGlyph(
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalIsDarkTheme.current
) {
    val ink = if (isDark) InkdayPaper else InkdayInk
    Canvas(modifier = modifier) {
        drawTesseractHypercube(
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.minDimension * 0.44f,
            angleXW = 0.52f,
            angleZW = 0.34f,
            edgeColor = ink,
            alphaScale = 0.92f,
            strokeWidthPx = (size.minDimension * 0.044f).coerceAtLeast(1.1f)
        )
    }
}

/**
 * Calm Inkday matte backdrop with a subtle monochrome spotlight vignette.
 */
@Composable
fun PassForgeBackdrop(
    isDark: Boolean,
    uiStyle: UiStyle,
    modifier: Modifier = Modifier
) {
    val baseBg = MaterialTheme.colorScheme.background
    val spot = if (isDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.025f)
    Canvas(modifier = modifier.background(baseBg)) {
        val topCenter = Offset(size.width * 0.5f, size.height * 0.08f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(spot, Color.Transparent),
                center = topCenter,
                radius = size.width * 0.95f
            ),
            radius = size.width * 0.95f,
            center = topCenter
        )
    }
}

/**
 * Signature Inkday 60-tick radial progress dial with animated spring sweep.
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
        label = "inkdayDialProgress"
    )
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f
            val activeTicks = (animatedProgress * tickCount).toInt()
            for (i in 0 until tickCount) {
                val angle = (i.toFloat() / tickCount * 2f * PI - PI / 2.0).toFloat()
                val isMajor = i % 5 == 0
                val innerR = outerR - if (isMajor) 13.dp.toPx() else 8.dp.toPx()
                val start = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR)
                val end = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR)
                val isLit = i < activeTicks
                drawLine(
                    color = if (isLit) activeColor else inactiveColor,
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        content()
    }
}

/**
 * Rolling odometer numeric transition for Inkday KPIs and health metrics.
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
            (slideInVertically(tween(260)) { if (goingUp) it / 2 else -it / 2 } + fadeIn(tween(220)))
                .togetherWith(slideOutVertically(tween(220)) { if (goingUp) -it / 2 else it / 2 } + fadeOut(tween(160)))
                .using(SizeTransform(clip = false))
        },
        label = "odometerCounter"
    ) { target ->
        Text(
            text = "$target$suffix",
            style = style,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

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
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedShape = shape ?: RoundedCornerShape(20.dp)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val elevatedSurface = MaterialTheme.colorScheme.surfaceContainer
    val outlineVar = MaterialTheme.colorScheme.outlineVariant

    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if ((onClick != null || onLongClick != null) && isPressed) 0.982f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glassCardScale"
    )

    val borderColor = if (accentColor != null) {
        accentColor.copy(alpha = if (isDark) 0.42f else 0.36f)
    } else {
        outlineVar
    }
    val fillBrush = remember(isDark, accentColor, surfaceColor, elevatedSurface) {
        val topTint = if (accentColor != null) {
            accentColor.copy(alpha = if (isDark) 0.08f else 0.04f)
        } else {
            elevatedSurface
        }
        Brush.verticalGradient(listOf(topTint, surfaceColor))
    }
    val rippleIndication = ripple(
        bounded = true,
        color = if (isDark) Color.White else Color.Black
    )

    val baseMod = modifier
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .shadow(
            elevation = if (isDark) 2.dp else 1.dp,
            shape = resolvedShape,
            ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.08f),
            spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.08f)
        )
        .clip(resolvedShape)
        .background(elevatedSurface, resolvedShape)
        .background(fillBrush, resolvedShape)
        .border(width = 0.85.dp, color = borderColor, shape = resolvedShape)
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

    Box(modifier = baseMod) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(content = content)
        }
    }
}

@Composable
fun GlassIconOrb(
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    shape: Shape = RoundedCornerShape(14.dp)
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = if (isDark) 0.16f else 0.12f))
            .border(0.85.dp, accent.copy(alpha = if (isDark) 0.28f else 0.22f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDark) accent else accent.copy(alpha = 0.92f),
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Minimal frosted glass Inkday tab dock with real-time pager drag tracking.
 */
@Composable
fun FloatingGlassDock(
    destinations: List<GlassNavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedProgress: Float? = null
) {
    val isDark = LocalIsDarkTheme.current
    val contentHaze = LocalGlassContentHaze.current
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val outlineVar = MaterialTheme.colorScheme.outlineVariant
    val pillShape = RoundedCornerShape(28.dp)
    val indicatorShape = RoundedCornerShape(22.dp)

    val dockSurface = if (isDark) {
        Color(0xD9141417)
    } else {
        Color(0xE8FFFFFF)
    }
    val dockGlassStyle = remember(isDark, dockSurface) {
        HazeStyle(
            backgroundColor = if (isDark) Color(0xFF0E0E10) else Color(0xFFF6F6F3),
            tint = HazeTint(dockSurface),
            blurRadius = 24.dp,
            noiseFactor = 0.03f,
            fallbackTint = HazeTint(dockSurface.copy(alpha = 0.96f))
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = if (isDark) 16.dp else 10.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f)
                )
                .clip(pillShape)
                .then(
                    if (contentHaze != null) {
                        Modifier.hazeEffect(state = contentHaze, style = dockGlassStyle) {
                            blurEnabled = true
                        }
                    } else {
                        Modifier.background(dockSurface, pillShape)
                    }
                )
                .border(0.9.dp, outlineVar, pillShape)
                .padding(5.dp)
        ) {
            val count = destinations.size.coerceAtLeast(1)
            val slotWidth = maxWidth / count
            val fallbackOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "glassDockIndicator"
            )
            val activeOffset = if (selectedProgress != null) {
                slotWidth * selectedProgress.coerceIn(0f, (count - 1).toFloat())
            } else {
                fallbackOffset
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(activeOffset.roundToPx(), 0) }
                    .size(width = slotWidth, height = 54.dp)
                    .clip(indicatorShape)
                    .background(primary)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                destinations.forEachIndexed { idx, dest ->
                    val selected = idx == selectedIndex
                    val tintColor by animateColorAsState(
                        targetValue = if (selected) onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "dockItemTint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(indicatorShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(idx) }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = null,
                            tint = tintColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            color = tintColor,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingGlassFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fabPressScale"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(56.dp)
            .shadow(
                elevation = if (isDark) 12.dp else 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(primary, shape)
            .border(0.85.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = onPrimary),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = onPrimary,
            modifier = Modifier.size(25.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
    titleContentColor = MaterialTheme.colorScheme.onBackground,
    actionIconContentColor = MaterialTheme.colorScheme.onBackground
)

@Composable
fun glassTextFieldColors(): TextFieldColors {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val focusedBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val unfocusedBg = MaterialTheme.colorScheme.surfaceContainerLow

    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = onSurface,
        unfocusedTextColor = onSurface,
        disabledTextColor = onSurface.copy(alpha = 0.45f),
        cursorColor = primary,
        focusedLabelColor = primary,
        unfocusedLabelColor = onSurfaceVar,
        focusedPlaceholderColor = onSurfaceVar,
        unfocusedPlaceholderColor = onSurfaceVar,
        focusedLeadingIconColor = primary,
        unfocusedLeadingIconColor = onSurfaceVar,
        focusedTrailingIconColor = onSurfaceVar,
        unfocusedTrailingIconColor = onSurfaceVar,
        focusedContainerColor = focusedBg,
        unfocusedContainerColor = unfocusedBg,
        disabledContainerColor = unfocusedBg.copy(alpha = 0.5f),
        focusedBorderColor = primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
fun glassChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
)

@Composable
fun GlassBanner(
    text: String,
    accent: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        accentColor = accent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
