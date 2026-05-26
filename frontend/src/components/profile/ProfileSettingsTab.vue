<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import type { ProfileSettingsDTO, ProfileUserDTO } from '@/types/profile'
import '@/styles/auth.scss'

defineProps<{
    user: ProfileUserDTO
    settings: ProfileSettingsDTO | null
}>()

const isPasswordDialogOpen = ref(false)
const showCurrentPassword = ref(false)
const showNewPassword = ref(false)
const showConfirmPassword = ref(false)
const passwordSuccess = ref(false)
const passwordError = ref<string | null>(null)
const passwordForm = reactive({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
})

const canSubmitPassword = computed(
    () =>
        passwordForm.currentPassword.trim().length > 0 &&
        passwordForm.newPassword.trim().length > 0 &&
        passwordForm.confirmPassword.trim().length > 0,
)

function resetPasswordDialog(): void {
    passwordForm.currentPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
    passwordError.value = null
    passwordSuccess.value = false
    showCurrentPassword.value = false
    showNewPassword.value = false
    showConfirmPassword.value = false
}

function openPasswordDialog(): void {
    resetPasswordDialog()
    isPasswordDialogOpen.value = true
}

function submitPasswordChange(): void {
    passwordSuccess.value = false
    passwordError.value = null

    if (!canSubmitPassword.value) {
        passwordError.value = '请填写完整密码信息'
        return
    }

    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
        passwordError.value = '两次输入的新密码不一致'
        return
    }

    passwordSuccess.value = true
}
</script>

<template>
    <div class="settings-stack">
        <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
            <h3>
                <v-icon icon="mdi-account-outline" color="primary" />
                &#20010;&#20154;&#36164;&#26009;
            </h3>
            <div class="settings-grid">
                <v-text-field
                    label="&#26174;&#31034;&#21517;&#31216;"
                    :model-value="user.displayName"
                />
                <v-text-field label="&#29992;&#25143;&#21517;" :model-value="user.username" />
            </div>
            <v-textarea label="&#31616;&#20171;" :model-value="user.bio" rows="3" />
            <v-btn color="primary">&#20445;&#23384;&#36164;&#26009;</v-btn>

            <v-divider class="my-7" />

            <div class="password-action-row">
                <div>
                    <h3><v-icon icon="mdi-key-outline" /> 修改密码</h3>
                    <p>通过弹窗验证当前密码并设置新的登录密码。</p>
                </div>
                <v-btn
                    color="on-surface"
                    variant="flat"
                    prepend-icon="mdi-lock-reset"
                    @click="openPasswordDialog"
                >
                    修改密码
                </v-btn>
            </div>
        </v-card>

        <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
            <h3>
                <v-icon icon="mdi-bell-outline" color="primary" /> &#23398;&#20064;&#20559;&#22909;
            </h3>
            <div class="preference-row">
                <div>
                    <strong>&#23398;&#20064;&#25552;&#37266;</strong>
                    <span
                        >&#25552;&#37266;&#25105;&#32487;&#32493;&#26410;&#23436;&#25104;&#30340;&#25945;&#31243;</span
                    >
                </div>
                <v-switch :model-value="settings?.learningReminders" color="primary" hide-details />
            </div>
            <div class="preference-row">
                <div>
                    <strong>&#31038;&#21306;&#20114;&#21160;</strong>
                    <span
                        >&#26377;&#20154;&#22238;&#22797;&#25105;&#30340;&#35780;&#35770;&#26102;&#21457;&#36865;&#36890;&#30693;</span
                    >
                </div>
                <v-switch
                    :model-value="settings?.communityInteractions"
                    color="primary"
                    hide-details
                />
            </div>
        </v-card>

        <v-card class="danger-card pa-5" variant="flat">
            <h3>&#21361;&#38505;&#25805;&#20316;</h3>
            <p>
                &#21024;&#38500;&#36134;&#21495;&#21518;&#26080;&#27861;&#24674;&#22797;&#65292;&#35831;&#35880;&#24910;&#25805;&#20316;&#12290;
            </p>
            <v-btn color="error" variant="tonal" prepend-icon="mdi-delete-outline">
                &#21024;&#38500;&#36134;&#21495;
            </v-btn>
        </v-card>

        <v-dialog
            v-model="isPasswordDialogOpen"
            width="min(420px, 92vw)"
            @after-leave="resetPasswordDialog"
        >
            <v-card class="auth-card pa-6">
                <div class="text-h5 meow-heading mb-1">修改密码</div>
                <div class="text-body-2 meow-muted mb-6">请输入当前密码，并确认两次新密码。</div>

                <v-alert v-if="passwordError" type="error" variant="tonal" class="mb-4">
                    {{ passwordError }}
                </v-alert>
                <v-alert v-if="passwordSuccess" type="success" variant="tonal" class="mb-4">
                    密码修改信息已提交
                </v-alert>

                <v-form @submit.prevent="submitPasswordChange">
                    <v-text-field
                        v-model="passwordForm.currentPassword"
                        label="当前密码"
                        :type="showCurrentPassword ? 'text' : 'password'"
                        prepend-inner-icon="mdi-lock-outline"
                        :append-inner-icon="showCurrentPassword ? 'mdi-eye-off' : 'mdi-eye'"
                        variant="outlined"
                        class="mb-3"
                        required
                        @click:append-inner="showCurrentPassword = !showCurrentPassword"
                    />

                    <v-text-field
                        v-model="passwordForm.newPassword"
                        label="新密码"
                        :type="showNewPassword ? 'text' : 'password'"
                        prepend-inner-icon="mdi-lock-reset"
                        :append-inner-icon="showNewPassword ? 'mdi-eye-off' : 'mdi-eye'"
                        variant="outlined"
                        class="mb-3"
                        required
                        @click:append-inner="showNewPassword = !showNewPassword"
                    />

                    <v-text-field
                        v-model="passwordForm.confirmPassword"
                        label="确认新密码"
                        :type="showConfirmPassword ? 'text' : 'password'"
                        prepend-inner-icon="mdi-lock-check-outline"
                        :append-inner-icon="showConfirmPassword ? 'mdi-eye-off' : 'mdi-eye'"
                        variant="outlined"
                        required
                        @click:append-inner="showConfirmPassword = !showConfirmPassword"
                    />

                    <v-btn color="primary" block class="mt-3" type="submit">更新密码</v-btn>
                    <v-btn block variant="plain" class="mt-3" @click="isPasswordDialogOpen = false"
                        >取消</v-btn
                    >
                </v-form>
            </v-card>
        </v-dialog>
    </div>
</template>
