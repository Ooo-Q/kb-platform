import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { pinia } from '@/stores'
import { useUserStore } from '@/stores/user'

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/HomeView.vue'),
    meta: { title: '知识库', requiresAuth: true }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册' }
  },
  {
    path: '/kb/:id',
    name: 'kb-detail',
    component: () => import('@/views/KbDetailView.vue'),
    meta: { title: '知识库详情', requiresAuth: true }
  },
  {
    path: '/doc/:id',
    name: 'doc-detail',
    component: () => import('@/views/DocDetailView.vue'),
    meta: { title: '文档详情', requiresAuth: true }
  },
  {
    path: '/qa',
    name: 'qa',
    component: () => import('@/views/QaView.vue'),
    meta: { title: 'AI 问答', requiresAuth: true }
  },
  {
    path: '/agent',
    name: 'agent',
    component: () => import('@/views/AgentView.vue'),
    meta: { title: '智能助手', requiresAuth: true }
  },
  {
    path: '/admin/login',
    name: 'admin-login',
    component: () => import('@/views/admin/LoginView.vue'),
    meta: { title: '管理员登录' }
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    redirect: '/admin/dashboard',
    meta: { title: '管理后台' },
    children: [
      {
        path: 'dashboard',
        name: 'admin-dashboard',
        component: () => import('@/views/admin/DashboardView.vue'),
        meta: { title: '数据概览' }
      },
      {
        path: 'users',
        name: 'admin-users',
        component: () => import('@/views/admin/UserManageView.vue'),
        meta: { title: '用户管理' }
      },
      {
        path: 'roles',
        name: 'admin-roles',
        component: () => import('@/views/admin/RoleManageView.vue'),
        meta: { title: '角色管理' }
      },
      {
        path: 'kbs',
        name: 'admin-kbs',
        component: () => import('@/views/admin/KbManageView.vue'),
        meta: { title: '知识库管理' }
      },
      {
        path: 'docs',
        name: 'admin-docs',
        component: () => import('@/views/admin/DocManageView.vue'),
        meta: { title: '文档管理' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

/**
 * 守卫：
 * 1) 用户端页面（requiresAuth）未登录 → /login
 * 2) /admin/** 需要登录且是 ADMIN
 * 3) 已登录访问登录页 → 回首页（管理员回后台）
 */
router.beforeEach((to) => {
  const userStore = useUserStore(pinia)

  if (to.meta.requiresAuth && !userStore.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  const isAdminArea = to.path.startsWith('/admin') && to.name !== 'admin-login'
  if (isAdminArea) {
    if (!userStore.isLoggedIn) {
      return { name: 'admin-login', query: { redirect: to.fullPath } }
    }
    if (!userStore.isAdmin) {
      return { name: 'home' }
    }
  }

  if (to.name === 'admin-login' && userStore.isLoggedIn && userStore.isAdmin) {
    return { name: 'admin-dashboard' }
  }
  if (to.name === 'login' && userStore.isLoggedIn) {
    return { name: 'home' }
  }
  if (to.name === 'register' && userStore.isLoggedIn) {
    return { name: 'home' }
  }

  return true
})

router.afterEach((to) => {
  const title = typeof to.meta.title === 'string' ? to.meta.title : ''
  document.title = title ? `${title} - 企业知识库平台` : '企业知识库平台'
})

export default router
