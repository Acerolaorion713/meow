<script setup lang="ts">
import { ref } from 'vue'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import initialMarkdown from '@/assets/testMd.md?raw'

const markdownSource = ref(initialMarkdown)
</script>

<template>
    <v-container fluid class="px-6">
        <v-row class="align-start" dense>
            <v-col cols="12" lg="8">
                <v-card class="meow-surface mb-4" rounded="xl">
                    <v-img
                        src="https://images.unsplash.com/photo-1498050108023-c5249f4df085?w=1400&q=80"
                        height="420"
                        cover
                    >
                        <div class="d-flex align-center justify-center fill-height">
                            <v-btn icon size="64" color="white" variant="tonal">
                                <v-icon size="32" icon="mdi-play" />
                            </v-btn>
                        </div>
                    </v-img>
                </v-card>

                <v-card class="meow-surface pa-4" rounded="xl">
                    <div class="text-h5 meow-heading mb-2">
                        Full Stack React & Node.js Tutorial for Beginners
                    </div>
                    <div class="text-caption meow-muted mb-3">1.2M views • 2 months ago</div>
                    <div class="d-flex align-center ga-3">
                        <v-avatar size="42">
                            <v-img src="https://i.pravatar.cc/150?img=15" />
                        </v-avatar>
                        <div>
                            <div class="text-body-2 font-weight-semibold">CodeMaster</div>
                            <div class="text-caption meow-muted">1.2M subscribers</div>
                        </div>
                        <v-spacer />
                        <v-btn color="primary">Subscribe</v-btn>
                    </div>
                </v-card>
            </v-col>

            <v-col cols="12" lg="4">
                <v-card
                    class="markdown-panel pa-4 d-flex flex-column"
                    rounded="xl"
                    style="max-height: calc(100vh - 160px); overflow: auto"
                >
                    <div class="d-flex align-center mb-3">
                        <v-icon icon="mdi-book-open-variant" class="mr-2" />
                        <div class="text-subtitle-1 font-weight-semibold">Interactive Tutorial</div>
                    </div>
                    <MarkdownViewer :source="markdownSource" />
                </v-card>
            </v-col>
        </v-row>
    </v-container>
</template>
