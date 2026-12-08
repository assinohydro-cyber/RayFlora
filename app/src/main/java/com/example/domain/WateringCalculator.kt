package com.example.domain

import com.example.data.model.LightLevelRequirement
import com.example.data.model.PlantCatalog
import com.example.data.model.PlantSpeciesGuide
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.QatarSoilType
import com.example.data.remote.WeatherForecastSummary
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.roundToInt

data class PotWaterStatus(
    val needsWater: Boolean,
    val daysUntilWater: Int,
    val hoursUntilWater: Int,
    val recommendedIntervalDays: Int,
    val soilType: QatarSoilType,
    val lastWateredAtMillis: Long?,
    val nextWaterAtMillis: Long,
    val weatherFactorLabel: String,
    val explanation: String
)

data class QatarPlantAdvisory(
    val weatherSnapshotLabel: String,
    val outdoorWaterIntervalDays: Int,
    val indoorWaterIntervalDays: Int,
    val recommendedSoil: QatarSoilType,
    val isCurrentMonthIdealToPlant: Boolean,
    val wateringAdvice: String,
    val heatAndSunAdvice: String,
    val soilAndSalinityAdvice: String
)

object WateringCalculator {
    const val DAY_MS = 86_400_000L
    private const val HOUR_MS = 3_600_000L

    /**
     * Seasonal daytime high & average humidity baseline for Umm Ebairiya / Doha, Qatar
     * used cleanly whenever live Open-Meteo data is still loading or offline.
     */
    fun qatarSeasonalBaseline(month: Int): Pair<Double, Int> {
        return when (month.coerceIn(1, 12)) {
            1 -> 22.0 to 64
            2 -> 24.0 to 58
            3 -> 28.0 to 50
            4 -> 34.0 to 40
            5 -> 40.0 to 32
            6 -> 42.0 to 28
            7 -> 43.0 to 34
            8 -> 42.0 to 44
            9 -> 39.0 to 48
            10 -> 35.0 to 52
            11 -> 29.0 to 58
            else -> 24.0 to 63
        }
    }

    data class IntervalCalculation(
        val intervalDays: Int,
        val climateLabel: String,
        val effectiveTempC: Double,
        val effectiveHumidity: Int,
        val isRainPause: Boolean
    )

    fun computeInterval(
        species: PlantSpeciesGuide,
        soilType: QatarSoilType,
        isOutdoor: Boolean,
        weather: WeatherForecastSummary?,
        month: Int = Calendar.getInstance().get(Calendar.MONTH) + 1
    ): IntervalCalculation {
        val (baseTemp, baseHumidity) = qatarSeasonalBaseline(month)
        val effectiveTemp = weather?.maxTempNext3DaysC ?: weather?.currentTempC ?: baseTemp
        val effectiveHumidity = weather?.humidityPercent ?: baseHumidity
        val rainMm = weather?.maxRainMmNext3Days ?: 0.0
        val rainProb = weather?.maxRainProbPercent ?: 0
        val rainExpected = isOutdoor && (rainMm >= 6.0 || rainProb >= 70)

        var climateFactor = 1.0
        var climateLabel: String

        if (isOutdoor) {
            when {
                rainExpected -> {
                    climateFactor = 1.45
                    climateLabel = "Qatar Rain Pause ($rainProb%)"
                }
                effectiveTemp >= 40.0 -> {
                    climateFactor = 0.55
                    climateLabel = "Peak Qatar Heat (${effectiveTemp.toInt()}°C)"
                }
                effectiveTemp >= 34.0 -> {
                    climateFactor = 0.72
                    climateLabel = "Hot Qatar Sun (${effectiveTemp.toInt()}°C)"
                }
                effectiveTemp >= 27.0 -> {
                    climateFactor = 0.88
                    climateLabel = "Warm Qatar Breeze (${effectiveTemp.toInt()}°C)"
                }
                else -> {
                    climateFactor = 1.15
                    climateLabel = "Cool Qatar Season (${effectiveTemp.toInt()}°C)"
                }
            }
            if (!rainExpected) {
                if (effectiveHumidity < 30) {
                    climateFactor *= 0.90
                } else if (effectiveHumidity > 72) {
                    climateFactor *= 1.10
                }
            }
        } else {
            // Indoor pots sit in ~22-24°C AC shelter, though summer AC lowers indoor humidity.
            when {
                effectiveTemp >= 36.0 -> {
                    climateFactor = 0.88
                    climateLabel = "Indoor AC Dry Air"
                }
                effectiveHumidity < 35 -> {
                    climateFactor = 0.92
                    climateLabel = "Low Indoor Humidity"
                }
                else -> {
                    climateFactor = 1.0
                    climateLabel = "Indoor Qatar Shelter"
                }
            }
        }

        val rawDays = species.wateringCadenceDays.toDouble() * soilType.retentionMultiplier * climateFactor
        val intervalDays = rawDays.roundToInt().coerceIn(1, 30)

        return IntervalCalculation(
            intervalDays = intervalDays,
            climateLabel = climateLabel,
            effectiveTempC = effectiveTemp,
            effectiveHumidity = effectiveHumidity,
            isRainPause = rainExpected
        )
    }

