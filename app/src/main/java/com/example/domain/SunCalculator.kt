package com.example.domain

import com.example.data.model.LightLevelRequirement
import com.example.data.model.PlantCatalog
import com.example.data.model.PotEntity
import com.example.data.model.RoomZoneEntity
import com.example.data.model.WallSegmentEntity
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

data class SolarPosition(
    val azimuthDeg: Double,     // True astronomical azimuth: 0 = North, 90 = East, 180 = South, 270 = West
    val elevationDeg: Double,   // -90..90 above horizon
    val shadowDx: Float,        // Normalized floor-plan screen X component of shadow cast
    val shadowDy: Float,        // Normalized floor-plan screen Y component of shadow cast
    val shadowLengthScale: Float,
    val blueprintAzimuthDeg: Double = azimuthDeg
) {
    val isDaylight: Boolean get() = elevationDeg > 0.0
}

data class LiveLocationTime(
    val month: Int,
    val dayOfMonth: Int,
    val hourDecimal: Double,
    val utcOffsetHours: Double,
    val timeZoneId: String
)

enum class SuitabilityRating(val label: String) {
    OPTIMAL("Optimal Match"),
    GOOD_PARTIAL("Good • Partial Sun"),
    BRIGHT_INDIRECT("Bright Indirect"),
    TOO_MUCH_SHADE("Too Much Shade"),
    HARSH_DIRECT_SUN("Harsh Direct Sun")
}

data class SunlightAnalysis(
    val solarPosition: SolarPosition,
    val estimatedLux: Int,
    val measuredSensorLux: Float?,
    val isInWallShadow: Boolean,
    val nearWindowBoost: Boolean,
    val suitabilityScore: Int, // 0..100
    val rating: SuitabilityRating,
    val plantRequirement: LightLevelRequirement?,
    val summary: String,
    val recommendation: String,
    val speciesCommonName: String? = null,
    val isSensorDriven: Boolean = false
)

object SunCalculator {
    private const val DEG_TO_RAD = PI / 180.0
    private const val RAD_TO_DEG = 180.0 / PI

    fun resolveLiveTimeForLocation(
        latitudeDeg: Double,
        longitudeDeg: Double,
        locationLabel: String,
        nowMillis: Long = System.currentTimeMillis()
    ): LiveLocationTime {
        val label = locationLabel.lowercase()
        val explicitTzId = when {
            "qatar" in label || "umm ebairiya" in label || "doha" in label || "al khor" in label || "al wakrah" in label || "lusail" in label || "rayyan" in label -> "Asia/Qatar"
            "dubai" in label || "uae" in label || "abu dhabi" in label -> "Asia/Dubai"
            "riyadh" in label || "jeddah" in label || "saudi" in label -> "Asia/Riyadh"
            "cairo" in label || "egypt" in label -> "Africa/Cairo"
            "london" in label || "uk" in label -> "Europe/London"
            "paris" in label || "france" in label -> "Europe/Paris"
            "new york" in label -> "America/New_York"
            "san francisco" in label -> "America/Los_Angeles"
            "tokyo" in label || "japan" in label -> "Asia/Tokyo"
            "sydney" in label || "australia" in label -> "Australia/Sydney"
            else -> null
        }

        val tz: TimeZone = when {
            explicitTzId != null -> TimeZone.getTimeZone(explicitTzId)
            label.startsWith("gps") -> TimeZone.getDefault()
            else -> {
                val defaultTz = TimeZone.getDefault()
                val defaultOffsetHrs = defaultTz.getOffset(nowMillis) / 3_600_000.0
                val approxGeoOffsetHrs = (longitudeDeg / 15.0).roundToInt().toDouble()
                if (kotlin.math.abs(defaultOffsetHrs - approxGeoOffsetHrs) <= 1.5) {
                    defaultTz
                } else {
                    val sign = if (approxGeoOffsetHrs >= 0) "+" else "-"
                    val absHrs = kotlin.math.abs(approxGeoOffsetHrs.toInt()).coerceIn(0, 14)
                    TimeZone.getTimeZone("GMT$sign$absHrs")
                }
            }
        }

        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val hourDecimal = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0 + cal.get(Calendar.SECOND) / 3600.0
        val utcOffsetHours = tz.getOffset(nowMillis) / 3_600_000.0
        return LiveLocationTime(
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            hourDecimal = hourDecimal,
            utcOffsetHours = utcOffsetHours,
            timeZoneId = tz.id
        )
    }

