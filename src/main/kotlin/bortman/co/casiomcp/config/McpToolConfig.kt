package bortman.co.casiomcp.config

import bortman.co.casiomcp.mcp.CasioHealthMcpToolService
import org.springframework.ai.tool.ToolCallbackProvider
import org.springframework.ai.tool.method.MethodToolCallbackProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class McpToolConfig {

    @Bean
    fun casioHealthToolCallbackProvider(
        casioHealthMcpToolService: CasioHealthMcpToolService,
    ): ToolCallbackProvider =
        MethodToolCallbackProvider.builder()
            .toolObjects(casioHealthMcpToolService)
            .build()
}
