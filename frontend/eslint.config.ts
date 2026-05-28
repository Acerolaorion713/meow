import { globalIgnores } from 'eslint/config'
import { defineConfigWithVueTs, vueTsConfigs } from '@vue/eslint-config-typescript'
import pluginVue from 'eslint-plugin-vue'
import pluginPlaywright from 'eslint-plugin-playwright'
import pluginVitest from '@vitest/eslint-plugin'
import pluginOxlint from 'eslint-plugin-oxlint'
import skipFormatting from 'eslint-config-prettier/flat'

export default defineConfigWithVueTs(
	{
		name: 'app/files-to-lint',
		files: ['**/*.{vue,ts,mts,tsx}'],
	},

	globalIgnores(['**/dist/**', '**/dist-ssr/**', '**/coverage/**', '**/public/mock/media/**']),

	// 1. 基础 JS 推荐规则
	{
		name: 'javascript/recommended',
		rules: {
			'no-unused-vars': 'warn',
			'no-undef': 'error',
		}
	},

	// 2. Vue 规则从 essential 升级到 recommended
	...pluginVue.configs['flat/recommended'],

	// 3. TS 规则升级到 strict（如果需要类型分析，请确保配置了 tsconfig）
	vueTsConfigs.strictTypeChecked,
	vueTsConfigs.stylisticTypeChecked,

	{
		...pluginPlaywright.configs['flat/recommended'],
		files: ['e2e/**/*.{test,spec}.{js,ts,jsx,tsx}'],
	},

	{
		...pluginVitest.configs.recommended,
		files: ['src/**/__tests__/*', 'test/**/*.ts'],
		rules: {
			'@typescript-eslint/restrict-template-expressions': 'off',
			'@typescript-eslint/no-unnecessary-template-expression': 'off',
		},
	},

	// 4. 自定义补充规则（可选，针对你觉得太松的地方）
	{
		rules: {
			'vue/multi-word-component-names': 'error', // 强制组件名必须多单词
			'no-console': process.env.NODE_ENV === 'production' ? 'warn' : 'off',
			'no-debugger': 'error',
		}
	},

	...pluginOxlint.buildFromOxlintConfigFile('.oxlintrc.json'),

	skipFormatting,
)
