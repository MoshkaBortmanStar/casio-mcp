package bortman.co.casiomcp.controller

import bortman.co.casiomcp.dto.DailyHealthSummaryDto
import bortman.co.casiomcp.dto.HealthStatusDto
import bortman.co.casiomcp.dto.LifelogSyncRequest
import bortman.co.casiomcp.dto.LifelogSyncResponse
import bortman.co.casiomcp.service.LifelogAnalyticsService
import bortman.co.casiomcp.service.LifelogIngestionService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/casio/api/v1")
class LifelogController(
    private val ingestionService: LifelogIngestionService,
    private val analyticsService: LifelogAnalyticsService,
) {
    @GetMapping("/health")
    fun health(): HealthStatusDto = analyticsService.getHealthStatus()

    @PostMapping("/sync/lifelog")
    fun syncLifelog(@Valid @RequestBody request: LifelogSyncRequest): LifelogSyncResponse =
        ingestionService.ingest(request)

    @GetMapping("/days/{date}")
    fun getDailySummary(@PathVariable date: String): DailyHealthSummaryDto =
        analyticsService.getDailyHealthSummary(date)
            ?: throw NoSuchElementException("No lifelog data found for date $date")
}
