package com.meow.gateway

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString

class DataGatewayArchitectureTest {

    private val packageRoot: Path = resolvePackageRoot()
    private val ignoredServiceSegments = listOf("/oss/service/")

    @Test
    fun servicePackagesShouldNotImportMapperRepositoryJdbcOrDataSource() {
        val serviceFiles = findKotlinFilesContainingSegment("/service/")
            .filterNot { path -> ignoredServiceSegments.any { segment -> path.invariantSeparatorsPathString.contains(segment) } }
        assertThat(serviceFiles).isNotEmpty
        assertForbiddenImports(serviceFiles, ".mapper")
        assertForbiddenImports(serviceFiles, ".gateway.repository")
        assertForbiddenImports(serviceFiles, "org.springframework.jdbc.core.JdbcTemplate")
        assertForbiddenImports(serviceFiles, "javax.sql.DataSource")
    }

    @Test
    fun controllerPackagesShouldNotImportMapperRepositoryJdbcOrDataSource() {
        val controllerFiles = findKotlinFilesContainingSegment("/controller/")
        assertThat(controllerFiles).isNotEmpty
        assertForbiddenImports(controllerFiles, ".mapper")
        assertForbiddenImports(controllerFiles, ".gateway.repository")
        assertForbiddenImports(controllerFiles, "org.springframework.jdbc.core.JdbcTemplate")
        assertForbiddenImports(controllerFiles, "javax.sql.DataSource")
    }

    @Test
    fun queryPackageShouldNotDependOnTransactionPackage() {
        val queryFiles = findKotlinFilesInDirectory("gateway/query")
        assertThat(queryFiles).isNotEmpty
        assertForbiddenImports(queryFiles, ".gateway.transaction")
    }

    @Test
    fun transactionPackageShouldNotDependOnOssOrMediaClient() {
        val transactionFiles = findKotlinFilesInDirectory("gateway/transaction")
        assertThat(transactionFiles).isNotEmpty
        assertForbiddenImports(transactionFiles, ".oss.client")
        assertForbiddenImports(transactionFiles, ".media.client")
    }

    private fun resolvePackageRoot(): Path {
        var cursor = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize()
        while (true) {
            val candidate = cursor.resolve("src/main/kotlin/com/meow")
            if (candidate.exists()) {
                return candidate
            }
            val parent = cursor.parent ?: break
            cursor = parent
        }
        throw IllegalStateException("Cannot locate src/main/kotlin/com/meow from user.dir=${System.getProperty("user.dir")}")
    }

    private fun findKotlinFilesContainingSegment(segment: String): List<Path> =
        Files.walk(packageRoot).use { paths ->
            paths
                .filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }
                .filter { it.invariantSeparatorsPathString.contains(segment) }
                .toList()
        }

    private fun findKotlinFilesInDirectory(relativeDir: String): List<Path> {
        val root = packageRoot.resolve(relativeDir)
        require(root.exists()) { "Required directory does not exist: $root" }
        return Files.walk(root).use { paths ->
            paths
                .filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }
                .toList()
        }
    }

    private fun assertForbiddenImports(files: List<Path>, forbiddenFragment: String) {
        files.forEach { path ->
            val forbiddenLine = Files.readAllLines(path)
                .map { it.trim() }
                .firstOrNull { it.startsWith("import ") && it.contains(forbiddenFragment) }
            assertThat(forbiddenLine)
                .withFailMessage("Forbidden import '%s' found in %s", forbiddenFragment, path)
                .isNull()
        }
    }
}
