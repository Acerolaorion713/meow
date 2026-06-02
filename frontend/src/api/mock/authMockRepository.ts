import { mockDelay } from '@/api/mock/mockDelay'
import { mockStore } from '@/api/mock/mockStore'
import type { AuthTokenDTO, CurrentUserDTO, LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'

export const authMockRepository = {
    login(payload: LoginPayload): Promise<LoginResponse> {
        return mockDelay(mockStore.login(payload.account))
    },
    register(_payload: RegisterPayload): Promise<void> {
        mockStore.register()
        return mockDelay(undefined)
    },
    logout(_refreshToken: string): Promise<void> {
        return mockDelay(undefined)
    },
    refresh(_refreshToken: string): Promise<AuthTokenDTO> {
        return mockDelay({ accessToken: 'mock-access-refreshed', refreshToken: 'mock-refresh-refreshed', tokenType: 'Bearer', expiresIn: 7200 })
    },
    getMe(): Promise<CurrentUserDTO> {
        return mockDelay(mockStore.getCurrentUser())
    },
}
