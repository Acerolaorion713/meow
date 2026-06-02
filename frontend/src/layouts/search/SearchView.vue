<script setup lang="ts">
import { useSearchResults } from '@/composables/useSearchResults'
import '@/styles/search.scss'

const { query, page, view, loading, error, updateQuery, load } = useSearchResults()

const tabs = [
    { value: 'ALL', label: '全部' },
    { value: 'TUTORIAL', label: '教程' },
    { value: 'USER', label: '作者' },
    { value: 'COMMUNITY', label: '社区' },
] as const

const sorts = [
    { value: 'RELEVANCE', label: '相关度优先' },
    { value: 'LATEST', label: '最新发布' },
    { value: 'HOT', label: '最热推荐' },
] as const
</script>

<template>
    <v-container class="search-page" fluid>
        <h1 class="search-title">搜索 "{{ query.q || '全部内容' }}" 的结果</h1>

        <section class="search-toolbar">
            <div class="search-pills" role="tablist">
                <v-btn
                    v-for="tab in tabs"
                    :key="tab.value"
                    :color="query.type === tab.value ? 'surface-variant' : undefined"
                    :variant="query.type === tab.value ? 'flat' : 'outlined'"
                    class="search-pill"
                    :class="{ 'search-pill--active': query.type === tab.value }"
                    @click="updateQuery({ type: tab.value, page: 1 })"
                >
                    {{ tab.label }}
                </v-btn>
            </div>
            <v-select
                :model-value="query.sort"
                :items="sorts"
                item-title="label"
                item-value="value"
                density="compact"
                variant="outlined"
                hide-details
                class="search-sort"
                menu-icon="mdi-filter-variant"
                @update:model-value="updateQuery({ sort: $event, page: 1 })"
            />
        </section>

        <v-alert v-if="error" type="error" variant="tonal" class="mb-4" :text="error">
            <template #append><v-btn variant="text" @click="load">重试</v-btn></template>
        </v-alert>
        <v-skeleton-loader v-if="loading" type="article, article, article" />

        <section v-else class="search-results">
            <v-empty-state v-if="page.total === 0" icon="mdi-magnify-close" title="没有找到结果" text="换一个关键词或切换类型试试。" />

            <v-card
                v-for="tutorial in view.tutorials"
                :key="`tutorial-${tutorial.id}`"
                class="search-tutorial-card"
                variant="flat"
                link
                @click="$router.push(`/canvas/${tutorial.id}`)"
            >
                <v-img :src="tutorial.thumbnail" width="250" height="130" cover class="search-tutorial-card__cover">
                    <div class="search-duration">{{ tutorial.duration }}</div>
                </v-img>
                <div class="search-tutorial-card__body">
                    <div class="search-card-head">
                        <h2>{{ tutorial.title }}</h2>
                        <v-chip size="x-small" color="primary" variant="tonal">标题匹配</v-chip>
                    </div>
                    <p>{{ tutorial.summary }}</p>
                    <div class="search-card-meta">
                        <v-avatar size="24"><v-img :src="tutorial.channelAvatar" /></v-avatar>
                        <strong>{{ tutorial.channel }}</strong>
                        <span>·</span>
                        <span>{{ tutorial.publishedLabel }}</span>
                        <span class="search-card-stat"><v-icon icon="mdi-thumb-up-outline" size="15" />{{ tutorial.likes }}</span>
                        <span class="search-card-stat"><v-icon icon="mdi-comment-outline" size="15" />{{ tutorial.comments }}</span>
                    </div>
                </div>
            </v-card>

            <v-card v-for="user in view.users" :key="`user-${user.id}`" class="result-card" variant="flat">
                <v-avatar size="58"><v-img :src="user.avatarUrl ?? '/mock/assets/images/placeholders/avatar.svg'" /></v-avatar>
                <div class="result-card__body">
                    <h3>{{ user.nickname }}</h3>
                    <p class="meow-muted">@{{ user.username }} · {{ user.level }} · {{ user.tutorialCount }} 个教程 · {{ user.followerCount }} 粉丝</p>
                </div>
                <v-chip :color="user.followed ? 'success' : 'primary'" variant="tonal">{{ user.followed ? '已关注' : '未关注' }}</v-chip>
                <v-btn class="result-action" variant="outlined" size="small" @click="$router.push(`/users/${user.id}`)">主页</v-btn>
            </v-card>

            <v-card v-for="community in view.communities" :key="`community-${community.id}`" class="result-card" variant="flat">
                <v-avatar size="56" rounded="lg"><v-img :src="community.avatarUrl ?? '/mock/assets/images/placeholders/community.svg'" /></v-avatar>
                <div class="result-card__body">
                    <h3>{{ community.name }}</h3>
                    <p class="meow-muted">{{ community.slug }} · {{ community.tutorialCount }} 个教程 · {{ community.followerCount }} 关注</p>
                    <p>{{ community.description }}</p>
                </div>
                <v-chip :color="community.followed ? 'success' : 'primary'" variant="tonal">{{ community.followed ? '已关注' : '未关注' }}</v-chip>
                <v-btn class="result-action" variant="outlined" size="small" @click="$router.push(`/community/${community.slug}`)">进入</v-btn>
            </v-card>
        </section>

        <v-pagination
            v-if="page.total > query.size"
            :model-value="query.page"
            :length="Math.ceil(page.total / query.size)"
            class="mt-4"
            @update:model-value="updateQuery({ page: $event })"
        />
    </v-container>
</template>
