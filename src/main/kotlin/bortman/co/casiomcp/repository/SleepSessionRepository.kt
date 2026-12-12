package bortman.co.casiomcp.repository

import bortman.co.casiomcp.entity.SleepSessionEntity
import org.springframework.data.jpa.repository.JpaRepository

interface SleepSessionRepository : JpaRepository<SleepSessionEntity, String> {
    fun findByReportDateBetweenOrderByReportDateAsc(
        fromDate: String,
        toDate: String,
    ): List<SleepSessionEntity>

    fun findFirstByOrderByReportDateDesc(): SleepSessionEntity?
}
