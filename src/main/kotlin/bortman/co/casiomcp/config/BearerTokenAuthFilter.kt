package bortman.co.casiomcp.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
class BearerTokenAuthFilter(
    private val properties: CasioMcpProperties,
) : OncePerRequestFilter() {

    private val expectedDigestBytes: ByteArray? = parseSha256Hex(properties.auth.tokenSha256)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        if (!requiresAuthentication(request)) {
            filterChain.doFilter(request, response)
            return
        }

        val expectedBytes = expectedDigestBytes
        if (expectedBytes == null) {
            writeErrorResponse(
                response = response,
                status = HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                error = "service_unavailable",
                message = "Bearer token authentication is not configured",
            )
            return
        }

        val bearerToken = extractBearerToken(request)
        if (bearerToken == null || !matchesTokenDigest(bearerToken, expectedBytes)) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
            writeErrorResponse(
                response = response,
                status = HttpServletResponse.SC_UNAUTHORIZED,
                error = "unauthorized",
                message = "Missing or invalid Bearer token",
            )
            return
        }

        filterChain.doFilter(request, response)
    }

    private fun requiresAuthentication(request: HttpServletRequest): Boolean {
        val path = request.requestURI
        return when {
            request.method.equals("GET", ignoreCase = true) && path == PUBLIC_HEALTH_PATH -> false
            path == API_ROOT || path.startsWith(API_PREFIX) -> true
            properties.auth.protectMcp && (path == MCP_ENDPOINT || path.startsWith("$MCP_ENDPOINT/")) -> true
            else -> false
        }
    }

    private fun extractBearerToken(request: HttpServletRequest): String? {
        val header = request.getHeader(HttpHeaders.AUTHORIZATION) ?: return null
        if (!header.startsWith(BEARER_PREFIX, ignoreCase = false)) {
            return null
        }
        val token = header.substring(BEARER_PREFIX.length).trim()
        return token.ifEmpty { null }
    }

    private fun matchesTokenDigest(token: String, expectedDigest: ByteArray): Boolean {
        val actualDigest = MessageDigest.getInstance("SHA-256")
            .digest(token.toByteArray(StandardCharsets.UTF_8))
        return MessageDigest.isEqual(actualDigest, expectedDigest)
    }

    private fun writeErrorResponse(
        response: HttpServletResponse,
        status: Int,
        error: String,
        message: String,
    ) {
        response.status = status
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = StandardCharsets.UTF_8.name()
        response.writer.write("""{"error":"$error","message":"$message"}""")
    }

    companion object {
        private const val PUBLIC_HEALTH_PATH = "/casio/api/v1/health"
        private const val API_ROOT = "/casio/api"
        private const val API_PREFIX = "/casio/api/"
        private const val MCP_ENDPOINT = "/casio/mcp"
        private const val BEARER_PREFIX = "Bearer "
        private val SHA256_HEX_REGEX = Regex("^[0-9a-fA-F]{64}$")

        internal fun parseSha256Hex(raw: String): ByteArray? {
            val trimmed = raw.trim()
            if (!SHA256_HEX_REGEX.matches(trimmed)) {
                return null
            }
            return ByteArray(32) { idx ->
                trimmed.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }
    }
}
