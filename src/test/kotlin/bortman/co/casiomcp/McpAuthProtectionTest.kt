package bortman.co.casiomcp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpAuthProtectionTest {

    @LocalServerPort
    private var serverPort: Int = 0

    private val httpClient: HttpClient = HttpClient.newHttpClient()

    private val initializeRequestBody = """
        {
          "jsonrpc": "2.0",
          "id": 1,
          "method": "initialize",
          "params": {
            "protocolVersion": "2025-03-26",
            "capabilities": {},
            "clientInfo": {
              "name": "casio-mcp-auth-test",
              "version": "1.0.0"
            }
          }
        }
    """.trimIndent()

    @Test
    fun mcpEndpointRequiresValidBearerTokenWhenProtectMcpIsEnabled() {
        val unauthenticatedResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/mcp"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(initializeRequestBody))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(401, unauthenticatedResponse.statusCode())

        val wrongTokenResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/mcp"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.INVALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(initializeRequestBody))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(401, wrongTokenResponse.statusCode())

        val validTokenResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/mcp"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(initializeRequestBody))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(200, validTokenResponse.statusCode())
    }

    companion object {
        @TempDir
        @JvmStatic
        lateinit var tempDatabaseDirectory: Path

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            registry.add("casiomcp.db.path") {
                tempDatabaseDirectory.resolve("casio-mcp-auth-test.db").toString()
            }
            registry.add("casiomcp.auth.token-sha256") {
                LifelogTestFixtures.VALID_PHONE_TOKEN_SHA256
            }
            registry.add("casiomcp.auth.protect-mcp") { "true" }
        }
    }
}
