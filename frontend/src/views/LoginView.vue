<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'

const username = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)
const route = useRoute()
const router = useRouter()

async function submit() {
  error.value = ''
  loading.value = true
  try {
    const result = await api('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username: username.value, password: password.value }),
    })
    localStorage.setItem('authToken', result.token)
    await router.replace(typeof route.query.redirect === 'string' ? route.query.redirect : '/students')
  } catch (e) {
    error.value = e.message || 'Unable to connect to the server.'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="login-page">
    <div class="login-card">
      <a class="brand login-brand" href="/login">
        <span class="brand-mark">S</span>
        <span>
          School<span class="brand-light">Desk</span>
        </span>
      </a>
      <h1>Sign in</h1>
      <p class="login-subtitle">Sign in to manage teacher records. Student changes and user creation require an admin account.</p>
      <form @submit.prevent="submit">
        <label for="username">Username</label>
        <input
          id="username"
          v-model="username"
          class="login-input"
          autocomplete="username"
          placeholder="Username"
          required
        />
        <label for="password">Password</label>
        <input
          id="password"
          v-model="password"
          class="login-input"
          type="password"
          autocomplete="current-password"
          placeholder="Password"
          required
        />
        <div v-if="error" class="error-message" role="alert">{{ error }}</div>
        <button class="primary-button" type="submit" :disabled="loading">
          {{ loading ? 'Please wait…' : 'Sign in' }}
        </button>
      </form>
      <RouterLink class="public-link" to="/students">Continue to public student records</RouterLink>
    </div>
  </section>
</template>

<style scoped>
.login-page {
  position: fixed;
  inset: 0;
  z-index: 5;
  display: grid;
  grid-template-columns: 1fr;
  place-items: center;
  padding: 24px;
  background: #f6f7fb;
}

.login-card {
  width: min(100%, 360px);
  padding: 32px;
  background: #fff;
  border: 1px solid #e7eaf0;
  border-radius: 10px;
}

.login-brand {
  margin-bottom: 30px;
  justify-content: center;
}

h1 {
  margin: 0 0 6px;
  color: #1d2940;
  font-family: Manrope, sans-serif;
  font-size: 23px;
  text-align: center;
}

.login-subtitle {
  margin: 0 0 24px;
  color: #929bad;
  font-size: 13px;
  text-align: center;
}

form {
  display: grid;
}

label {
  margin: 0 0 7px;
  color: #3b465c;
  font-size: 12px;
  font-weight: 600;
}

.login-input {
  width: 100%;
  height: 42px;
  margin-bottom: 18px;
  padding: 0 11px;
  border: 1px solid #dfe4ec;
  border-radius: 6px;
  outline: none;
  color: #26334c;
  font-size: 13px;
}

.login-input:focus {
  border-color: #6682d6;
}

.primary-button {
  height: 42px;
  margin-top: 2px;
  border-radius: 6px;
  box-shadow: none;
}

.primary-button:hover {
  transform: none;
}

.auth-switch,
.public-link {
  display: block;
  width: 100%;
  margin-top: 16px;
  border: 0;
  background: transparent;
  color: #4169d6;
  text-align: center;
  text-decoration: none;
  font-size: 12px;
  font-weight: 600;
}

.public-link {
  margin-top: 20px;
  color: #929bad;
  font-weight: 500;
}

.optional-label {
  color: #929bad;
  font-weight: 400;
}

@media (max-width: 650px) {
  .login-page {
    display: grid;
    padding: 20px;
  }

  .login-card {
    padding: 26px;
  }
}
</style>
