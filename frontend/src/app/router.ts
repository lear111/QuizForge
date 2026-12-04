import { createRouter, createWebHistory } from 'vue-router'

const routeShell = { render: () => null }

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'home', component: routeShell },
    { path: '/login', name: 'login', component: routeShell },
    { path: '/register', name: 'register', component: routeShell },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})
