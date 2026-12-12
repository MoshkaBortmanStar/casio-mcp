package bortman.co.casiomcp.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "casiomcp")
data class CasioMcpProperties(
    val db: DbProperties = DbProperties(),
    val auth: AuthProperties = AuthProperties(),
) {
    data class DbProperties(
        val path: String = "./data/casio.db",
    )

    data class AuthProperties(
        val tokenSha256: String = "",
        val protectMcp: Boolean = false,
    )
}
