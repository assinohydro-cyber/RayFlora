package com.example.data.local

import com.example.data.model.FloorPlanEntity
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotScheduleEntity
import com.example.data.model.RoomZoneEntity
import com.example.data.model.TreatmentEntity
import com.example.data.model.TreatmentLogEntity
import com.example.data.model.WallSegmentEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class QHomeRepository(private val dao: QHomeDao) {
    val floorPlans: Flow<List<FloorPlanEntity>> = dao.observeFloorPlans()
    val rooms: Flow<List<RoomZoneEntity>> = dao.observeRooms()
    val walls: Flow<List<WallSegmentEntity>> = dao.observeWalls()
    val pots: Flow<List<PotEntity>> = dao.observePots()
    val treatments: Flow<List<TreatmentEntity>> = dao.observeTreatments()
    val schedules: Flow<List<PotScheduleEntity>> = dao.observeSchedules()
    val logs: Flow<List<TreatmentLogEntity>> = dao.observeLogs()

    suspend fun initializeIfNeeded() = SeedData.ensureSeeded(dao)

    suspend fun upsertFloorPlan(plan: FloorPlanEntity) = dao.insertFloorPlan(plan)
    suspend fun updateFloorPlan(plan: FloorPlanEntity) = dao.updateFloorPlan(plan)
    suspend fun deleteFloorPlanWithContents(planId: String) {
        val potIds = dao.getPotIdsForPlan(planId)
        potIds.forEach { dao.deleteSchedulesForPot(it) }
        dao.deletePotsForPlan(planId)
        dao.deleteWallsForPlan(planId)
        dao.deleteRoomsForPlan(planId)
        dao.deleteFloorPlan(planId)
    }

    suspend fun upsertRoom(room: RoomZoneEntity) = dao.insertRoom(room)
    suspend fun deleteRoom(id: String) = dao.deleteRoom(id)

    suspend fun upsertWall(wall: WallSegmentEntity) = dao.insertWall(wall)
    suspend fun deleteWall(id: String) = dao.deleteWall(id)
    suspend fun clearAllWalls() = dao.clearAllWalls()

    suspend fun upsertPot(pot: PotEntity) = dao.insertPot(pot)

    suspend fun updatePotTransform(pot: PotEntity, posX: Float, posY: Float, scale: Float, rotationDeg: Float, roomName: String, isOutdoor: Boolean) {
        if (pot.isPositionLocked) return
        dao.updatePot(
            pot.copy(
                posX = posX,
                posY = posY,
                scale = scale.coerceIn(0.55f, 2.4f),
                rotationDeg = rotationDeg,
                roomName = roomName,
                isOutdoor = isOutdoor
            )
        )
    }

    suspend fun setPotPositionLocked(pot: PotEntity, locked: Boolean) {
        dao.updatePot(pot.copy(isPositionLocked = locked))
    }

    suspend fun transitionPotLifecycle(
        pot: PotEntity,
        newStage: PotLifecycleStage,
        speciesId: String?,
        soilType: com.example.data.model.QatarSoilType? = null,
        initialNextWaterAtMillis: Long? = null
    ) {
        val cleanedSpecies = if (newStage == PotLifecycleStage.PLANTED) {
            speciesId ?: pot.speciesId ?: "tomato"
        } else {
            null
        }
        val resolvedSoil = soilType?.name ?: if (newStage == PotLifecycleStage.PLANTED && pot.speciesId != cleanedSpecies) {
            com.example.data.model.QatarSoilType.recommendedFor(cleanedSpecies, pot.isOutdoor).name
        } else {
            pot.soilType
        }
        dao.updatePot(
            pot.copy(
                lifecycleStage = newStage.name,
                speciesId = cleanedSpecies,
                soilType = resolvedSoil,
                lastWateredAtMillis = if (newStage == PotLifecycleStage.PLANTED) pot.lastWateredAtMillis else null,
                nextWaterAtMillis = if (newStage == PotLifecycleStage.PLANTED) {
                    initialNextWaterAtMillis ?: pot.nextWaterAtMillis
                } else {
                    null
                }
            )
        )
        // Enforce conditional rule: non-planted pots cannot hold active fertilizer/treatment schedules
        if (newStage != PotLifecycleStage.PLANTED) {
            dao.deleteSchedulesForPot(pot.id)
        }
    }

    suspend fun waterPot(pot: PotEntity, wateredAtMillis: Long, nextWaterAtMillis: Long) {
        if (pot.stage != PotLifecycleStage.PLANTED) return
        dao.updatePot(
            pot.copy(
                lastWateredAtMillis = wateredAtMillis,
                nextWaterAtMillis = nextWaterAtMillis
            )
        )
    }

    suspend fun updatePotSoilType(
        pot: PotEntity,
        soilType: com.example.data.model.QatarSoilType,
        recalculatedNextWaterAtMillis: Long?
    ) {
        dao.updatePot(
            pot.copy(
                soilType = soilType.name,
                nextWaterAtMillis = recalculatedNextWaterAtMillis ?: pot.nextWaterAtMillis
            )
        )
    }

    suspend fun deletePots(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.forEach { dao.deleteSchedulesForPot(it) }
        dao.deletePotsByIds(ids)
    }

    suspend fun addTreatment(treatment: TreatmentEntity) = dao.insertTreatment(treatment)
    suspend fun deleteTreatment(id: String) = dao.deleteTreatment(id)

    suspend fun assignSchedule(pot: PotEntity, treatment: TreatmentEntity, dueAtMillis: Long) {
        if (pot.stage != PotLifecycleStage.PLANTED) return
        dao.deleteScheduleForPotAndTreatment(pot.id, treatment.id)
        dao.insertSchedule(
            PotScheduleEntity(
                id = UUID.randomUUID().toString(),
                potId = pot.id,
                treatmentId = treatment.id,
                nextDueAtMillis = dueAtMillis,
                lastAppliedAtMillis = null
            )
        )
    }

    suspend fun logTreatmentApplied(
        pot: PotEntity,
        treatment: TreatmentEntity,
        appliedAtMillis: Long,
        dosageUsed: String,
        notes: String,
        wasWeatherDelayed: Boolean = false,
        replacingDueTreatmentId: String? = null
    ) {
        if (pot.stage != PotLifecycleStage.PLANTED) return
        val log = TreatmentLogEntity(
            id = UUID.randomUUID().toString(),
            potId = pot.id,
            treatmentId = treatment.id,
            treatmentName = treatment.name,
            category = treatment.category,
            appliedAtMillis = appliedAtMillis,
            dosageUsed = dosageUsed.ifBlank { treatment.dosageGuide },
            notes = notes,
            wasWeatherDelayed = wasWeatherDelayed
        )
        val nextDue = appliedAtMillis + treatment.frequencyDays * 86_400_000L
        val nextSchedule = PotScheduleEntity(
            id = UUID.randomUUID().toString(),
            potId = pot.id,
            treatmentId = treatment.id,
            nextDueAtMillis = nextDue,
            lastAppliedAtMillis = appliedAtMillis,
            postponedReason = null
        )
        dao.recordTreatmentAndReschedule(
            log = log,
            nextSchedule = nextSchedule,
            replacingDueTreatmentId = replacingDueTreatmentId
        )
    }

    suspend fun postponeWeatherSensitiveSchedules(
        pots: List<PotEntity>,
        treatments: List<TreatmentEntity>,
        schedules: List<PotScheduleEntity>,
        delayDays: Int = 2,
        reason: String
    ): Int {
        val treatmentMap = treatments.associateBy { it.id }
        val potMap = pots.associateBy { it.id }
        val now = System.currentTimeMillis()
        val windowCutoff = now + 3 * 86_400_000L
        var count = 0
        schedules.forEach { schedule ->
            val pot = potMap[schedule.potId] ?: return@forEach
            val treatment = treatmentMap[schedule.treatmentId] ?: return@forEach
            if (pot.stage == PotLifecycleStage.PLANTED &&
                (treatment.isOutdoorWeatherSensitive || pot.isOutdoor) &&
                schedule.nextDueAtMillis <= windowCutoff
            ) {
                dao.insertSchedule(
                    schedule.copy(
                        nextDueAtMillis = schedule.nextDueAtMillis + delayDays * 86_400_000L,
                        postponedReason = reason
                    )
                )
                count++
            }
        }
        return count
    }
}
