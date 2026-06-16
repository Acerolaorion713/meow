import { ApiRequestError, getApiErrorMessage } from '@/utils/api'

const AUTH_ERROR_CODES = [40101, 40102, 40103]
const SLUG_PATTERN_MESSAGE = 'Slug 只能包含小写字母、数字和短横线，且不能以短横线开头或结尾'
const SLUG_NUMERIC_MESSAGE = 'Slug 不能为纯数字'
const SLUG_RESERVED_MESSAGE = '该 Slug 为系统保留字段，请更换'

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
    const message = getApiErrorMessage(error, '')
    const lowerMessage = message.toLowerCase()

    if (code === 40002 && lowerMessage.includes('slug')) {
        if (lowerMessage.includes('reserved') || message.includes('保留')) return { slug: SLUG_RESERVED_MESSAGE }
        if (message.includes('纯数字')) return { slug: SLUG_NUMERIC_MESSAGE }
        return { slug: message || SLUG_PATTERN_MESSAGE }
    }
    if (code === 40002 || code === 40003) return { general: message || '表单参数错误' }
    if (AUTH_ERROR_CODES.includes(code ?? 0)) return { general: '登录后才能创建社区' }
    if (code === 40300) return { general: '当前账号暂无创建社区权限' }
    if (code === 40941) return { name: '社区名称已存在' }
    if (code === 40942) return { slug: '该 Slug 已被使用' }
    if (code === 50000) return { general: '服务器错误，请稍后重试' }

    return { general: message || '创建社区失败，请稍后重试' }
}

export function mapFollowCommunityError(error: unknown): string {
    if (isAuthError(error)) return '登录后才能关注社区'
    if (isStatusInvalidError(error)) return '当前社区状态不允许该操作'
    return getApiErrorMessage(error, '操作失败，请稍后重试')
}

export function mapCommunityLoadError(error: unknown): string {
    if (isNotFoundError(error)) return '社区不存在或已不可访问'
    return getApiErrorMessage(error, '社区加载失败，请稍后重试')
}