    fun computeSolarPosition(
        latitudeDeg: Double,
        longitudeDeg: Double,
        month: Int,        // 1..12
        dayOfMonth: Int,   // 1..31
        hourDecimal: Double, // 0.0..24.0 local clock time at location
        northOffsetDeg: Double = 0.0, // Clockwise rotation of blueprint North from top
        utcOffsetHours: Double? = null
    ): SolarPosition {
        val dayOfYear = approxDayOfYear(month, dayOfMonth)
        // Fractional year gamma (radians)
        val gamma = (2.0 * PI / 365.0) * (dayOfYear - 1 + (hourDecimal - 12.0) / 24.0)

        // Solar declination (radians) - Spencer equation
        val decl = 0.006918 -
            0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)

        // Local hour angle (degrees -> radians), centered at 12:00 solar noon
        val eqTimeMin = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma)
            )
        val effectiveUtcOffset = utcOffsetHours ?: (longitudeDeg / 15.0).roundToInt().toDouble()
        val standardMeridianDeg = effectiveUtcOffset * 15.0
        val approxTimeOffsetMin = eqTimeMin + (longitudeDeg - standardMeridianDeg) * 4.0
        val trueSolarTimeHours = hourDecimal + approxTimeOffsetMin / 60.0
        val hourAngleRad = ((trueSolarTimeHours - 12.0) * 15.0) * DEG_TO_RAD

        val latRad = latitudeDeg.coerceIn(-89.0, 89.0) * DEG_TO_RAD
        val cosZenith = (sin(latRad) * sin(decl) + cos(latRad) * cos(decl) * cos(hourAngleRad))
            .coerceIn(-1.0, 1.0)
        val zenithRad = acos(cosZenith)
        val elevationDeg = 90.0 - (zenithRad * RAD_TO_DEG)

        // Solar azimuth (clockwise from North)
        val sinZenith = sin(zenithRad).coerceAtLeast(1e-5)
        val cosAzimuth = ((sin(latRad) * cosZenith - sin(decl)) / (cos(latRad) * sinZenith))
            .coerceIn(-1.0, 1.0)
        var azimuthDeg = acos(cosAzimuth) * RAD_TO_DEG
        azimuthDeg = if (hourAngleRad > 0) {
            (azimuthDeg + 180.0) % 360.0
        } else {
            (540.0 - azimuthDeg) % 360.0
        }
        if (azimuthDeg.isNaN()) azimuthDeg = 180.0

        // Floor plan orientation: +X = East, -X = West, -Y = North, +Y = South (adjusted by northOffsetDeg)
        val blueprintAzimuthDeg = ((azimuthDeg + northOffsetDeg) % 360.0 + 360.0) % 360.0
        val azRad = blueprintAzimuthDeg * DEG_TO_RAD
        val sunDirX = sin(azRad).toFloat()
        val sunDirY = (-cos(azRad)).toFloat()

        // Shadow is cast opposite the sun!
        val shadowDx = -sunDirX
        val shadowDy = -sunDirY

        val clampedElev = elevationDeg.coerceIn(7.0, 85.0) * DEG_TO_RAD
        val rawLength = (1.0 / tan(clampedElev)).toFloat()
        val shadowLengthScale = if (elevationDeg <= 0.0) 0f else rawLength.coerceIn(0.15f, 3.6f)

        return SolarPosition(
            azimuthDeg = azimuthDeg,
            elevationDeg = elevationDeg,
            shadowDx = shadowDx,
            shadowDy = shadowDy,
            shadowLengthScale = shadowLengthScale,
            blueprintAzimuthDeg = blueprintAzimuthDeg
        )
    }

    /**
     * Checks if a floor-plan point (px, py) lies inside a wall's shadow cone along the sun vector.
     */
    fun isPointOccludedByWall(
        px: Float,
        py: Float,
        walls: List<WallSegmentEntity>,
        solar: SolarPosition
    ): Boolean {
        if (solar.elevationDeg <= 2.0) return true
        // Ray from point toward sun: direction = (-shadowDx, -shadowDy)
        val rayDx = -solar.shadowDx
        val rayDy = -solar.shadowDy
        // Max shadow reach in floor plan units (~100 units per meter)
        val maxReach = 280f * solar.shadowLengthScale

        for (wall in walls) {
            if (wall.isWindow) continue // Glass windows transmit sunlight!
            val dist = raySegmentIntersectionDistance(
                ox = px, oy = py, dx = rayDx, dy = rayDy,
                x1 = wall.startX, y1 = wall.startY, x2 = wall.endX, y2 = wall.endY
            )
            if (dist != null && dist in 4f..maxReach) {
                return true
            }
        }
        return false
    }

    fun isNearSunlitWindow(
        px: Float,
        py: Float,
        walls: List<WallSegmentEntity>,
        solar: SolarPosition
    ): Boolean {
        if (solar.elevationDeg <= 2.0) return false
        val rayDx = -solar.shadowDx
        val rayDy = -solar.shadowDy
        for (wall in walls) {
            if (!wall.isWindow) continue
            val dist = raySegmentIntersectionDistance(
                ox = px, oy = py, dx = rayDx, dy = rayDy,
                x1 = wall.startX, y1 = wall.startY, x2 = wall.endX, y2 = wall.endY
            )
            if (dist != null && dist in 4f..320f) {
                return true
            }
        }
        return false
    }

    fun analyzeSpot(
        x: Float,
        y: Float,
        selectedPot: PotEntity?,
        rooms: List<RoomZoneEntity>,
        walls: List<WallSegmentEntity>,
        latitudeDeg: Double,
        longitudeDeg: Double,
        month: Int,
        dayOfMonth: Int,
        hourDecimal: Double,
        sensorLux: Float?,
        northOffsetDeg: Double = 0.0,
        utcOffsetHours: Double? = null,
        fallbackSpeciesId: String? = null
    ): SunlightAnalysis {
        val solar = computeSolarPosition(
            latitudeDeg = latitudeDeg,
            longitudeDeg = longitudeDeg,
            month = month,
            dayOfMonth = dayOfMonth,
            hourDecimal = hourDecimal,
            northOffsetDeg = northOffsetDeg,
            utcOffsetHours = utcOffsetHours
        )
        val containingRoom = rooms.firstOrNull { r ->
            x >= r.x && x <= r.x + r.width && y >= r.y && y <= r.y + r.height
        }
        val isOutdoor = selectedPot?.isOutdoor ?: (containingRoom?.isOutdoor ?: true)
        val occluded = isPointOccludedByWall(x, y, walls, solar)
        val nearWindow = isNearSunlitWindow(x, y, walls, solar)

        // Theoretical clear-sky horizontal irradiance -> approximate lux
        val elevRad = max(0.0, solar.elevationDeg) * DEG_TO_RAD
        val clearSkyOutdoorLux = if (solar.elevationDeg <= 0.0) 80.0 else 95_000.0 * sin(elevRad)

        val modeledLux = when {
            solar.elevationDeg <= 0.0 -> 80
            isOutdoor && !occluded -> clearSkyOutdoorLux.toInt()
            isOutdoor && occluded -> (clearSkyOutdoorLux * 0.24).toInt()
            !isOutdoor && nearWindow && !occluded -> (clearSkyOutdoorLux * 0.55).toInt()
            !isOutdoor && !occluded -> (clearSkyOutdoorLux * 0.22).toInt()
            else -> (clearSkyOutdoorLux * 0.08).toInt()
        }.coerceIn(50, 95_000)

        // When the phone's light sensor delivers a live reading, evaluate that true measured lux directly
        val isSensorDriven = sensorLux != null
        val effectiveLux = if (sensorLux != null) {
            sensorLux.roundToInt().coerceAtLeast(0)
        } else {
            modeledLux
        }

        val speciesId = selectedPot?.speciesId ?: fallbackSpeciesId
        val species = speciesId?.let { PlantCatalog.byId(it) }
        val requirement = species?.lightRequirement

        val (score, rating, summary, recommendation) = evaluateSuitability(
            lux = effectiveLux,
            requirement = requirement,
            occluded = occluded,
            nearWindow = nearWindow,
            isOutdoor = isOutdoor,
            solar = solar,
            speciesName = species?.commonName,
            isSensorDriven = isSensorDriven
        )

        return SunlightAnalysis(
            solarPosition = solar,
            estimatedLux = effectiveLux,
            measuredSensorLux = sensorLux,
            isInWallShadow = occluded,
            nearWindowBoost = nearWindow,
            suitabilityScore = score,
            rating = rating,
            plantRequirement = requirement,
            summary = summary,
            recommendation = recommendation,
            speciesCommonName = species?.commonName,
            isSensorDriven = isSensorDriven
        )
    }

    private fun evaluateSuitability(
        lux: Int,
        requirement: LightLevelRequirement?,
        occluded: Boolean,
        nearWindow: Boolean,
        isOutdoor: Boolean,
        solar: SolarPosition,
        speciesName: String?,
        isSensorDriven: Boolean = false
    ): Quad<Int, SuitabilityRating, String, String> {
        if (!isSensorDriven && solar.elevationDeg <= 1.0) {
            return Quad(
                35,
                SuitabilityRating.TOO_MUCH_SHADE,
                "Sun is below the horizon (${solar.elevationDeg.toInt()}°). Preview daytime hours for peak beam analysis.",
                "Slide the sun timeline to 10:00–16:00 to inspect direct window beam paths."
            )
        }

        val target = requirement ?: LightLevelRequirement.BRIGHT_INDIRECT
        val minLux = target.minRecommendedLux
        val maxLux = target.maxRecommendedLux
        val subject = speciesName ?: "Selected spot"

        return when {
            lux in minLux..maxLux -> {
                val mid = (minLux + maxLux) / 2.0
                val distRatio = kotlin.math.abs(lux - mid) / (maxLux - minLux).coerceAtLeast(1)
                val score = (98 - (distRatio * 18)).toInt().coerceIn(82, 99)
                val rating = if (target == LightLevelRequirement.BRIGHT_INDIRECT) {
                    SuitabilityRating.BRIGHT_INDIRECT
                } else {
                    SuitabilityRating.OPTIMAL
                }
                val summaryMsg = if (isSensorDriven) {
                    "Good light for $subject! Mobile sensor measured $lux lux (ideal: $minLux–$maxLux lux)."
                } else {
                    "$subject receives ideal light ($lux lux) for ${target.label.lowercase()}."
                }
                val tipMsg = if (isSensorDriven) {
                    "Current spot matches $subject's ${target.label.lowercase()} requirement."
                } else if (nearWindow) {
                    "Window sunlight beam hits cleanly without harsh thermal stress."
                } else {
                    "Keep pot at this spot and rotate 90° weekly for even canopy growth."
                }
                Quad(score, rating, summaryMsg, tipMsg)
            }
            lux > maxLux -> {
                val excessRatio = ((lux - maxLux).toFloat() / maxLux.coerceAtLeast(1)).coerceIn(0f, 1.5f)
                val score = (75 - excessRatio * 35).toInt().coerceIn(28, 74)
                val summaryMsg = if (isSensorDriven) {
                    "Too bright for $subject ($lux lux measured vs. $maxLux lux max for ${target.label.lowercase()})."
                } else {
                    "Direct sun intensity ($lux lux) exceeds ${target.label} comfort ceiling."
                }
                Quad(
                    score,
                    SuitabilityRating.HARSH_DIRECT_SUN,
                    summaryMsg,
                    "Shift pot 1–1.5 m deeper indoors or behind a sheer curtain to prevent leaf scorch."
                )
            }
            lux >= (minLux * 0.55f).toInt() -> {
                val score = (58 + ((lux.toFloat() / minLux) * 20)).toInt().coerceIn(55, 79)
                val summaryMsg = if (isSensorDriven) {
                    "Slightly dim for $subject ($lux lux measured; prefers $minLux–$maxLux lux)."
                } else {
                    "Partial shade ($lux lux). Slightly below optimal ${target.label} threshold."
                }
                Quad(
                    score,
                    SuitabilityRating.GOOD_PARTIAL,
                    summaryMsg,
                    if (isSensorDriven) {
                        "Move slightly closer to a bright window or sunlit patio edge for faster growth."
                    } else if (occluded) {
                        "Wall shadow clips the beam here—shift closer to a south or east window."
                    } else {
                        "Acceptable for maintenance, though growth will be slower than full window exposure."
                    }
                )
            }
            else -> {
                val score = ((lux.toFloat() / minLux.coerceAtLeast(1)) * 50).toInt().coerceIn(12, 49)
                val rating = SuitabilityRating.TOO_MUCH_SHADE
                val summaryMsg = if (isSensorDriven) {
                    "Too dark for $subject ($lux lux measured; needs $minLux–$maxLux lux for ${target.label.lowercase()})."
                } else {
                    val cause = if (occluded) "Solid wall shadow blocks direct sun rays at this time."
                    else if (!isOutdoor && !nearWindow) "Deep interior corner receives weak sky bounce."
                    else "Low solar elevation limits available light."
                    "Too much shade ($lux lux) for ${speciesName ?: "this spot"}. $cause"
                }
                Quad(
                    score,
                    rating,
                    summaryMsg,
                    if (isSensorDriven) {
                        "Place $subject closer to an unobstructed sunlit window, terrace, or grow light."
                    } else {
                        "Relocate toward an unobstructed South/East window or Garden Terrace."
                    }
                )
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun raySegmentIntersectionDistance(
        ox: Float, oy: Float, dx: Float, dy: Float,
        x1: Float, y1: Float, x2: Float, y2: Float
    ): Float? {
        val sx = x2 - x1
        val sy = y2 - y1
        val denom = dx * sy - dy * sx
        if (kotlin.math.abs(denom) < 1e-5f) return null
        val qpx = x1 - ox
        val qpy = y1 - oy
        val t = (qpx * sy - qpy * sx) / denom
        val u = (qpx * dy - qpy * dx) / denom
        return if (t >= 0f && u in 0f..1f) t else null
    }

    private fun approxDayOfYear(month: Int, dayOfMonth: Int): Int {
        val daysBeforeMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val m = month.coerceIn(1, 12) - 1
        return (daysBeforeMonth[m] + dayOfMonth.coerceIn(1, 31)).coerceIn(1, 365)
    }
}
