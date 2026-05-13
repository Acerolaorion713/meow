import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/app/AppShell.vue'
import WatchShell from '@/layouts/watch/WatchShell.vue'
import AuthShell from '@/layouts/auth/AuthShell.vue'
import HomeView from '@/views/HomeView.vue'
import AuthView from '@/views/AuthView.vue'
import WatchView from '@/views/WatchView.vue'

const router = createRouter({
    history: createWebHistory(import.meta.env.BASE_URL),
    routes: [
        {
            path: '/',
            component: AppShell,
            children: [
                {
                    path: '',
                    name: 'home',
                    component: HomeView,
                },
            ],
        },
        {
            path: '/watch/:id?',
            component: WatchShell,
            children: [
                {
                    path: '',
                    name: 'watch',
                    component: WatchView,
                },
            ],
        },
        {
            path: '/auth',
            component: AuthShell,
            children: [
                {
                    path: '',
                    name: 'auth',
                    component: AuthView,
                },
            ],
        },
        {
            path: '/:pathMatch(.*)*',
            redirect: '/',
        },
    ],
})

export default router
