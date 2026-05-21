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

export interface LoginResponse {
    accessToken: string
    refreshToken: string
    tokenType: string
    expiresIn: number
    user: UserProfile
}

export interface RegisterPayload {
    username: string
    nickname: string
    email: string
    password: string
}

export interface LoginPayload {
    account: string
    password: string
}

export interface AuthState {
    accessToken: string
    refreshToken: string
    user: UserProfile
}
