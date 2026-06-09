import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/app/AppShell.vue'
import { useAuthStore } from '@/stores/auth'

interface AuthRouteLike {
    matched: { meta: { requiresAuth?: unknown; requiresAdmin?: unknown } }[]
    fullPath: string
}

export function isProtectedRoute(route: AuthRouteLike): boolean {
    return route.matched.some((record) => record.meta.requiresAuth)
}

function isAdminRoute(route: AuthRouteLike): boolean {
    return route.matched.some((record) => record.meta.requiresAdmin)
}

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
                    component: () => import('@/layouts/creator/CreatorNewView.vue'),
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

export function resolvePostLoginRedirect(rawRedirect: unknown, role?: string | null): string {
    if (typeof rawRedirect !== 'string' || !rawRedirect.startsWith('/')) return '/'
    if (rawRedirect.startsWith('//')) return '/'

    const resolved = router.resolve(rawRedirect)
    if (!resolved.matched.length) return '/'
    if (isAdminRoute(resolved) && role !== 'ADMIN') return '/'
    return resolved.fullPath
}

function authRedirectFrom(route: AuthRouteLike) {
    return {
        path: '/',
        query: {
            auth: '1',
            redirect: route.fullPath,
        },
    }
}

router.beforeEach((to) => {
    if (to.meta.requiresAuth) {
        const authStore = useAuthStore()
        if (!authStore.isAuthenticated) {
            return authRedirectFrom(to)
        }

        if (to.meta.requiresAdmin && authStore.user?.role !== 'ADMIN') {
            return '/'
        }
    }

    return true
})

if (typeof window !== 'undefined') {
    let handlingAuthExpired = false
    window.addEventListener('meow:auth-expired', () => {
        if (handlingAuthExpired) return
        handlingAuthExpired = true
        const current = router.currentRoute.value
        const redirect = isProtectedRoute(current) ? authRedirectFrom(current) : true
        void Promise.resolve(redirect === true ? undefined : router.replace(redirect)).finally(() => {
            window.setTimeout(() => {
                handlingAuthExpired = false
            }, 0)
        })
    })
}

export default router
