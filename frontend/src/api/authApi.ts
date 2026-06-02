import { authRepository } from '@/api/repository'
import type { AuthTokenDTO, CurrentUserDTO, LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'

export const authApi = {
    login(payload: LoginPayload): Promise<LoginResponse> {
        return authRepository.login(payload)
    },
    register(payload: RegisterPayload): Promise<void> {
        return authRepository.register(payload)
    },
    logout(refreshToken: string): Promise<void> {
        return authRepository.logout(refreshToken)
    },
    refresh(refreshToken: string): Promise<AuthTokenDTO> {
        return authRepository.refresh(refreshToken)
    },
    getMe(): Promise<CurrentUserDTO> {
        return authRepository.getMe()
    },
}
