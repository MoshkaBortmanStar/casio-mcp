package bortman.co.casiomcp

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class CasioMcpApplication

fun main(args: Array<String>) {
    runApplication<CasioMcpApplication>(*args)
}
