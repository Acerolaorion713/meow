package com.meow.config

import com.meow.security.handler.AccessDeniedHandlerImpl
import com.meow.security.handler.AuthenticationEntryPointImpl
import com.meow.security.jwt.JwtAuthenticationFilter
import com.meow.oss.security.OssInternalAccessFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.firewall.StrictHttpFirewall
import org.springframework.security.web.util.matcher.RequestMatcher

@Configuration
@EnableMethodSecurity
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val ossInternalAccessFilter: OssInternalAccessFilter,
    private val authenticationEntryPoint: AuthenticationEntryPointImpl,
    private val accessDeniedHandler: AccessDeniedHandlerImpl,
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .cors(Customizer.withDefaults())
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .exceptionHandling {
                it.authenticationEntryPoint(authenticationEntryPoint)
                it.accessDeniedHandler(accessDeniedHandler)
            }
            .authorizeHttpRequests {
                it.requestMatchers(
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/auth/refresh",
                    "/api/auth/logout",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/error",
                ).permitAll()
                it.requestMatchers("/file/**").permitAll()
                it.requestMatchers(HttpMethod.GET, "/file/**").permitAll()
                it.requestMatchers(HttpMethod.HEAD, "/file/**").permitAll()
                it.requestMatchers("/internal/file/**").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/communities/**").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/search").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/tutorials").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/tutorials/*/workspace").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/tutorials/*/comments").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/resources/*").permitAll()
                it.requestMatchers(HttpMethod.POST, "/api/resources/*/access-url").permitAll()
                // Profile: public user pages (anonymous access with optional viewerState)
                it.requestMatchers(HttpMethod.GET, "/api/users/*").permitAll()
                it.requestMatchers(HttpMethod.GET, "/api/users/*/tutorials").permitAll()
                it.requestMatchers(
                    RequestMatcher { request ->
                        request.method == HttpMethod.GET.name() && isFrontendRouteRequest(request.requestURI)
                    },
                ).permitAll()
                it.anyRequest().authenticated()
            }
            .addFilterBefore(ossInternalAccessFilter, UsernamePasswordAuthenticationFilter::class.java)
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun httpFirewall(): StrictHttpFirewall =
        StrictHttpFirewall().apply {
            setAllowUrlEncodedPercent(true)
        }

    private fun isFrontendRouteRequest(path: String): Boolean {
        if (path.isBlank() || path == "/") {
            return true
        }
        if (path.startsWith("/api/") || path == "/api") {
            return false
        }
        if (path.startsWith("/file/") || path == "/file") {
            return false
        }
        if (path.startsWith("/internal/") || path == "/internal") {
            return false
        }
        if (path.startsWith("/v3/") || path == "/v3") {
            return false
        }
        if (path.startsWith("/swagger-ui/") || path == "/swagger-ui" || path == "/swagger-ui.html") {
            return false
        }
        return true
    }
}
