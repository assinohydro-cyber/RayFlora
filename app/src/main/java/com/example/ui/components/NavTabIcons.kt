package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class NavTabIconType {
    FLOOR_PLAN,
    TREATMENTS,
    PLANT_GUIDE,
    AI_HEALTH
}

@Composable
fun ProfessionalNavTabIcon(
    type: NavTabIconType,
    contentDescriptionText: String,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.98f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nav_tab_icon_scale"
    )

    val primaryGreen by animateColorAsState(
        targetValue = if (selected) Color(0xFF1E7B56) else Color(0xFF6B7D74),
        animationSpec = tween(220),
        label = "nav_primary_green"
    )
    val brightGreen by animateColorAsState(
        targetValue = if (selected) Color(0xFF42B883) else Color(0xFF8C9E95),
        animationSpec = tween(220),
        label = "nav_bright_green"
    )
    val warmAccent by animateColorAsState(
        targetValue = if (selected) Color(0xFFE0734B) else Color(0xFF86958E),
        animationSpec = tween(220),
        label = "nav_warm_accent"
    )
    val goldAccent by animateColorAsState(
        targetValue = if (selected) Color(0xFFF0B435) else Color(0xFF9AA8A1),
        animationSpec = tween(220),
        label = "nav_gold_accent"
    )
    val aquaAccent by animateColorAsState(
        targetValue = if (selected) Color(0xFF289FD9) else Color(0xFF84968F),
        animationSpec = tween(220),
        label = "nav_aqua_accent"
    )
    val surfaceTint by animateColorAsState(
        targetValue = if (selected) Color(0xFFFDFBF5) else Color(0xFFF1F4F1),
        animationSpec = tween(220),
        label = "nav_surface_tint"
    )

    Canvas(
        modifier = modifier
            .size(26.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                contentDescription = contentDescriptionText
            }
    ) {
        when (type) {
            NavTabIconType.FLOOR_PLAN -> drawFloorPlanIcon(
                selected = selected,
                wallDark = primaryGreen,
                wallLight = brightGreen,
                sunGold = goldAccent,
                terracotta = warmAccent,
                floorColor = surfaceTint
            )
            NavTabIconType.TREATMENTS -> drawTreatmentsIcon(
                selected = selected,
                bottleDark = primaryGreen,
                bottleLight = brightGreen,
                nozzleGold = goldAccent,
                dropBlue = aquaAccent
            )
            NavTabIconType.PLANT_GUIDE -> drawPlantGuideIcon(
                selected = selected,
                coverCoral = warmAccent,
                pageCream = surfaceTint,
                leafDark = primaryGreen,
                leafBright = brightGreen,
                ribbonGold = goldAccent
            )
            NavTabIconType.AI_HEALTH -> drawAiHealthIcon(
                selected = selected,
                leafDark = primaryGreen,
                leafBright = brightGreen,
                lensTeal = aquaAccent,
                sparkleGold = goldAccent
            )
        }
    }
}

