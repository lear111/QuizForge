import { createApp } from 'vue'
import QuizForgeApp from './QuizForgeApp.vue'
import { router } from './router'

createApp(QuizForgeApp).use(router).mount('#app')
