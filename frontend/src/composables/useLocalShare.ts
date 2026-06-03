export interface ShareTarget {
    title: string
    url: string
    text?: string
}

export function useLocalShare() {
    async function share(target: ShareTarget): Promise<'shared' | 'copied'> {
        const shareApi = Reflect.get(navigator, 'share')
        if (typeof shareApi === 'function') {
            await shareApi.call(navigator, {
                title: target.title,
                text: target.text ?? target.title,
                url: target.url,
            })
            return 'shared'
        }

        await navigator.clipboard.writeText(target.url)
        return 'copied'
    }

    function getTutorialShareUrl(tutorialId: string | number): string {
        return `${window.location.origin}/canvas/${String(tutorialId)}`
    }

    return {
        share,
        getTutorialShareUrl,
    }
}
