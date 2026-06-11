import axios, { type AxiosRequestConfig } from 'axios'
import { apiClient } from '@/api/client'
import type { ApiResponse } from '@/types/api'

export class ApiRequestError extends Error {
    code?: number
    status?: number

    constructor(message: string, options: { code?: number; status?: number } = {}) {
        super(message)
        this.name = 'ApiRequestError'
        this.code = options.code
        this.status = options.status
    }
}

export function getApiErrorMessage(error: unknown, fallback = '操作失败，请稍后重试'): string {
    if (error instanceof ApiRequestError) {
        if (error.code === 40302) return '当前用户状态不可用，无法继续该操作。'
        if (error.code === 40920) return '当前用户被封禁，暂时无法登录。'
        if (error.code === 40936) return '资源尚未就绪，暂不能恢复上架。'
    }

    if (error instanceof Error && error.message) {
        return error.message
    }

    if (
        typeof error === 'object' &&
        error !== null &&
        'message' in error &&
        typeof (error as { message?: unknown }).message === 'string'
    ) {
        return (error as { message: string }).message
    }

    return fallback
}

export async function request<T>(path: string, config: AxiosRequestConfig = {}): Promise<T> {
    try {
        const response = await apiClient.request<ApiResponse<T>>({
            url: path,
            ...config,
        })

        const body = response.data

        if (body.code !== 0) {
            throw new ApiRequestError(body.message || 'Request failed', { code: body.code })
        }

        if (body.data === null || typeof body.data === 'undefined') {
            return {} as T
        }

        return body.data
    } catch (error) {
        if (axios.isAxiosError(error)) {
            const data = error.response?.data as ApiResponse<unknown> | undefined
            if (data?.message) {
                throw new ApiRequestError(data.message, {
                    code: data.code,
                    status: error.response?.status,
                })
            }
            throw new ApiRequestError(error.message || 'Request failed', {
                status: error.response?.status,
            })
        }
        throw error
    }
}

export async function requestNullable<T>(path: string, config: AxiosRequestConfig = {}): Promise<T | null> {
    try {
        const response = await apiClient.request<ApiResponse<T>>({
            url: path,
            ...config,
        })

        const body = response.data

        if (body.code !== 0) {
            throw new ApiRequestError(body.message || 'Request failed', { code: body.code })
        }

        return body.data ?? null
    } catch (error) {
        if (axios.isAxiosError(error)) {
            const data = error.response?.data as ApiResponse<unknown> | undefined
            if (data?.message) {
                throw new ApiRequestError(data.message, {
                    code: data.code,
                    status: error.response?.status,
                })
            }
            throw new ApiRequestError(error.message || 'Request failed', {
                status: error.response?.status,
            })
        }
        throw error
    }
}

export async function requestVoid(path: string, config: AxiosRequestConfig = {}): Promise<void> {
    await requestNullable<unknown>(path, config)
}
