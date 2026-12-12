package bortman.co.casiomcp.repository

import bortman.co.casiomcp.entity.NightlyRecoveryEntity
import org.springframework.data.jpa.repository.JpaRepository

interface NightlyRecoveryRepository : JpaRepository<NightlyRecoveryEntity, String> {
    fun findByReportDateBetweenOrderByReportDateAsc(
        fromDate: String,
        toDate: String,
    ): List<NightlyRecoveryEntity>

    fun findFirstByOrderByReportDateDesc(): NightlyRecoveryEntity?
}
