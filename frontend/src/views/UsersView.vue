<script setup>
import { ref } from 'vue'
import { api } from '../api'

const username = ref('')
const email = ref('')
const password = ref('')
const error = ref('')
const success = ref('')
const saving = ref(false)

async function createUser() {
  error.value = ''
  success.value = ''
  saving.value = true
  try {
    await api('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({
        username: username.value,
        email: email.value || null,
        password: password.value,
      }),
    })
    success.value = `User account for ${username.value.trim()} was created.`
    username.value = ''
    email.value = ''
    password.value = ''
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section class="content-page">
    <header class="page-header">
      <div>
        <div class="breadcrumb">WORKSPACE <span>/</span> USERS</div>
        <h1>Create user</h1>
        <p>Create a standard user account. New accounts cannot manage student records.</p>
      </div>
    </header>

    <form class="record-form" @submit.prevent="createUser">
      <div class="form-title">
        <div>
          <h2>New user account</h2>
          <p>Share the username and temporary password with the new user.</p>
        </div>
      </div>
      <div class="form-grid">
        <label>
          Username
          <input v-model.trim="username" required maxlength="80" autocomplete="off" />
        </label>
        <label>
          Email address <span class="optional-label">(optional)</span>
          <input v-model.trim="email" type="email" maxlength="254" autocomplete="email" />
        </label>
        <label>
          Temporary password
          <input v-model="password" type="password" required minlength="8" autocomplete="new-password" />
        </label>
      </div>
      <div v-if="error" class="error-message" role="alert">{{ error }}</div>
      <div v-if="success" class="success-message" role="status">{{ success }}</div>
      <div class="form-actions">
        <button class="primary-button compact-button" type="submit" :disabled="saving">
          {{ saving ? 'Creating…' : 'Create user' }}
        </button>
      </div>
    </form>
  </section>
</template>
