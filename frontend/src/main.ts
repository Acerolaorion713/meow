import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createVuetify } from 'vuetify'
import '@mdi/font/css/materialdesignicons.css'
import App from './App.vue'
import router from './router'

const vuetify = createVuetify()
const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(vuetify)

export default createVuetify({
    // 2. 确保配置中指定了使用 mdi 集合 (通常默认就是这个)
    icons: {
        defaultSet: 'mdi',
    },
    // ... 其他配置
})

app.mount('#app')
