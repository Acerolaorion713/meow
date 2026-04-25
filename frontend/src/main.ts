import './assets/main.css'
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createVuetify } from 'vuetify'
import '@mdi/font/css/materialdesignicons.css'
// 引入 vuetify 样式（确保基础样式加载）
import 'vuetify/styles'
import App from './App.vue'
import router from './router'

const myCustomTheme = {
    dark: false,
    colors: {
        primary: '#2196f3',
        'primary-dark': '#1976d2',
        'border-light': 'rgba(39, 85, 236, 0.08)',
        'primary-light-bg': 'rgba(33, 150, 243, 0.1)',
    },
    variables: {
        // 覆盖全局悬停透明度，设为 0 可以配合你自己写的 hover 效果
        'hover-opacity': 0,
        'activated-opacity': 0.1,
    }
}

const vuetify = createVuetify({
    // 1. 图标配置
    icons: {
        defaultSet: 'mdi',
    },
    // 2. 主题配置：统一定义颜色
    theme: {
        defaultTheme: 'myCustomTheme',
        themes: {
            myCustomTheme,
        },
    },
    // 3. 核心：全局组件默认属性 (Defaults)
    // 这部分替代了你大部分的 CSS 选择器
    defaults: {
        VBtn: {
            variant: 'outlined', // 默认使用外框模式 (替代你 CSS 的第 2 点)
            elevation: 1,       
            color: 'rgba(0, 0, 0, 0.7)', // 默认文字颜色
            style: [
                { border: '1px solid rgba(39, 85, 236, 0.08)' }
            ]
        },
        VPagination: {
            variant: 'outlined',      // 统一描边模式
            activeColor: 'primary',   // 统一激活颜色
            density: 'comfortable',   // 统一间距
            rounded: 'lg',            // 统一圆角
            // 核心调整：通过 CSS 变量直接把边框透明度拉低到 0.05
            style: [{ '--v-border-opacity': '0.05' }]
        }
    }
})

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(vuetify)
app.mount('#app')