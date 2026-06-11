package com.meow.review.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findUserById
import com.meow.gateway.transaction.AdminDelistTutorialCommand
import com.meow.gateway.transaction.AdminRestoreTutorialCommand
import com.meow.gateway.transaction.BanUserCommand
import com.meow.gateway.transaction.BanUserResult
import com.meow.gateway.transaction.TutorialDraftMutationResult
import com.meow.gateway.transaction.UnbanUserCommand
import com.meow.gateway.transaction.UnbanUserResult
import com.meow.gateway.transaction.adminDelistTutorial
import com.meow.gateway.transaction.adminRestoreTutorial
import com.meow.gateway.transaction.banUser
import com.meow.gateway.transaction.unbanUser
import com.meow.review.dto.AdminUserStatusResponse
import com.meow.review.dto.TutorialModerationStateResponse
import java.time.LocalDateTime
import org.springframework.stereotype.Service

@Service
class AdminModerationService(
    private val dataGateway: DataGateway,
) {
    fun delistTutorial(tutorialId: Long, reason: String?): TutorialModerationStateResponse {
        val actor = requireAdmin()
        validateOptionalReason(reason)
        val snapshot = mutationOrThrow(dataGateway.transaction.adminDelistTutorial(AdminDelistTutorialCommand(tutorialId, actor.userId, reason?.trim()?.takeIf { it.isNotBlank() })))
        return snapshot.toTutorialModerationResponse()
    }

    fun restoreTutorial(tutorialId: Long): TutorialModerationStateResponse {
        requireAdmin()
        val snapshot = mutationOrThrow(dataGateway.transaction.adminRestoreTutorial(AdminRestoreTutorialCommand(tutorialId, SecurityUtil.getCurrentUserId())))
        return snapshot.toTutorialModerationResponse()
    }

    fun banUser(userId: Long, reason: String?): AdminUserStatusResponse {
        val actor = requireAdmin()
        validateOptionalReason(reason)
        if (actor.userId == userId) {
            throw BusinessException(ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED, "不能对自己执行该操作")
        }
        when (dataGateway.transaction.banUser(BanUserCommand(userId, LocalDateTime.now()))) {
            is BanUserResult.Banned -> Unit
            BanUserResult.UserNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "请求资源不存在")
            BanUserResult.TargetIsAdmin -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "无权限访问")
            BanUserResult.InvalidStatus -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "当前用户被封禁，暂时无法登录")
        }
        return requireUser(userId).toStatusResponse()
    }

    fun unbanUser(userId: Long): AdminUserStatusResponse {
        requireAdmin()
        when (dataGateway.transaction.unbanUser(UnbanUserCommand(userId))) {
            is UnbanUserResult.Unbanned -> Unit
            UnbanUserResult.UserNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "请求资源不存在")
            UnbanUserResult.InvalidStatus -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "当前用户被封禁，暂时无法登录")
        }
        return requireUser(userId).toStatusResponse()
    }

    private fun mutationOrThrow(result: TutorialDraftMutationResult): com.meow.gateway.transaction.TutorialDraftMutationSnapshot =
        when (result) {
            is TutorialDraftMutationResult.Succeeded -> result.snapshot
            TutorialDraftMutationResult.TutorialNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "请求资源不存在")
            TutorialDraftMutationResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "无权限访问")
            TutorialDraftMutationResult.InvalidTutorialStatus -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "当前用户被封禁，暂时无法登录")
            TutorialDraftMutationResult.ResourceNotReady -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "资源尚未就绪")
            TutorialDraftMutationResult.CommunityNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "请求资源不存在")
            TutorialDraftMutationResult.CommunityInactive -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "当前用户被封禁，暂时无法登录")
        }

    private fun com.meow.gateway.transaction.TutorialDraftMutationSnapshot.toTutorialModerationResponse() =
        TutorialModerationStateResponse(
            id = tutorialId,
            status = status,
            reviewStatus = reviewStatus,
            deletedAt = deletedAt?.toString(),
            publishedAt = publishedAt?.toString(),
            canRestore = status == "DELETED" && reviewStatus == "APPROVED" && deletedAt != null,
        )

    private fun validateOptionalReason(reason: String?) {
        val normalized = reason?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (normalized.length > 2000) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "reason is invalid")
        }
    }

    private fun requireAdmin(): com.meow.security.LoginUser {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        if (loginUser.authorities.none { it.authority == "ROLE_ADMIN" }) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "无权限访问")
        }
        return loginUser
    }

    private fun requireUser(userId: Long): UserAccountSnapshot =
        dataGateway.query.findUserById(FindUserByIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "请求资源不存在")

    private fun UserAccountSnapshot.toStatusResponse() =
        AdminUserStatusResponse(userId, username, nickname, status)
}
