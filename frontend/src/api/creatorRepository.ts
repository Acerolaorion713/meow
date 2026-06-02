import { API_BASE_URL } from '@/api/env'
import { creatorMockApi } from '@/api/creatorMockApi'
import { creatorRealApi } from '@/api/creatorRealApi'

export const creatorRepository = API_BASE_URL ? creatorRealApi : creatorMockApi
