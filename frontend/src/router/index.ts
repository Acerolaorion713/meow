import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/app/AppShell.vue'
import CanvasShell from '@/layouts/canvas/CanvasShell.vue'
import AuthShell from '@/layouts/auth/AuthShell.vue'
import HomeView from '@/views/HomeView.vue'
import AuthView from '@/views/AuthView.vue'
import CanvasView from '@/views/CanvasView.vue'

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
            path: '/canvas/:id?',
            component: CanvasShell,
            children: [
                {
                    path: '',
                    name: 'canvas',
                    component: CanvasView,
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
