package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.FloorPlanEntity
import com.example.data.model.PotEntity
import com.example.data.model.PotScheduleEntity
import com.example.data.model.RoomZoneEntity
import com.example.data.model.TreatmentEntity
import com.example.data.model.TreatmentLogEntity
import com.example.data.model.WallSegmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QHomeDao {
    // Floor Plans
    @Query("SELECT * FROM floor_plans ORDER BY createdAt ASC")
    fun observeFloorPlans(): Flow<List<FloorPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFloorPlan(plan: FloorPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFloorPlans(plans: List<FloorPlanEntity>)

    @Update
    suspend fun updateFloorPlan(plan: FloorPlanEntity)

    @Query("DELETE FROM floor_plans WHERE id = :id")
    suspend fun deleteFloorPlan(id: String)

    @Query("SELECT COUNT(*) FROM floor_plans")
    suspend fun countFloorPlans(): Int

    @Query("DELETE FROM room_zones WHERE floorPlanId = :planId")
    suspend fun deleteRoomsForPlan(planId: String)

    @Query("DELETE FROM wall_segments WHERE floorPlanId = :planId")
    suspend fun deleteWallsForPlan(planId: String)

    @Query("SELECT id FROM pots WHERE floorPlanId = :planId")
    suspend fun getPotIdsForPlan(planId: String): List<String>

    @Query("DELETE FROM pots WHERE floorPlanId = :planId")
    suspend fun deletePotsForPlan(planId: String)

    // Rooms
    @Query("SELECT * FROM room_zones")
    fun observeRooms(): Flow<List<RoomZoneEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: RoomZoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRooms(rooms: List<RoomZoneEntity>)

    @Query("DELETE FROM room_zones WHERE id = :id")
    suspend fun deleteRoom(id: String)

    // Walls
    @Query("SELECT * FROM wall_segments")
    fun observeWalls(): Flow<List<WallSegmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWall(wall: WallSegmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWalls(walls: List<WallSegmentEntity>)

    @Query("DELETE FROM wall_segments WHERE id = :id")
    suspend fun deleteWall(id: String)

    @Query("DELETE FROM wall_segments")
    suspend fun clearAllWalls()

    // Pots
    @Query("SELECT * FROM pots ORDER BY createdAt ASC")
    fun observePots(): Flow<List<PotEntity>>

    @Query("SELECT * FROM pots ORDER BY createdAt ASC")
    suspend fun getPotsOnce(): List<PotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPot(pot: PotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPots(pots: List<PotEntity>)

    @Update
    suspend fun updatePot(pot: PotEntity)

    @Query("DELETE FROM pots WHERE id IN (:ids)")
    suspend fun deletePotsByIds(ids: List<String>)

    // Treatments
    @Query("SELECT * FROM treatments ORDER BY isCustom ASC, name ASC")
    fun observeTreatments(): Flow<List<TreatmentEntity>>

    @Query("SELECT * FROM treatments")
    suspend fun getTreatmentsOnce(): List<TreatmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTreatment(treatment: TreatmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTreatments(treatments: List<TreatmentEntity>)

    @Query("DELETE FROM treatments WHERE id = :id")
    suspend fun deleteTreatment(id: String)

    // Schedules
    @Query("SELECT * FROM pot_schedules ORDER BY nextDueAtMillis ASC")
    fun observeSchedules(): Flow<List<PotScheduleEntity>>

    @Query("SELECT * FROM pot_schedules ORDER BY nextDueAtMillis ASC")
    suspend fun getSchedulesOnce(): List<PotScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: PotScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedules(schedules: List<PotScheduleEntity>)

    @Query("DELETE FROM pot_schedules WHERE potId = :potId")
    suspend fun deleteSchedulesForPot(potId: String)

    @Query("DELETE FROM pot_schedules WHERE potId = :potId AND treatmentId = :treatmentId")
    suspend fun deleteScheduleForPotAndTreatment(potId: String, treatmentId: String)

    // Treatment Logs
    @Query("SELECT * FROM treatment_logs ORDER BY appliedAtMillis DESC")
    fun observeLogs(): Flow<List<TreatmentLogEntity>>

    @Query("SELECT * FROM treatment_logs ORDER BY appliedAtMillis DESC")
    suspend fun getLogsOnce(): List<TreatmentLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: TreatmentLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<TreatmentLogEntity>)

    @Transaction
    suspend fun recordTreatmentAndReschedule(
        log: TreatmentLogEntity,
        nextSchedule: PotScheduleEntity,
        replacingDueTreatmentId: String?
    ) {
        insertLog(log)
        deleteScheduleForPotAndTreatment(log.potId, log.treatmentId)
        if (!replacingDueTreatmentId.isNullOrBlank() && replacingDueTreatmentId != log.treatmentId) {
            deleteScheduleForPotAndTreatment(log.potId, replacingDueTreatmentId)
        }
        insertSchedule(nextSchedule)
    }

    @Query("SELECT COUNT(*) FROM pots")
    suspend fun countPots(): Int
}
