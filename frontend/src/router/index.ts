import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/app/AppShell.vue'
import AuthView from '@/layouts/auth/AuthView.vue'
import CanvasView from '@/layouts/canvas/CanvasView.vue'
import HomeView from '@/layouts/home/HomeView.vue'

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
            name: 'canvas',
            component: CanvasView,
        },
        {
            path: '/auth',
            name: 'auth',
            component: AuthView,
        },
        {
            path: '/:pathMatch(.*)*',
            redirect: '/',
        },
    ],
})

export default router
