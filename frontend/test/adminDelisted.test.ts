import { flushPromises, mount, shallowMount } from '@vue/test-utils'
import { computed, reactive, ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import AdminReviewHeader from '../src/components/admin/AdminReviewHeader.vue'
import CreatorTutorialTable from '../src/components/creator/CreatorTutorialTable.vue'

const mocks = vi.hoisted(() => ({
    push: vi.fn(),
    restoreTutorial: vi.fn(),
    loadReviews: vi.fn(),
    loadDetail: vi.fn(),
}))

vi.mock('vue-router', () => ({
    useRouter: () => ({ push: mocks.push }),
}))

vi.mock('@/api/admin', () => ({
    adminReviewRepository: {
        restoreTutorial: mocks.restoreTutorial,
        delistTutorial: vi.fn(),
    },
}))

const delistedItem = vi.hoisted(() => ({
    id: 1001,
    title: '已下架教程',
    summary: 'summary',
    coverUrl: null,
    status: 'DELETED',
    reviewStatus: 'APPROVED',
    submittedAt: '2026-06-01T00:00:00Z',
    reviewedAt: null,
    rejectedReason: null,
    publishedAt: '2026-06-01T00:00:00Z',
    deletedAt: '2026-06-02T00:00:00Z',
    canRestore: true,
    updatedAt: '2026-06-02T00:00:00Z',
    creator: { id: 1, username: 'creator', nickname: 'Creator', avatarUrl: null },
    community: { id: 2, name: 'Community', slug: 'community' },
    primaryVideo: { id: 3, playbackType: 'HLS', durationMs: 1000 },
    hasSource: true,
    hasSubtitle: true,
}))

vi.mock('@/composables/admin', () => ({
    useAdminReviews: () => ({
        overview: ref({ pendingCount: 0, approvedCount: 0, rejectedCount: 0, delistedCount: 1 }),
        page: reactive({ items: [delistedItem], page: 1, size: 20, total: 1, hasNext: false }),
        loading: ref(false),
        error: ref(null),
        status: ref('DELISTED'),
        currentPage: ref(1),
        updateFilters: vi.fn(),
        load: mocks.loadReviews,
    }),
    useAdminReviewDetail: () => ({
        detail: ref({
            tutorial: {
                id: 1001,
                title: '已下架教程',
                summary: 'summary',
                coverUrl: null,
                status: 'DELETED',
                reviewStatus: 'APPROVED',
                submittedAt: '2026-06-01T00:00:00Z',
                reviewedAt: null,
                rejectedReason: null,
                publishedAt: '2026-06-01T00:00:00Z',
                deletedAt: '2026-06-02T00:00:00Z',
                canRestore: true,
                createdAt: '2026-06-01T00:00:00Z',
                updatedAt: '2026-06-02T00:00:00Z',
            },
            creator: { id: 1, nickname: 'Creator', avatarUrl: null },
            community: { id: 2, name: 'Community', slug: 'community' },
            source: { url: '/source.md' },
            video: { id: 3, playbackType: 'HLS', playbackUrl: '/video.m3u8', posterUrl: null, durationMs: 1000, tracks: [] },
            structureCheck: { issues: [], parsedSteps: [], markdown: { status: 'SUCCESS' }, steps: { total: 0 }, subtitle: { status: 'READY' } },
            reviewRecords: [],
        }),
        sourceMarkdown: ref('## Step 1'),
        drafts: ref([]),
        loading: ref(false),
        error: ref(null),
        load: mocks.loadDetail,
        approve: vi.fn(),
        reject: vi.fn(),
    }),
    useAdminStepAudit: () => ({
        headerStatus: computed(() => ({ label: '未审核', icon: 'mdi-shield-alert-outline', className: 'admin-review-status--pending' })),
        reviewedCount: computed(() => 0),
        unreviewedCount: computed(() => 0),
        issueCount: computed(() => 0),
        issueDrafts: computed(() => []),
        activePage: ref(1),
        activeStep: computed(() => null),
        activeDraft: computed(() => null),
        stepMenu: ref(false),
        visibleStepPages: computed(() => []),
        stepStatusLabel: vi.fn(() => '未审核'),
        stepStatusClass: vi.fn(() => 'admin-review-status--pending'),
        draftForPage: vi.fn(() => null),
        buildRejectReason: vi.fn(() => ''),
        setStep: vi.fn(),
        goStep: vi.fn(),
        markStep: vi.fn(),
    }),
    useAdminStructureCheck: () => ({
        hasBlockingStructureError: ref(false),
        hasStructureWarning: ref(false),
        hasSubtitle: ref(true),
        missingTimestampSteps: ref([]),
        displayedStructureIssues: ref([]),
        groupedStructureIssues: ref([]),
        totalSteps: ref(0),
    }),
}))

vi.mock('@/composables/common', () => ({
    useSearchHistory: () => ({
        history: ref([]),
        addHistory: vi.fn(),
        removeHistory: vi.fn(),
        clearHistory: vi.fn(),
    }),
}))

const globalStubs = {
    'v-container': { template: '<div><slot /></div>' },
    'v-card': { template: '<div><slot /></div>' },
    'v-img': { template: '<div />' },
    'v-icon': { props: ['icon'], template: '<i>{{ icon }}</i>' },
    'v-chip': { template: '<span><slot /></span>' },
    'v-empty-state': { props: ['title', 'text'], template: '<div>{{ title }} {{ text }}</div>' },
    'v-progress-linear': { template: '<div />' },
    'v-pagination': { template: '<div />' },
    'v-dialog': { template: '<div><slot /></div>' },
    'v-card-title': { template: '<div><slot /></div>' },
    'v-card-text': { template: '<div><slot /></div>' },
    'v-card-actions': { template: '<div><slot /></div>' },
    'v-spacer': { template: '<span />' },
    'v-textarea': { template: '<textarea />' },
    'v-snackbar': { template: '<div><slot /></div>' },
    'v-alert': { template: '<div><slot /></div>' },
    'v-tooltip': { template: '<span><slot name="activator" :props="{}" /><slot /></span>' },
    'v-btn': { props: ['icon', 'prependIcon'], template: '<button v-bind="$attrs" @click="$emit(\'click\', $event)"><slot />{{ icon }}{{ prependIcon }}</button>' },
    SearchHistoryCombobox: { template: '<input />' },
}

describe('admin delisted governance UI', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        mocks.restoreTutorial.mockResolvedValue({})
        Object.defineProperty(window, 'matchMedia', {
            writable: true,
            value: vi.fn().mockImplementation(() => ({
                matches: false,
                media: '',
                onchange: null,
                addListener: vi.fn(),
                removeListener: vi.fn(),
                addEventListener: vi.fn(),
                removeEventListener: vi.fn(),
                dispatchEvent: vi.fn(),
            })),
        })
    })

    it('shows delisted list items as 已下架 and restores them without showing 已通过', async () => {
        const AdminReviewsView = (await import('../src/layouts/admin/AdminReviewsView.vue')).default
        const wrapper = mount(AdminReviewsView, { global: { stubs: globalStubs } })

        expect(wrapper.get('.admin-status-chip').text()).toContain('已下架')
        expect(wrapper.text()).toContain('恢复上架')
        expect(wrapper.get('.admin-status-chip').text()).not.toContain('已通过')

        await wrapper.get('[aria-label="恢复上架"]').trigger('click')
        await wrapper.findAll('button').find((button) => button.text().includes('确认恢复'))?.trigger('click')
        await flushPromises()

        expect(mocks.restoreTutorial).toHaveBeenCalledWith(1001)
        expect(mocks.loadReviews).toHaveBeenCalled()
        expect(wrapper.text()).toContain('教程已恢复上架')
    })

    it('renders the detail header in readonly delisted mode and emits restore', async () => {
        const wrapper = mount(AdminReviewHeader, {
            props: {
                title: '已下架教程',
                status: { label: '已下架', icon: 'mdi-delete-clock-outline', className: 'admin-status--delisted' },
                reviewedCount: 0,
                draftCount: 0,
                approveDisabled: true,
                actionMode: 'delisted',
                restoreLoading: false,
            },
            global: { stubs: globalStubs },
        })

        expect(wrapper.text()).toContain('已下架')
        expect(wrapper.text()).toContain('恢复上架')
        expect(wrapper.text()).not.toContain('通过')
        expect(wrapper.text()).not.toContain('驳回')

        await wrapper.findAll('button').find((button) => button.text().includes('恢复上架'))?.trigger('click')

        expect(wrapper.emitted('restore')?.length).toBeGreaterThan(0)
    })

    it('renders AdminReviewDetailView in readonly delisted mode and restores via admin restore API', async () => {
        const AdminReviewDetailView = (await import('../src/layouts/admin/AdminReviewDetailView.vue')).default
        const wrapper = mount(AdminReviewDetailView, {
            global: {
                stubs: {
                    ...globalStubs,
                    AdminReviewVideoPanel: { template: '<div />' },
                    AdminReviewStepCard: { template: '<div />' },
                    AdminReviewMetaCard: { template: '<div />' },
                    AdminReviewStructureCard: { template: '<div />' },
                    AdminReviewStepList: { props: ['readonly'], template: '<div>{{ readonly ? "只读步骤" : "标记问题 通过步骤" }}</div>' },
                    AdminReviewActionBar: { template: '<div>确认通过</div>' },
                    RejectReasonDialog: { template: '<div>确认驳回</div>' },
                },
            },
        })

        expect(wrapper.text()).toContain('已下架')
        expect(wrapper.text()).toContain('恢复上架')
        expect(wrapper.text()).toContain('只读步骤')
        expect(wrapper.text()).not.toContain('通过步骤')
        expect(wrapper.text()).not.toContain('确认通过')
        expect(wrapper.text()).not.toContain('确认驳回')
        expect(wrapper.text()).not.toContain('驳回')

        await wrapper.findAll('button').find((button) => button.text().includes('恢复上架'))?.trigger('click')
        await flushPromises()

        expect(mocks.restoreTutorial).toHaveBeenCalledWith(1001)
        expect(mocks.push).toHaveBeenCalledWith({ path: '/admin/reviews', query: { view: 'DELISTED' } })
        expect(wrapper.text()).toContain('已恢复上架')
    })
})

describe('creator table delisted fallback', () => {
    it('filters admin-delisted tutorials and hides dangerous actions', () => {
        const wrapper = shallowMount(CreatorTutorialTable, {
            props: {
                page: {
                    items: [
                        {
                            id: 1001,
                            title: '管理员已下架',
                            summary: 'summary',
                            status: 'DELETED',
                            reviewStatus: 'APPROVED',
                            community: { id: 2, name: 'Community', slug: 'community' },
                            coverUrl: null,
                            primaryVideo: { id: 3, status: 'READY', playbackType: 'HLS', playbackUrl: '/video.m3u8', posterUrl: null, durationMs: 1000 },
                            hasSource: true,
                            hasSubtitle: true,
                            updatedAt: '2026-06-02T00:00:00Z',
                            deletedAt: '2026-06-02T00:00:00Z',
                        },
                    ],
                    page: 1,
                    size: 20,
                    total: 1,
                    hasNext: false,
                },
            },
            global: { stubs: globalStubs },
        })

        expect(wrapper.text()).not.toContain('管理员已下架')
        expect(wrapper.text()).not.toContain('继续编辑')
        expect(wrapper.text()).not.toContain('预览')
        expect(wrapper.text()).not.toContain('撤回为草稿')
    })
})
