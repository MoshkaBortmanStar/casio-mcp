package bortman.co.casiomcp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.file.Files
import java.nio.file.Path

@SpringBootTest
class CasioMcpApplicationTests {

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    @Test
    fun contextLoadsWithSqlitePragmasAndFlywayTables() {
        val journalMode = jdbcClient.sql("PRAGMA journal_mode").query(String::class.java).single()
        val synchronous = jdbcClient.sql("PRAGMA synchronous").query(Int::class.java).single()
        val foreignKeys = jdbcClient.sql("PRAGMA foreign_keys").query(Int::class.java).single()
        val busyTimeout = jdbcClient.sql("PRAGMA busy_timeout").query(Int::class.java).single()

        assertEquals("wal", journalMode.lowercase())
        assertEquals(1, synchronous)
        assertEquals(1, foreignKeys)
        assertEquals(5000, busyTimeout)

        val tables = jdbcClient.sql(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'flyway_schema_history' ORDER BY name",
        ).query(String::class.java).list()

        assertEquals(
            listOf(
                "daily_activity",
                "heart_rate_samples",
                "nightly_recovery",
                "sleep_sessions",
                "sync_dumps",
                "workout_sessions",
            ),
            tables,
        )
    }

    companion object {
        @TempDir
        @JvmStatic
        lateinit var tempDatabaseDirectory: Path

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            val dbFile = tempDatabaseDirectory.resolve("nested/casio-context-test.db")
            Files.createDirectories(dbFile.parent)
            registry.add("casiomcp.db.path") { dbFile.toString() }
            registry.add("casiomcp.auth.token-sha256") {
                LifelogTestFixtures.VALID_PHONE_TOKEN_SHA256
            }
        }
    }
}
