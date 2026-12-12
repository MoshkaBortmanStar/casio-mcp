package bortman.co.casiomcp

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import java.nio.file.Files
import java.nio.file.Path

@SpringBootApplication
@ConfigurationPropertiesScan
class CasioMcpApplication

fun main(args: Array<String>) {
    val dbPath = resolveDatabasePath(args)
    Path.of(dbPath).toAbsolutePath().normalize().parent?.let(Files::createDirectories)
    runApplication<CasioMcpApplication>(*args)
}

internal fun resolveDatabasePath(args: Array<String>): String =
    args.firstNotNullOfOrNull { arg ->
        arg.removePrefix("--casiomcp.db.path=").takeIf { it != arg }
    }
        ?: System.getProperty("casiomcp.db.path")?.takeIf { it.isNotBlank() }
        ?: System.getenv("CASIOMCP_DB_PATH")?.takeIf { it.isNotBlank() }
        ?: "./data/casio.db"
