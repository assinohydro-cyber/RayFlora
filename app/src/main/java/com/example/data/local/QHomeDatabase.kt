package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.DEFAULT_FLOOR_PLAN_ID
import com.example.data.model.FloorPlanEntity
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotScheduleEntity
import com.example.data.model.PotShape
import com.example.data.model.QatarSoilType
import com.example.data.model.RoomZoneEntity
import com.example.data.model.TreatmentCategory
import com.example.data.model.TreatmentEntity
import com.example.data.model.TreatmentLogEntity
import com.example.data.model.WallSegmentEntity

@Database(
    entities = [
        FloorPlanEntity::class,
        RoomZoneEntity::class,
        WallSegmentEntity::class,
        PotEntity::class,
        TreatmentEntity::class,
        PotScheduleEntity::class,
        TreatmentLogEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class QHomeDatabase : RoomDatabase() {
    abstract fun qHomeDao(): QHomeDao

    companion object {
        @Volatile
        private var INSTANCE: QHomeDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pots ADD COLUMN soilType TEXT NOT NULL DEFAULT 'COCO_PERLITE_POTTING'"
                )
                db.execSQL("ALTER TABLE pots ADD COLUMN lastWateredAtMillis INTEGER")
                db.execSQL("ALTER TABLE pots ADD COLUMN nextWaterAtMillis INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS floor_plans (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        isOutdoorDefault INTEGER NOT NULL DEFAULT 0,
                        northOffsetDeg REAL NOT NULL DEFAULT 0.0,
                        traceImageUri TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO floor_plans (id, name, isOutdoorDefault, northOffsetDeg, createdAt) VALUES ('$DEFAULT_FLOOR_PLAN_ID', 'Main House', 0, 0.0, 0)"
                )
                db.execSQL(
                    "ALTER TABLE room_zones ADD COLUMN floorPlanId TEXT NOT NULL DEFAULT '$DEFAULT_FLOOR_PLAN_ID'"
                )
                db.execSQL(
                    "ALTER TABLE wall_segments ADD COLUMN floorPlanId TEXT NOT NULL DEFAULT '$DEFAULT_FLOOR_PLAN_ID'"
                )
                db.execSQL(
                    "ALTER TABLE pots ADD COLUMN floorPlanId TEXT NOT NULL DEFAULT '$DEFAULT_FLOOR_PLAN_ID'"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE room_zones ADD COLUMN tileScale REAL NOT NULL DEFAULT 1.0"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pots ADD COLUMN isPositionLocked INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): QHomeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QHomeDatabase::class.java,
                    "qhome_plants.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object SeedData {
    private const val DAY_MS = 86_400_000L

    suspend fun ensureSeeded(dao: QHomeDao) {
        val now = System.currentTimeMillis()
        if (dao.countFloorPlans() == 0) {
            dao.insertFloorPlans(
                listOf(
                    FloorPlanEntity(
                        id = DEFAULT_FLOOR_PLAN_ID,
                        name = "Main House",
                        isOutdoorDefault = false,
                        createdAt = now - 2_000L
                    ),
                    FloorPlanEntity(
                        id = "plan_rooftop",
                        name = "Rooftop",
                        isOutdoorDefault = true,
                        createdAt = now - 1_000L
                    )
                )
            )
            // Starter open outdoor rooftop zone so users can immediately place sun-loving plants upstairs
            dao.insertRoom(
                RoomZoneEntity(
                    id = "room_rooftop_open",
                    name = "Rooftop Terrace",
                    x = 120f, y = 160f, width = 760f, height = 740f,
                    floorStyle = "TERRACE",
                    isOutdoor = true,
                    floorPlanId = "plan_rooftop"
                )
            )
        }

        if (dao.countPots() > 0) return

        // Floor plan coordinate space: 0..1000 x 0..1100 architectural units (100 units ~= 1 meter)
        val rooms = listOf(
            RoomZoneEntity(
                id = "room_living",
                name = "Living Room",
                x = 90f, y = 120f, width = 480f, height = 460f,
                floorStyle = "WOOD", isOutdoor = false
            ),
            RoomZoneEntity(
                id = "room_kitchen",
                name = "Kitchen & Herb Nook",
                x = 570f, y = 120f, width = 340f, height = 460f,
                floorStyle = "TILE", isOutdoor = false
            ),
            RoomZoneEntity(
                id = "room_sunroom",
                name = "South Sunroom",
                x = 90f, y = 580f, width = 480f, height = 340f,
                floorStyle = "STONE", isOutdoor = false
            ),
            RoomZoneEntity(
                id = "room_patio",
                name = "Garden Terrace",
                x = 570f, y = 580f, width = 340f, height = 340f,
                floorStyle = "TERRACE", isOutdoor = true
            )
        )

        val walls = listOf(
            // North wall (Living + Kitchen) with east window
            WallSegmentEntity(id = "w_n1", startX = 90f, startY = 120f, endX = 650f, endY = 120f, isWindow = false),
            WallSegmentEntity(id = "w_n_win", startX = 650f, startY = 120f, endX = 830f, endY = 120f, isWindow = true),
            WallSegmentEntity(id = "w_n2", startX = 830f, startY = 120f, endX = 910f, endY = 120f, isWindow = false),
            // West exterior wall
            WallSegmentEntity(id = "w_w1", startX = 90f, startY = 120f, endX = 90f, endY = 660f, isWindow = false),
            WallSegmentEntity(id = "w_w_win", startX = 90f, startY = 660f, endX = 90f, endY = 850f, isWindow = true),
            WallSegmentEntity(id = "w_w2", startX = 90f, startY = 850f, endX = 90f, endY = 920f, isWindow = false),
            // East exterior wall (Kitchen + open terrace boundary)
            WallSegmentEntity(id = "w_e1", startX = 910f, startY = 120f, endX = 910f, endY = 300f, isWindow = false),
            WallSegmentEntity(id = "w_e_win", startX = 910f, startY = 300f, endX = 910f, endY = 480f, isWindow = true),
            WallSegmentEntity(id = "w_e2", startX = 910f, startY = 480f, endX = 910f, endY = 580f, isWindow = false),
            // South wall with large sunroom bay window
            WallSegmentEntity(id = "w_s1", startX = 90f, startY = 920f, endX = 180f, endY = 920f, isWindow = false),
            WallSegmentEntity(id = "w_s_win", startX = 180f, startY = 920f, endX = 490f, endY = 920f, isWindow = true),
            WallSegmentEntity(id = "w_s2", startX = 490f, startY = 920f, endX = 570f, endY = 920f, isWindow = false),
            // Interior divider Living / Kitchen (with doorway gap)
            WallSegmentEntity(id = "w_i1", startX = 570f, startY = 120f, endX = 570f, endY = 330f, isWindow = false),
            WallSegmentEntity(id = "w_i2", startX = 570f, startY = 440f, endX = 570f, endY = 580f, isWindow = false),
            // Interior divider Living / Sunroom (glass partition + doorway)
            WallSegmentEntity(id = "w_i3", startX = 90f, startY = 580f, endX = 270f, endY = 580f, isWindow = false),
            WallSegmentEntity(id = "w_i4_win", startX = 270f, startY = 580f, endX = 460f, endY = 580f, isWindow = true),
            // Terrace sliding glass door
            WallSegmentEntity(id = "w_i5_win", startX = 570f, startY = 580f, endX = 830f, endY = 580f, isWindow = true),
            WallSegmentEntity(id = "w_i6", startX = 830f, startY = 580f, endX = 910f, endY = 580f, isWindow = false)
        )

        val treatments = listOf(
            TreatmentEntity(
                id = "tr_npk",
                name = "NPK 10-10-10 Liquid Feed",
                category = TreatmentCategory.DIRECT_FERTILIZER.name,
                frequencyDays = 14,
                dosageGuide = "5 mL per 1 L water (soil drench)",
                isOutdoorWeatherSensitive = false,
                notes = "Balanced macro-nutrition for active foliage & root growth"
            ),
            TreatmentEntity(
                id = "tr_foliar",
                name = "Seaweed & Kelp Foliar Mist",
                category = TreatmentCategory.FOLIAR_SPRAY.name,
                frequencyDays = 10,
                dosageGuide = "2.5 mL per 1 L water (fine mist undersides)",
                isOutdoorWeatherSensitive = true,
                notes = "Apply in morning shade; avoid >35°C sun or heavy rain"
            ),
            TreatmentEntity(
                id = "tr_humic",
                name = "Humic & Fulvic Acid Elixir",
                category = TreatmentCategory.HUMIC_ACID.name,
                frequencyDays = 21,
                dosageGuide = "3 mL per 1 L water (root zone)",
                isOutdoorWeatherSensitive = false,
                notes = "Unlocks trace minerals and buffers root soil pH"
            ),
            TreatmentEntity(
                id = "tr_calmag",
                name = "Cal-Mag + Iron Nutrient Spray",
                category = TreatmentCategory.NUTRITIONAL_SPRAY.name,
                frequencyDays = 14,
                dosageGuide = "3 mL per 1 L water",
                isOutdoorWeatherSensitive = true,
                notes = "Corrects chlorosis and strengthens new cell walls"
            ),
            TreatmentEntity(
                id = "tr_neem",
                name = "Cold-Pressed Neem Pest Shield",
                category = TreatmentCategory.PEST_SHIELD.name,
                frequencyDays = 14,
                dosageGuide = "4 mL + 1 drop mild soap per 1 L water",
                isOutdoorWeatherSensitive = true,
                notes = "Preventive barrier against spider mites and aphids"
            )
        )

        val pots = listOf(
            PotEntity(
                id = "pot_monstera",
                label = "Living Monstera",
                shapeName = PotShape.ROUND_TERRACOTTA.name,
                lifecycleStage = PotLifecycleStage.PLANTED.name,
                speciesId = "monstera",
                posX = 240f, posY = 390f, scale = 1.15f, rotationDeg = 18f,
                roomName = "Living Room", isOutdoor = false,
                soilType = QatarSoilType.POTTING_SOIL_PERLITE_MIX.name,
                lastWateredAtMillis = now - 2 * DAY_MS,
                nextWaterAtMillis = now + 5 * DAY_MS
            ),
            PotEntity(
                id = "pot_lemon",
                label = "Sunroom Meyer Lemon",
                shapeName = PotShape.ROUND_TERRACOTTA.name,
                lifecycleStage = PotLifecycleStage.PLANTED.name,
                speciesId = "meyer_lemon",
                posX = 330f, posY = 770f, scale = 1.22f, rotationDeg = -12f,
                roomName = "South Sunroom", isOutdoor = false,
                soilType = QatarSoilType.POTTING_SOIL_SAND_PERLITE_MIX.name,
                lastWateredAtMillis = now - 1 * DAY_MS,
                nextWaterAtMillis = now + 3 * DAY_MS
            ),
            PotEntity(
                id = "pot_basil",
                label = "Kitchen Sweet Basil",
                shapeName = PotShape.ROUND_TERRACOTTA.name,
                lifecycleStage = PotLifecycleStage.PLANTED.name,
                speciesId = "basil",
                posX = 760f, posY = 340f, scale = 0.92f, rotationDeg = 42f,
                roomName = "Kitchen & Herb Nook", isOutdoor = false,
                soilType = QatarSoilType.POTTING_SOIL_PERLITE_MIX.name,
                lastWateredAtMillis = now - 4 * DAY_MS,
                nextWaterAtMillis = now - 3_600_000L
            ),
            PotEntity(
                id = "pot_rose",
                label = "Terrace Patio Rose",
                shapeName = PotShape.ROUND_TERRACOTTA.name,
                lifecycleStage = PotLifecycleStage.PLANTED.name,
                speciesId = "garden_rose",
                posX = 740f, posY = 760f, scale = 1.08f, rotationDeg = 0f,
                roomName = "Garden Terrace", isOutdoor = true,
                soilType = QatarSoilType.LOAM_SAND_FERTILIZER_MIX.name,
                lastWateredAtMillis = now - 5 * DAY_MS,
                nextWaterAtMillis = now - 7_200_000L
            ),
            PotEntity(
                id = "pot_soil_prep",
                label = "Prep Pot (Soil Ready)",
                shapeName = PotShape.ROUND_TERRACOTTA.name,
                lifecycleStage = PotLifecycleStage.SOIL_ONLY.name,
                speciesId = null,
                posX = 460f, posY = 230f, scale = 0.95f, rotationDeg = 0f,
                roomName = "Living Room", isOutdoor = false,
                soilType = QatarSoilType.LOAM_SAND_FERTILIZER_MIX.name
            ),
            PotEntity(
                id = "pot_empty_spare",
                label = "Spare Terracotta #6",
                shapeName = PotShape.ROUND_TERRACOTTA.name,
                lifecycleStage = PotLifecycleStage.EMPTY.name,
                speciesId = null,
                posX = 660f, posY = 660f, scale = 0.88f, rotationDeg = 0f,
                roomName = "Garden Terrace", isOutdoor = true,
                soilType = QatarSoilType.OTHER.name
            )
        )

        // Demonstrate all 3 planted pot states immediately:
        // - Monstera: Normal (due in 8 days)
        // - Meyer Lemon: Yellow Warning (due in 2 days!)
        // - Sweet Basil: Red Due (due today!)
        // - Patio Rose: Yellow Warning (due in 1 day!)
        val schedules = listOf(
            PotScheduleEntity(
                id = "sch_1",
                potId = "pot_monstera",
                treatmentId = "tr_npk",
                nextDueAtMillis = now + 8 * DAY_MS,
                lastAppliedAtMillis = now - 6 * DAY_MS
            ),
            PotScheduleEntity(
                id = "sch_2",
                potId = "pot_lemon",
                treatmentId = "tr_calmag",
                nextDueAtMillis = now + 2 * DAY_MS - 3_600_000L, // ~1.9 days -> Yellow Warning!
                lastAppliedAtMillis = now - 12 * DAY_MS
            ),
            PotScheduleEntity(
                id = "sch_3",
                potId = "pot_basil",
                treatmentId = "tr_foliar",
                nextDueAtMillis = now - 1_800_000L, // Due today -> Red Due!
                lastAppliedAtMillis = now - 10 * DAY_MS
            ),
            PotScheduleEntity(
                id = "sch_4",
                potId = "pot_rose",
                treatmentId = "tr_neem",
                nextDueAtMillis = now + 1 * DAY_MS + 7_200_000L, // ~1.3 days -> Yellow Warning!
                lastAppliedAtMillis = now - 13 * DAY_MS
            )
        )

        val logs = listOf(
            TreatmentLogEntity(
                id = "log_1",
                potId = "pot_monstera",
                treatmentId = "tr_npk",
                treatmentName = "NPK 10-10-10 Liquid Feed",
                category = TreatmentCategory.DIRECT_FERTILIZER.name,
                appliedAtMillis = now - 6 * DAY_MS,
                dosageUsed = "5 mL / 1 L water",
                notes = "Pushed new fenestrated leaf shoot"
            ),
            TreatmentLogEntity(
                id = "log_2",
                potId = "pot_monstera",
                treatmentId = "tr_humic",
                treatmentName = "Humic & Fulvic Acid Elixir",
                category = TreatmentCategory.HUMIC_ACID.name,
                appliedAtMillis = now - 19 * DAY_MS,
                dosageUsed = "3 mL / 1 L water",
                notes = "Spring root flush drench"
            ),
            TreatmentLogEntity(
                id = "log_3",
                potId = "pot_lemon",
                treatmentId = "tr_calmag",
                treatmentName = "Cal-Mag + Iron Nutrient Spray",
                category = TreatmentCategory.NUTRITIONAL_SPRAY.name,
                appliedAtMillis = now - 12 * DAY_MS,
                dosageUsed = "3 mL / 1 L water",
                notes = "Foliar mist on lower citrus canopy"
            ),
            TreatmentLogEntity(
                id = "log_4",
                potId = "pot_basil",
                treatmentId = "tr_foliar",
                treatmentName = "Seaweed & Kelp Foliar Mist",
                category = TreatmentCategory.FOLIAR_SPRAY.name,
                appliedAtMillis = now - 10 * DAY_MS,
                dosageUsed = "2.5 mL / 1 L water",
                notes = "Applied after morning pruning"
            )
        )

        dao.insertRooms(rooms)
        dao.insertWalls(walls)
        dao.insertTreatments(treatments)
        dao.insertPots(pots)
        dao.insertSchedules(schedules)
        dao.insertLogs(logs)
    }
}
