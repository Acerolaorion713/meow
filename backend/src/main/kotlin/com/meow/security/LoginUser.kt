package com.meow.security

import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails

class LoginUser(
    val userId: Long,
    private val usernameValue: String,
    private val role: String,
    private val status: String = "ACTIVE",
) : UserDetails {

    override fun getAuthorities(): Collection<GrantedAuthority> =
        listOf(SimpleGrantedAuthority("ROLE_$role"))

    override fun getPassword(): String? = null

    override fun getUsername(): String = usernameValue

    override fun isAccountNonExpired(): Boolean = true

    override fun isAccountNonLocked(): Boolean = status != "LOCKED"

    override fun isCredentialsNonExpired(): Boolean = true

    override fun isEnabled(): Boolean = status == "ACTIVE"
}
