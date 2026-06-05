import './styles/app.scss'
import './styles/tokens.scss'
import './styles/layout.scss'
import './styles/sidebar.scss'
import './styles/markdown-theme.scss'
import './styles/tutorial-markdown.scss'
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import '@mdi/font/css/materialdesignicons.css'
import App from './App.vue'
import router from './router'
import { vuetify } from './plugins/vuetify'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(vuetify)
app.mount('#app')
