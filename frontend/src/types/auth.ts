export interface UserProfile {
    id: number
    username: string
    nickname: string
    email: string
    avatarUrl?: string | null
    role: string
    status: string
    level: number
    createdAt: string
}

export type CurrentUserDTO = UserProfile

export interface LoginResponse {
    accessToken: string
    refreshToken: string
    tokenType: string
    expiresIn: number
    user: UserProfile
}

export type AuthTokenDTO = Omit<LoginResponse, 'user' | 'refreshToken'> & { refreshToken?: string }

export interface RegisterRequest {
    username: string
    nickname: string
    email: string
    password: string
}

export type RegisterPayload = RegisterRequest

export interface LoginRequest {
    account: string
    password: string
}

export type LoginPayload = LoginRequest

export interface AuthState {
    accessToken: string
    refreshToken: string
    user: UserProfile
}
