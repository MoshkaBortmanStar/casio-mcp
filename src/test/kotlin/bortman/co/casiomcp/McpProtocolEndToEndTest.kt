package bortman.co.casiomcp

import bortman.co.casiomcp.dto.WorkoutBatchSyncRequest
import bortman.co.casiomcp.service.LifelogIngestionService
import bortman.co.casiomcp.service.WorkoutIngestionService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpProtocolEndToEndTest {

    @LocalServerPort
    private var serverPort: Int = 0

    @Autowired
    private lateinit var ingestionService: LifelogIngestionService

    @Autowired
    private lateinit var workoutIngestionService: WorkoutIngestionService

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private val httpClient: HttpClient = HttpClient.newHttpClient()

    @Test
    fun streamableHttpHandshakeListsAndInvokesAllSevenHealthAndWorkoutTools() {
        ingestionService.ingest(LifelogTestFixtures.MORNING_SLEEP_AND_RECOVERY_PAYLOAD)
        ingestionService.ingest(LifelogTestFixtures.EVENING_ACTIVITY_UPDATE_PAYLOAD)
        ingestionService.ingest(LifelogTestFixtures.SECONDARY_DAY_FULL_PAYLOAD)
        workoutIngestionService.syncWorkouts(
            WorkoutBatchSyncRequest(
                workouts = listOf(
                    WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_REQUEST,
                    WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_REQUEST,
                ),
            ),
        )
        val initializePayload = """
            {
              "jsonrpc": "2.0",
              "id": 1,
              "method": "initialize",
              "params": {
                "protocolVersion": "2025-03-26",
                "capabilities": {},
                "clientInfo": {
                  "name": "casio-mcp-integration-test",
                  "version": "1.0.0"
                }
              }
            }
        """.trimIndent()

        val initResponse = postMcpJsonRpc(initializePayload, sessionId = null)
        assertEquals(200, initResponse.statusCode())
        val sessionId = initResponse.headers().firstValue("Mcp-Session-Id").orElse(null)
        assertNotNull(sessionId, "Expected Mcp-Session-Id header from /casio/mcp initialize response")

        val initJson = parseMcpJsonRpcBody(initResponse.body())
        assertEquals("casio-mcp", initJson.path("result").path("serverInfo").path("name").asString())
        assertEquals("1.0.0", initJson.path("result").path("serverInfo").path("version").asString())

        val initializedNotification = """
            {
              "jsonrpc": "2.0",
              "method": "notifications/initialized"
            }
        """.trimIndent()
        val notificationResponse = postMcpJsonRpc(initializedNotification, sessionId = sessionId)
        assertTrue(
            notificationResponse.statusCode() in listOf(200, 202),
            "Expected 200 or 202 for notifications/initialized, got ${notificationResponse.statusCode()}",
        )

        val toolsListResponse = postMcpJsonRpc(
            """{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}""",
            sessionId = sessionId,
        )
        assertEquals(200, toolsListResponse.statusCode())
        val toolsListJson = parseMcpJsonRpcBody(toolsListResponse.body())
        val toolsArray = toolsListJson.path("result").path("tools")
        val toolNames = (0 until toolsArray.size()).map { toolsArray[it].path("name").asString() }.toSet()
        assertEquals(
            setOf(
                "get_daily_health_summary",
                "get_health_trends",
                "get_sleep_and_recovery",
                "get_heart_rate_timeline",
                "get_sync_status",
                "get_workouts",
                "get_workout_details",
            ),
            toolNames,
        )
        for (toolNode in toolsArray) {
            assertTrue(toolNode.path("description").asString().isNotBlank())
            assertTrue(toolNode.path("inputSchema").isObject)
        }

        // 1. get_daily_health_summary (default latest date)
        val dailyPayload = callToolAndParseResult(
            sessionId = sessionId!!,
            requestId = 3,
            toolName = "get_daily_health_summary",
            argumentsJson = "{}",
        )
        assertEquals(LifelogTestFixtures.SECONDARY_REPORT_DATE, dailyPayload.path("reportDate").asString())
        assertEquals(11450, dailyPayload.path("steps").asInt())
        assertEquals(88, dailyPayload.path("sleep").path("sleepScore").asInt())
        assertEquals(1, dailyPayload.path("workouts").size())
        assertEquals(
            WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_UID,
            dailyPayload.path("workouts")[0].path("workoutUid").asString(),
        )

        // 2. get_health_trends (multi-day range assembled via kotlinx.coroutines)
        val trendsPayload = callToolAndParseResult(
            sessionId = sessionId,
            requestId = 4,
            toolName = "get_health_trends",
            argumentsJson = """{"fromDate":"${LifelogTestFixtures.PRIMARY_REPORT_DATE}","toDate":"${LifelogTestFixtures.SECONDARY_REPORT_DATE}"}""",
        )
        assertEquals(2, trendsPayload.path("daysCount").asInt())
        assertEquals(10650.0, trendsPayload.path("averages").path("avgSteps").asDouble())
        assertEquals(72.0, trendsPayload.path("averages").path("avgHrvRmssdMs").asDouble())
        assertEquals(86.0, trendsPayload.path("averages").path("avgSleepScore").asDouble())

        // 3. get_sleep_and_recovery (explicit primary date where evening sync kept morning sleep/recovery)
        val sleepRecoveryPayload = callToolAndParseResult(
            sessionId = sessionId,
            requestId = 5,
            toolName = "get_sleep_and_recovery",
            argumentsJson = """{"date":"${LifelogTestFixtures.PRIMARY_REPORT_DATE}"}""",
        )
        assertEquals(LifelogTestFixtures.PRIMARY_REPORT_DATE, sleepRecoveryPayload.path("reportDate").asString())
        assertEquals(450, sleepRecoveryPayload.path("sleep").path("durationMinutes").asInt())
        assertEquals(5, sleepRecoveryPayload.path("sleep").path("segments").size())
        assertEquals(68, sleepRecoveryPayload.path("recovery").path("hrvRmssdMs").asInt())
        assertEquals(4.2, sleepRecoveryPayload.path("recovery").path("ansCharge").asDouble())

        // 4. get_heart_rate_timeline (15-min bucketing)
        val hrTimelinePayload = callToolAndParseResult(
            sessionId = sessionId,
            requestId = 6,
            toolName = "get_heart_rate_timeline",
            argumentsJson = """{"date":"${LifelogTestFixtures.PRIMARY_REPORT_DATE}","bucketMinutes":15}""",
        )
        assertEquals(LifelogTestFixtures.PRIMARY_REPORT_DATE, hrTimelinePayload.path("reportDate").asString())
        assertEquals(15, hrTimelinePayload.path("bucketMinutes").asInt())
        assertEquals(7, hrTimelinePayload.path("totalSamples").asInt())
        val buckets = hrTimelinePayload.path("buckets")
        assertEquals(4, buckets.size())
        assertEquals("${LifelogTestFixtures.PRIMARY_REPORT_DATE}T07:00", buckets[0].path("windowStart").asString())
        assertEquals(56, buckets[0].path("minBpm").asInt())
        assertEquals(68, buckets[0].path("maxBpm").asInt())
        assertEquals(3, buckets[0].path("sampleCount").asInt())

        // 5. get_sync_status
        val syncStatusPayload = callToolAndParseResult(
            sessionId = sessionId,
            requestId = 7,
            toolName = "get_sync_status",
            argumentsJson = "{}",
        )
        assertEquals(2, syncStatusPayload.path("totalStoredDays").asInt())
        assertEquals(LifelogTestFixtures.PRIMARY_REPORT_DATE, syncStatusPayload.path("earliestDate").asString())
        assertEquals(LifelogTestFixtures.SECONDARY_REPORT_DATE, syncStatusPayload.path("latestDate").asString())
        assertEquals(LifelogTestFixtures.WATCH_MODEL_DW_H5600, syncStatusPayload.path("watchModel").asString())
        val missingDatesNode = syncStatusPayload.path("missingDatesLast7Days")
        val missingDates = (0 until missingDatesNode.size()).map { missingDatesNode[it].asString() }
        assertTrue(LifelogTestFixtures.MISSING_REPORT_DATE in missingDates)
        assertEquals(5, missingDates.size)

        // 6. get_workouts (default latest 20, plus sportType filter)
        val allWorkoutsPayload = callToolAndParseResult(
            sessionId = sessionId,
            requestId = 8,
            toolName = "get_workouts",
            argumentsJson = "{}",
        )
        assertEquals(2, allWorkoutsPayload.size())
        assertEquals(
            WorkoutTestFixtures.EVENING_5K_RUNNING_WORKOUT_UID,
            allWorkoutsPayload[0].path("workoutUid").asString(),
        )
        assertEquals("RUNNING", allWorkoutsPayload[0].path("sportType").asString())
        assertEquals(5, allWorkoutsPayload[0].path("lapCount").asInt())
        assertEquals(
            WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID,
            allWorkoutsPayload[1].path("workoutUid").asString(),
        )
        assertEquals("GYM_WORKOUT", allWorkoutsPayload[1].path("sportType").asString())

        val gymOnlyPayload = callToolAndParseResult(
            sessionId = sessionId,
            requestId = 9,
            toolName = "get_workouts",
            argumentsJson = """{"fromDate":"${LifelogTestFixtures.PRIMARY_REPORT_DATE}","toDate":"${LifelogTestFixtures.SECONDARY_REPORT_DATE}","sportType":"GYM_WORKOUT"}""",
        )
        assertEquals(1, gymOnlyPayload.size())
        assertEquals(
            WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID,
            gymOnlyPayload[0].path("workoutUid").asString(),
        )

        // 7. get_workout_details (default 30s HR bucketing + laps + 5 HR zones)
        val workoutDetailPayload = callToolAndParseResult(
            sessionId = sessionId,
            requestId = 10,
            toolName = "get_workout_details",
            argumentsJson = """{"workoutUid":"${WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID}"}""",
        )
        assertEquals(
            WorkoutTestFixtures.GYM_BENCH_PRESS_WORKOUT_UID,
            workoutDetailPayload.path("workoutUid").asString(),
        )
        assertEquals(30, workoutDetailPayload.path("hrBucketSeconds").asInt())
        assertEquals(7, workoutDetailPayload.path("hrSampleCount").asInt())
        assertEquals(5, workoutDetailPayload.path("hrZones").size())
        assertEquals(4, workoutDetailPayload.path("laps").size())
        assertEquals(3, workoutDetailPayload.path("hrCurve").size())
        assertEquals(90, workoutDetailPayload.path("hrCurve")[0].path("minBpm").asInt())
        assertEquals(114, workoutDetailPayload.path("hrCurve")[0].path("maxBpm").asInt())
        assertEquals(52, workoutDetailPayload.path("carbsPct").asInt())
        assertEquals(43, workoutDetailPayload.path("fatPct").asInt())
        assertEquals(5, workoutDetailPayload.path("proteinPct").asInt())
    }

    private fun callToolAndParseResult(
        sessionId: String,
        requestId: Int,
        toolName: String,
        argumentsJson: String,
    ): JsonNode {
        val body = """
            {
              "jsonrpc": "2.0",
              "id": $requestId,
              "method": "tools/call",
              "params": {
                "name": "$toolName",
                "arguments": $argumentsJson
              }
            }
        """.trimIndent()
        val response = postMcpJsonRpc(body, sessionId = sessionId)
        assertEquals(200, response.statusCode(), "Expected 200 for tools/call $toolName, body=${response.body()}")
        val rpcJson = parseMcpJsonRpcBody(response.body())
        val resultNode = rpcJson.path("result")
        assertFalse(resultNode.path("isError").asBoolean(false), "Tool $toolName returned error: $resultNode")

        val structured = resultNode.path("structuredContent")
        if (!structured.isMissingNode && !structured.isNull && structured.isObject) {
            return structured
        }
        val textContent = resultNode.path("content").firstOrNull()?.path("text")?.asString()
        assertNotNull(textContent, "Expected text content from tool $toolName: $resultNode")
        return objectMapper.readTree(textContent)
    }

    private fun postMcpJsonRpc(payload: String, sessionId: String?): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/mcp"))
            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
            .POST(HttpRequest.BodyPublishers.ofString(payload))
        if (sessionId != null) {
            builder.header("Mcp-Session-Id", sessionId)
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun parseMcpJsonRpcBody(rawBody: String): JsonNode {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("{")) {
            return objectMapper.readTree(trimmed)
        }
        val sseDataLine = trimmed.lineSequence()
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .firstOrNull { it.startsWith("{") }
            ?: error("Could not extract JSON-RPC payload from response: $rawBody")
        return objectMapper.readTree(sseDataLine)
    }

    companion object {
        @TempDir
        @JvmStatic
        lateinit var tempDatabaseDirectory: Path

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            registry.add("casiomcp.db.path") {
                tempDatabaseDirectory.resolve("casio-mcp-e2e-test.db").toString()
            }
            registry.add("casiomcp.auth.token-sha256") {
                LifelogTestFixtures.VALID_PHONE_TOKEN_SHA256
            }
            registry.add("casiomcp.auth.protect-mcp") { "false" }
        }
    }
}
