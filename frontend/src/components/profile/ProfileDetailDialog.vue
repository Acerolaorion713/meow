<script setup lang="ts">
import { computed } from 'vue'
import AppPagination from '@/components/common/AppPagination.vue'
import type {
    ProfileDetailDialogType,
    ProfileFollowingCommunityViewModel,
    ProfileFollowingUserViewModel,
    ProfileLikeItemViewModel,
} from '@/types/profile'

const props = defineProps<{
    activeDialog: ProfileDetailDialogType | null
    likes: ProfileLikeItemViewModel[]
    followingUsers: ProfileFollowingUserViewModel[]
    followingCommunities: ProfileFollowingCommunityViewModel[]
    likesPage: number
    likesTotal: number
    likesSize: number
    followingUsersPage: number
    followingUsersTotal: number
    followingUsersSize: number
    followingCommunitiesPage: number
    followingCommunitiesTotal: number
    followingCommunitiesSize: number
    loading: boolean
    error: string | null
}>()

const emit = defineEmits<{
    close: []
    openTutorial: [id: number]
    openUser: [id: number]
    openCommunity: [id: number]
    updatePage: [page: number]
}>()

const isOpen = computed({
    get: () => props.activeDialog !== null,
    set: (value: boolean) => {
        if (!value) emit('close')
    },
})

const title = computed(() => {
    if (props.activeDialog === 'likes') return '最近点赞的教程'
    if (props.activeDialog === 'followingUsers') return '关注用户'
    if (props.activeDialog === 'followingCommunities') return '关注社区'
    return ''
})

const pagination = computed(() => {
    if (props.activeDialog === 'likes') {
        return { page: props.likesPage, total: props.likesTotal, size: props.likesSize, empty: props.likes.length === 0 }
    }
    if (props.activeDialog === 'followingUsers') {
        return {
            page: props.followingUsersPage,
            total: props.followingUsersTotal,
            size: props.followingUsersSize,
            empty: props.followingUsers.length === 0,
        }
    }
    if (props.activeDialog === 'followingCommunities') {
        return {
            page: props.followingCommunitiesPage,
            total: props.followingCommunitiesTotal,
            size: props.followingCommunitiesSize,
            empty: props.followingCommunities.length === 0,
        }
    }
    return null
})

function handleActivate(
    event: KeyboardEvent,
    action: () => void,
): void {
    if (event.key !== 'Enter' && event.key !== ' ') {
        return
    }

    event.preventDefault()
    action()
}
</script>

<template>
    <v-dialog v-model="isOpen" width="min(460px, 92vw)">
        <v-card class="profile-dialog-card" variant="flat">
            <div class="profile-dialog-header">
                <h3>{{ title }}</h3>
                <v-btn icon="mdi-close" variant="text" size="small" @click="emit('close')" />
            </div>

            <div v-if="loading" class="pa-4">
                <v-skeleton-loader type="list-item-avatar-two-line@3" />
            </div>

            <v-alert v-else-if="error" type="error" variant="tonal" class="ma-4">
                {{ error }}
            </v-alert>

            <v-list v-else-if="activeDialog === 'likes'" class="bg-transparent profile-dialog-list">
                <v-list-item
                    v-for="item in likes"
                    :key="item.tutorialId"
                    rounded="lg"
                    role="button"
                    tabindex="0"
                    @click="emit('openTutorial', item.tutorialId)"
                    @keydown="handleActivate($event, () => emit('openTutorial', item.tutorialId))"
                >
                    <template #prepend>
                        <v-avatar rounded="lg" size="44"><v-img :src="item.coverUrl || undefined" cover /></v-avatar>
                    </template>
                    <v-list-item-title>{{ item.title }}</v-list-item-title>
                    <v-list-item-subtitle>{{ item.authorName }} · {{ item.likedAtText }}</v-list-item-subtitle>
                    <template #append><v-icon icon="mdi-chevron-right" /></template>
                </v-list-item>
                <v-list-item v-if="!likes.length" title="暂无点赞记录" />
            </v-list>

            <v-list v-else-if="activeDialog === 'followingUsers'" class="bg-transparent profile-dialog-list">
                <v-list-item
                    v-for="item in followingUsers"
                    :key="item.id"
                    rounded="lg"
                    role="button"
                    tabindex="0"
                    @click="emit('openUser', item.id)"
                    @keydown="handleActivate($event, () => emit('openUser', item.id))"
                >
                    <template #prepend>
                        <v-avatar size="42"><v-img :src="item.avatarUrl || undefined" /></v-avatar>
                    </template>
                    <v-list-item-title>{{ item.displayName }}</v-list-item-title>
                    <v-list-item-subtitle>@{{ item.username }} · {{ item.levelText }}</v-list-item-subtitle>
                    <template #append><v-icon icon="mdi-chevron-right" /></template>
                </v-list-item>
                <v-list-item v-if="!followingUsers.length" title="暂无关注用户" />
            </v-list>

            <v-list v-else-if="activeDialog === 'followingCommunities'" class="bg-transparent profile-dialog-list">
                <v-list-item
                    v-for="item in followingCommunities"
                    :key="item.id"
                    rounded="lg"
                    role="button"
                    tabindex="0"
                    @click="emit('openCommunity', item.id)"
                    @keydown="handleActivate($event, () => emit('openCommunity', item.id))"
                >
                    <template #prepend>
                        <v-avatar rounded="lg" size="42"><v-img :src="item.coverUrl || undefined" /></v-avatar>
                    </template>
                    <v-list-item-title>{{ item.name }}</v-list-item-title>
                    <v-list-item-subtitle>{{ item.description }}</v-list-item-subtitle>
                    <template #append><v-icon icon="mdi-chevron-right" /></template>
                </v-list-item>
                <v-list-item v-if="!followingCommunities.length" title="暂无关注社区" />
            </v-list>

            <div v-if="!loading && !error && pagination && !pagination.empty && pagination.total > pagination.size" class="profile-dialog-pagination">
                <AppPagination
                    :page="pagination.page"
                    :total="pagination.total"
                    :size="pagination.size"
                    :disabled="loading"
                    aria-label="个人中心详情分页"
                    @update:page="emit('updatePage', $event)"
                />
            </div>
        </v-card>
    </v-dialog>
</template>
