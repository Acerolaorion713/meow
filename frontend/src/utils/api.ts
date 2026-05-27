import axios, { type AxiosRequestConfig } from 'axios'
import { apiClient } from '@/api/client'
import type { ApiResponse } from '@/types/api'

export async function request<T>(path: string, config: AxiosRequestConfig = {}): Promise<T> {
    try {
        const response = await apiClient.request<ApiResponse<T>>({
            url: path,
            ...config,
        })

        const body = response.data

        if (body.code !== 0) {
            throw new Error(body.message || 'Request failed')
        }

        if (body.data === null || typeof body.data === 'undefined') {
            return {} as T
        }

        return body.data
    } catch (error) {
        if (axios.isAxiosError(error)) {
            const data = error.response?.data as ApiResponse<unknown> | undefined
            if (data?.message) {
                throw new Error(data.message)
            }
            throw new Error(error.message || 'Request failed')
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
            throw new Error(body.message || 'Request failed')
        }

        return body.data ?? null
    } catch (error) {
        if (axios.isAxiosError(error)) {
            const data = error.response?.data as ApiResponse<unknown> | undefined
            if (data?.message) {
                throw new Error(data.message)
            }
            throw new Error(error.message || 'Request failed')
        }
        throw error
    }
}

export async function requestVoid(path: string, config: AxiosRequestConfig = {}): Promise<void> {
    await requestNullable<unknown>(path, config)
}
