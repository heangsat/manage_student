<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'

const route = useRoute()
const router = useRouter()
const username = ref('')
const role = ref('')
const isLoginPage = computed(() => route.name === 'login')

async function signOut() {
  try {
    await api('/api/auth/logout', { method: 'POST' })
  } catch {
    // Still clear the local token when it has expired or the server is unavailable.
  } finally {
    localStorage.removeItem('authToken')
    username.value = ''
    role.value = ''
    await router.replace({ name: 'login' })
  }
}

async function loadUser() {
  if (!localStorage.getItem('authToken')) {
    username.value = ''
    role.value = ''
    return
  }
  try {
    const user = await api('/api/auth/me')
    username.value = user.username
    role.value = user.role
  } catch {
    username.value = ''
    role.value = ''
  }
}

watch(() => route.fullPath, loadUser)
onMounted(loadUser)
</script>

<template>
  <div class="app-shell">
    <aside v-if="!isLoginPage" class="sidebar">
      <a class="brand" href="/students" @click.prevent="router.push('/students')">
        <span class="brand-mark">S</span>
        <span>
          School<span class="brand-light">Desk</span>
        </span>
      </a>
      <div class="nav-caption">WORKSPACE</div>
      <nav class="side-nav">
        <RouterLink to="/students" class="nav-link">
          <span class="nav-icon">▦</span> Students
        </RouterLink>
        <RouterLink to="/teachers" class="nav-link">
          <span class="nav-icon">♙</span> Teachers
        </RouterLink>
        <RouterLink v-if="role === 'ADMIN' || role === 'ROLE_ADMIN'" to="/users" class="nav-link">
          <span class="nav-icon">＋</span> Users
        </RouterLink>
      </nav>
      <div class="sidebar-bottom">
        <div class="avatar">{{ username.slice(0, 1).toUpperCase() || 'G' }}</div>
        <div class="account-copy">
          <strong>{{ username || 'Guest' }}</strong>
          <span>{{ username ? 'Signed in' : 'Public access' }}</span>
        </div>
        <button
          v-if="username"
          class="icon-button logout-button"
          aria-label="Log out"
          title="Log out"
          @click="signOut"
        >
          ↪
        </button>
        <RouterLink v-else class="icon-button" to="/login" aria-label="Sign in" title="Sign in">→</RouterLink>
      </div>
    </aside>
    <main class="main-area" :class="{ 'login-area': isLoginPage }">
      <RouterView />
    </main>
  </div>
</template>