    fun evaluatePotWatering(
        pot: PotEntity,
        weather: WeatherForecastSummary?,
        month: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
        nowMillis: Long = System.currentTimeMillis()
    ): PotWaterStatus? {
        if (pot.stage != PotLifecycleStage.PLANTED) return null

        val species = PlantCatalog.byId(pot.speciesId)
        val soilType = pot.qatarSoilType
        val calc = computeInterval(
            species = species,
            soilType = soilType,
            isOutdoor = pot.isOutdoor,
            weather = weather,
            month = month
        )

        val effectiveNextWaterMillis = when {
            pot.lastWateredAtMillis != null -> pot.lastWateredAtMillis + calc.intervalDays * DAY_MS
            pot.nextWaterAtMillis != null -> pot.nextWaterAtMillis
            else -> pot.createdAt + calc.intervalDays * DAY_MS
        }

        val diffMs = effectiveNextWaterMillis - nowMillis
        val needsWater = diffMs <= 0L
        val hoursRemaining = ceil(diffMs.toDouble() / HOUR_MS).toInt()
        val daysRemaining = StatusCalculator.calendarDaysBetween(nowMillis, effectiveNextWaterMillis)

        val explanation = "${species.commonName} • ${soilType.shortLabel} • ${calc.climateLabel} → every ${calc.intervalDays}d"

        return PotWaterStatus(
            needsWater = needsWater,
            daysUntilWater = daysRemaining,
            hoursUntilWater = hoursRemaining,
            recommendedIntervalDays = calc.intervalDays,
            soilType = soilType,
            lastWateredAtMillis = pot.lastWateredAtMillis,
            nextWaterAtMillis = effectiveNextWaterMillis,
            weatherFactorLabel = calc.climateLabel,
            explanation = explanation
        )
    }

