<script setup lang="ts">
import { computed, ref } from 'vue'
import VideoCard from '@/components/VideoCard.vue'

const tags = [
    'All',
    'Tutorials',
    'Programming',
    'Baking',
    'Design',
    'Woodworking',
    'Music',
    'Live',
    'Recently Uploaded',
]

const activeCategory = ref('All')

const videos = [
    {
        id: 'v1',
        title: 'Full Stack React & Node.js Tutorial for Beginners',
        thumbnail: 'https://images.unsplash.com/photo-1498050108023-c5249f4df085?w=1200&q=80',
        duration: '45:20',
        channel: 'CodeMaster',
        channelAvatar: 'https://i.pravatar.cc/150?img=15',
        views: '1.2M views',
        publishedAt: '2 months ago',
        category: 'Programming',
    },
    {
        id: 'v2',
        title: 'Mastering UI/UX Design in Figma: Complete Guide',
        thumbnail: 'https://images.unsplash.com/photo-1521737711867-e3b97375f902?w=1200&q=80',
        duration: '32:15',
        channel: 'DesignPro',
        channelAvatar: 'https://i.pravatar.cc/150?img=32',
        views: '850K views',
        publishedAt: '1 week ago',
        category: 'Design',
    },
    {
        id: 'v3',
        title: 'How to Bake the Perfect Chocolate Cake',
        thumbnail: 'https://images.unsplash.com/photo-1490474418585-ba9bad8fd0ea?w=1200&q=80',
        duration: '18:40',
        channel: 'Sweet Kitchen',
        channelAvatar: 'https://i.pravatar.cc/150?img=48',
        views: '2.5M views',
        publishedAt: '5 months ago',
        category: 'Baking',
    },
    {
        id: 'v4',
        title: 'Advanced Video Editing in Premiere Pro',
        thumbnail: 'https://images.unsplash.com/photo-1518770660439-4636190af475?w=1200&q=80',
        duration: '25:10',
        channel: 'CineTools',
        channelAvatar: 'https://i.pravatar.cc/150?img=12',
        views: '420K views',
        publishedAt: '3 weeks ago',
        category: 'Tutorials',
    },
    {
        id: 'v5',
        title: 'Build a Wooden Desk from Scratch',
        thumbnail: 'https://images.unsplash.com/photo-1505852679233-d9fd70aff56d?w=1200&q=80',
        duration: '40:12',
        channel: 'WoodWorks',
        channelAvatar: 'https://i.pravatar.cc/150?img=24',
        views: '640K views',
        publishedAt: '3 days ago',
        category: 'Woodworking',
    },
    {
        id: 'v6',
        title: 'Music Theory for Beginners',
        thumbnail: 'https://images.unsplash.com/photo-1464375117522-1311d6a5b81f?w=1200&q=80',
        duration: '22:30',
        channel: 'Harmony Lab',
        channelAvatar: 'https://i.pravatar.cc/150?img=40',
        views: '300K views',
        publishedAt: '6 days ago',
        category: 'Music',
    },
]

const heroVideos = computed(() => videos.slice(0, 5))

const heroScroll = ref<HTMLElement | null>(null)

function scrollHero(direction: 'left' | 'right'): void {
    const container = heroScroll.value
    if (!container) {
        return
    }
    const offset = container.clientWidth * 0.9
    container.scrollBy({ left: direction === 'left' ? -offset : offset, behavior: 'smooth' })
}

const filteredVideos = computed(() => {
    if (activeCategory.value === 'All') {
        return videos
    }
    return videos.filter((video) => video.category === activeCategory.value)
})
</script>

