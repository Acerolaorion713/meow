<script setup lang="ts">
const mainLinks = [
    { title: 'Home', icon: 'mdi-home', to: '/' },
    { title: 'Shorts', icon: 'mdi-play-box', to: '/shorts' },
    { title: 'Subscriptions', icon: 'mdi-play-circle-outline', to: '/subscriptions' },
]

const youLinks = [
    { title: 'Library', icon: 'mdi-folder-outline', to: '/library' },
    { title: 'History', icon: 'mdi-history', to: '/history' },
    { title: 'Your videos', icon: 'mdi-video-outline', to: '/your-videos' },
    { title: 'Watch later', icon: 'mdi-clock-outline', to: '/watch-later' },
    { title: 'Liked videos', icon: 'mdi-thumb-up-outline', to: '/liked-videos' },
]
// 删除了 exploreLinks
</script>

<template>
    <!-- 添加 no-scrollbar 类名 -->
    <v-list nav density="comfortable" class="pt-4 no-scrollbar bg-transparent sidebar-list">
        <v-list-item
            v-for="item in mainLinks"
            :key="item.title"
            :title="item.title"
            :prepend-icon="item.icon"
            :to="item.to"
            class="sidebar-item"
        />

        <v-divider class="my-3 mx-4" />

        <v-list-subheader class="text-uppercase text-xs font-weight-bold px-6"
            >You</v-list-subheader
        >
        <v-list-item
            v-for="item in youLinks"
            :key="item.title"
            :title="item.title"
            :prepend-icon="item.icon"
            :to="item.to"
            class="sidebar-item"
        />

        <v-divider class="my-3 mx-4" />

        <div class="px-6 pb-6 text-[10px] text-gray-500 leading-snug opacity-70">
            <div>About Press Copyright Contact us Creators</div>
            <div class="mt-1">Terms Privacy Policy & Safety</div>
            <div class="mt-3">© 2026 Meow LLC</div>
        </div>
    </v-list>
</template>
