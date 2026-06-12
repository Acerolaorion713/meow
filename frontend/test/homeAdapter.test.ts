import { shallowMount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import { adaptHomeTutorial } from '../src/api/home/homeAdapter'
import HomeVideoCard from '../src/components/home/HomeVideoCard.vue'
import type { HomeTutorialDTO } from '../src/types/home'

function tutorial(durationMs: number | null): HomeTutorialDTO {
    return {
        id: 101,
        title: 'Real duration tutorial',
        summary: 'Uses backend duration',
        cover: { resourceId: 1, url: '/file/public/covers/101.jpg' },
        durationMs,
        publishedAt: '2026-06-07T00:00:00Z',
        author: {
            id: 7,
            nickname: 'Creator',
            avatar: null,
        },
        stats: {
            viewCount: 12,
            likeCount: 3,
            commentCount: 2,
            saveCount: 1,
        },
        viewerState: {
            liked: false,
            saved: false,
        },
    }
}

describe('home duration display', () => {
    const stubs = {
        'v-card': { template: '<div><slot /></div>' },
        'v-avatar': { template: '<div><slot /></div>' },
        'v-img': { template: '<div><slot /></div>' },
        'v-chip': { template: '<span><slot /></span>' },
        'v-tooltip': { template: '<div><slot name="activator" :props="{}" /><slot /></div>' },
        'v-btn': { template: '<button><slot /></button>' },
        'v-icon': { template: '<i />' },
        'v-divider': { template: '<hr />' },
    }

    it('formats backend durationMs for home cards without falling back to two seconds', () => {
        const video = adaptHomeTutorial(tutorial(28433))

        expect(video.durationMs).toBe(28433)
        expect(video.duration).toBe('0:28')
        expect(video.duration).not.toBe('0:02')
        expect(video.duration).not.toBe('00:02')
    })

    it('renders the duration chip only when a positive backend duration exists', () => {
        const video = adaptHomeTutorial(tutorial(28433))
        const wrapper = shallowMount(HomeVideoCard, {
            props: { video },
            global: {
                stubs,
            },
        })

        expect(wrapper.findAll('span').some((node) => node.text() === '0:28')).toBe(true)

        const zeroDuration = shallowMount(HomeVideoCard, {
            props: { video: adaptHomeTutorial(tutorial(0)) },
            global: {
                stubs,
            },
        })

        expect(zeroDuration.findAll('span').some((node) => /^(\d+:)?\d{2}$/.test(node.text()))).toBe(false)

        const nullDuration = shallowMount(HomeVideoCard, {
            props: { video: adaptHomeTutorial(tutorial(null)) },
            global: {
                stubs,
            },
        })

        expect(nullDuration.findAll('span').some((node) => /^(\d+:)?\d{2}$/.test(node.text()))).toBe(false)
    })
})
