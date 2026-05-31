import { ApiRequestError } from '@/utils/api'

const AUTH_ERROR_CODES = [40101, 40102, 40103]

export interface CommunityCreateFieldErrors {
    name?: string
    slug?: string
    description?: string
    general?: string
}

export function getApiErrorCode(error: unknown): number | undefined {
    return error instanceof ApiRequestError ? error.code : undefined
}

export function isAuthError(error: unknown): boolean {
    const code = getApiErrorCode(error)
    return Boolean(code && AUTH_ERROR_CODES.includes(code))
}

export function isNotFoundError(error: unknown): boolean {
    return getApiErrorCode(error) === 40400
}

export function isForbiddenError(error: unknown): boolean {
    return getApiErrorCode(error) === 40300
}

export function isStatusInvalidError(error: unknown): boolean {
    return getApiErrorCode(error) === 40920
}

export function mapCreateCommunityFieldErrors(error: unknown): CommunityCreateFieldErrors {
    const code = getApiErrorCode(error)

    if (code === 40002 || code === 40003) return { general: '表单参数错误' }
    if (AUTH_ERROR_CODES.includes(code ?? 0)) return { general: '登录后才能创建社区' }
    if (code === 40300) return { general: '当前账号暂无创建社区权限' }
    if (code === 40941) return { name: '社区名称已存在' }
    if (code === 40942) return { slug: '该社区标识已被使用' }
    if (code === 50000) return { general: '服务器错误，请稍后重试' }

    return { general: error instanceof Error ? error.message : '创建社区失败' }
}

export function mapFollowCommunityError(error: unknown): string {
    if (isAuthError(error)) return '登录后才能关注社区'
    if (isStatusInvalidError(error)) return '当前社区状态不允许该操作'
    return '操作失败，请稍后重试'
}

export function mapCommunityLoadError(error: unknown): string {
    if (isNotFoundError(error)) return '社区不存在或已不可访问'
    return error instanceof Error ? error.message : '社区加载失败'
}
