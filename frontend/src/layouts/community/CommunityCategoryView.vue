<script setup lang="ts">
import CommunityDirectoryCard from '@/components/community/CommunityDirectoryCard.vue'
import { useCommunityDirectory } from '@/composables/community/useCommunityDirectory'
import '@/styles/community.scss'

const { activeCategory, categoryTabs, visibleCategories, toggleCategory, isCategoryExpanded } =
    useCommunityDirectory()
</script>

<template>
    <v-container fluid class="community-page community-directory-page">
        <div class="community-directory-shell">
            <header class="community-directory-hero">
                <div class="community-hero-icon">
                    <v-icon icon="mdi-compass-outline" size="26" />
                </div>
                <div>
                    <h1 class="text-h5 meow-heading">探索社区分类</h1>
                    <p class="text-body-2 meow-muted">发现新的兴趣主题，参与更多讨论</p>
                </div>
            </header>

            <v-chip-group v-model="activeCategory" class="community-category-tabs" mandatory>
                <v-chip
                    v-for="tab in categoryTabs"
                    :key="tab.id"
                    :value="tab.id"
                    :variant="activeCategory === tab.id ? 'flat' : 'outlined'"
                    :color="activeCategory === tab.id ? 'on-surface' : 'primary'"
                    class="community-tab-chip"
                    :class="{ 'is-active': activeCategory === tab.id }"
                >
                    {{ tab.title }}
                </v-chip>
            </v-chip-group>

            <div class="community-directory-sections">
                <section
                    v-for="category in visibleCategories"
                    :key="category.id"
                    class="community-directory-section"
                >
                    <div class="community-directory-section-heading">
                        <v-icon :icon="category.icon" :color="category.iconColor" size="22" />
                        <h2 class="text-h6 meow-heading">{{ category.title }}</h2>
                    </div>

                    <div class="community-directory-grid">
                        <CommunityDirectoryCard
                            v-for="community in isCategoryExpanded(category.id)
                                ? category.communities
                                : category.communities.slice(0, 6)"
                            :key="community.id"
                            :community="community"
                        />
                    </div>

                    <div
                        v-if="category.communities.length > 6 && activeCategory === 'all'"
                        class="community-more-row"
                    >
                        <v-btn
                            variant="tonal"
                            rounded="pill"
                            :append-icon="
                                isCategoryExpanded(category.id)
                                    ? 'mdi-chevron-up'
                                    : 'mdi-chevron-down'
                            "
                            @click="toggleCategory(category.id)"
                        >
                            {{ isCategoryExpanded(category.id) ? '收起' : '展开更多推荐' }}
                        </v-btn>
                    </div>
                </section>
            </div>
        </div>
    </v-container>
</template>
