export const MOCK_BASE = '/mock'

export const MOCK_API = {
  auth: `${MOCK_BASE}/api/auth.json`,
  home: `${MOCK_BASE}/api/home.json`,
  canvas: `${MOCK_BASE}/api/canvas.json`,
  profile: `${MOCK_BASE}/api/profile.json`,
  users: `${MOCK_BASE}/api/users.json`,
  communities: `${MOCK_BASE}/api/communities.json`,
  search: `${MOCK_BASE}/api/search.json`,
  creator: `${MOCK_BASE}/api/creator.json`,
  admin: `${MOCK_BASE}/api/admin.json`,
  resources: `${MOCK_BASE}/api/resources.json`,
} as const

export const MOCK_MEDIA = {
  tutorial101: {
    source: `${MOCK_BASE}/media/tutorials/101/source.md`,
    cover: `${MOCK_BASE}/media/tutorials/101/cover.svg`,
    poster: `${MOCK_BASE}/media/tutorials/101/poster.jpg`,
    uploadSource: `${MOCK_BASE}/media/tutorials/101/upload-source.mp4`,
    hls: `${MOCK_BASE}/media/tutorials/101/hls/master.m3u8`,
    subtitleZhCN: `${MOCK_BASE}/media/tutorials/101/subtitles/zh-CN.vtt`,
  },
  avatars: {
    alice: `${MOCK_BASE}/media/avatars/alice.svg`,
    bob: `${MOCK_BASE}/media/avatars/bob.svg`,
    admin: `${MOCK_BASE}/media/avatars/admin.svg`,
  },
  placeholders: {
    avatar: `${MOCK_BASE}/media/placeholders/avatar.svg`,
    cover: `${MOCK_BASE}/media/placeholders/cover.svg`,
    community: `${MOCK_BASE}/media/placeholders/community.svg`,
    textTutorial: `${MOCK_BASE}/media/placeholders/text-tutorial.svg`,
  },
} as const
