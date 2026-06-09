export interface AuthFormState {
    account: string
    username: string
    nickname: string
    email: string
    password: string
    confirmPassword: string
}

const PASSWORD_RULE_TEXT = '正确格式：密码长度需为 6-20 个字符，并且至少包含数字、字母、特殊字符中的两类。'

export function validateLogin(form: Pick<AuthFormState, 'account' | 'password'>): string | null {
    const account = form.account.trim()
    const password = form.password.trim()

    if (!account) {
        return '请输入用户名或邮箱。'
    }
    if (!password) {
        return '请输入密码。'
    }
    if (account.length > 100) {
        return '账号长度不能超过 100 个字符。'
    }
    if (password.length < 6 || password.length > 20) {
        return `密码长度需为 6-20 个字符。${PASSWORD_RULE_TEXT}`
    }
    return null
}

function getPasswordCategoryCount(password: string): number {
    const hasDigit = /\d/.test(password)
    const hasLetter = /[a-zA-Z]/.test(password)
    const hasSpecial = /[^a-zA-Z0-9]/.test(password)

    return [hasDigit, hasLetter, hasSpecial].filter(Boolean).length
}

function passwordCategoryDescription(password: string): string {
    const categories: string[] = []
    if (/\d/.test(password)) categories.push('数字')
    if (/[a-zA-Z]/.test(password)) categories.push('字母')
    if (/[^a-zA-Z0-9]/.test(password)) categories.push('特殊字符')
    return categories.length ? `当前只检测到：${categories.join('、')}。` : '当前没有检测到数字、字母或特殊字符。'
}

export function validateRegister(
    form: Pick<AuthFormState, 'username' | 'nickname' | 'email' | 'password' | 'confirmPassword'>,
): string | null {
    const username = form.username.trim()
    const nickname = form.nickname.trim()
    const email = form.email.trim()
    const password = form.password.trim()

    if (!username) {
        return '请输入用户名。正确格式：用户名长度需为 4-50 个字符。'
    }
    if (username.length < 4 || username.length > 50) {
        return `用户名长度不符合要求，当前为 ${String(username.length)} 个字符。正确格式：用户名长度需为 4-50 个字符。`
    }
    if (!nickname) {
        return '请输入昵称。正确格式：昵称长度需为 2-50 个字符。'
    }
    if (nickname.length < 2 || nickname.length > 50) {
        return `昵称长度不符合要求，当前为 ${String(nickname.length)} 个字符。正确格式：昵称长度需为 2-50 个字符。`
    }
    if (!email) {
        return '请输入邮箱。正确格式示例：name@example.com。'
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        return '邮箱格式不正确。正确格式示例：name@example.com。'
    }
    if (email.length > 100) {
        return `邮箱长度不能超过 100 个字符，当前为 ${String(email.length)} 个字符。`
    }
    if (!password) {
        return `请输入密码。${PASSWORD_RULE_TEXT}`
    }
    if (password.length < 6 || password.length > 20) {
        return `密码长度不符合要求，当前为 ${String(password.length)} 个字符。${PASSWORD_RULE_TEXT}`
    }
    if (getPasswordCategoryCount(password) < 2) {
        return `密码复杂度不符合要求。${passwordCategoryDescription(password)}${PASSWORD_RULE_TEXT}`
    }
    if (form.password !== form.confirmPassword) {
        return '两次输入的密码不一致，请重新确认密码。'
    }
    return null
}