private fun DrawScope.drawFloorPlanIcon(
    selected: Boolean,
    wallDark: Color,
    wallLight: Color,
    sunGold: Color,
    terracotta: Color,
    floorColor: Color
) {
    val w = size.width
    val h = size.height
    val pad = w * 0.08f
    val boxSize = w - pad * 2f
    val corner = CornerRadius(w * 0.16f, w * 0.16f)

    // Soft base floor plate with subtle depth shadow
    drawRoundRect(
        color = wallDark.copy(alpha = if (selected) 0.16f else 0.08f),
        topLeft = Offset(pad, pad + h * 0.04f),
        size = Size(boxSize, boxSize),
        cornerRadius = corner
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(floorColor, floorColor.copy(alpha = 0.88f)),
            start = Offset(pad, pad),
            end = Offset(w - pad, h - pad)
        ),
        topLeft = Offset(pad, pad),
        size = Size(boxSize, boxSize),
        cornerRadius = corner
    )

    // Warm sun beam across floor corner when selected
    if (selected) {
        val beamPath = Path().apply {
            moveTo(pad + boxSize * 0.16f, pad + boxSize * 0.06f)
            lineTo(pad + boxSize * 0.56f, pad + boxSize * 0.06f)
            lineTo(pad + boxSize * 0.94f, pad + boxSize * 0.62f)
            lineTo(pad + boxSize * 0.62f, pad + boxSize * 0.94f)
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.linearGradient(
                colors = listOf(sunGold.copy(alpha = 0.42f), sunGold.copy(alpha = 0.08f)),
                start = Offset(pad, pad),
                end = Offset(w - pad, h - pad)
            )
        )
    }

    // Crisp outer blueprint wall frame
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(wallLight, wallDark),
            start = Offset(pad, pad),
            end = Offset(w - pad, h - pad)
        ),
        topLeft = Offset(pad, pad),
        size = Size(boxSize, boxSize),
        cornerRadius = corner,
        style = Stroke(width = w * 0.095f, join = StrokeJoin.Round)
    )

    // Interior room divider walls (clean architectural L-partition with doorway gap)
    val wallStroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(
        color = wallDark,
        start = Offset(pad + boxSize * 0.52f, pad + boxSize * 0.05f),
        end = Offset(pad + boxSize * 0.52f, pad + boxSize * 0.46f),
        strokeWidth = wallStroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = wallDark,
        start = Offset(pad + boxSize * 0.05f, pad + boxSize * 0.54f),
        end = Offset(pad + boxSize * 0.38f, pad + boxSize * 0.54f),
        strokeWidth = wallStroke.width,
        cap = StrokeCap.Round
    )

    // Top-down terracotta pot + bright emerald plant badge in bottom-right room
    val potCenter = Offset(pad + boxSize * 0.71f, pad + boxSize * 0.70f)
    val potRadius = w * 0.14f
    drawCircle(
        color = terracotta,
        radius = potRadius,
        center = potCenter
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(wallLight, wallDark),
            center = Offset(potCenter.x - potRadius * 0.25f, potCenter.y - potRadius * 0.25f),
            radius = potRadius * 1.1f
        ),
        radius = potRadius * 0.68f,
        center = potCenter
    )
}