<template>
    <v-container fluid class="px-6">
        <v-row class="align-start" no-gutters>
            <v-col cols="12" lg="8" class="pr-lg-6">
                <div class="d-flex align-center justify-space-between mb-4">
                    <div>
                        <div class="text-overline text-uppercase">Trending Tutorials</div>
                        <div class="text-h5 meow-heading">Level up with curated, step-first learning.</div>
                    </div>
                    <div class="d-flex align-center ga-2">
                        <v-btn
                            icon="mdi-chevron-left"
                            variant="tonal"
                            density="comfortable"
                            class="hero-nav-btn"
                            @click="scrollHero('left')"
                        />
                        <v-btn
                            icon="mdi-chevron-right"
                            variant="tonal"
                            density="comfortable"
                            class="hero-nav-btn"
                            @click="scrollHero('right')"
                        />
                    </div>
                </div>

                <div ref="heroScroll" class="hero-scroll">
                    <div v-for="video in heroVideos" :key="video.id" class="hero-item">
                        <VideoCard :video="video" class="video-card-hover" />
                    </div>
                </div>
            </v-col>

            <v-col cols="12" lg="4" class="mt-6 mt-lg-0">
                <v-card
                    class="pa-4 continue-card video-card"
                    :to="`/watch/${videos[1].id}`"
                    link
                    variant="flat"
                >
                    <div class="d-flex align-center mb-4">
                        <v-icon icon="mdi-play-circle" class="mr-2" />
                        <div class="text-subtitle-1 font-weight-semibold">Continue Watching</div>
                    </div>
                    <div class="continue-media">
                        <v-img
                            src="https://images.unsplash.com/photo-1515879218367-8466d910aaa4?w=1200&q=80"
                            height="140"
                            cover
                            class="rounded-lg"
                        />
                    </div>
                    <div class="mt-4">
                        <div class="text-body-2 font-weight-semibold continue-title">
                            Mastering UI/UX Design in Figma: Complete Guide
                        </div>
                        <div class="text-caption meow-muted mt-1">12:45 of 32:15</div>
                        <v-progress-linear class="mt-3" :model-value="42" height="6" rounded color="primary" />
                    </div>
                </v-card>
            </v-col>
        </v-row>

        <v-row class="mt-8" no-gutters>
            <v-col cols="12" class="pr-lg-6">
                <v-chip-group v-model="activeCategory" class="home-chip-group" mandatory>
                    <v-chip
                        v-for="tag in tags"
                        :key="tag"
                        :value="tag"
                        :color="activeCategory === tag ? 'primary' : 'primary'"
                        :variant="activeCategory === tag ? 'flat' : 'outlined'"
                        class="mr-2 px-4 shadow-sm chip-interactive"
                        :class="{
                            'text-white elevation-2': activeCategory === tag,
                            'text-on-surface': activeCategory !== tag,
                        }"
                    >
                        {{ tag }}
                    </v-chip>
                </v-chip-group>
            </v-col>
        </v-row>

        <v-row dense class="mt-4">
            <v-col v-for="video in filteredVideos" :key="video.id" cols="12" sm="6" lg="4">
                <VideoCard :video="video" class="video-card-hover" />
            </v-col>
        </v-row>
    </v-container>
</template>

<style scoped>
.video-card-hover {
    transition: background-color 0.2s ease;
}

.video-card-hover:hover {
    background-color: color-mix(in srgb, rgb(var(--v-theme-on-surface)) 6%, transparent);
}

.chip-interactive {
    transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1) !important;
    border-color: rgba(var(--v-border-color), 0.1) !important;
    /* 强制边框极淡 */
}

.chip-interactive:hover {
    transform: translateY(-2px);
    /* 悬停浮起感 */
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.05) !important;
    /* 淡淡的投影 */
    background-color: var(--v-theme-surface-variant) !important;
}

.chip-interactive.v-chip--selected:hover {
    background-color: rgb(var(--v-theme-primary)) !important;
}

.chip-interactive:active {
    transform: translateY(0);
    /* 点击按下感 */
}

.hero-scroll {
    display: flex;
    gap: 16px;
    overflow-x: auto;
    padding-bottom: 8px;
    scroll-behavior: smooth;
    scroll-snap-type: x proximity;
}

.hero-item {
    flex: 0 0 300px;
    scroll-snap-align: start;
}

.hero-nav-btn {
    border-radius: 999px;
}
</style>
