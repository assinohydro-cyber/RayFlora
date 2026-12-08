package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PlantCatalog
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.domain.PotWaterStatus
import com.example.domain.WateringCalculator
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.SunAmberTertiary
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.WeatherUiState
import java.util.Calendar

private enum class GuideSectionTab(val label: String) {
    QATAR_CARE("Qatar Care"),
    PLANTING("Planting"),
    PRUNE_HARVEST("Prune & Tips")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantGuideScreen(
    selectedSpeciesId: String,
    pots: List<PotEntity>,
    waterStatuses: Map<String, PotWaterStatus> = emptyMap(),
    weatherState: WeatherUiState = WeatherUiState.Loading,
    locationLabel: String = "Umm Ebairiya, Qatar",
    currentMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
    onSelectSpecies: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var activeSectionIndex by remember { mutableIntStateOf(0) }

    val forecast = (weatherState as? WeatherUiState.Success)?.forecast
    val placedPots = remember(pots) {
        pots.filter { it.stage == PotLifecycleStage.PLANTED && it.speciesId != null }
    }
    val placedSpeciesIds = remember(placedPots) {
        placedPots.mapNotNull { it.speciesId }.toSet()
    }
    val placedSpecies = remember(placedSpeciesIds) {
        PlantCatalog.species.filter { it.id in placedSpeciesIds }
    }

    val isSearching = searchQuery.isNotBlank()
    val baseList = remember(isSearching, placedSpecies, searchQuery) {
        if (isSearching) {
            val q = searchQuery.trim().lowercase()
            PlantCatalog.species.filter { sp ->
                sp.commonName.lowercase().contains(q) ||
                    sp.scientificName.lowercase().contains(q) ||
                    sp.category.lowercase().contains(q)
            }
        } else {
            placedSpecies
        }
    }

    val effectiveCategory = if (isSearching) selectedCategory else "All"
    val filteredSpecies = remember(baseList, effectiveCategory) {
        if (effectiveCategory == "All") baseList
        else baseList.filter { it.category == effectiveCategory }
    }

    val guide = remember(filteredSpecies, selectedSpeciesId) {
        filteredSpecies.firstOrNull { it.id == selectedSpeciesId } ?: filteredSpecies.firstOrNull()
    }

    val monthLabels = remember {
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }

    val (fallbackTemp, fallbackHumidity) = WateringCalculator.qatarSeasonalBaseline(currentMonth)
    val tempDisplay = forecast?.currentTempC?.toInt() ?: fallbackTemp.toInt()
    val humDisplay = forecast?.humidityPercent ?: fallbackHumidity

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize().testTag("plant_guide_screen")
    ) {
        // Minimal Header + Compact Weather Pill
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Plant Guide", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = if (isSearching) "Catalog search" else "Your house plants (${placedSpecies.size})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = Color(0xFF0288D1).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("qatar_guide_weather_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Default.Thermostat, contentDescription = null, tint = Color(0xFF0288D1), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${tempDisplay}°C • ${humDisplay}% RH",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0288D1)
                        )
                    }
                }
            }
        }

        // Clean Search Input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search any plant (tomatoes, jasmine, lime...)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("clear_guide_search_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("plant_guide_search_input")
            )
        }

        // Category strip shown only during search so default screen stays calm
        if (isSearching) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PlantCatalog.categories, key = { it }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // Empty state
        if (guide == null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().testTag("plant_guide_empty_state")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    ) {
                        Icon(
                            imageVector = if (isSearching) Icons.Default.Search else Icons.Default.Home,
                            contentDescription = null,
                            tint = ForestPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (isSearching) "No plants match \"$searchQuery\"" else "No planted pots in your layout yet",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isSearching) {
                                "Try searching for Tomatoes, Cucumber, Jasmine, or Mint."
                            } else {
                                "Add a plant on the Floor Plan to view its Qatar care guide here, or search any plant above."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (isSearching) {
                            OutlinedButton(onClick = { searchQuery = "" }) {
                                Text("Back to My Plants")
                            }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Placed / Matched Species Selector Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredSpecies, key = { it.id }) { sp ->
                    val count = placedPots.count { it.speciesId == sp.id }
                    FilterChip(
                        selected = sp.id == guide.id,
                        onClick = { onSelectSpecies(sp.id) },
                        label = {
                            Text(
                                text = if (count > 0) "${sp.commonName} ($count)" else sp.commonName,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.testTag("guide_chip_${sp.id}")
                    )
                }
            }
        }

        val matchingPots = placedPots.filter { it.speciesId == guide.id }
        val advisory = WateringCalculator.buildQatarGuideAdvisory(
            guide = guide,
            weather = forecast,
            month = currentMonth,
            placedPots = matchingPots
        )

        // Compact Hero Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(guide.commonName, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = "${guide.scientificName} • ${guide.category}",
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (matchingPots.isNotEmpty()) {
                            val thirstyCount = matchingPots.count { waterStatuses[it.id]?.needsWater == true }
                            Surface(
                                color = if (thirstyCount > 0) Color(0xFF0288D1) else ForestPrimary,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (thirstyCount > 0) "$thirstyCount Needs Water" else "${matchingPots.size} Hydrated",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactSpecPill(Icons.Default.WbSunny, guide.lightRequirement.label.substringBefore(" ("), SunAmberTertiary)
                        CompactSpecPill(
                            Icons.Default.WaterDrop,
                            "~${advisory.outdoorWaterIntervalDays}d out / ${advisory.indoorWaterIntervalDays}d in",
                            Color(0xFF0288D1)
                        )
                        CompactSpecPill(Icons.Default.Eco, advisory.recommendedSoil.shortLabel, StatusHealthyGreen)
                    }
                }
            }
        }

        // 3-Tab Section Switcher (1 focused section visible at a time)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    GuideSectionTab.entries.forEachIndexed { idx, tab ->
                        val selected = activeSectionIndex == idx
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeSectionIndex = idx }
                                .testTag("guide_section_${tab.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Focused Section Content
        item {
            when (GuideSectionTab.entries[activeSectionIndex]) {
                GuideSectionTab.QATAR_CARE -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(locationLabel, style = MaterialTheme.typography.titleMedium)
                                Surface(
                                    color = (if (advisory.isCurrentMonthIdealToPlant) StatusHealthyGreen else TerracottaSecondary).copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (advisory.isCurrentMonthIdealToPlant) "Ideal Season Now" else "Off-Peak Season",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (advisory.isCurrentMonthIdealToPlant) StatusHealthyGreen else TerracottaSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            CleanCarePoint(Icons.Default.WaterDrop, "Watering", advisory.wateringAdvice, Color(0xFF0288D1))
                            CleanCarePoint(Icons.Default.WbSunny, "Sun & Heat", advisory.heatAndSunAdvice, SunAmberTertiary)
                            CleanCarePoint(Icons.Default.Eco, "Soil & Salinity", advisory.soilAndSalinityAdvice, ForestPrimary)
                        }
                    }
                }

                GuideSectionTab.PLANTING -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Spa, contentDescription = null, tint = StatusHealthyGreen, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Best Planting Months", style = MaterialTheme.typography.titleMedium)
                                    Text(guide.propagationWindowSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                monthLabels.forEachIndexed { idx, label ->
                                    val monthNum = idx + 1
                                    val active = monthNum in guide.propagationMonths
                                    val isNow = monthNum == currentMonth
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .width(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) StatusHealthyGreen else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                            .then(if (isNow) Modifier.border(2.dp, SunAmberTertiary, RoundedCornerShape(8.dp)) else Modifier)
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active || isNow) FontWeight.Bold else FontWeight.Normal),
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            Text("Method: ${guide.propagationMethod}", style = MaterialTheme.typography.labelLarge, color = ForestPrimary)
                            guide.propagationSteps.take(3).forEachIndexed { idx, step ->
                                Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                GuideSectionTab.PRUNE_HARVEST -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                            CleanCarePoint(
                                Icons.Default.ContentCut,
                                "Pruning • ${guide.pruningTiming}",
                                guide.pruningRules.take(2).joinToString("\n• ", prefix = "• "),
                                TerracottaSecondary
                            )
                            CleanCarePoint(
                                Icons.Default.LocalFlorist,
                                "Harvest / Readiness",
                                guide.harvestOrReadinessCues.take(2).joinToString("\n• ", prefix = "• "),
                                SunAmberTertiary
                            )
                            if (guide.proTips.isNotEmpty()) {
                                Surface(
                                    color = ForestPrimary.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Tip: ${guide.proTips.first()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ForestPrimary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSpecPill(icon: ImageVector, text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.13f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = color)
        }
    }
}

@Composable
private fun CleanCarePoint(
    icon: ImageVector,
    title: String,
    body: String,
    accent: Color
) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.14f))
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
