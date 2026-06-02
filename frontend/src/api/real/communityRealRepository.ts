import {
    createRealCommunity,
    followRealCommunity,
    getRealCommunityDetail,
    getRealCommunityOverview,
    getRealCommunityPage,
    getRealCommunityTutorials,
    unfollowRealCommunity,
} from '@/api/real/communityRealApi'

export const communityRealRepository = {
    getOverview: getRealCommunityOverview,
    getCommunityPage: getRealCommunityPage,
    createCommunity: createRealCommunity,
    getCommunityDetail: getRealCommunityDetail,
    getCommunityTutorials: getRealCommunityTutorials,
    followCommunity: followRealCommunity,
    unfollowCommunity: unfollowRealCommunity,
}
