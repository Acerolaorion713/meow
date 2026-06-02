import { API_BASE_URL } from '@/api/env'
import { adminReviewMockApi } from '@/api/adminReviewMockApi'
import { adminReviewRealApi } from '@/api/adminReviewRealApi'

export const adminReviewRepository = API_BASE_URL ? adminReviewRealApi : adminReviewMockApi