    fun nextWaterTimestampAfterWatering(
        pot: PotEntity,
        weather: WeatherForecastSummary?,
        month: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
        wateredAtMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Int> {
        val species = PlantCatalog.byId(pot.speciesId)
        val calc = computeInterval(
            species = species,
            soilType = pot.qatarSoilType,
            isOutdoor = pot.isOutdoor,
            weather = weather,
            month = month
        )
        return (wateredAtMillis + calc.intervalDays * DAY_MS) to calc.intervalDays
    }

    fun buildQatarGuideAdvisory(
        guide: PlantSpeciesGuide,
        weather: WeatherForecastSummary?,
        month: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
        placedPots: List<PotEntity> = emptyList()
    ): QatarPlantAdvisory {
        val (baseTemp, baseHumidity) = qatarSeasonalBaseline(month)
        val tempNow = weather?.currentTempC ?: baseTemp
        val peakTemp = weather?.maxTempNext3DaysC ?: tempNow
        val humidity = weather?.humidityPercent ?: baseHumidity
        val condition = weather?.conditionLabel ?: "Qatar Seasonal Forecast"
        val rainMm = weather?.maxRainMmNext3Days ?: 0.0
        val rainProb = weather?.maxRainProbPercent ?: 0

        val outdoorSoil = QatarSoilType.recommendedFor(guide.id, isOutdoor = true)
        val indoorSoil = QatarSoilType.recommendedFor(guide.id, isOutdoor = false)

        val outdoorCalc = computeInterval(guide, outdoorSoil, isOutdoor = true, weather = weather, month = month)
        val indoorCalc = computeInterval(guide, indoorSoil, isOutdoor = false, weather = weather, month = month)

        val weatherSnapshot = if (weather != null) {
            "$condition • ${tempNow.toInt()}°C (3d high ${peakTemp.toInt()}°C) • $humidity% RH" +
                if (rainProb >= 30) " • $rainProb% rain" else ""
        } else {
            "Seasonal Qatar Climate • ~${tempNow.toInt()}°C • $humidity% RH"
        }

        val wateringAdvice = buildString {
            append("Under today's Qatar weather (${tempNow.toInt()}°C, $humidity% RH), water ")
            append("${guide.commonName} roughly every ${outdoorCalc.intervalDays} day(s) outdoors ")
            append("(${outdoorSoil.shortLabel}) or every ${indoorCalc.intervalDays} day(s) indoors. ")
            when {
                rainMm >= 6.0 || rainProb >= 70 -> append("Rain is forecast ($rainProb% chance)—hold outdoor watering until topsoil dries 2–3 cm.")
                peakTemp >= 36.0 -> append("Water early at dawn (5–7 AM) or after sunset to stop midday steam-scorch and evaporation.")
                else -> append("Check moisture 3 cm deep; empty saucers so roots don't sit in stagnant water.")
            }
        }

        val heatAndSunAdvice = when {
            peakTemp >= 38.0 && guide.lightRequirement == LightLevelRequirement.FULL_SUN ->
                "High Qatar UV (${peakTemp.toInt()}°C): even sun-lovers appreciate 30–40% shade net from 11 AM–3 PM to stop terracotta pot roots overheating."
            peakTemp >= 35.0 && guide.lightRequirement != LightLevelRequirement.FULL_SUN ->
                "Keep indoors away from harsh west glass or use sheer curtains—Qatar afternoon sun (>35°C) will scorch tender leaves."
            month in 11..12 || month in 1..3 ->
                "Prime Qatar cool-season sunlight! Outdoor balconies and south windows give ideal growth without severe heat stress."
            else ->
                "Warm Qatar sun is strong—gradually acclimate newly potted plants over 5 days before full outdoor exposure."
        }

        val customPlacedSoils = placedPots.map { it.qatarSoilType.shortLabel }.distinct()
        val soilPrefix = if (customPlacedSoils.isNotEmpty()) {
            "Your placed pot(s) use ${customPlacedSoils.joinToString(", ")}. "
        } else {
            "Recommended for Qatar: ${outdoorSoil.displayName}. "
        }
        val soilAndSalinityAdvice = soilPrefix +
            "Local Qatar soils and municipal/bore water tend to be alkaline & mineral-rich—flush pots deeply with filtered water once a month and pair with humic acid or chelated iron."

        return QatarPlantAdvisory(
            weatherSnapshotLabel = weatherSnapshot,
            outdoorWaterIntervalDays = outdoorCalc.intervalDays,
            indoorWaterIntervalDays = indoorCalc.intervalDays,
            recommendedSoil = outdoorSoil,
            isCurrentMonthIdealToPlant = month in guide.propagationMonths,
            wateringAdvice = wateringAdvice,
            heatAndSunAdvice = heatAndSunAdvice,
            soilAndSalinityAdvice = soilAndSalinityAdvice
        )
    }
}
