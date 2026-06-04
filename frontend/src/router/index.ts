import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/app/AppShell.vue'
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
                    component: () => import('@/layouts/home/HomeView.vue'),
                },
                {
                    path: 'community',
                    name: 'community',
                    component: () => import('@/layouts/community/CommunityDirectoryView.vue'),
                },
                {
                    path: 'community/:id',
                    name: 'community-detail',
                    component: () => import('@/layouts/community/CommunityView.vue'),
                },
                {
                    path: 'search',
                    name: 'search',
                    component: () => import('@/layouts/search/SearchView.vue'),
                },
                {
                    path: 'creator',
                    name: 'creator',
                    component: () => import('@/layouts/creator/CreatorCenterView.vue'),
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'creator/new',
                    name: 'creator-new',
                    component: () => import('@/layouts/creator/CreatorUploadView.vue'),
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'creator/upload',
                    redirect: '/creator/new',
                },
                {
                    path: 'creator/:tutorialId/upload',
                    name: 'creator-upload',
                    component: () => import('@/layouts/creator/CreatorUploadView.vue'),
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'creator/:tutorialId/edit',
                    name: 'creator-edit',
                    component: () => import('@/layouts/creator/CreatorEditView.vue'),
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'creator/:tutorialId/preview',
                    name: 'creator-preview',
                    component: () => import('@/layouts/creator/CreatorPreviewView.vue'),
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'admin/reviews',
                    name: 'admin-reviews',
                    component: () => import('@/layouts/admin/AdminReviewsView.vue'),
                    meta: {
                        requiresAuth: true,
                        requiresAdmin: true,
                    },
                },
                {
                    path: 'admin/reviews/:tutorialId',
                    name: 'admin-review-detail',
                    component: () => import('@/layouts/admin/AdminReviewDetailView.vue'),
                    meta: {
                        requiresAuth: true,
                        requiresAdmin: true,
                    },
                },
                {
                    path: 'profile',
                    name: 'profile',
                    component: () => import('@/layouts/profile/ProfileView.vue'),
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'users/:userId',
                    name: 'public-profile',
                    component: () => import('@/layouts/profile/PublicProfileView.vue'),
                },
            ],
        },
        {
            path: '/canvas/:id?',
            name: 'canvas',
            component: () => import('@/layouts/canvas/CanvasView.vue'),
        },
        {
            path: '/auth',
            name: 'auth',
            redirect: (to) => ({
                path: '/',
                query: {
                    auth: '1',
                    ...(typeof to.query.redirect === 'string' ? { redirect: to.query.redirect } : {}),
                },
            }),
        },
        {
            path: '/:pathMatch(.*)*',
            redirect: '/',
        },
    ],
})

router.beforeEach((to, from) => {
    if (to.meta.requiresAuth) {
        const authStore = useAuthStore()
        if (!authStore.isAuthenticated) {
            const fallbackPath = from.name ? from.path : '/'
            return {
                path: fallbackPath,
                query: {
                    ...(from.name ? from.query : {}),
                    auth: '1',
                    redirect: to.fullPath,
                },
            }
        }

        if (to.meta.requiresAdmin && authStore.user?.role !== 'ADMIN') {
            return '/'
        }
    }

    return true
})

export default router
