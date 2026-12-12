package bortman.co.casiomcp.persistence

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

data class SyncDumpRecord(
    val dumpSha256: String,
    val reportDate: String,
    val capturedAt: String,
    val timezoneOffsetMinutes: Int,
    val watchModel: String,
    val rawSizeBytes: Int,
    val rawPayload: ByteArray?,
    val receivedAt: String,
)

data class LatestSyncMetadata(
    val receivedAt: String,
    val watchModel: String,
)

@Repository
class SyncDumpRepository(
    private val jdbcClient: JdbcClient,
) {
    fun existsBySha256(dumpSha256: String): Boolean =
        jdbcClient.sql("SELECT COUNT(1) FROM sync_dumps WHERE dump_sha256 = :sha")
            .param("sha", dumpSha256)
            .query(Int::class.java)
            .single() > 0

    fun insert(record: SyncDumpRecord) {
        jdbcClient.sql(
            """
            INSERT INTO sync_dumps (
                dump_sha256,
                report_date,
                captured_at,
                timezone_offset_minutes,
                watch_model,
                raw_size_bytes,
                raw_payload,
                received_at
            ) VALUES (
                :dumpSha256,
                :reportDate,
                :capturedAt,
                :timezoneOffsetMinutes,
                :watchModel,
                :rawSizeBytes,
                :rawPayload,
                :receivedAt
            )
            """.trimIndent(),
        )
            .param("dumpSha256", record.dumpSha256)
            .param("reportDate", record.reportDate)
            .param("capturedAt", record.capturedAt)
            .param("timezoneOffsetMinutes", record.timezoneOffsetMinutes)
            .param("watchModel", record.watchModel)
            .param("rawSizeBytes", record.rawSizeBytes)
            .param("rawPayload", record.rawPayload)
            .param("receivedAt", record.receivedAt)
            .update()
    }

    fun findLatestSyncMetadata(): LatestSyncMetadata? =
        jdbcClient.sql(
            """
            SELECT received_at, watch_model
            FROM sync_dumps
            ORDER BY id DESC
            LIMIT 1
            """.trimIndent(),
        )
            .query { rs, _ ->
                LatestSyncMetadata(
                    receivedAt = rs.getString("received_at"),
                    watchModel = rs.getString("watch_model"),
                )
            }
            .optional()
            .orElse(null)

    fun pingDatabase(): Boolean =
        jdbcClient.sql("SELECT 1")
            .query(Int::class.java)
            .single() == 1
}
