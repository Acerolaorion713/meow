export type CommunityCategoryId = 'all' | 'tech' | 'design' | 'entertainment' | 'lifestyle'
export type CommunityTone =
    | 'blue'
    | 'yellow'
    | 'purple'
    | 'pink'
    | 'orange'
    | 'teal'
    | 'green'
    | 'red'
    | 'gray'
    | 'rose'
    | 'indigo'
    | 'amber'
    | 'slate'
    | 'violet'
    | 'emerald'
    | 'cyan'
    | 'stone'

import type { HomeTutorialDTO } from '@/types/home'

export interface CommunityCategory {
    id: Exclude<CommunityCategoryId, 'all'>
    title: string
    icon: string
    iconColor: string
    communities: CommunitySummary[]
}

export interface CommunitySummary {
    id: string
    name: string
    description: string
    members: string
    icon: string
    tone: CommunityTone
}

export interface CommunityDetail extends CommunitySummary {
    online: string
    createdAt: string
    rules: string[]
}

export interface CommunityCategoriesDTO {
    categories: CommunityCategory[]
    defaults: {
        online: string
        createdAt: string
        rules: string[]
    }
}

export interface CommunityDirectoryViewModel extends CommunityCategoriesDTO {}

export interface CommunityTutorialDTO extends HomeTutorialDTO {
    communityIds: string[]
}
