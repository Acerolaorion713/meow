package com.meow.gateway.query

import java.time.OffsetDateTime

data class ListHomeTutorialsQuery(
    val keyword: String?,
    val sort: String?,
    val page: Int,
    val size: Int,
)

data class FindPlayableHomeTutorialsByIdsQuery(
    val tutorialIds: List<Long>,
)

data class HomeTutorialSnapshot(
    val id: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val authorUserId: Long,
    val publishedAt: OffsetDateTime?,
    val videoId: Long,
    val playbackUrl: String?,
    val posterUrl: String?,
    val durationMs: Long?,
)

data class FindTutorialAccessQuery(
    val tutorialId: Long,
)

data class TutorialAccessSnapshot(
    val id: Long,
    val status: String,
    val reviewStatus: String,
    val deleted: Boolean,
    val publiclyPlayable: Boolean,
)

fun DataQuery.listHomeTutorials(query: ListHomeTutorialsQuery): PageResult<HomeTutorialSnapshot> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 100)
    val offset = (normalizedPage - 1) * normalizedSize
    val tutorials = workspaceReader.listHomeTutorials(query.keyword?.takeIf { it.isNotBlank() }, query.sort, offset, normalizedSize)
    val total = workspaceReader.countHomeTutorials(query.keyword?.takeIf { it.isNotBlank() })
    return PageResult(
        page = normalizedPage,
        size = normalizedSize,
        total = total,
        items = tutorials,
    )
}

fun DataQuery.findTutorialAccess(query: FindTutorialAccessQuery): TutorialAccessSnapshot? =
    workspaceReader.findTutorialAccess(query.tutorialId)

fun DataQuery.findPlayableHomeTutorialsByIds(query: FindPlayableHomeTutorialsByIdsQuery): Map<Long, HomeTutorialSnapshot> =
    workspaceReader.findPlayableHomeTutorialsByIds(query.tutorialIds)