private fun DrawScope.drawTreatmentsIcon(
    selected: Boolean,
    bottleDark: Color,
    bottleLight: Color,
    nozzleGold: Color,
    dropBlue: Color
) {
    val w = size.width
    val h = size.height

    // Sleek misting spray bottle (left-center)
    val bottleLeft = w * 0.14f
    val bottleRight = w * 0.58f
    val bottleTop = h * 0.38f
    val bottleBottom = h * 0.90f

    // Subtle ground shadow
    drawOval(
        color = bottleDark.copy(alpha = if (selected) 0.18f else 0.09f),
        topLeft = Offset(bottleLeft + w * 0.02f, h * 0.87f),
        size = Size(bottleRight - bottleLeft - w * 0.04f, h * 0.07f)
    )

    // Rounded glass body
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(bottleLight.copy(alpha = 0.92f), bottleDark),
            start = Offset(bottleLeft, bottleTop),
            end = Offset(bottleRight, bottleBottom)
        ),
        topLeft = Offset(bottleLeft, bottleTop),
        size = Size(bottleRight - bottleLeft, bottleBottom - bottleTop),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
    )

    // Specular vertical glass highlight on bottle left shoulder
    drawLine(
        color = Color.White.copy(alpha = if (selected) 0.55f else 0.35f),
        start = Offset(bottleLeft + w * 0.09f, bottleTop + h * 0.09f),
        end = Offset(bottleLeft + w * 0.09f, bottleBottom - h * 0.10f),
        strokeWidth = w * 0.055f,
        cap = StrokeCap.Round
    )

    // Bottle neck collar
    val neckWidth = w * 0.20f
    val neckCenterX = (bottleLeft + bottleRight) / 2f
    drawRoundRect(
        color = nozzleGold,
        topLeft = Offset(neckCenterX - neckWidth / 2f, h * 0.26f),
        size = Size(neckWidth, h * 0.14f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
    )

    // Crisp sprayer head + trigger nozzle
    val triggerPath = Path().apply {
        moveTo(neckCenterX - w * 0.07f, h * 0.14f)
        lineTo(neckCenterX + w * 0.20f, h * 0.14f)
        lineTo(neckCenterX + w * 0.22f, h * 0.22f)
        lineTo(neckCenterX + w * 0.08f, h * 0.26f)
        lineTo(neckCenterX - w * 0.07f, h * 0.26f)
        close()
    }
    drawPath(path = triggerPath, color = bottleDark)

    // Subtle mist dots
    if (selected) {
        drawCircle(color = dropBlue.copy(alpha = 0.85f), radius = w * 0.032f, center = Offset(w * 0.68f, h * 0.15f))
        drawCircle(color = dropBlue.copy(alpha = 0.65f), radius = w * 0.025f, center = Offset(w * 0.77f, h * 0.11f))
        drawCircle(color = dropBlue.copy(alpha = 0.65f), radius = w * 0.025f, center = Offset(w * 0.77f, h * 0.21f))
    }

    // Glossy 3D nutrient droplet (foreground right)
    val dropCenterX = w * 0.74f
    val dropTopY = h * 0.34f
    val dropBottomY = h * 0.88f
    val dropHalfW = w * 0.19f
    val dropPath = Path().apply {
        moveTo(dropCenterX, dropTopY)
        cubicTo(
            dropCenterX + dropHalfW * 1.15f, h * 0.56f,
            dropCenterX + dropHalfW, dropBottomY,
            dropCenterX, dropBottomY
        )
        cubicTo(
            dropCenterX - dropHalfW, dropBottomY,
            dropCenterX - dropHalfW * 1.15f, h * 0.56f,
            dropCenterX, dropTopY
        )
        close()
    }
    drawPath(
        path = dropPath,
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(dropBlue, Color.White, 0.42f),
                dropBlue,
                dropBlue.copy(alpha = 0.95f)
            ),
            center = Offset(dropCenterX - dropHalfW * 0.3f, h * 0.62f),
            radius = dropHalfW * 2.1f
        )
    )
    // Specular glint on droplet
    drawOval(
        color = Color.White.copy(alpha = if (selected) 0.75f else 0.45f),
        topLeft = Offset(dropCenterX - dropHalfW * 0.48f, h * 0.58f),
        size = Size(w * 0.07f, h * 0.13f)
    )
}

