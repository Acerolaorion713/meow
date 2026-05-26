import axios, { type AxiosRequestConfig } from 'axios'

export interface ApiResponse<T> {
    code: number
    message: string
    data: T | null
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? ''

const client = axios.create({
    baseURL: API_BASE_URL,
    headers: {
        'Content-Type': 'application/json',
    },
})

export async function request<T>(path: string, config: AxiosRequestConfig = {}): Promise<T> {
    try {
        const response = await client.request<ApiResponse<T>>({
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
        const response = await client.request<ApiResponse<T>>({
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
