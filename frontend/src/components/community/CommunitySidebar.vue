<script setup lang="ts">
import type { CommunityDetail } from '@/types/community'

defineProps<{
    community: CommunityDetail
}>()
</script>

<template>
    <aside class="community-side-column">
        <v-card class="community-widget community-about-card pa-5" variant="flat">
            <div class="community-about-heading">
                <div class="community-avatar size-lg" :class="`is-${community.tone}`">
                    {{ community.icon }}
                </div>
                <h2 class="text-h6 meow-heading">{{ community.name }}</h2>
            </div>

            <p class="community-about-description">{{ community.description }}</p>

            <div class="community-stats">
                <div class="community-stat">
                    <v-icon icon="mdi-account-multiple-outline" size="22" />
                    <div>
                        <strong>{{ community.members }}</strong>
                        <span>Members</span>
                    </div>
                </div>
                <div class="community-stat">
                    <v-icon icon="mdi-circle" size="16" color="success" />
                    <div>
                        <strong>{{ community.online }}</strong>
                        <span>Online</span>
                    </div>
                </div>
                <div class="community-stat">
                    <v-icon icon="mdi-cake-variant-outline" size="22" />
                    <span>{{ community.createdAt }}</span>
                </div>
            </div>

            <div class="community-sidebar-actions">
                <v-btn block color="primary" variant="flat" size="large">Join Community</v-btn>
                <v-btn block color="surface-variant" variant="flat" size="large">Create Post</v-btn>
            </div>
        </v-card>

        <v-card class="community-widget pa-5" variant="flat">
            <div class="widget-heading">
                <v-icon icon="mdi-shield-check-outline" color="primary" size="18" />
                <h3>Rules</h3>
            </div>
            <ol class="community-rules">
                <li v-for="rule in community.rules" :key="rule">{{ rule }}</li>
            </ol>
        </v-card>

        <div class="reference-footnote">
            <p>Meow Tutorial Platform © 2026</p>
            <div class="reference-footnote-links">
                <a href="#">Privacy</a>
                <a href="#">Terms</a>
                <a href="#">Help</a>
            </div>
        </div>
    </aside>
</template>
