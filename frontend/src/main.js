import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import App from './App.vue'
import LoginView from './views/LoginView.vue'
import StudentsView from './views/StudentsView.vue'
import TeachersView from './views/TeachersView.vue'
import UsersView from './views/UsersView.vue'
import './style.css'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: LoginView },
    { path: '/', redirect: '/students' },
    { path: '/students', name: 'students', component: StudentsView },
    { path: '/teachers', name: 'teachers', component: TeachersView, meta: { requiresAuth: true } },
    { path: '/users', name: 'users', component: UsersView, meta: { requiresAuth: true, requiresAdmin: true } },
    { path: '/:pathMatch(.*)*', redirect: '/students' },
  ],
})

router.beforeEach(async (to) => {
  if (!to.meta.requiresAuth) return true
  try {
    const token = localStorage.getItem('authToken')
    if (!token) throw new Error('No token')
    const response = await fetch('/api/auth/me', { headers: { Authorization: `Bearer ${token}` } })
    if (!response.ok) throw new Error('Invalid token')
    const user = await response.json()
    if (to.meta.requiresAdmin && user.role !== 'ADMIN' && user.role !== 'ROLE_ADMIN') {
      return { name: 'students' }
    }
    return true
  } catch {
    // The backend may be starting; send the user to login rather than exposing a protected view.
  }
  localStorage.removeItem('authToken')
  return { name: 'login', query: { redirect: to.fullPath } }
})

createApp(App).use(router).mount('#app')
