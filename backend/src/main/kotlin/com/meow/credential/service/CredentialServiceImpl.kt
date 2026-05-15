package com.meow.credential.service

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.credential.config.CredentialProperties
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.key.CredentialPrivateKeyProvider
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import java.time.Instant
import java.util.Date
import org.springframework.stereotype.Service

@Service
class CredentialServiceImpl(
    private val properties: CredentialProperties,
    private val privateKeyProvider: CredentialPrivateKeyProvider,
) : CredentialService {

    override fun issueResourceCredential(request: IssueResourceCredentialRequest): SignedCredentialResponse {
        validate(request)
        val ttl = (request.expireSeconds ?: properties.defaultExpireSeconds)
            .coerceAtLeast(properties.minExpireSeconds)
            .coerceAtMost(properties.maxExpireSeconds)
        val now = Instant.now()
        val expiresAt = now.plusSeconds(ttl)
        val token = Jwts.builder()
            .setIssuer(properties.issuer)
            .setSubject(request.subject.trim())
            .setAudience(request.audience.trim())
            .claim("action", request.action.trim())
            .claim("bucket", request.bucket.trim())
            .claim("key", request.key.trim())
            .claim("purpose", request.purpose.trim())
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(expiresAt))
            .setHeaderParam("kid", properties.keyId)
            .signWith(privateKeyProvider.getPrivateKey(), SignatureAlgorithm.RS256)
            .compact()
        return SignedCredentialResponse(token, expiresAt.epochSecond, properties.keyId)
    }

    private fun validate(request: IssueResourceCredentialRequest) {
        if (request.action.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "credential action must not be blank")
        }
        if (request.bucket.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "credential bucket must not be blank")
        }
        if (request.key.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "credential key must not be blank")
        }
        if (request.subject.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "credential subject must not be blank")
        }
        if (request.purpose.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "credential purpose must not be blank")
        }
        if (request.audience.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "credential audience must not be blank")
        }
    }
}
