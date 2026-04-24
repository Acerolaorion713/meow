import katex from '@vscode/markdown-it-katex'
import hljs from 'highlight.js'
import MarkdownItCopyCode from 'markdown-it-copy-code'
import MarkdownIt, { type Options as MarkdownItOptions, type PluginSimple } from 'markdown-it'
// @ts-expect-error: markdown-it-mark lacks type definitions
import mark from 'markdown-it-mark'
// @ts-expect-error: markdown-it-quote lacks type definitions
import markdownQuote from 'markdown-it-quote'

const escapeHtml = MarkdownIt().utils.escapeHtml

const highlight: (str: string, lang: string) => string = (str, lang) => {
    if (lang && hljs.getLanguage(lang)) {
        try {
            const highlighted = hljs.highlight(str, { language: lang }).value;
            return `<pre class="hljs"><code class="language-${lang}">${highlighted}</code></pre>`;
        } catch (__) { }
    }
    // 兜底方案：如果没有指定语言或解析失败，使用默认转义
    return `<pre class="hljs"><code>${md.utils.escapeHtml(str)}</code></pre>`;
}

const md = new MarkdownIt({
    html: true,
    breaks: true,
    linkify: true,
    highlight,
}).use(mark).use(markdownQuote)

const katexPlugin = katex as unknown as PluginSimple & { default?: PluginSimple }
md.use(katexPlugin.default ?? katexPlugin)

md.use(MarkdownItCopyCode, {
    containerClass: 'markdown-copy-code-container',
    buttonClass: 'markdown-copy-code-button',
    copySVGClass: 'markdown-copy-code-copy',
    doneSVGClass: 'markdown-copy-code-done',
    copySVG:
        '<svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true"><path fill="currentColor" d="M16 1H6a2 2 0 0 0-2 2v12h2V3h10zm3 4H10a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2m0 16H10V7h9z"/></svg>',
    doneSVG:
        '<svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true"><path fill="currentColor" d="M9 16.2 4.8 12l-1.4 1.4L9 19 21 7l-1.4-1.4z"/></svg>',
})

const defaultValidateLink = md.validateLink

md.validateLink = (url: string): boolean => {
    if (url.startsWith('action://')) {
        return true
    }
    return defaultValidateLink(url)
}

export function renderContent(content: string): string {
    if (!content) {
        return ''
    }

    return md.render(content)
}
