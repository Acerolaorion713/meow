<script setup lang="ts">
const model = defineModel<boolean>({ required: true })
</script>

<template>
    <v-dialog v-model="model" width="360" persistent>
        <v-card class="creator-submit-dialog" variant="flat">
            <v-icon icon="mdi-check-circle" color="success" size="44" />
            <h3>提交成功</h3>
            <p>教程已提交审核，正在返回创作中心。</p>
        </v-card>
    </v-dialog>
</template>
