package bortman.co.casiomcp.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "sync_dumps")
class SyncDumpEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "dump_sha256", nullable = false, unique = true)
    var dumpSha256: String,

    @Column(name = "report_date", nullable = false)
    var reportDate: String,

    @Column(name = "captured_at", nullable = false)
    var capturedAt: String,

    @Column(name = "timezone_offset_minutes", nullable = false)
    var timezoneOffsetMinutes: Int,

    @Column(name = "watch_model", nullable = false)
    var watchModel: String,

    @Column(name = "raw_size_bytes", nullable = false)
    var rawSizeBytes: Int,

    @Column(name = "raw_payload", columnDefinition = "BLOB")
    var rawPayload: ByteArray? = null,

    @Column(name = "received_at", nullable = false)
    var receivedAt: String,
)
