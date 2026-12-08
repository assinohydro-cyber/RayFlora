package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.SuitabilityRating
import com.example.domain.SunlightAnalysis
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.StatusWarningYellow
import com.example.ui.theme.SunAmberTertiary

@Composable
fun LightMeterPanel(
    analysis: SunlightAnalysis,
    potLabel: String?,
    hasHardwareSensor: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scoreColor = when (analysis.rating) {
        SuitabilityRating.OPTIMAL, SuitabilityRating.BRIGHT_INDIRECT -> StatusHealthyGreen
        SuitabilityRating.GOOD_PARTIAL -> SunAmberTertiary
        SuitabilityRating.HARSH_DIRECT_SUN -> StatusWarningYellow
        SuitabilityRating.TOO_MUCH_SHADE -> StatusDueRed
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 10.dp,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("light_meter_panel")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.WbSunny, contentDescription = null, tint = SunAmberTertiary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Sunlight Suitability Meter",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = potLabel?.let { "Analyzing $it • Tap map to test any spot" }
                            ?: "Tap any floor plan spot to analyze sun suitability",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_light_meter_btn")) {
                    Icon(Icons.Default.Close, contentDescription = "Close light meter")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Radial Suitability Score Gauge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(92.dp)
                ) {
                    Canvas(modifier = Modifier.size(86.dp)) {
                        drawArc(
                            color = scoreColor.copy(alpha = 0.16f),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = scoreColor,
                            startAngle = 135f,
                            sweepAngle = 270f * (analysis.suitabilityScore / 100f),
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${analysis.suitabilityScore}%",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = scoreColor
                        )
                        Text(
                            text = "SCORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = scoreColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = analysis.rating.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = scoreColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "Est. Intensity: ${analysis.estimatedLux} lux  |  Sun Az: ${analysis.solarPosition.azimuthDeg.toInt()}°  El: ${analysis.solarPosition.elevationDeg.toInt()}°",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val shadowText = if (analysis.isInWallShadow) "In Wall Shadow" else "Clear Sun Path"
                        val windowText = if (analysis.nearWindowBoost) "Window Beam +" else "Ambient Bounce"
                        TagChip(shadowText, if (analysis.isInWallShadow) StatusWarningYellow else StatusHealthyGreen)
                        TagChip(windowText, MaterialTheme.colorScheme.primary)
                    }
                    if (hasHardwareSensor) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = analysis.measuredSensorLux?.let { "Device Light Sensor: ${it.toInt()} lux live" }
                                    ?: "Device Light Sensor active (awaiting lux change)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(analysis.summary, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tip: ${analysis.recommendation}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TagChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
