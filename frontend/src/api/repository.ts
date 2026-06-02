import { env } from '@/config/env'
import { adminReviewMockRepository } from '@/api/mock/adminReviewMockRepository'
import { authMockRepository } from '@/api/mock/authMockRepository'
import { canvasMockRepository } from '@/api/mock/canvasMockRepository'
import { communityMockRepository } from '@/api/mock/communityMockRepository'
import { creatorMockRepository } from '@/api/mock/creatorMockRepository'
import { homeMockRepository } from '@/api/mock/homeMockRepository'
import { profileMockRepository } from '@/api/mock/profileMockRepository'
import { resourceMockRepository } from '@/api/mock/resourceMockRepository'
import { searchMockRepository } from '@/api/mock/searchMockRepository'
import { userMockRepository } from '@/api/mock/userMockRepository'
import { adminReviewRealRepository } from '@/api/real/adminReviewRealRepository'
import { authRealRepository } from '@/api/real/authRealRepository'
import { canvasRealRepository } from '@/api/real/canvasRealRepository'
import { communityRealRepository } from '@/api/real/communityRealRepository'
import { creatorRealRepository } from '@/api/real/creatorRealRepository'
import { homeRealRepository } from '@/api/real/homeRealRepository'
import { profileRealRepository } from '@/api/real/profileRealRepository'
import { resourceRealRepository } from '@/api/real/resourceRealRepository'
import { searchRealRepository } from '@/api/real/searchRealRepository'
import { userRealRepository } from '@/api/real/userRealRepository'

const useReal = env.apiMode === 'real'

export const authRepository = useReal ? authRealRepository : authMockRepository
export const homeRepository = useReal ? homeRealRepository : homeMockRepository
export const canvasRepository = useReal ? canvasRealRepository : canvasMockRepository
export const profileRepository = useReal ? profileRealRepository : profileMockRepository
export const userRepository = useReal ? userRealRepository : userMockRepository
export const communityRepository = useReal ? communityRealRepository : communityMockRepository
export const searchRepositoryApi = useReal ? searchRealRepository : searchMockRepository
export const creatorRepositoryApi = useReal ? creatorRealRepository : creatorMockRepository
export const adminReviewRepositoryApi = useReal ? adminReviewRealRepository : adminReviewMockRepository
export const resourceRepository = useReal ? resourceRealRepository : resourceMockRepository
