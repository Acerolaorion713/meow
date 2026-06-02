import { createRealComment, getRealComments } from '@/api/real/commentsRealApi'
import {
    followRealUser,
    likeRealTutorial,
    saveRealTutorial,
    unfollowRealUser,
    unlikeRealTutorial,
    unsaveRealTutorial,
} from '@/api/real/interactionRealApi'
import { patchRealProgress } from '@/api/real/progressRealApi'
import { getRealWorkspace } from '@/api/real/workspaceRealApi'

export const canvasRealRepository = {
    getWorkspace: getRealWorkspace,
    updateProgress: patchRealProgress,
    getComments: getRealComments,
    createComment: createRealComment,
    likeTutorial: likeRealTutorial,
    unlikeTutorial: unlikeRealTutorial,
    saveTutorial: saveRealTutorial,
    unsaveTutorial: unsaveRealTutorial,
    followUser: followRealUser,
    unfollowUser: unfollowRealUser,
}
