package bortman.co.casiomcp.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.sqlite.SQLiteConfig
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import javax.sql.DataSource

@Configuration
class SqliteDataSourceConfiguration {

    @Bean
    fun dataSource(properties: CasioMcpProperties): DataSource {
        val dbPath = Path.of(properties.db.path).toAbsolutePath().normalize()
        dbPath.parent?.let { parent ->
            Files.createDirectories(parent)
        }

        val sqliteConfig = SQLiteConfig().apply {
            setJournalMode(SQLiteConfig.JournalMode.WAL)
            setSynchronous(SQLiteConfig.SynchronousMode.NORMAL)
            enforceForeignKeys(true)
            setBusyTimeout(5000)
        }

        val hikariConfig = HikariConfig().apply {
            poolName = "casio-mcp-sqlite"
            driverClassName = "org.sqlite.JDBC"
            jdbcUrl = "jdbc:sqlite:$dbPath"
            maximumPoolSize = 1
            dataSourceProperties = sqliteConfig.toProperties()
        }

        return HikariDataSource(hikariConfig)
    }

    @Bean(destroyMethod = "close")
    fun analyticsCoroutineDispatcher(): ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()
}
