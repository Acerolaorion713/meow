package com.meow.gateway

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString

class DataGatewayArchitectureTest {

    private val packageRoot: Path = resolvePackageRoot()

    @Test
    fun servicePackagesShouldNotImportMapperRepositoryJdbcOrDataSource() {
        val serviceFiles = findKotlinFilesContainingSegment("/service/")
            .filterNot { it.invariantSeparatorsPathString.contains("/oss/service/") }
        assertThat(serviceFiles).isNotEmpty
        assertForbiddenImports(serviceFiles, ".mapper")
        assertForbiddenImports(serviceFiles, ".gateway.repository")
        assertForbiddenImports(serviceFiles, "org.springframework.jdbc.core.JdbcTemplate")
        assertForbiddenImports(serviceFiles, "javax.sql.DataSource")
    }

    @Test
    fun controllerPackagesShouldNotImportMapperRepositoryJdbcOrDataSource() {
        val controllerFiles = findKotlinFilesContainingSegment("/controller/")
            .filterNot { it.invariantSeparatorsPathString.contains("/oss/controller/") }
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

    @Test
    fun shouldNotContainLegacyCommunityGatewayTypes() {
        val allFiles = Files.walk(packageRoot).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }.toList()
        }
        assertNoForbiddenTypeDeclaration(allFiles, "CommunityGateway")
        assertNoForbiddenTypeDeclaration(allFiles, "CommunityQueryGateway")
        assertNoForbiddenTypeDeclaration(allFiles, "CommunityCommandGateway")
    }

    @Test
    fun businessModulesShouldNotContainMapperPackages() {
        val forbiddenDirs = listOf(
            "auth/mapper",
            "community/mapper",
            "tutorial/mapper",
            "record/mapper",
            "content/mapper",
        )
        forbiddenDirs.forEach { relative ->
            val path = packageRoot.resolve(relative)
            assertThat(path.exists())
                .withFailMessage("Forbidden mapper directory exists: %s", path)
                .isFalse()
        }
    }

    @Test
    fun mapperFilesShouldResideInGatewayInternalMapper() {
        val allMapperFiles = Files.walk(packageRoot).use { paths ->
            paths
                .filter { Files.isRegularFile(it) && it.fileName.toString().endsWith("Mapper.kt") }
                .toList()
        }
        assertThat(allMapperFiles).isNotEmpty
        val illegalMapper = allMapperFiles.firstOrNull {
            val normalized = it.invariantSeparatorsPathString
            !normalized.contains("/gateway/internal/mapper/") && !normalized.contains("/oss/mapper/")
        }
        assertThat(illegalMapper)
            .withFailMessage("Mapper file must be under gateway/internal/mapper or oss/mapper: %s", illegalMapper)
            .isNull()

        val gatewayMapperRoot = packageRoot.resolve("gateway/internal/mapper")
        assertThat(gatewayMapperRoot.exists())
            .withFailMessage("Required mapper root does not exist: %s", gatewayMapperRoot)
            .isTrue()
        val gatewayMapperFiles = Files.walk(gatewayMapperRoot).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith("Mapper.kt") }.toList()
        }
        assertThat(gatewayMapperFiles)
            .withFailMessage("gateway/internal/mapper should contain mapper files")
            .isNotEmpty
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

    private fun assertNoForbiddenTypeDeclaration(files: List<Path>, typeName: String) {
        val pattern = Regex("""\b(class|interface|object)\s+$typeName\b""")
        files.forEach { path ->
            val forbiddenLine = Files.readAllLines(path)
                .firstOrNull { pattern.containsMatchIn(it) }
            assertThat(forbiddenLine)
                .withFailMessage("Forbidden type declaration '%s' found in %s", typeName, path)
                .isNull()
        }
    }
}
