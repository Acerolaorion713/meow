package com.meow.gateway.internal.reader

import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import com.meow.gateway.internal.mapper.content.SearchCommunityRow
import com.meow.gateway.internal.mapper.content.SearchTutorialRow
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.identity.SearchUserRow
import com.meow.gateway.internal.mapper.identity.UserMapper
import org.springframework.stereotype.Component

@Component
class SearchReader(
    private val tutorialsMapper: TutorialsMapper,
    private val userMapper: UserMapper,
    private val communitiesMapper: CommunitiesMapper,
) {
    fun searchTutorialCandidates(keyword: String, authorUserIds: Set<Long>, limit: Int): List<SearchTutorialRow> =
        tutorialsMapper.searchPublishedTutorialCandidates(keyword, authorUserIds.toList(), limit)

    fun countTutorialMatches(keyword: String, authorUserIds: Set<Long>): Long =
        tutorialsMapper.countPublishedTutorialMatches(keyword, authorUserIds.toList())

    fun countPublishedTutorialsByAuthorIds(authorUserIds: Set<Long>): Map<Long, Long> =
        if (authorUserIds.isEmpty()) {
            emptyMap()
        } else {
            tutorialsMapper.countPublishedTutorialsByAuthorIds(authorUserIds.toList()).associate { it.authorUserId to it.tutorialCount }
        }

    fun searchActiveUsers(keyword: String, limit: Int): List<SearchUserRow> =
        userMapper.searchActiveUsers(keyword, limit)

    fun searchActiveUserNicknameMatches(keyword: String): List<SearchUserRow> =
        userMapper.searchActiveUserNicknameMatches(keyword)

    fun countActiveUserMatches(keyword: String): Long =
        userMapper.countActiveUserMatches(keyword)

    fun searchActiveCommunities(keyword: String, limit: Int): List<SearchCommunityRow> =
        communitiesMapper.searchActiveCommunities(keyword, limit)

    fun countActiveCommunityMatches(keyword: String): Long =
        communitiesMapper.countActiveCommunityMatches(keyword)
}
