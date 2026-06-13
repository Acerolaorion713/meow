package com.meow.credential.service

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ApiErrorCodes
import com.meow.credential.config.CredentialProperties
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.key.CredentialPrivateKeyProvider
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import java.time.Instant
import java.util.Date
import java.util.UUID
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
            .setId(UUID.randomUUID().toString())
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
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential action must not be blank")
        }
        if (request.action.trim() !in ALLOWED_ACTIONS) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential action is not allowed")
        }
        if (request.bucket.isBlank()) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential bucket must not be blank")
        }
        if (request.key.isBlank()) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential key must not be blank")
        }
        if (request.subject.isBlank()) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential subject must not be blank")
        }
        if (request.purpose.isBlank()) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential purpose must not be blank")
        }
        if (request.purpose.trim() !in ALLOWED_PURPOSES) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential purpose is not allowed")
        }
        if (request.audience.isBlank()) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential audience must not be blank")
        }
        if (request.audience.trim() !in ALLOWED_AUDIENCES) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "credential audience is not allowed")
        }
    }

    private companion object {
        private val ALLOWED_ACTIONS = setOf("oss:PutObject", "oss:DeleteObject")
        private val ALLOWED_AUDIENCES = setOf("meow-oss")
        private val ALLOWED_PURPOSES = setOf(
            "upload_source_video",
            "upload_subtitle",
            "upload_avatar",
            "upload_profile_background",
            "upload_cover",
            "upload_tutorial_source",
            "media_output_write",
            "e2e_oss_put",
            "e2e_oss_delete",
        )
    }
}
