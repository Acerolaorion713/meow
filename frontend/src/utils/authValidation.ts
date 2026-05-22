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
        return 'Please enter your username or email.'
    }
    if (!form.password.trim()) {
        return 'Please enter your password.'
    }
    if (form.account.trim().length > 100) {
        return 'Account must be at most 100 characters.'
    }
    if (form.password.trim().length < 6 || form.password.trim().length > 20) {
        return 'Password must be 6-20 characters.'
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
        return 'Username is required.'
    }
    if (username.length < 4 || username.length > 50) {
        return 'Username must be 4-50 characters.'
    }
    if (!nickname) {
        return 'Nickname is required.'
    }
    if (nickname.length < 2 || nickname.length > 50) {
        return 'Nickname must be 2-50 characters.'
    }
    if (username.toLowerCase() === nickname.toLowerCase()) {
        return 'Username and nickname must be different.'
    }
    if (!email) {
        return 'Email is required.'
    }
    if (!email.includes('@')) {
        return 'Please enter a valid email address.'
    }
    if (email.length > 100) {
        return 'Email must be at most 100 characters.'
    }
    if (!password) {
        return 'Password is required.'
    }
    if (password.length < 6 || password.length > 20) {
        return 'Password must be 6-20 characters.'
    }
    if (form.password !== form.confirmPassword) {
        return 'Passwords do not match.'
    }
    return null
}
