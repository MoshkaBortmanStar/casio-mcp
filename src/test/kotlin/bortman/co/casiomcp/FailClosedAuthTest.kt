package bortman.co.casiomcp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FailClosedAuthTest {

    @LocalServerPort
    private var serverPort: Int = 0

    private val httpClient: HttpClient = HttpClient.newHttpClient()

    @Test
    fun protectedApiFailsClosedWhenTokenSha256IsUnconfiguredWhileHealthStaysOpen() {
        val healthResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/api/v1/health"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(200, healthResponse.statusCode())

        val protectedResponse = httpClient.send(
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:$serverPort/casio/api/v1/days/${LifelogTestFixtures.PRIMARY_REPORT_DATE}"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${LifelogTestFixtures.VALID_PHONE_BEARER_TOKEN}")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        assertEquals(503, protectedResponse.statusCode())
    }

    companion object {
        @TempDir
        @JvmStatic
        lateinit var tempDatabaseDirectory: Path

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            registry.add("casiomcp.db.path") {
                tempDatabaseDirectory.resolve("casio-fail-closed-test.db").toString()
            }
            registry.add("casiomcp.auth.token-sha256") { "" }
        }
    }
}
