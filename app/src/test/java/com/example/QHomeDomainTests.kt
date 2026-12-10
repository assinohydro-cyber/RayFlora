package com.example

import com.example.data.model.PlantCatalog
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotScheduleEntity
import com.example.data.model.PotVisualState
import com.example.data.model.QatarSoilType
import com.example.data.model.WallSegmentEntity
import com.example.data.remote.GitHubUpdateRepository
import com.example.data.remote.WeatherForecastSummary
import com.example.domain.StatusCalculator
import com.example.domain.SuitabilityRating
import com.example.domain.SunCalculator
import com.example.domain.WateringCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QHomeDomainTests {
    private val dayMs = 86_400_000L

    @Test
    fun `status calculator triggers exact 5 pot states`() {
        val now = 1_700_000_000_000L
        val emptyPot = PotEntity(id = "1", label = "Empty", lifecycleStage = PotLifecycleStage.EMPTY.name, posX = 0f, posY = 0f)
        val soilPot = PotEntity(id = "2", label = "Soil", lifecycleStage = PotLifecycleStage.SOIL_ONLY.name, posX = 0f, posY = 0f)
        val plantedPot = PotEntity(id = "3", label = "Planted", lifecycleStage = PotLifecycleStage.PLANTED.name, speciesId = "monstera", posX = 0f, posY = 0f)

        assertEquals(PotVisualState.EMPTY, StatusCalculator.evaluatePot(emptyPot, emptyList(), now).visualState)
        assertEquals(PotVisualState.SOIL_ONLY, StatusCalculator.evaluatePot(soilPot, emptyList(), now).visualState)

        // 5 days away -> Normal
        val normalSchedule = listOf(PotScheduleEntity(potId = "3", treatmentId = "tr1", nextDueAtMillis = now + 5 * dayMs))
        assertEquals(PotVisualState.PLANTED_NORMAL, StatusCalculator.evaluatePot(plantedPot, normalSchedule, now).visualState)

        // 2 days prior -> Yellow Warning
        val warning2d = listOf(PotScheduleEntity(potId = "3", treatmentId = "tr1", nextDueAtMillis = now + 2 * dayMs))
        assertEquals(PotVisualState.PLANTED_YELLOW_WARNING, StatusCalculator.evaluatePot(plantedPot, warning2d, now).visualState)

        // 1 day prior -> Yellow Warning
        val warning1d = listOf(PotScheduleEntity(potId = "3", treatmentId = "tr1", nextDueAtMillis = now + 1 * dayMs))
        assertEquals(PotVisualState.PLANTED_YELLOW_WARNING, StatusCalculator.evaluatePot(plantedPot, warning1d, now).visualState)

        // Exact due day -> Red Due
        val dueToday = listOf(PotScheduleEntity(potId = "3", treatmentId = "tr1", nextDueAtMillis = now))
        assertEquals(PotVisualState.PLANTED_RED_DUE, StatusCalculator.evaluatePot(plantedPot, dueToday, now).visualState)
    }

    @Test
    fun `solar position midday in northern hemisphere casts shadow northward`() {
        val solar = SunCalculator.computeSolarPosition(
            latitudeDeg = 37.7749,
            longitudeDeg = -122.4194,
            month = 6,
            dayOfMonth = 21,
            hourDecimal = 12.2
        )
        assertTrue("Midday elevation should be high: ${solar.elevationDeg}", solar.elevationDeg > 60.0)
        // Sun is roughly South (azimuth ~180), so shadow dy should be negative (North / up on screen)
        assertTrue("Midday shadow should cast northward (dy < 0): ${solar.shadowDy}", solar.shadowDy < 0f)
    }

    @Test
    fun `changing house compass direction rotates blueprint shadow vector`() {
        val base = SunCalculator.computeSolarPosition(25.4197, 51.4547, 11, 17, 12.0, northOffsetDeg = 0.0)
        val rotated90 = SunCalculator.computeSolarPosition(25.4197, 51.4547, 11, 17, 12.0, northOffsetDeg = 90.0)
        // Rotating blueprint North clockwise by 90° shifts blueprintAzimuth by +90°
        val diff = ((rotated90.blueprintAzimuthDeg - base.blueprintAzimuthDeg) + 360.0) % 360.0
        assertEquals(90.0, diff, 0.01)
    }

    @Test
    fun `qatar vegetable fruit flower and desert plant catalog includes all requested species`() {
        val requiredIds = listOf(
            "tomato", "cucumber", "cabbage", "green_chilli", "kumquat", "lime",
            "jojoba", "kashmiri_jasmine", "bougainvillea", "watermelon", "mint",
            "aloe_vera", "pomegranate"
        )
        val presentIds = PlantCatalog.species.map { it.id }.toSet()
        requiredIds.forEach { id ->
            assertTrue("Expected plant $id in PlantCatalog", id in presentIds)
        }
    }

    @Test
    fun `qatar watering engine adapts to weather soil and plant species`() {
        val hotQatarWeather = WeatherForecastSummary(
            currentTempC = 41.0,
            humidityPercent = 24,
            cloudCoverPercent = 5,
            conditionLabel = "Clear Sky",
            maxTempNext3DaysC = 43.0,
            maxRainMmNext3Days = 0.0,
            maxRainProbPercent = 0,
            shouldPostponeOutdoorSprays = true,
            advisoryTitle = "Severe Heatwave",
            advisoryMessage = null
        )
        val coolRainyQatarWeather = WeatherForecastSummary(
            currentTempC = 22.0,
            humidityPercent = 76,
            cloudCoverPercent = 80,
            conditionLabel = "Rain Showers",
            maxTempNext3DaysC = 24.0,
            maxRainMmNext3Days = 14.0,
            maxRainProbPercent = 85,
            shouldPostponeOutdoorSprays = true,
            advisoryTitle = "Rain",
            advisoryMessage = null
        )

        val pomegranate = PlantCatalog.byId("pomegranate")
        val aloe = PlantCatalog.byId("aloe_vera")
        val tomato = PlantCatalog.byId("tomato")

        val hotSandy = WateringCalculator.computeInterval(pomegranate, QatarSoilType.POTTING_SOIL_SAND_PERLITE_MIX, true, hotQatarWeather, month = 7)
        val coolLoam = WateringCalculator.computeInterval(pomegranate, QatarSoilType.LOAM_SAND_FERTILIZER_MIX, true, coolRainyQatarWeather, month = 1)
        assertTrue("Hot fast-draining Qatar pot (${hotSandy.intervalDays}d) must need water sooner than cool rainy loam (${coolLoam.intervalDays}d)", hotSandy.intervalDays < coolLoam.intervalDays)

        val tomatoHot = WateringCalculator.computeInterval(tomato, QatarSoilType.LOAM_SAND_FERTILIZER_MIX, true, hotQatarWeather, month = 7)
        val aloeHot = WateringCalculator.computeInterval(aloe, QatarSoilType.POTTING_SOIL_SAND_PERLITE_MIX, true, hotQatarWeather, month = 7)
        assertTrue("Tomatoes (${tomatoHot.intervalDays}d) must need water more often than Aloe Vera (${aloeHot.intervalDays}d)", tomatoHot.intervalDays < aloeHot.intervalDays)

        assertEquals(4, QatarSoilType.entries.size)
        assertEquals(QatarSoilType.POTTING_SOIL_PERLITE_MIX, QatarSoilType.fromNameOrNull("COCO_PERLITE_POTTING"))
        assertEquals(QatarSoilType.OTHER, QatarSoilType.fromNameOrNull("OTHER"))

        val now = 1_700_000_000_000L
        val pot = PotEntity(
            id = "p_tomato",
            label = "Patio Tomato",
            lifecycleStage = PotLifecycleStage.PLANTED.name,
            speciesId = "tomato",
            posX = 700f,
            posY = 700f,
            isOutdoor = true,
            soilType = QatarSoilType.LOAM_SAND_FERTILIZER_MIX.name,
            lastWateredAtMillis = now
        )
        val freshStatus = WateringCalculator.evaluatePotWatering(pot, hotQatarWeather, month = 7, nowMillis = now)
        assertNotNull(freshStatus)
        assertFalse("Freshly watered pot should not show water drop", freshStatus!!.needsWater)

        val laterMillis = now + freshStatus.recommendedIntervalDays * dayMs + 1_000L
        val thirstyStatus = WateringCalculator.evaluatePotWatering(pot, hotQatarWeather, month = 7, nowMillis = laterMillis)
        assertTrue("Pot should show water drop badge after Qatar interval elapses", thirstyStatus!!.needsWater)

        val advisory = WateringCalculator.buildQatarGuideAdvisory(tomato, hotQatarWeather, month = 10, placedPots = listOf(pot))
        assertTrue(advisory.isCurrentMonthIdealToPlant)
        assertTrue(advisory.wateringAdvice.contains("Qatar"))
    }

    @Test
    fun `wall blocks sunbeam while window transmits light`() {
        val solar = SunCalculator.computeSolarPosition(37.7749, -122.4194, 6, 21, 12.2)
        val solidSouthWall = listOf(
            WallSegmentEntity(startX = 100f, startY = 300f, endX = 400f, endY = 300f, isWindow = false)
        )
        val windowSouthWall = listOf(
            WallSegmentEntity(startX = 100f, startY = 300f, endX = 400f, endY = 300f, isWindow = true)
        )

        // Point just north of the wall (y = 250) should be occluded by solid wall, not by window
        assertTrue(SunCalculator.isPointOccludedByWall(250f, 250f, solidSouthWall, solar))
        assertFalse(SunCalculator.isPointOccludedByWall(250f, 250f, windowSouthWall, solar))
        assertTrue(SunCalculator.isNearSunlitWindow(250f, 250f, windowSouthWall, solar))
    }

    @Test
    fun `light meter penalizes full sun plant placed in deep wall shade`() {
        val basilPot = PotEntity(
            id = "b1", label = "Basil", lifecycleStage = PotLifecycleStage.PLANTED.name,
            speciesId = "basil", posX = 250f, posY = 260f, isOutdoor = false
        )
        val solidSouthWall = listOf(
            WallSegmentEntity(startX = 100f, startY = 300f, endX = 400f, endY = 300f, isWindow = false)
        )
        val analysis = SunCalculator.analyzeSpot(
            x = 250f, y = 260f,
            selectedPot = basilPot,
            rooms = emptyList(),
            walls = solidSouthWall,
            latitudeDeg = 37.7749, longitudeDeg = -122.4194,
            month = 6, dayOfMonth = 21, hourDecimal = 12.2,
            sensorLux = null
        )
        assertTrue(analysis.isInWallShadow)
        assertEquals(SuitabilityRating.TOO_MUCH_SHADE, analysis.rating)
    }

    @Test
    fun `qatar live clock and night mode disable sun and shadow below horizon`() {
        val qatarDay = SunCalculator.computeSolarPosition(
            latitudeDeg = 25.4197,
            longitudeDeg = 51.4547,
            month = 12,
            dayOfMonth = 4,
            hourDecimal = 11.5,
            utcOffsetHours = 3.0
        )
        assertTrue("Midday Qatar should have sun above horizon", qatarDay.isDaylight)
        assertTrue(qatarDay.shadowLengthScale > 0f)

        val qatarNight = SunCalculator.computeSolarPosition(
            latitudeDeg = 25.4197,
            longitudeDeg = 51.4547,
            month = 12,
            dayOfMonth = 4,
            hourDecimal = 21.0,
            utcOffsetHours = 3.0
        )
        assertFalse("Nighttime Qatar should not show sun or shadows", qatarNight.isDaylight)
        assertEquals(0f, qatarNight.shadowLengthScale, 0.0001f)

        val liveQatar = SunCalculator.resolveLiveTimeForLocation(
            latitudeDeg = 25.4197,
            longitudeDeg = 51.4547,
            locationLabel = "Umm Ebairiya, Qatar"
        )
        assertEquals("Asia/Qatar", liveQatar.timeZoneId)
        assertEquals(3.0, liveQatar.utcOffsetHours, 0.01)
    }

    @Test
    fun `github update parser and semantic version comparison work accurately`() {
        assertEquals("alice" to "qhome-plants", GitHubUpdateRepository.parseOwnerRepo("alice/qhome-plants"))
        assertEquals("alice" to "qhome-plants", GitHubUpdateRepository.parseOwnerRepo("https://github.com/alice/qhome-plants.git"))
        assertEquals("alice" to "qhome-plants", GitHubUpdateRepository.parseOwnerRepo("https://github.com/alice/qhome-plants/releases"))
        assertEquals(null, GitHubUpdateRepository.parseOwnerRepo("not-a-repo"))

        assertTrue(GitHubUpdateRepository.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(GitHubUpdateRepository.isNewerVersion("v1.1.0.1", "1.1.0"))
        assertTrue(GitHubUpdateRepository.isNewerVersion("v1.1.0.12", "1.1.0.5"))
        assertTrue(GitHubUpdateRepository.isNewerVersion("v1.2.0", "1.1.0.12"))
        assertTrue(GitHubUpdateRepository.isNewerVersion("rayflora-v1.2.0", "1.1.0"))
        assertTrue(GitHubUpdateRepository.isNewerVersion("v1.10.0", "1.2.0"))
        assertTrue(GitHubUpdateRepository.isNewerVersion("2.0", "1.9.9"))
        assertFalse(GitHubUpdateRepository.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(GitHubUpdateRepository.isNewerVersion("v1.1.0.5", "1.1.0.5"))
        assertFalse(GitHubUpdateRepository.isNewerVersion("v1.0.5", "1.1.0"))

        val newerRelease = com.example.data.remote.GitHubReleaseInfo(
            repoSlug = "assinohydro-cyber/RayFlora",
            latestVersionTag = "v1.2.0",
            latestVersionClean = "1.2.0",
            releaseTitle = "RayFlora v1.2.0",
            releaseNotes = "Bug fixes",
            releasePageUrl = "https://github.com/assinohydro-cyber/RayFlora/releases/tag/v1.2.0",
            apkDownloadUrl = "https://github.com/assinohydro-cyber/RayFlora/releases/download/v1.2.0/RayFlora.apk",
            publishedDate = "2026-12-09",
            isNewerThanCurrent = true
        )
        assertTrue(GitHubUpdateRepository.shouldAutoPushUpdate(newerRelease, dismissedTag = "", autoDownloadEnabled = true))
        assertFalse(GitHubUpdateRepository.shouldAutoPushUpdate(newerRelease, dismissedTag = "v1.2.0", autoDownloadEnabled = true))
        assertFalse(GitHubUpdateRepository.shouldAutoPushUpdate(newerRelease, dismissedTag = "", autoDownloadEnabled = false))
        assertFalse(GitHubUpdateRepository.shouldAutoPushUpdate(newerRelease.copy(apkDownloadUrl = null), dismissedTag = "", autoDownloadEnabled = true))
    }

    @Test
    fun `mobile light sensor reading evaluates plant suitability directly even indoors at night`() {
        val monsteraPot = PotEntity(
            id = "m1",
            label = "Living Room Monstera",
            lifecycleStage = PotLifecycleStage.PLANTED.name,
            speciesId = "monstera", // Bright Indirect: 6,500..22,000 lux
            posX = 300f,
            posY = 300f,
            isOutdoor = false
        )

        // Evening hour (21:00) under a 9,000 lux bright lamp -> should still be good light!
        val goodSensorAnalysis = SunCalculator.analyzeSpot(
            x = 300f, y = 300f,
            selectedPot = monsteraPot,
            rooms = emptyList(),
            walls = emptyList(),
            latitudeDeg = 25.4197, longitudeDeg = 51.4547,
            month = 12, dayOfMonth = 4, hourDecimal = 21.0,
            sensorLux = 9_000f
        )
        assertTrue(goodSensorAnalysis.isSensorDriven)
        assertEquals(9_000, goodSensorAnalysis.estimatedLux)
        assertEquals(SuitabilityRating.BRIGHT_INDIRECT, goodSensorAnalysis.rating)
        assertTrue(goodSensorAnalysis.summary.contains("Monstera"))

        // Midday outdoors/window model would be high, but live sensor measures dark room (250 lux) -> too dark!
        val dimSensorAnalysis = SunCalculator.analyzeSpot(
            x = 300f, y = 300f,
            selectedPot = monsteraPot,
            rooms = emptyList(),
            walls = emptyList(),
            latitudeDeg = 25.4197, longitudeDeg = 51.4547,
            month = 6, dayOfMonth = 21, hourDecimal = 12.2,
            sensorLux = 250f
        )
        assertTrue(dimSensorAnalysis.isSensorDriven)
        assertEquals(250, dimSensorAnalysis.estimatedLux)
        assertEquals(SuitabilityRating.TOO_MUCH_SHADE, dimSensorAnalysis.rating)
    }
}
