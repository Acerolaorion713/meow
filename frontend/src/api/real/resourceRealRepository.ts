import {
    cancelRealUploadSession,
    completeRealUploadSession,
    createRealUploadSession,
    getRealUploadSession,
    uploadRealResource,
} from '@/api/real/resourceRealApi'

export const resourceRealRepository = {
    uploadResource: uploadRealResource,
    createUploadSession: createRealUploadSession,
    getUploadSession: getRealUploadSession,
    completeUploadSession: completeRealUploadSession,
    cancelUploadSession: cancelRealUploadSession,
}
