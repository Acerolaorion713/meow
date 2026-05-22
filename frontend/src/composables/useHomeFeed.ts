import { computed, ref } from 'vue'

export type HomeViewMode = 'card' | 'compact'

export interface HomeVideo {
    id: string
    title: string
    summary: string
    thumbnail: string
    duration: string
    channel: string
    channelAvatar: string
    views: string
    likes: string
    comments: string
    publishedAt: string
    category: string
}

export interface HomeCommunity {
    id: string
    name: string
    members?: string
    growth?: string
    tone: string
}

const tags = [
    'All',
    'Tutorials',
    'Programming',
    'Baking',
    'Design',
    'Woodworking',
    'Music',
    'Live',
    'Recently Uploaded',
]

const videos: HomeVideo[] = [
    {
        id: 'v1',
        title: 'Full Stack React & Node.js Tutorial for Beginners',
        summary:
            'Learn how to build a full-stack app from scratch using React, Node.js, and MongoDB. This tutorial walks through setup, APIs, and deployment.',
        thumbnail: 'https://images.unsplash.com/photo-1498050108023-c5249f4df085?w=1200&q=80',
        duration: '45:20',
        channel: 'CodeMaster',
        channelAvatar: 'https://i.pravatar.cc/150?img=15',
        views: '1.2M views',
        likes: '4.2K',
        comments: '342',
        publishedAt: '2 months ago',
        category: 'Programming',
    },
    {
        id: 'v2',
        title: 'Mastering UI/UX Design in Figma: Complete Guide',
        summary:
            'A complete guide to building a consistent design system in Figma with components, tokens, and handoff tips.',
        thumbnail: 'https://images.unsplash.com/photo-1521737711867-e3b97375f902?w=1200&q=80',
        duration: '32:15',
        channel: 'DesignPro',
        channelAvatar: 'https://i.pravatar.cc/150?img=32',
        views: '850K views',
        likes: '869',
        comments: '189',
        publishedAt: '1 week ago',
        category: 'Design',
    },
    {
        id: 'v3',
        title: 'How to Bake the Perfect Chocolate Cake',
        summary:
            'From ingredients to frosting, bake a moist chocolate cake with pro tips for texture and flavor.',
        thumbnail: 'https://images.unsplash.com/photo-1490474418585-ba9bad8fd0ea?w=1200&q=80',
        duration: '18:40',
        channel: 'Sweet Kitchen',
        channelAvatar: 'https://i.pravatar.cc/150?img=48',
        views: '2.5M views',
        likes: '713',
        comments: '132',
        publishedAt: '5 months ago',
        category: 'Baking',
    },
    {
        id: 'v4',
        title: 'Advanced Video Editing in Premiere Pro',
        summary:
            'Advanced editing techniques covering color grading, motion graphics, and efficient timeline workflows.',
        thumbnail: 'https://images.unsplash.com/photo-1518770660439-4636190af475?w=1200&q=80',
        duration: '25:10',
        channel: 'CineTools',
        channelAvatar: 'https://i.pravatar.cc/150?img=12',
        views: '420K views',
        likes: '639',
        comments: '33',
        publishedAt: '3 weeks ago',
        category: 'Tutorials',
    },
    {
        id: 'v5',
        title: 'DIY Woodworking: Build a Coffee Table',
        summary:
            'Measure, cut, and finish a modern coffee table with beginner-friendly tools and joinery tips.',
        thumbnail: 'https://images.unsplash.com/photo-1505852679233-d9fd70aff56d?w=1200&q=80',
        duration: '40:12',
        channel: 'WoodWorks',
        channelAvatar: 'https://i.pravatar.cc/150?img=24',
        views: '640K views',
        likes: '486',
        comments: '58',
        publishedAt: '3 days ago',
        category: 'Woodworking',
    },
    {
        id: 'v6',
        title: 'Music Theory for Beginners',
        summary:
            'Understand scales, chords, and rhythm with practical examples you can apply immediately.',
        thumbnail: 'https://images.unsplash.com/photo-1464375117522-1311d6a5b81f?w=1200&q=80',
        duration: '22:30',
        channel: 'Harmony Lab',
        channelAvatar: 'https://i.pravatar.cc/150?img=40',
        views: '300K views',
        likes: '300',
        comments: '27',
        publishedAt: '6 days ago',
        category: 'Music',
    },
]

const followedCommunities: HomeCommunity[] = [
    { id: 'r/reactjs', name: 'r/reactjs', members: '345K members', tone: 'primary' },
    { id: 'r/webdev', name: 'r/webdev', members: '1.2M members', tone: 'secondary' },
    { id: 'r/ui_design', name: 'r/UI_Design', members: '89K members', tone: 'info' },
]

const trendingCommunities: HomeCommunity[] = [
    { id: 'r/baking', name: 'r/baking', growth: '+12% this week', tone: 'warning' },
    { id: 'r/woodworking', name: 'r/woodworking', growth: '+5% this week', tone: 'amber' },
]

export function useHomeFeed() {
    const viewMode = ref<HomeViewMode>('card')
    const activeCategory = ref('All')
    const expandedSummaries = ref<Record<string, boolean>>({})

    const filteredVideos = computed(() => {
        if (activeCategory.value === 'All') {
            return videos
        }
        return videos.filter((video) => video.category === activeCategory.value)
    })

    const continueWatchingVideo = computed(() => videos[1] ?? videos[0] ?? null)

    function toggleSummary(id: string): void {
        expandedSummaries.value = {
            ...expandedSummaries.value,
            [id]: !expandedSummaries.value[id],
        }
    }

    function isSummaryOpen(id: string): boolean {
        return Boolean(expandedSummaries.value[id])
    }

    return {
        viewMode,
        tags,
        activeCategory,
        filteredVideos,
        continueWatchingVideo,
        followedCommunities,
        trendingCommunities,
        toggleSummary,
        isSummaryOpen,
    }
}
