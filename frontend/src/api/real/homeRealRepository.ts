import { getRealContinueLearning, getRealTutorials } from '@/api/real/homeRealApi'

export const homeRealRepository = {
    getTutorials: getRealTutorials,
    getContinueLearning: getRealContinueLearning,
}
