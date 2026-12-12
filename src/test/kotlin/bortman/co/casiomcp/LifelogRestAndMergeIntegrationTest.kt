package bortman.co.casiomcp

import bortman.co.casiomcp.dto.DailyHealthSummaryDto
import bortman.co.casiomcp.dto.HealthStatusDto
import bortman.co.casiomcp.dto.LifelogSyncResponse
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class LifelogRestAndMergeIntegrationTest {

    @LocalServerPort
    private var serverPort: Int = 0

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private val httpClient: HttpClient = HttpClient.newHttpClient()

    private fun baseUrl(path: String): URI = URI.create("http://127.0.0.1:$serverPort$path")

    @Test
    @Order(1)
    fun publicHealthEndpointRespondsWithoutBearerToken() {
        val response = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/health"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

        assertEquals(200, response.statusCode())
        val health = objectMapper.readValue<HealthStatusDto>(response.body())
        assertEquals("UP", health.status)
        assertEquals("OK", health.database)
        assertEquals(0, health.storedDays)
    }

    @Test
    @Order(2)
    fun apiEndpointsRejectMissingOrInvalidBearerTokenWith401() {
        val bodyJson = objectMapper.writeValueAsString(LifelogTestFixtures.MORNING_SLEEP_AND_RECOVERY_PAYLOAD)

        val missingAuthResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(401, missingAuthResponse.statusCode())

        val invalidAuthResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/days/${LifelogTestFixtures.PRIMARY_REPORT_DATE}"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.INVALID_PHONE_BEARER_TOKEN}")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(401, invalidAuthResponse.statusCode())
    }

    @Test
    @Order(3)
    fun morningSyncFollowedByEveningSyncPreservesSleepAndRecoveryAndMergesActivity() {
        val morningJson = objectMapper.writeValueAsString(LifelogTestFixtures.MORNING_SLEEP_AND_RECOVERY_PAYLOAD)
        val morningResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(morningJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

        assertEquals(200, morningResponse.statusCode())
        val morningSync = objectMapper.readValue<LifelogSyncResponse>(morningResponse.body())
        assertFalse(morningSync.deduplicated)
        assertEquals(1420, morningSync.steps)
        assertEquals(680, morningSync.caloriesKcal)
        assertEquals(4, morningSync.heartRateSamplesStored)
        assertTrue(morningSync.hasSleep)
        assertTrue(morningSync.hasRecovery)

        val eveningJson = objectMapper.writeValueAsString(LifelogTestFixtures.EVENING_ACTIVITY_UPDATE_PAYLOAD)
        val eveningResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(eveningJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

        assertEquals(200, eveningResponse.statusCode())
        val eveningSync = objectMapper.readValue<LifelogSyncResponse>(eveningResponse.body())
        assertFalse(eveningSync.deduplicated)
        assertEquals(9850, eveningSync.steps)
        assertEquals(2340, eveningSync.caloriesKcal)
        assertEquals(7, eveningSync.heartRateSamplesStored)
        assertTrue(eveningSync.hasSleep)
        assertTrue(eveningSync.hasRecovery)

        val dayResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/days/${LifelogTestFixtures.PRIMARY_REPORT_DATE}"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

        assertEquals(200, dayResponse.statusCode())
        val summary = objectMapper.readValue<DailyHealthSummaryDto>(dayResponse.body())
        assertEquals(9850, summary.steps)
        assertEquals(10000, summary.stepGoal)
        assertEquals(7420, summary.distanceMeters)
        assertEquals(2340, summary.caloriesKcal)
        assertEquals(690, summary.activeCaloriesKcal)
        assertEquals(52, summary.hrMinBpm)
        assertEquals(148, summary.hrMaxBpm)
        assertEquals(95, summary.hrAvgBpm)
        assertEquals(54, summary.restingHrBpm)
        assertEquals(67, summary.cardioLoad)
        assertEquals("PRODUCTIVE", summary.cardioLoadStatus)
        assertEquals(420, summary.hourlySteps[7])
        assertEquals(1520, summary.hourlySteps[17])
        assertEquals(7, summary.heartRateSampleCount)

        val sleep = summary.sleep
        assertNotNull(sleep)
        assertEquals(450, sleep!!.durationMinutes)
        assertEquals(84, sleep.sleepScore)
        assertEquals(98, sleep.deepMinutes)
        assertEquals(5, sleep.segments.size)

        val recovery = summary.recovery
        assertNotNull(recovery)
        assertEquals("GOOD", recovery!!.rechargeStatus)
        assertEquals(78, recovery.rechargeScore)
        assertEquals(4.2, recovery.ansCharge)
        assertEquals(68, recovery.hrvRmssdMs)
        assertEquals(53, recovery.hrAvgSleepBpm)
    }

    @Test
    @Order(4)
    fun duplicatePayloadIsDeduplicatedBySha256() {
        val duplicateEveningJson = objectMapper.writeValueAsString(LifelogTestFixtures.EVENING_ACTIVITY_UPDATE_PAYLOAD)
        val duplicateResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(duplicateEveningJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

        assertEquals(200, duplicateResponse.statusCode())
        val syncResult = objectMapper.readValue<LifelogSyncResponse>(duplicateResponse.body())
        assertTrue(syncResult.deduplicated)
        assertEquals(9850, syncResult.steps)
        assertTrue(syncResult.hasSleep)
        assertTrue(syncResult.hasRecovery)

        val secondaryJson = objectMapper.writeValueAsString(LifelogTestFixtures.SECONDARY_DAY_FULL_PAYLOAD)
        val firstCanonicalResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(secondaryJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(200, firstCanonicalResponse.statusCode())
        assertFalse(objectMapper.readValue<LifelogSyncResponse>(firstCanonicalResponse.body()).deduplicated)

        val secondCanonicalResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/sync/lifelog"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(secondaryJson))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(200, secondCanonicalResponse.statusCode())
        assertTrue(objectMapper.readValue<LifelogSyncResponse>(secondCanonicalResponse.body()).deduplicated)
    }

    @Test
    @Order(5)
    fun unknownDateReturns404AndHealthReflectsStoredDays() {
        val missingDayResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/days/${LifelogTestFixtures.UNKNOWN_REPORT_DATE}"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(404, missingDayResponse.statusCode())

        val healthResponse = httpClient.send(
            HttpRequest.newBuilder(baseUrl("/casio/api/v1/health"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(200, healthResponse.statusCode())
        val health = objectMapper.readValue<HealthStatusDto>(healthResponse.body())
        assertEquals(2, health.storedDays)
        assertNotNull(health.lastSyncAt)
    }

    companion object {
        @TempDir
        @JvmStatic
        lateinit var tempDatabaseDirectory: Path

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            registry.add("casiomcp.db.path") {
                tempDatabaseDirectory.resolve("casio-rest-merge-test.db").toString()
            }
            registry.add("casiomcp.auth.token-sha256") {
                LifelogTestFixtures.VALID_PHONE_TOKEN_SHA256
            }
        }
    }
}
