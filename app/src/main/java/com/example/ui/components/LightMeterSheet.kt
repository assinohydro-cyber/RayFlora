package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.FloorPlanEntity
import com.example.data.model.PlantCatalog
import com.example.data.model.PotAssetProvider
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotVisualState
import com.example.domain.PotStatusSummary
import com.example.domain.SuitabilityRating
import com.example.domain.SunlightAnalysis
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.StatusWarningYellow
import com.example.ui.theme.SunAmberTertiary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun LightMeterPlantPickerDialog(
    activeFloorPlanId: String,
    floorPlans: List<FloorPlanEntity>,
    activeLayoutPots: List<PotEntity>,
    allPots: List<PotEntity>,
    potStatuses: Map<String, PotStatusSummary>,
    selectedPotId: String?,
    onSelectLayoutPot: (PotEntity) -> Unit,
    onSelectCatalogSpecies: (String) -> Unit,
    onSelectGeneralSpot: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val planNames = remember(floorPlans) { floorPlans.associate { it.id to it.name } }

    val plantedInActive = remember(activeLayoutPots, searchQuery) {
        val q = searchQuery.trim().lowercase()
        activeLayoutPots
            .filter { it.stage == PotLifecycleStage.PLANTED && it.speciesId != null }
            .filter { pot ->
                if (q.isEmpty()) true
                else {
                    val sp = pot.speciesId?.let { PlantCatalog.byId(it) }
                    pot.label.lowercase().contains(q) ||
                        pot.roomName.lowercase().contains(q) ||
                        (sp?.commonName?.lowercase()?.contains(q) == true)
                }
            }
    }

    val plantedElsewhere = remember(allPots, activeFloorPlanId, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allPots
            .filter { it.floorPlanId != activeFloorPlanId && it.stage == PotLifecycleStage.PLANTED && it.speciesId != null }
            .filter { pot ->
                if (q.isEmpty()) true
                else {
                    val sp = pot.speciesId?.let { PlantCatalog.byId(it) }
                    pot.label.lowercase().contains(q) ||
                        pot.roomName.lowercase().contains(q) ||
                        (sp?.commonName?.lowercase()?.contains(q) == true)
                }
            }
    }

    val matchingCatalog = remember(searchQuery, plantedInActive, plantedElsewhere) {
        val q = searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            PlantCatalog.species.filter {
                it.commonName.lowercase().contains(q) || it.scientificName.lowercase().contains(q)
            }.take(8)
        } else if (plantedInActive.isEmpty() && plantedElsewhere.isEmpty()) {
            PlantCatalog.species.take(6)
        } else {
            emptyList()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
                .testTag("light_meter_plant_picker_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SunAmberTertiary.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = null,
                                tint = SunAmberTertiary
                            )
                        }
                        Column {
                            Text(
                                text = "Which Plant Are You Measuring?",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Pick a plant from your layout to measure its spot with your phone's light sensor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_plant_picker_btn")) {
                        Icon(Icons.Default.Close, contentDescription = "Close plant picker")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search plant name or room") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("light_meter_plant_search")
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp)
                ) {
                    if (plantedInActive.isNotEmpty()) {
                        item {
                            Text(
                                text = "Plants in Current Layout",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(plantedInActive, key = { it.id }) { pot ->
                            val species = pot.speciesId?.let { PlantCatalog.byId(it) }
                            val visual = potStatuses[pot.id]?.visualState ?: PotVisualState.PLANTED_NORMAL
                            val isSelected = pot.id == selectedPotId
                            val targetRange = species?.lightRequirement?.let {
                                "${numFmt.format(it.minRecommendedLux)}–${numFmt.format(it.maxRecommendedLux)} lux"
                            }
                            LayoutPlantPickerRow(
                                plantName = species?.commonName ?: pot.label,
                                subtitle = "${pot.label} • ${pot.roomName}",
                                lightNeed = species?.lightRequirement?.label ?: "General Light",
                                luxRange = targetRange,
                                drawableRes = PotAssetProvider.drawableFor(pot.shape, visual),
                                isSelected = isSelected,
                                onClick = { onSelectLayoutPot(pot) },
                                modifier = Modifier.testTag("meter_pick_pot_${pot.id}")
                            )
                        }
                    }

                    if (plantedElsewhere.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Plants in Other Layouts",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(plantedElsewhere, key = { it.id }) { pot ->
                            val species = pot.speciesId?.let { PlantCatalog.byId(it) }
                            val visual = potStatuses[pot.id]?.visualState ?: PotVisualState.PLANTED_NORMAL
                            val planTitle = planNames[pot.floorPlanId] ?: "Layout"
                            val targetRange = species?.lightRequirement?.let {
                                "${numFmt.format(it.minRecommendedLux)}–${numFmt.format(it.maxRecommendedLux)} lux"
                            }
                            LayoutPlantPickerRow(
                                plantName = species?.commonName ?: pot.label,
                                subtitle = "${pot.label} • $planTitle (${pot.roomName})",
                                lightNeed = species?.lightRequirement?.label ?: "General Light",
                                luxRange = targetRange,
                                drawableRes = PotAssetProvider.drawableFor(pot.shape, visual),
                                isSelected = pot.id == selectedPotId,
                                onClick = { onSelectLayoutPot(pot) },
                                modifier = Modifier.testTag("meter_pick_pot_${pot.id}")
                            )
                        }
                    }

                    if (plantedInActive.isEmpty() && plantedElsewhere.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No planted pots in your layout yet. Pick a plant species below to test your phone's current spot before planting:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    if (matchingCatalog.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (plantedInActive.isEmpty() && plantedElsewhere.isEmpty()) {
                                    "Test Light for Plant Species"
                                } else {
                                    "Or Test Another Plant Species"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(matchingCatalog, key = { "sp_${it.id}" }) { sp ->
                            val req = sp.lightRequirement
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectCatalogSpecies(sp.id) }
                                    .testTag("meter_pick_species_${sp.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Yard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sp.commonName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${req.label} • ${numFmt.format(req.minRecommendedLux)}–${numFmt.format(req.maxRecommendedLux)} lux",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Measure",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onSelectGeneralSpot,
                        modifier = Modifier.testTag("meter_general_spot_btn")
                    ) {
                        Text("General Light Check")
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutPlantPickerRow(
    plantName: String,
    subtitle: String,
    lightNeed: String,
    luxRange: String?,
    drawableRes: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.44f)
        },
        shape = RoundedCornerShape(14.dp),
        border = if (isSelected) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = plantName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = plantName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (luxRange != null) "$lightNeed ($luxRange)" else lightNeed,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.Sensors,
                contentDescription = "Measure light",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun LightMeterPanel(
    analysis: SunlightAnalysis,
    potLabel: String?,
    hasHardwareSensor: Boolean,
    onSwitchPlant: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val plantName = analysis.speciesCommonName ?: potLabel ?: "Selected Plant"
    val isIdeal = analysis.rating == SuitabilityRating.OPTIMAL || analysis.rating == SuitabilityRating.BRIGHT_INDIRECT

    val scoreColor = when (analysis.rating) {
        SuitabilityRating.OPTIMAL, SuitabilityRating.BRIGHT_INDIRECT -> StatusHealthyGreen
        SuitabilityRating.GOOD_PARTIAL -> SunAmberTertiary
        SuitabilityRating.HARSH_DIRECT_SUN -> StatusWarningYellow
        SuitabilityRating.TOO_MUCH_SHADE -> StatusDueRed
    }

    val verdictTitle = when (analysis.rating) {
        SuitabilityRating.OPTIMAL, SuitabilityRating.BRIGHT_INDIRECT -> "Good Light for $plantName"
        SuitabilityRating.GOOD_PARTIAL -> "Fair Light (Slightly Low) for $plantName"
        SuitabilityRating.HARSH_DIRECT_SUN -> "Too Bright for $plantName"
        SuitabilityRating.TOO_MUCH_SHADE -> "Too Dark for $plantName"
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
                        text = analysis.speciesCommonName?.let { "Light Check: $it" }
                            ?: "Live Light Meter",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val spotNote = buildString {
                        if (potLabel != null) append("$potLabel • ")
                        append(
                            if (hasHardwareSensor) "Hold phone by plant to measure"
                            else "Tap map to check simulated light"
                        )
                    }
                    Text(
                        text = spotNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onSwitchPlant,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("switch_meter_plant_btn")
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Plant", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_light_meter_btn")) {
                    Icon(Icons.Default.Close, contentDescription = "Close light meter")
                }
            }

            // Mobile Light Sensor Measuring Status
            if (hasHardwareSensor) {
                Surface(
                    color = if (analysis.measuredSensorLux != null) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        SunAmberTertiary.copy(alpha = 0.14f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = analysis.measuredSensorLux?.let {
                                    "Mobile Light Sensor: ${numFmt.format(it.toInt())} lux live"
                                } ?: "Measuring with phone's light sensor…",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (analysis.measuredSensorLux == null) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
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
                    modifier = Modifier.size(88.dp)
                ) {
                    Canvas(modifier = Modifier.size(82.dp)) {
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
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = scoreColor
                        )
                        Text(
                            text = "MATCH",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = scoreColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (isIdeal) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = scoreColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = verdictTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = scoreColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val req = analysis.plantRequirement
                    val readingLabel = if (analysis.isSensorDriven) "Measured" else "Solar Est."
                    Text(
                        text = buildString {
                            append("$readingLabel: ${numFmt.format(analysis.estimatedLux)} lux")
                            if (req != null) {
                                append("  •  Ideal: ${numFmt.format(req.minRecommendedLux)}–${numFmt.format(req.maxRecommendedLux)} lux")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (analysis.isSensorDriven) {
                            TagChip("Phone Sensor Live", MaterialTheme.colorScheme.primary)
                        }
                        val shadowText = if (analysis.isInWallShadow) "In Wall Shadow" else "Clear Sun Path"
                        val windowText = if (analysis.nearWindowBoost) "Window Beam +" else "Ambient Bounce"
                        TagChip(shadowText, if (analysis.isInWallShadow) StatusWarningYellow else StatusHealthyGreen)
                        TagChip(windowText, MaterialTheme.colorScheme.primary)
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
                        style = MaterialTheme.typography.bodySmall,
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
