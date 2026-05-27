import type { AuthTokenDTO, CurrentUserDTO, LoginPayload, LoginResponse, RegisterPayload } from '@/types/auth'

const USERS_URL = '/mock/data/auth/users.json'

async function loadUsers(): Promise<CurrentUserDTO[]> {
    const response = await fetch(USERS_URL)
    if (!response.ok) throw new Error(`${USERS_URL} load failed (${String(response.status)})`)
    return response.json() as Promise<CurrentUserDTO[]>
}

function tokenFor(user: CurrentUserDTO): LoginResponse {
    return {
        accessToken: `mock-access-${String(user.id)}`,
        refreshToken: `mock-refresh-${String(user.id)}`,
        tokenType: 'Bearer',
        expiresIn: 3600,
        user,
    }
}

export async function loginMockApi(payload: LoginPayload): Promise<LoginResponse> {
    const users = await loadUsers()
    const user = users.find((item) => item.username === payload.account || item.email === payload.account) ?? users[0]
    if (!user) throw new Error('Mock user not found')
    return tokenFor(user)
}

export function registerMockApi(payload: RegisterPayload): Promise<void> {
    if (!payload.username || !payload.email || !payload.password) throw new Error('Invalid register payload')
    return Promise.resolve()
}

export function logoutMockApi(): Promise<void> {
    return Promise.resolve()
}

export function refreshMockApi(refreshToken: string): Promise<AuthTokenDTO> {
    return Promise.resolve({
        accessToken: refreshToken.replace('mock-refresh', 'mock-access'),
        refreshToken,
        tokenType: 'Bearer',
        expiresIn: 3600,
    })
}

export async function getCurrentUserMockApi(): Promise<CurrentUserDTO> {
    const users = await loadUsers()
    const user = users[0]
    if (!user) throw new Error('Mock user not found')
    return user
}
