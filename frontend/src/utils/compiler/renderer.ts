import katex from '@vscode/markdown-it-katex'
import hljs from 'highlight.js'
import MarkdownItCopyCode from 'markdown-it-copy-code'
import MarkdownIt, { type PluginSimple } from 'markdown-it'
// @ts-expect-error: markdown-it-mark lacks type definitions
import mark from 'markdown-it-mark'
// @ts-expect-error: markdown-it-quote lacks type definitions
import markdownQuote from 'markdown-it-quote'

let currentParaIndex = 0

interface MarkdownTokenLike {
    type: string
}

type RuleName =
    | 'paragraph_open'
    | 'heading_open'
    | 'table_open'
    | 'bullet_list_open'
    | 'ordered_list_open'
    | 'fence'
    | 'math_block'

const blockRules: RuleName[] = [
    'paragraph_open',
    'heading_open',
    'table_open',
    'bullet_list_open',
    'ordered_list_open',
    'fence',
    'math_block',
]

function isParagraphInsideList(tokens: MarkdownTokenLike[], idx: number): boolean {
    let listDepth = 0

    for (let i = 0; i < idx; i += 1) {
        const token = tokens[i]
        if (typeof token === 'undefined') {
            continue
        }

        if (token.type === 'bullet_list_open' || token.type === 'ordered_list_open') {
            listDepth += 1
            continue
        }

        if (token.type === 'bullet_list_close' || token.type === 'ordered_list_close') {
            listDepth = Math.max(0, listDepth - 1)
        }
    }

    return listDepth > 0
}

function nextParaIndex(): string {
    currentParaIndex += 1
    return String(currentParaIndex)
}

function addDataParaToOpeningTag(html: string, dataPara: string): string {
    const openingTagMatch = /^<([a-zA-Z][\w-]*)\b/.exec(html)
    if (!openingTagMatch) {
        return html
    }
    const tagName = openingTagMatch[1]
    if (typeof tagName === 'undefined') {
        return html
    }
    const openTagRegex = new RegExp(`^<${tagName}\\b`)
    return html.replace(openTagRegex, `<${tagName} data-para="${dataPara}"`)
}

function isBlockSyntaxLine(line: string): boolean {
    return (
        /^#{1,6}\s/.test(line) ||
        /^>\s?/.test(line) ||
        /^([-*+]\s|\d+\.\s)/.test(line) ||
        /^\|.*\|$/.test(line) ||
        /^[:\-\s|]+$/.test(line) ||
        line.startsWith('```') ||
        /^---+$/.test(line) ||
        /^\[\[.*\]\]/.test(line)
    )
}

function normalizeParagraphsByNewline(content: string): string {
    const lines = content.split(/\r?\n/)
    const normalized: string[] = []
    let inCodeFence = false

    for (let i = 0; i < lines.length; i += 1) {
        const line = lines[i]
        if (typeof line === 'undefined') {
            continue
        }

        const trimmed = line.trim()

        if (trimmed.startsWith('```')) {
            inCodeFence = !inCodeFence
            normalized.push(line)
            continue
        }

        if (inCodeFence) {
            normalized.push(line)
            continue
        }

        normalized.push(line)

        if (trimmed === '') {
            continue
        }

        const nextLine = lines[i + 1]
        if (typeof nextLine === 'undefined') {
            continue
        }

        const nextTrimmed = nextLine.trim()
        if (nextTrimmed === '') {
            continue
        }

        if (isBlockSyntaxLine(trimmed) || isBlockSyntaxLine(nextTrimmed)) {
            continue
        }

        normalized.push('')
    }

    return normalized.join('\n')
}

const highlight: (str: string, lang: string) => string = (str, lang) => {
    if (lang && hljs.getLanguage(lang)) {
        try {
            const highlighted = hljs.highlight(str, { language: lang }).value
            return `<pre class="hljs"><code class="language-${lang}">${highlighted}</code></pre>`
        } catch { /* empty */ }
    }
    // 兜底方案：如果没有指定语言或解析失败，使用默认转义
    return `<pre class="hljs"><code>${md.utils.escapeHtml(str)}</code></pre>`
}

const md = new MarkdownIt({
    html: true,
    breaks: true,
    linkify: true,
    highlight,
})
    .use(mark)
    .use(markdownQuote)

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

const defaultValidateLink = md.validateLink.bind(md)

blockRules.forEach((rule) => {
    const defaultRender = md.renderer.rules[rule]?.bind(md.renderer.rules)

    md.renderer.rules[rule] = (tokens, idx, options, env, self): string => {
        const token = tokens[idx]
        if (!token) {
            return defaultRender
                ? defaultRender(tokens, idx, options, env, self)
                : self.renderToken(tokens, idx, options)
        }

        if (rule === 'heading_open') {
            const headingLevel = Number.parseInt(token.tag.replace('h', ''), 10)
            if (Number.isNaN(headingLevel) || headingLevel < 3 || headingLevel > 6) {
                return defaultRender
                    ? defaultRender(tokens, idx, options, env, self)
                    : self.renderToken(tokens, idx, options)
            }
        }

        if (rule === 'paragraph_open' && isParagraphInsideList(tokens, idx)) {
            return defaultRender
                ? defaultRender(tokens, idx, options, env, self)
                : self.renderToken(tokens, idx, options)
        }

        const dataPara = nextParaIndex()

        if (rule === 'fence' || rule === 'math_block') {
            const rendered = defaultRender
                ? defaultRender(tokens, idx, options, env, self)
                : self.renderToken(tokens, idx, options)
            return addDataParaToOpeningTag(rendered, dataPara)
        }

        token.attrSet('data-para', dataPara)
        return defaultRender
            ? defaultRender(tokens, idx, options, env, self)
            : self.renderToken(tokens, idx, options)
    }
})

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

    currentParaIndex = 0
    const normalizedContent = normalizeParagraphsByNewline(content)
    return md.render(normalizedContent)
}
