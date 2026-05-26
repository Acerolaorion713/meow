package com.meow.config

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.Resource
import org.springframework.util.StringUtils
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.resource.PathResourceResolver

@Configuration
@EnableConfigurationProperties(FrontendProperties::class)
@ConditionalOnProperty(prefix = "meow.frontend", name = ["enabled"], havingValue = "true")
class FrontendWebConfig(
    private val frontendProperties: FrontendProperties,
) : WebMvcConfigurer {
    override fun addViewControllers(registry: ViewControllerRegistry) {
        val distPath = frontendProperties.distPath.trim()
        if (!frontendProperties.enabled || !StringUtils.hasText(distPath)) {
            return
        }
        registry.addViewController("/").setViewName("forward:/index.html")
    }

    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        val distPath = frontendProperties.distPath.trim()
        if (!StringUtils.hasText(distPath)) {
            return
        }

        val normalized = if (distPath.endsWith("/")) distPath else "$distPath/"
        registry.addResourceHandler("/**")
            .addResourceLocations("file:$normalized")
            .resourceChain(true)
            .addResolver(object : PathResourceResolver() {
                override fun getResource(resourcePath: String, location: Resource): Resource? {
                    val normalizedPath = resourcePath.removePrefix("/")
                    if (normalizedPath.isBlank() || normalizedPath == ".") {
                        val index = location.createRelative("index.html")
                        return if (index.exists() && index.isReadable) index else null
                    }

                    val requested = location.createRelative(normalizedPath)
                    if (requested.exists() && requested.isReadable) {
                        return requested
                    }
                    if (!shouldFallbackToIndex(normalizedPath)) {
                        return null
                    }
                    val index = location.createRelative("index.html")
                    return if (index.exists() && index.isReadable) index else null
                }
            })
    }

    private fun shouldFallbackToIndex(resourcePath: String): Boolean {
        if (resourcePath.isBlank()) {
            return true
        }
        if (resourcePath.contains('.')) {
            return false
        }
        return !(resourcePath == "api" || resourcePath.startsWith("api/") ||
            resourcePath == "file" || resourcePath.startsWith("file/") ||
            resourcePath == "internal" || resourcePath.startsWith("internal/") ||
            resourcePath == "v3" || resourcePath.startsWith("v3/") ||
            resourcePath == "swagger-ui" || resourcePath.startsWith("swagger-ui/") ||
            resourcePath == "swagger-ui.html")
    }
}