private fun DrawScope.drawPlantGuideIcon(
    selected: Boolean,
    coverCoral: Color,
    pageCream: Color,
    leafDark: Color,
    leafBright: Color,
    ribbonGold: Color
) {
    val w = size.width
    val h = size.height

    // Outer terracotta book cover with rounded spine
    val coverTop = h * 0.22f
    val coverBottom = h * 0.88f
    drawRoundRect(
        color = coverCoral.copy(alpha = if (selected) 0.20f else 0.08f),
        topLeft = Offset(w * 0.07f, coverTop + h * 0.04f),
        size = Size(w * 0.86f, coverBottom - coverTop),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(coverCoral, coverCoral.copy(alpha = 0.86f)),
            start = Offset(w * 0.07f, coverTop),
            end = Offset(w * 0.93f, coverBottom)
        ),
        topLeft = Offset(w * 0.07f, coverTop),
        size = Size(w * 0.86f, coverBottom - coverTop),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )

    // Left and right open cream pages with subtle center fold shading
    val leftPage = Path().apply {
        moveTo(w * 0.13f, h * 0.26f)
        quadraticTo(w * 0.34f, h * 0.22f, w * 0.50f, h * 0.29f)
        lineTo(w * 0.50f, h * 0.82f)
        quadraticTo(w * 0.34f, h * 0.76f, w * 0.13f, h * 0.80f)
        close()
    }
    val rightPage = Path().apply {
        moveTo(w * 0.87f, h * 0.26f)
        quadraticTo(w * 0.66f, h * 0.22f, w * 0.50f, h * 0.29f)
        lineTo(w * 0.50f, h * 0.82f)
        quadraticTo(w * 0.66f, h * 0.76f, w * 0.87f, h * 0.80f)
        close()
    }
    drawPath(
        path = leftPage,
        brush = Brush.horizontalGradient(
            colors = listOf(pageCream, pageCream.copy(alpha = 0.90f)),
            startX = w * 0.13f,
            endX = w * 0.50f
        )
    )
    drawPath(
        path = rightPage,
        brush = Brush.horizontalGradient(
            colors = listOf(pageCream.copy(alpha = 0.88f), pageCream),
            startX = w * 0.50f,
            endX = w * 0.87f
        )
    )

    // Crisp spine crease line
    drawLine(
        color = coverCoral.copy(alpha = 0.45f),
        start = Offset(w * 0.50f, h * 0.29f),
        end = Offset(w * 0.50f, h * 0.82f),
        strokeWidth = w * 0.035f
    )

    // Minimalist guide text lines on left page
    val lineAlpha = if (selected) 0.40f else 0.28f
    drawLine(
        color = leafDark.copy(alpha = lineAlpha),
        start = Offset(w * 0.21f, h * 0.42f),
        end = Offset(w * 0.41f, h * 0.42f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = leafDark.copy(alpha = lineAlpha),
        start = Offset(w * 0.21f, h * 0.54f),
        end = Offset(w * 0.38f, h * 0.54f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = leafDark.copy(alpha = lineAlpha),
        start = Offset(w * 0.21f, h * 0.66f),
        end = Offset(w * 0.35f, h * 0.66f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )

    // Gold bookmark ribbon peeking from bottom right
    val ribbonPath = Path().apply {
        moveTo(w * 0.67f, h * 0.78f)
        lineTo(w * 0.78f, h * 0.78f)
        lineTo(w * 0.78f, h * 0.94f)
        lineTo(w * 0.725f, h * 0.89f)
        lineTo(w * 0.67f, h * 0.94f)
        close()
    }
    drawPath(path = ribbonPath, color = ribbonGold)

    // Botanical emerald leaf emerging gracefully from center-right of open guide
    val leafPath = Path().apply {
        moveTo(w * 0.54f, h * 0.64f)
        cubicTo(w * 0.48f, h * 0.36f, w * 0.58f, h * 0.16f, w * 0.74f, h * 0.12f)
        cubicTo(w * 0.79f, h * 0.34f, w * 0.72f, h * 0.56f, w * 0.54f, h * 0.64f)
        close()
    }
    drawPath(
        path = leafPath,
        brush = Brush.linearGradient(
            colors = listOf(leafBright, leafDark),
            start = Offset(w * 0.74f, h * 0.12f),
            end = Offset(w * 0.54f, h * 0.64f)
        )
    )
    // Clean leaf midrib vein
    drawLine(
        color = Color.White.copy(alpha = if (selected) 0.78f else 0.50f),
        start = Offset(w * 0.55f, h * 0.62f),
        end = Offset(w * 0.70f, h * 0.22f),
        strokeWidth = w * 0.038f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawAiHealthIcon(
    selected: Boolean,
    leafDark: Color,
    leafBright: Color,
    lensTeal: Color,
    sparkleGold: Color
) {
    val w = size.width
    val h = size.height

    // Precision scanner corner brackets / reticle subtly framing the leaf
    val bracketStroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val bAlpha = if (selected) 0.95f else 0.60f
    // Top-left corner
    drawPath(
        path = Path().apply {
            moveTo(w * 0.12f, h * 0.30f)
            lineTo(w * 0.12f, h * 0.16f)
            quadraticTo(w * 0.12f, h * 0.12f, w * 0.16f, h * 0.12f)
            lineTo(w * 0.30f, h * 0.12f)
        },
        color = lensTeal.copy(alpha = bAlpha),
        style = bracketStroke
    )
    // Bottom-left corner
    drawPath(
        path = Path().apply {
            moveTo(w * 0.12f, h * 0.70f)
            lineTo(w * 0.12f, h * 0.84f)
            quadraticTo(w * 0.12f, h * 0.88f, w * 0.16f, h * 0.88f)
            lineTo(w * 0.30f, h * 0.88f)
        },
        color = lensTeal.copy(alpha = bAlpha),
        style = bracketStroke
    )
    // Bottom-right corner
    drawPath(
        path = Path().apply {
            moveTo(w * 0.88f, h * 0.70f)
            lineTo(w * 0.88f, h * 0.84f)
            quadraticTo(w * 0.88f, h * 0.88f, w * 0.84f, h * 0.88f)
            lineTo(w * 0.70f, h * 0.88f)
        },
        color = lensTeal.copy(alpha = bAlpha),
        style = bracketStroke
    )

    // Layered botanical leaf inside the scanner frame
    val leafPath = Path().apply {
        moveTo(w * 0.29f, h * 0.74f)
        cubicTo(w * 0.22f, h * 0.44f, w * 0.40f, h * 0.22f, w * 0.72f, h * 0.26f)
        cubicTo(w * 0.76f, h * 0.56f, w * 0.58f, h * 0.76f, w * 0.29f, h * 0.74f)
        close()
    }
    drawPath(
        path = leafPath,
        brush = Brush.linearGradient(
            colors = listOf(leafBright, leafDark),
            start = Offset(w * 0.72f, h * 0.26f),
            end = Offset(w * 0.29f, h * 0.74f)
        )
    )

    // Stem + crisp central vein & two lateral veins
    val veinColor = Color.White.copy(alpha = if (selected) 0.82f else 0.52f)
    drawLine(
        color = leafDark,
        start = Offset(w * 0.24f, h * 0.80f),
        end = Offset(w * 0.31f, h * 0.72f),
        strokeWidth = w * 0.06f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = veinColor,
        start = Offset(w * 0.32f, h * 0.71f),
        end = Offset(w * 0.62f, h * 0.37f),
        strokeWidth = w * 0.042f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = veinColor.copy(alpha = veinColor.alpha * 0.75f),
        start = Offset(w * 0.43f, h * 0.58f),
        end = Offset(w * 0.40f, h * 0.43f),
        strokeWidth = w * 0.032f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = veinColor.copy(alpha = veinColor.alpha * 0.75f),
        start = Offset(w * 0.48f, h * 0.53f),
        end = Offset(w * 0.62f, h * 0.55f),
        strokeWidth = w * 0.032f,
        cap = StrokeCap.Round
    )

    // Crisp 4-point AI diagnostic star sparkle (top-right)
    val sx = w * 0.79f
    val sy = h * 0.21f
    val sr = w * 0.14f
    val inner = sr * 0.32f
    val sparklePath = Path().apply {
        moveTo(sx, sy - sr)
        quadraticTo(sx + inner * 0.3f, sy - inner * 0.3f, sx + sr, sy)
        quadraticTo(sx + inner * 0.3f, sy + inner * 0.3f, sx, sy + sr)
        quadraticTo(sx - inner * 0.3f, sy + inner * 0.3f, sx - sr, sy)
        quadraticTo(sx - inner * 0.3f, sy - inner * 0.3f, sx, sy - sr)
        close()
    }
    drawPath(
        path = sparklePath,
        brush = Brush.radialGradient(
            colors = listOf(Color.White, sparkleGold),
            center = Offset(sx, sy),
            radius = sr
        )
    )
}
