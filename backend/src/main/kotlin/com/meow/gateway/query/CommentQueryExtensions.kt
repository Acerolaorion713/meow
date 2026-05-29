package com.meow.gateway.query

import com.meow.content.entity.Comments

data class ListTutorialCommentsQuery(val tutorialId: Long, val page: Int, val size: Int)
data class ListCommentRepliesQuery(val rootIds: Set<Long>)
data class CountCommentRepliesQuery(val rootIds: Set<Long>)

data class CommentPageResult(
    val items: List<Comments>,
    val page: Int,
    val size: Int,
    val total: Long,
)

fun DataQuery.listTutorialComments(query: ListTutorialCommentsQuery): CommentPageResult =
    CommentPageResult(
        items = workspaceReader.listTopLevelComments(query.tutorialId, query.page, query.size),
        page = query.page,
        size = query.size,
        total = workspaceReader.countTopLevelComments(query.tutorialId),
    )

fun DataQuery.listCommentReplies(query: ListCommentRepliesQuery): List<Comments> =
    workspaceReader.listReplies(query.rootIds)

fun DataQuery.countCommentReplies(query: CountCommentRepliesQuery): Map<Long, Long> =
    workspaceReader.countReplies(query.rootIds)
