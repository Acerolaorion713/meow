import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/app/AppShell.vue'
import AuthView from '@/layouts/auth/AuthView.vue'
import CanvasView from '@/layouts/canvas/CanvasView.vue'
import CommunityDirectoryView from '@/layouts/community/CommunityDirectoryView.vue'
import CommunityView from '@/layouts/community/CommunityView.vue'
import HomeView from '@/layouts/home/HomeView.vue'
import PublicProfileView from '@/layouts/profile/PublicProfileView.vue'
import ProfileView from '@/layouts/profile/ProfileView.vue'
import { useAuthStore } from '@/stores/auth'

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
                {
                    path: 'community',
                    name: 'community',
                    component: CommunityDirectoryView,
                },
                {
                    path: 'community/:id',
                    name: 'community-detail',
                    component: CommunityView,
                },
                {
                    path: 'profile',
                    name: 'profile',
                    component: ProfileView,
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'users/:userId',
                    name: 'public-profile',
                    component: PublicProfileView,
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

router.beforeEach((to) => {
    if (to.meta.requiresAuth) {
        const authStore = useAuthStore()
        if (!authStore.isAuthenticated) {
            return {
                path: '/auth',
                query: {
                    redirect: to.fullPath,
                },
            }
        }
    }

    return true
})

export default router
