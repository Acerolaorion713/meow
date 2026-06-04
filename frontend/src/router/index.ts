import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/app/AppShell.vue'
import AdminReviewDetailView from '@/layouts/admin/AdminReviewDetailView.vue'
import AdminReviewsView from '@/layouts/admin/AdminReviewsView.vue'
import CanvasView from '@/layouts/canvas/CanvasView.vue'
import CommunityDirectoryView from '@/layouts/community/CommunityDirectoryView.vue'
import CommunityView from '@/layouts/community/CommunityView.vue'
import CreatorCenterView from '@/layouts/creator/CreatorCenterView.vue'
import CreatorEditView from '@/layouts/creator/CreatorEditView.vue'
import CreatorPreviewView from '@/layouts/creator/CreatorPreviewView.vue'
import CreatorUploadView from '@/layouts/creator/CreatorUploadView.vue'
import HomeView from '@/layouts/home/HomeView.vue'
import PublicProfileView from '@/layouts/profile/PublicProfileView.vue'
import ProfileView from '@/layouts/profile/ProfileView.vue'
import SearchView from '@/layouts/search/SearchView.vue'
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
                    path: 'search',
                    name: 'search',
                    component: SearchView,
                },
                {
                    path: 'creator',
                    name: 'creator',
                    component: CreatorCenterView,
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'creator/new',
                    name: 'creator-new',
                    component: CreatorUploadView,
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
                    component: CreatorUploadView,
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'creator/:tutorialId/edit',
                    name: 'creator-edit',
                    component: CreatorEditView,
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'creator/:tutorialId/preview',
                    name: 'creator-preview',
                    component: CreatorPreviewView,
                    meta: {
                        requiresAuth: true,
                    },
                },
                {
                    path: 'admin/reviews',
                    name: 'admin-reviews',
                    component: AdminReviewsView,
                    meta: {
                        requiresAuth: true,
                        requiresAdmin: true,
                    },
                },
                {
                    path: 'admin/reviews/:tutorialId',
                    name: 'admin-review-detail',
                    component: AdminReviewDetailView,
                    meta: {
                        requiresAuth: true,
                        requiresAdmin: true,
                    },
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
