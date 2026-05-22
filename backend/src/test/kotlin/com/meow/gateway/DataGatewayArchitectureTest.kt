package com.meow.gateway

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension

class DataGatewayArchitectureTest {

    private val projectRoot: Path = Path.of("src/main/kotlin/com/meow")

    @Test
    fun servicePackageShouldNotImportMapperOrGatewayRepository() {
        val serviceFiles = findFiles("auth/service")
        assertImportsNotContaining(serviceFiles, ".mapper")
        assertImportsNotContaining(serviceFiles, ".gateway.repository")
    }

    @Test
    fun controllerPackageShouldNotImportMapperOrGatewayRepository() {
        val controllerFiles = findFiles("auth/controller")
        assertImportsNotContaining(controllerFiles, ".mapper")
        assertImportsNotContaining(controllerFiles, ".gateway.repository")
    }

    @Test
    fun queryPackageShouldNotDependOnTransactionPackage() {
        val queryFiles = findFiles("gateway/query")
        assertImportsNotContaining(queryFiles, ".gateway.transaction")
    }

    @Test
    fun transactionPackageShouldNotDependOnOssOrMediaClient() {
        val transactionFiles = findFiles("gateway/transaction")
        assertImportsNotContaining(transactionFiles, ".oss.client")
        assertImportsNotContaining(transactionFiles, ".media.client")
    }

    private fun findFiles(relativeDir: String): List<Path> {
        val root = projectRoot.resolve(relativeDir)
        if (!Files.exists(root)) {
            return emptyList()
        }
        return Files.walk(root).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.extension == "kt" }.toList()
        }
    }

    private fun assertImportsNotContaining(files: List<Path>, forbiddenFragment: String) {
        files.forEach { path ->
            val lines = Files.readAllLines(path)
            val forbidden = lines.firstOrNull { line ->
                val trimmed = line.trim()
                trimmed.startsWith("import ") && trimmed.contains(forbiddenFragment)
            }
            assertThat(forbidden)
                .withFailMessage("Forbidden import '%s' found in %s", forbiddenFragment, path)
                .isNull()
        }
    }
}
