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

export const authRepository = authRealRepository
export const homeRepository = homeRealRepository
export const canvasRepository = canvasRealRepository
export const profileRepository = profileRealRepository
export const userRepository = userRealRepository
export const communityRepository = communityRealRepository
export const searchRepositoryApi = searchRealRepository
export const creatorRepositoryApi = creatorRealRepository
export const adminReviewRepositoryApi = adminReviewRealRepository
export const resourceRepository = resourceRealRepository
