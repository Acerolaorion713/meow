import markdownit from 'markdown-it'
import mk from "@vscode/markdown-it-katex";
import MarkdownItCopyCode from 'markdown-it-copy-code'
import hljs from 'highlight.js'

const md = markdownit({
    html: true,
    breaks: true,
    linkify: true,
    highlight: function (str: string, lang: string): string {
        if (lang && hljs.getLanguage(lang)) {
            try {
                const highlighted = hljs.highlight(str, { language: lang }).value;
                return `<pre class="hljs"><code class="language-${lang}">${highlighted}</code></pre>`;
            } catch (__) { }
        }
        // 兜底方案：如果没有指定语言或解析失败，使用默认转义
        return `<pre class="hljs"><code>${md.utils.escapeHtml(str)}</code></pre>`;
    }
})

// @ts-ignore
md.use(mk.default || mk) // 兼容 CommonJS 和 ES 模块的导出方式

md.use(MarkdownItCopyCode, {
    // if you want use default config, just ignore options below.
    // below shows default options
    containerClass: 'markdown-copy-code-container',
    buttonClass: 'markdown-copy-code-button',
    copySVGClass: 'markdown-copy-code-copy',
    doneSVGClass: 'markdown-copy-code-done',
    // default is hugeicons:task-01
    copySVG: '<svg>...</svg>',
    // default is hugeicons:task-done-01
    doneSVG: '<svg>...</svg>',
})

const defaultValidateLink = md.validateLink

// 🌟 修复 3: 显式声明 url 是 string 类型，返回值是 boolean
md.validateLink = function (url: string): boolean {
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