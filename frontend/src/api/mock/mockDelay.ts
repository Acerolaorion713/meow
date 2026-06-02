import { env } from '@/config/env'

export function mockDelay<T>(value: T, delayMs = env.debug ? 80 : 0): Promise<T> {
    if (delayMs <= 0) return Promise.resolve(value)
    return new Promise((resolve) => {
        window.setTimeout(() => {
            resolve(value)
        }, delayMs)
    })
}
