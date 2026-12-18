<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'

const students = ref([])
const error = ref('')
const loading = ref(true)
const saving = ref(false)
const editingId = ref(null)
const showForm = ref(false)
const canManage = ref(false)
const emptyDraft = () => ({
  name: '',
  email: '',
  phone: '',
  grade: '',
  dateOfBirth: '',
})
const draft = ref(emptyDraft())

async function loadStudents() {
  error.value = ''
  try {
    students.value = await api('/api/students')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

async function loadPermissions() {
  if (!localStorage.getItem('authToken')) {
    canManage.value = false
    return
  }
  try {
    const user = await api('/api/auth/me')
    canManage.value = user.role === 'ADMIN' || user.role === 'ROLE_ADMIN'
  } catch {
    canManage.value = false
  }
}

function startCreate() {
  editingId.value = null
  draft.value = emptyDraft()
  showForm.value = true
}

function startEdit(student) {
  editingId.value = student.id
  draft.value = { ...student }
  showForm.value = true
}

function cancelEdit() {
  showForm.value = false
  editingId.value = null
}

async function saveStudent() {
  saving.value = true
  error.value = ''
  try {
    const body = JSON.stringify(draft.value)
    await api(editingId.value ? `/api/student/${editingId.value}` : '/api/students', {
      method: editingId.value ? 'PUT' : 'POST',
      body,
    })
    cancelEdit()
    await loadStudents()
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}

async function deleteStudent(student) {
  if (!window.confirm(`Delete ${student.name}? This cannot be undone.`)) {
    return
  }
  try {
    await api(`/api/student/${student.id}`, { method: 'DELETE' })
    await loadStudents()
  } catch (e) {
    error.value = e.message
  }
}

onMounted(() => {
  loadStudents()
  loadPermissions()
})
</script>

<template>
  <section class="content-page">
    <header class="page-header">
      <div>
        <div class="breadcrumb">WORKSPACE <span>/</span> STUDENTS</div>
        <h1>Students</h1>
        <p v-if="canManage">Keep track of your school's student community.</p>
        <p v-else>View student records. Sign in as an admin to manage them.</p>
      </div>
      <div class="header-actions">
        <div class="header-date">SCHOOL DIRECTORY <span>● LIVE</span></div>
        <button v-if="canManage" class="primary-button compact-button" @click="startCreate">
          ＋ Add student
        </button>
      </div>
    </header>

    <div class="stats-row">
      <div class="stat-card">
        <span class="stat-icon blue">♙</span>
        <div>
          <span class="stat-label">TOTAL STUDENTS</span>
          <strong>{{ students.length }}</strong>
        </div>
        <span class="stat-foot">Enrolled</span>
      </div>
      <div class="stat-card">
        <span class="stat-icon green">↗</span>
        <div>
          <span class="stat-label">WITH EMAIL</span>
          <strong>{{ students.filter(student => student.email).length }}</strong>
        </div>
        <span class="stat-foot">Across school</span>
      </div>
    </div>

    <form v-if="canManage && showForm" class="record-form" @submit.prevent="saveStudent">
      <div class="form-title">
        <div>
          <h2>{{ editingId ? 'Edit student' : 'Add student' }}</h2>
          <p>Enter the student details below.</p>
        </div>
        <button type="button" class="icon-button" aria-label="Close form" @click="cancelEdit">
          ×
        </button>
      </div>
      <div class="form-grid">
        <label>
          Full name
          <input v-model.trim="draft.name" required maxlength="120" placeholder="Student name" />
        </label>
        <label>
          Email address
          <input v-model.trim="draft.email" type="email" maxlength="254" placeholder="student@example.com" />
        </label>
        <label>
          Phone number
          <input v-model.trim="draft.phone" type="tel" maxlength="32" placeholder="+1 555 0100" />
        </label>
        <label>
          Grade / class
          <input v-model.trim="draft.grade" maxlength="80" placeholder="Grade 8" />
        </label>
        <label>
          Date of birth
          <input v-model="draft.dateOfBirth" type="date" />
        </label>
      </div>
      <div class="form-actions">
        <button type="button" class="secondary-button" @click="cancelEdit">Cancel</button>
        <button class="primary-button compact-button" type="submit" :disabled="saving">
          {{ saving ? 'Saving…' : editingId ? 'Save changes' : 'Create student' }}
        </button>
      </div>
    </form>

    <div class="table-card">
      <div class="table-heading">
        <div>
          <h2>Student directory</h2>
          <p>A complete list of enrolled students</p>
        </div>
        <span class="count-pill">{{ students.length }} RECORDS</span>
      </div>
      <div v-if="error" class="error-message table-error" role="alert">{{ error }}</div>
      <div v-if="loading" class="empty-state">Loading student records…</div>
      <div v-else class="table-scroll">
        <table>
          <thead>
            <tr>
              <th>STUDENT</th>
              <th>EMAIL ADDRESS</th>
              <th v-if="canManage">PHONE</th>
              <th>GRADE / CLASS</th>
              <th v-if="canManage">DATE OF BIRTH</th>
              <th>STATUS</th>
              <th v-if="canManage">ACTIONS</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(student, index) in students" :key="student.id">
              <td>
                <div class="person-cell">
                  <span class="person-avatar" :class="`tone-${index % 5}`">
                    {{ student.name.split(' ').map(part => part[0]).slice(0, 2).join('') }}
                  </span>
                  <strong>{{ student.name }}</strong>
                </div>
              </td>
              <td class="muted-cell">{{ student.email || '—' }}</td>
              <td v-if="canManage" class="muted-cell">{{ student.phone || '—' }}</td>
              <td><span class="grade-pill">{{ student.grade || '—' }}</span></td>
              <td v-if="canManage" class="muted-cell">{{ student.dateOfBirth || '—' }}</td>
              <td><span class="status-pill"><i></i> Active</span></td>
              <td v-if="canManage">
                <div class="row-actions">
                  <button class="text-action" @click="startEdit(student)">Edit</button>
                  <button class="text-action danger-action" @click="deleteStudent(student)">Delete</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="!students.length" class="empty-state">
          <template v-if="canManage">No student records found. Add the first student to get started.</template>
          <template v-else>No student records found.</template>
        </div>
      </div>
    </div>
  </section>
</template>
