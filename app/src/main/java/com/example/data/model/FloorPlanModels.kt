package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

const val DEFAULT_FLOOR_PLAN_ID = "plan_main"

@Entity(tableName = "floor_plans")
data class FloorPlanEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isOutdoorDefault: Boolean = false,
    val northOffsetDeg: Float = 0f,
    val traceImageUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

enum class FloorStyle(
    val displayName: String,
    val category: String,
    val isOutdoorDefault: Boolean,
    val swatchArgb: Long,
    val isDarkSurface: Boolean = false
) {
    WOOD("Oak Wood", "Wood", false, 0xFFDDC39F, false),
    DARK_WALNUT("Dark Walnut", "Wood", false, 0xFF8C6643, true),
    WOOD_DECK("Teak Decking", "Wood", true, 0xFFB08456, true),
    TILE("Porcelain Tile", "Tiles", false, 0xFFEDEAE2, false),
    MARBLE_TILE("Marble Slab", "Tiles", false, 0xFFF4F3EF, false),
    VINTAGE_DOTTED_TILE("Vintage Dotted", "Tiles", false, 0xFFE8E4DA, false),
    OCTAGON_DOT_TILE("Octagon & Dot", "Tiles", false, 0xFFEDEAE2, false),
    TERRAZZO_TILE("Terrazzo Speckle", "Tiles", false, 0xFFE2DDD3, false),
    CHECKER_TILE("Heritage Checker", "Tiles", false, 0xFFD4D0C7, false),
    HEXAGON_MOSAIC("Hexagon Mosaic", "Tiles", false, 0xFFE6E4DE, false),
    HERRINGBONE_TILE("Herringbone Tile", "Tiles", false, 0xFFDED9CE, false),
    MOROCCAN_TILE("Arabesque Tile", "Tiles", false, 0xFFDCE4DF, false),
    TERRACOTTA_TILE("Terracotta Tile", "Tiles", true, 0xFFC77956, true),
    STONE("Qatar Limestone", "Stone", false, 0xFFE5DEC9, false),
    FLAGSTONE("Desert Flagstone", "Stone", true, 0xFFD3C3A7, false),
    TERRACE("Sandstone Paver", "Stone", true, 0xFFDFD8C8, false),
    GRAVEL("Pebble Stone", "Outdoor", true, 0xFFC8C2B5, false),
    GRASS("Garden Grass", "Outdoor", true, 0xFF6B9A4D, true),
    DESERT_SAND("Qatar Sand", "Outdoor", true, 0xFFE6CF9F, false);

    companion object {
        val categories: List<String> = listOf("All", "Tiles", "Stone", "Wood", "Outdoor")

        fun fromName(raw: String?): FloorStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WOOD
    }
}

@Entity(tableName = "room_zones")
data class RoomZoneEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val floorStyle: String = FloorStyle.WOOD.name,
    val tileScale: Float = 1.0f,
    val isOutdoor: Boolean = false,
    val floorPlanId: String = DEFAULT_FLOOR_PLAN_ID
)

@Entity(tableName = "wall_segments")
data class WallSegmentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val thickness: Float = 14f,
    val isWindow: Boolean = false,
    val heightMeters: Float = 2.8f,
    val floorPlanId: String = DEFAULT_FLOOR_PLAN_ID
)

@Entity(tableName = "pots")
data class PotEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val label: String,
    val shapeName: String = PotShape.ROUND_TERRACOTTA.name,
    val lifecycleStage: String = PotLifecycleStage.EMPTY.name,
    val speciesId: String? = null,
    val posX: Float,
    val posY: Float,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val roomName: String = "Living Room",
    val isOutdoor: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val soilType: String = QatarSoilType.POTTING_SOIL_PERLITE_MIX.name,
    val lastWateredAtMillis: Long? = null,
    val nextWaterAtMillis: Long? = null,
    val floorPlanId: String = DEFAULT_FLOOR_PLAN_ID,
    val isPositionLocked: Boolean = false
) {
    val shape: PotShape
        get() = runCatching { PotShape.valueOf(shapeName) }.getOrDefault(PotShape.ROUND_TERRACOTTA)

    val stage: PotLifecycleStage
        get() = runCatching { PotLifecycleStage.valueOf(lifecycleStage) }.getOrDefault(PotLifecycleStage.EMPTY)

    val qatarSoilType: QatarSoilType
        get() = QatarSoilType.fromNameOrNull(soilType)
            ?: QatarSoilType.recommendedFor(speciesId, isOutdoor)
}

@Entity(tableName = "treatments")
data class TreatmentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String = TreatmentCategory.DIRECT_FERTILIZER.name,
    val frequencyDays: Int = 14,
    val dosageGuide: String = "5 mL per 1 L water",
    val isOutdoorWeatherSensitive: Boolean = false,
    val notes: String = "",
    val isCustom: Boolean = false
) {
    val treatmentCategory: TreatmentCategory
        get() = runCatching { TreatmentCategory.valueOf(category) }.getOrDefault(TreatmentCategory.DIRECT_FERTILIZER)
}

@Entity(tableName = "pot_schedules")
data class PotScheduleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val potId: String,
    val treatmentId: String,
    val nextDueAtMillis: Long,
    val lastAppliedAtMillis: Long? = null,
    val postponedReason: String? = null
)

@Entity(tableName = "treatment_logs")
data class TreatmentLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val potId: String,
    val treatmentId: String,
    val treatmentName: String,
    val category: String,
    val appliedAtMillis: Long,
    val dosageUsed: String,
    val notes: String = "",
    val wasWeatherDelayed: Boolean = false
)
