<script setup lang="ts">
import type { ProfileSettingsDTO, ProfileUserDTO } from '@/types/profile'

defineProps<{
    user: ProfileUserDTO
    settings: ProfileSettingsDTO | null
}>()
</script>

<template>
    <div class="settings-stack">
        <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
            <h3><v-icon icon="mdi-account-outline" color="primary" /> &#20010;&#20154;&#36164;&#26009;</h3>
            <div class="settings-grid">
                <v-text-field label="&#26174;&#31034;&#21517;&#31216;" :model-value="user.displayName" />
                <v-text-field label="&#29992;&#25143;&#21517;" :model-value="user.username" />
            </div>
            <v-textarea label="&#31616;&#20171;" :model-value="user.bio" rows="3" />
            <v-btn color="primary">&#20445;&#23384;&#36164;&#26009;</v-btn>

            <v-divider class="my-7" />

            <h3><v-icon icon="mdi-key-outline" /> &#20462;&#25913;&#23494;&#30721;</h3>
            <div class="password-fields">
                <v-text-field label="&#24403;&#21069;&#23494;&#30721;" type="password" />
                <v-text-field label="&#26032;&#23494;&#30721;" type="password" />
                <v-text-field label="&#30830;&#35748;&#26032;&#23494;&#30721;" type="password" />
            </div>
            <v-btn color="on-surface" variant="flat">&#26356;&#26032;&#23494;&#30721;</v-btn>
        </v-card>

        <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
            <h3><v-icon icon="mdi-bell-outline" color="primary" /> &#23398;&#20064;&#20559;&#22909;</h3>
            <div class="preference-row">
                <div>
                    <strong>&#23398;&#20064;&#25552;&#37266;</strong>
                    <span>&#25552;&#37266;&#25105;&#32487;&#32493;&#26410;&#23436;&#25104;&#30340;&#25945;&#31243;</span>
                </div>
                <v-switch :model-value="settings?.learningReminders" color="primary" hide-details />
            </div>
            <div class="preference-row">
                <div>
                    <strong>&#31038;&#21306;&#20114;&#21160;</strong>
                    <span>&#26377;&#20154;&#22238;&#22797;&#25105;&#30340;&#35780;&#35770;&#26102;&#21457;&#36865;&#36890;&#30693;</span>
                </div>
                <v-switch :model-value="settings?.communityInteractions" color="primary" hide-details />
            </div>
        </v-card>

        <v-card class="danger-card pa-5" variant="flat">
            <h3>&#21361;&#38505;&#25805;&#20316;</h3>
            <p>&#21024;&#38500;&#36134;&#21495;&#21518;&#26080;&#27861;&#24674;&#22797;&#65292;&#35831;&#35880;&#24910;&#25805;&#20316;&#12290;</p>
            <v-btn color="error" variant="tonal" prepend-icon="mdi-delete-outline">
                &#21024;&#38500;&#36134;&#21495;
            </v-btn>
        </v-card>
    </div>
</template>
