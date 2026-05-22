package com.meow.gateway.transaction

class CreateCommunityCommand(
    val name: String,
    val slug: String,
    val description: String?,
    val createdByUserId: Long,
)

sealed interface CreateCommunityResult {
    data class Created(val communityId: Long) : CreateCommunityResult
    data object NameAlreadyExists : CreateCommunityResult
    data object SlugAlreadyExists : CreateCommunityResult
    data object CreatorNotFound : CreateCommunityResult
    data object CommunityIdMissing : CreateCommunityResult
}

class AddCommunityFollowCommand(
    val userId: Long,
    val communityId: Long,
)

sealed interface AddCommunityFollowResult {
    data object Succeeded : AddCommunityFollowResult
    data object AlreadyFollowed : AddCommunityFollowResult
    data object CommunityNotFound : AddCommunityFollowResult
    data object InvalidCommunityState : AddCommunityFollowResult
}

class RemoveCommunityFollowCommand(
    val userId: Long,
    val communityId: Long,
)

sealed interface RemoveCommunityFollowResult {
    data object Succeeded : RemoveCommunityFollowResult
    data object NotFollowing : RemoveCommunityFollowResult
    data object CommunityNotFound : RemoveCommunityFollowResult
}

fun DataTransaction.createCommunity(command: CreateCommunityCommand): CreateCommunityResult =
    communityTxExecutor.createCommunity(command)

fun DataTransaction.addCommunityFollow(command: AddCommunityFollowCommand): AddCommunityFollowResult =
    communityFollowTxExecutor.addCommunityFollow(command)

fun DataTransaction.removeCommunityFollow(command: RemoveCommunityFollowCommand): RemoveCommunityFollowResult =
    communityFollowTxExecutor.removeCommunityFollow(command)
