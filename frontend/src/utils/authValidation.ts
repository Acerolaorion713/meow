export interface AuthFormState {
    account: string
    username: string
    nickname: string
    email: string
    password: string
    confirmPassword: string
}

export function validateLogin(form: Pick<AuthFormState, 'account' | 'password'>): string | null {
    if (!form.account.trim()) {
        return '请输入用户名或邮箱。'
    }
    if (!form.password.trim()) {
        return '请输入密码。'
    }
    if (form.account.trim().length > 100) {
        return '账号长度不能超过 100 个字符。'
    }
    if (form.password.trim().length < 6 || form.password.trim().length > 20) {
        return '密码长度需为 6-20 个字符。'
    }
    return null
}

export function validateRegister(
    form: Pick<AuthFormState, 'username' | 'nickname' | 'email' | 'password' | 'confirmPassword'>,
): string | null {
    const username = form.username.trim()
    const nickname = form.nickname.trim()
    const email = form.email.trim()
    const password = form.password.trim()

    if (!username) {
        return '请输入用户名。'
    }
    if (username.length < 4 || username.length > 50) {
        return '用户名长度需为 4-50 个字符。'
    }
    if (!nickname) {
        return '请输入昵称。'
    }
    if (nickname.length < 2 || nickname.length > 50) {
        return '昵称长度需为 2-50 个字符。'
    }
    if (username.toLowerCase() === nickname.toLowerCase()) {
        return '用户名和昵称不能相同。'
    }
    if (!email) {
        return '请输入邮箱。'
    }
    if (!email.includes('@')) {
        return '请输入有效的邮箱地址。'
    }
    if (email.length > 100) {
        return '邮箱长度不能超过 100 个字符。'
    }
    if (!password) {
        return '请输入密码。'
    }
    if (password.length < 6 || password.length > 20) {
        return '密码长度需为 6-20 个字符。'
    }
    if (form.password !== form.confirmPassword) {
        return '两次输入的密码不一致。'
    }
    return null
}
