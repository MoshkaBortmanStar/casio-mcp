package bortman.co.casiomcp.repository

import bortman.co.casiomcp.entity.DailyActivityEntity
import org.springframework.data.jpa.repository.JpaRepository

interface DailyActivityRepository : JpaRepository<DailyActivityEntity, String> {
    fun findByReportDateBetweenOrderByReportDateAsc(
        fromDate: String,
        toDate: String,
    ): List<DailyActivityEntity>

    fun findFirstByOrderByReportDateAsc(): DailyActivityEntity?

    fun findFirstByOrderByReportDateDesc(): DailyActivityEntity?
}
