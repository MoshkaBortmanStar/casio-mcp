package bortman.co.casiomcp.repository

import bortman.co.casiomcp.entity.SyncDumpEntity
import org.springframework.data.jpa.repository.JpaRepository

interface SyncDumpRepository : JpaRepository<SyncDumpEntity, Long> {
    fun existsByDumpSha256(dumpSha256: String): Boolean

    fun findFirstByOrderByIdDesc(): SyncDumpEntity?
}
