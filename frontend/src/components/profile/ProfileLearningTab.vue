<script setup lang="ts">
import type { ProfileLearningDTO } from '@/types/profile'

defineProps<{
    learning: ProfileLearningDTO[]
}>()

const emit = defineEmits<{
    openTutorial: [id: string | number]
}>()

function progressPercent(currentStep: number, totalSteps: number): number {
    if (totalSteps <= 0) return 0
    return Math.round((currentStep / totalSteps) * 100)
}
</script>

<template>
    <div class="profile-list">
        <v-card
            v-for="item in learning"
            :key="item.id"
            class="learning-card pa-4 pa-sm-5"
            variant="flat"
            link
            @click="emit('openTutorial', item.tutorial.id)"
        >
            <v-img :src="item.tutorial.cover?.url" cover class="learning-cover">
                <v-chip class="ma-3" color="surface" size="small" variant="flat">
                    {{ item.tutorial.category }}
                </v-chip>
            </v-img>
            <div class="learning-body">
                <div class="learning-heading">
                    <h3>{{ item.tutorial.title }}</h3>
                    <v-chip
                        :color="item.status === 'COMPLETED' ? 'success' : 'primary'"
                        variant="tonal"
                        size="small"
                        :prepend-icon="item.status === 'COMPLETED' ? 'mdi-check-circle-outline' : 'mdi-play-outline'"
                    >
                        <span v-if="item.status === 'COMPLETED'">&#24050;&#23436;&#25104;</span>
                        <span v-else>&#23398;&#20064;&#20013;</span>
                    </v-chip>
                </div>
                <div class="profile-meta">
                    <span><v-icon icon="mdi-clock-outline" /> &#26368;&#36817;&#23398;&#20064;&#65306;{{ item.lastLearningTime }}</span>
                    <span>
                        <v-icon icon="mdi-chart-bar" />
                        &#31532; {{ item.currentStep }} / {{ item.totalSteps }} &#27493;
                    </span>
                </div>
                <div class="learning-progress">
                    <div>
                        <span>&#25972;&#20307;&#36827;&#24230;</span>
                        <strong>{{ progressPercent(item.currentStep, item.totalSteps) }}%</strong>
                    </div>
                    <v-progress-linear
                        :model-value="progressPercent(item.currentStep, item.totalSteps)"
                        height="8"
                        rounded
                        :color="item.status === 'COMPLETED' ? 'success' : 'primary'"
                    />
                </div>
                <v-btn color="primary" class="learning-action" append-icon="mdi-chevron-right">
                    <span v-if="item.status === 'COMPLETED'">&#22797;&#20064;&#25945;&#31243;</span>
                    <span v-else>&#32487;&#32493;&#23398;&#20064;</span>
                </v-btn>
            </div>
        </v-card>
    </div>
</template>
