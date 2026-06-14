package com.meow.gateway.query

import java.time.LocalDateTime
import java.util.UUID

class FindUserByIdQuery(val userId: Long)
class FindUsersByIdsQuery(val userIds: Set<Long>)

class FindUserByUsernameQuery(val username: String)

class FindUserByEmailQuery(val email: String)

class FindUserByAccountQuery(val account: String)

class FindLoginCredentialByUserIdQuery(val userId: Long)

class FindRefreshSessionByTokenHashQuery(val refreshTokenHash: String)

data class UserAccountSnapshot(
    val userId: Long,
    val username: String,
    val nickname: String,
    val email: String,
    val avatarUrl: String?,
    val profileBackgroundUrl: String?,
    val role: String,
    val status: String,
    val level: Int,
    val createdAt: java.time.LocalDateTime?,
    val updatedAt: java.time.LocalDateTime?,
)

data class LoginCredentialSnapshot(
    val userId: Long,
    val passwordHash: String,
    val loginFailCount: Int,
    val lockedUntil: LocalDateTime?,
)

data class RefreshSessionSnapshot(
    val sessionId: Long,
    val userId: Long,
    val refreshTokenHash: String,
    val jti: UUID,
    val revoked: Boolean,
    val expiresAt: LocalDateTime,
)

fun DataQuery.findUserById(query: FindUserByIdQuery): UserAccountSnapshot? = identityReader.findUserById(query.userId)

fun DataQuery.findUsersByIds(query: FindUsersByIdsQuery): Map<Long, UserAccountSnapshot> = identityReader.findUsersByIds(query.userIds)

fun DataQuery.findUserByUsername(query: FindUserByUsernameQuery): UserAccountSnapshot? =
    identityReader.findUserByUsername(query.username)

fun DataQuery.findUserByEmail(query: FindUserByEmailQuery): UserAccountSnapshot? = identityReader.findUserByEmail(query.email)

fun DataQuery.findUserByAccount(query: FindUserByAccountQuery): UserAccountSnapshot? = identityReader.findUserByAccount(query.account)

fun DataQuery.findLoginCredentialByUserId(query: FindLoginCredentialByUserIdQuery): LoginCredentialSnapshot? =
    identityReader.findLoginCredentialByUserId(query.userId)

fun DataQuery.findRefreshSessionByTokenHash(query: FindRefreshSessionByTokenHashQuery): RefreshSessionSnapshot? =
    identityReader.findRefreshSessionByTokenHash(query.refreshTokenHash)
