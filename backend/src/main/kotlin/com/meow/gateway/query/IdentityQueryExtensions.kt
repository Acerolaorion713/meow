package com.meow.gateway.query

import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User

class FindUserByIdQuery(val userId: Long)

class FindUserByUsernameQuery(val username: String)

class FindUserByEmailQuery(val email: String)

class FindUserByAccountQuery(val account: String)

class FindAuthByUserIdQuery(val userId: Long)

class FindSessionByRefreshTokenHashQuery(val refreshTokenHash: String)

fun DataQuery.findUserById(query: FindUserByIdQuery): User? = identityReader.findUserById(query.userId)

fun DataQuery.findUserByUsername(query: FindUserByUsernameQuery): User? = identityReader.findUserByUsername(query.username)

fun DataQuery.findUserByEmail(query: FindUserByEmailQuery): User? = identityReader.findUserByEmail(query.email)

fun DataQuery.findUserByAccount(query: FindUserByAccountQuery): User? = identityReader.findUserByAccount(query.account)

fun DataQuery.findAuthByUserId(query: FindAuthByUserIdQuery): Auth? = identityReader.findAuthByUserId(query.userId)

fun DataQuery.findSessionByRefreshTokenHash(query: FindSessionByRefreshTokenHashQuery): Session? =
    identityReader.findSessionByRefreshTokenHash(query.refreshTokenHash)
