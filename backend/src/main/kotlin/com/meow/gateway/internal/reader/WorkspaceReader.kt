package com.meow.gateway.internal.reader

import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.FindMediaWorkspaceQuery
import com.meow.gateway.query.MediaWorkspaceSnapshot
import com.meow.gateway.query.WorkspaceTrackSnapshot
import com.meow.gateway.query.WorkspaceTutorialSnapshot
import com.meow.gateway.query.WorkspaceVideoSnapshot
import org.springframework.stereotype.Component

@Component
class WorkspaceReader(
    private val tutorialsMapper: TutorialsMapper,
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
) {
    fun findMediaWorkspace(query: FindMediaWorkspaceQuery): MediaWorkspaceSnapshot? {
        val tutorial = tutorialsMapper.findById(query.tutorialId) ?: return null
        val video = tutorial.primaryVideoId?.let { videosMapper.findById(it) }
            ?: videosMapper.findPrimaryByTutorialId(query.tutorialId)
        return MediaWorkspaceSnapshot(
            tutorial = WorkspaceTutorialSnapshot(
                id = requireNotNull(tutorial.id),
                title = tutorial.title,
                summary = tutorial.summary,
                status = tutorial.status,
                reviewStatus = tutorial.reviewStatus,
                authorUserId = tutorial.authorUserId,
            ),
            video = video?.let {
                val ready = it.status == "READY"
                WorkspaceVideoSnapshot(
                    id = requireNotNull(it.id),
                    status = it.status,
                    playbackType = it.playbackType,
                    playbackUrl = it.playbackUrl.takeIf { ready },
                    posterUrl = it.posterUrl.takeIf { ready },
                    tracks = if (ready) {
                        videoTracksMapper.listByVideoId(requireNotNull(it.id))
                            .filter { track -> track.kind == "SUBTITLE" && track.status == "READY" && !track.vttUrl.isNullOrBlank() }
                            .map { track -> WorkspaceTrackSnapshot(track.language, track.label, track.kind, requireNotNull(track.vttUrl)) }
                    } else {
                        emptyList()
                    },
                )
            },
        )
    }
}
