package com.meow.search.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.CommunitySearchSnapshot
import com.meow.gateway.query.SearchQuery
import com.meow.gateway.query.SearchResultSnapshot
import com.meow.gateway.query.SearchSort
import com.meow.gateway.query.SearchType
import com.meow.gateway.query.TutorialSearchSnapshot
import com.meow.gateway.query.UserSearchSnapshot
import com.meow.gateway.query.search
import com.meow.search.dto.CommunitySearchDTO
import com.meow.search.dto.CommunitySearchStatsDTO
import com.meow.search.dto.SearchResponseDTO
import com.meow.search.dto.SearchResultDTO
import com.meow.search.dto.TutorialCommunityDTO
import com.meow.search.dto.TutorialSearchDTO
import com.meow.search.dto.TutorialSearchStatsDTO
import com.meow.search.dto.UserSearchDTO
import com.meow.search.dto.UserSearchStatsDTO
import com.meow.search.dto.UserSearchViewerStateDTO
import com.meow.tutorial.dto.HomeAuthorDto
import com.meow.tutorial.dto.HomeViewerStateDto
import com.meow.tutorial.dto.ResourceRefDto
import org.springframework.stereotype.Service

@Service
class SearchService(
    private val dataGateway: DataGateway,
) {
    fun search(q: String?, type: String?, sort: String?, page: Int?, size: Int?): SearchResponseDTO {
        if (q == null) {
            throw BusinessException(ApiErrorCodes.PARAM_MISSING, "q is required")
        }
        val keyword = q.trim()
        if (keyword.isBlank() || keyword.length > KEYWORD_MAX_LENGTH) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid q")
        }
        val normalizedType = parseType(type)
        val normalizedSort = parseSort(sort)
        val normalizedPage = page ?: 1
        val normalizedSize = size ?: 20
        if (normalizedPage < 1 || normalizedSize !in 1..MAX_PAGE_SIZE) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid pagination")
        }

        val result = dataGateway.query.search(
            SearchQuery(
                keyword = keyword,
                type = normalizedType,
                sort = normalizedSort,
                page = normalizedPage,
                size = normalizedSize,
                viewerUserId = SecurityUtil.getCurrentUserIdOrNull(),
            ),
        )
        return SearchResponseDTO(
            query = keyword,
            type = normalizedType.name,
            sort = normalizedSort.name,
            page = result.page,
            size = result.size,
            total = result.total,
            hasNext = result.page.toLong() * result.size < result.total,
            items = result.items.map { it.toDto() },
        )
    }

    private fun SearchResultSnapshot.toDto(): SearchResultDTO =
        when (this) {
            is TutorialSearchSnapshot -> SearchResultDTO(
                type = SearchType.TUTORIAL.name,
                score = score,
                matchedFields = matchedFields,
                tutorial = TutorialSearchDTO(
                    id = id,
                    title = title,
                    summary = summary,
                    cover = coverUrl?.let { ResourceRefDto(null, it) },
                    durationMs = durationMs,
                    publishedAt = publishedAt?.toString(),
                    author = HomeAuthorDto(
                        id = author.userId,
                        nickname = author.nickname,
                        avatar = author.avatarUrl?.let { ResourceRefDto(null, it) },
                    ),
                    stats = TutorialSearchStatsDTO(
                        likeCount = likeCount,
                        commentCount = commentCount,
                        saveCount = saveCount,
                    ),
                    viewerState = if (viewerStateAvailable) {
                        HomeViewerStateDto(liked = liked, saved = saved)
                    } else {
                        null
                    },
                    community = TutorialCommunityDTO(
                        id = communityId,
                        slug = communitySlug,
                        name = communityName,
                    ),
                ),
            )
            is UserSearchSnapshot -> SearchResultDTO(
                type = SearchType.USER.name,
                score = score,
                matchedFields = matchedFields,
                user = UserSearchDTO(
                    id = id,
                    username = username,
                    nickname = nickname,
                    avatarUrl = avatarUrl,
                    level = level,
                    stats = UserSearchStatsDTO(
                        publishedTutorialCount = publishedTutorialCount,
                        followerCount = followerCount,
                    ),
                    viewerState = if (viewerStateAvailable) {
                        UserSearchViewerStateDTO(followed = followed, self = self)
                    } else {
                        null
                    },
                ),
            )
            is CommunitySearchSnapshot -> SearchResultDTO(
                type = SearchType.COMMUNITY.name,
                score = score,
                matchedFields = matchedFields,
                community = CommunitySearchDTO(
                    id = id,
                    slug = slug,
                    name = name,
                    description = description,
                    coverUrl = coverUrl,
                    stats = CommunitySearchStatsDTO(
                        tutorialCount = tutorialCount,
                        followerCount = followerCount,
                    ),
                    followed = followed,
                    createdAt = createdAt.toString(),
                    updatedAt = updatedAt.toString(),
                    latestTutorialPublishedAt = latestTutorialPublishedAt?.toString(),
                ),
            )
        }

    private fun parseType(type: String?): SearchType =
        try {
            SearchType.valueOf(type?.uppercase() ?: SearchType.ALL.name)
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid type")
        }

    private fun parseSort(sort: String?): SearchSort =
        try {
            SearchSort.valueOf(sort?.uppercase() ?: SearchSort.RELEVANCE.name)
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid sort")
        }

    private companion object {
        const val KEYWORD_MAX_LENGTH = 100
        const val MAX_PAGE_SIZE = 50
    }
}
