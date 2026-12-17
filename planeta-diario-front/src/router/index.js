import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'auth',
      component: () => import('@/pages/AuthPage.vue') //? Lazy loading 
    },
    {
      path: '/',
      name: 'home',
      component: () => import('@/pages/HomePage.vue')
    },
    {
      path: '/perfil',
      name: 'profile',
      component: () => import('@/pages/ProfilePage.vue'),
      meta: { requiresAuth: true }
    },
    {
      path: '/noticia',
      name: 'noticia',
      component: () => import('@/pages/NoticiaPage.vue')
    },
    {
      path: '/dossies/novo',
      name: 'dossie-novo',
      component: () => import('@/pages/NoticiaPage.vue'),
      meta: { requiresAuth: true }
    },
    {
      path: '/autor/:username',
      name: 'autor',
      component: () => import('@/pages/AutorPage.vue')
    },
  ]
})

router.beforeEach((to) => {
  const token = localStorage.getItem('token')
  const temSessao = token && token !== 'undefined' && token !== 'null'
  if (to.meta.requiresAuth && !temSessao) {
    return { path: '/login' }
  }
})

export default router