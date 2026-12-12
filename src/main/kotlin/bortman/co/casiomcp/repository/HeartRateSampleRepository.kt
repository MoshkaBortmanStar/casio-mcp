package bortman.co.casiomcp.repository

import bortman.co.casiomcp.entity.HeartRateSampleEntity
import bortman.co.casiomcp.entity.HeartRateSampleId
import org.springframework.data.jpa.repository.JpaRepository

interface HeartRateSampleRepository : JpaRepository<HeartRateSampleEntity, HeartRateSampleId> {
    fun findByIdReportDateOrderByIdSampleTimeAsc(reportDate: String): List<HeartRateSampleEntity>

    fun countByIdReportDate(reportDate: String): Int
}
