<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'

const teachers = ref([])
const error = ref('')
const loading = ref(true)
const saving = ref(false)
const editingId = ref(null)
const showForm = ref(false)
const emptyDraft = () => ({
  name: '',
  email: '',
  subject: '',
  phone: '',
  department: '',
  qualification: '',
})
const draft = ref(emptyDraft())

async function loadTeachers() {
  error.value = ''
  try {
    teachers.value = await api('/api/teachers')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

function startCreate() {
  editingId.value = null
  draft.value = emptyDraft()
  showForm.value = true
}

function startEdit(teacher) {
  editingId.value = teacher.id
  draft.value = { ...teacher }
  showForm.value = true
}

function cancelEdit() {
  showForm.value = false
  editingId.value = null
}

async function saveTeacher() {
  saving.value = true
  error.value = ''
  try {
    await api(editingId.value ? `/api/teacher/${editingId.value}` : '/api/teachers', {
      method: editingId.value ? 'PUT' : 'POST',
      body: JSON.stringify(draft.value),
    })
    cancelEdit()
    await loadTeachers()
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}

async function deleteTeacher(teacher) {
  if (!window.confirm(`Delete ${teacher.name}? This cannot be undone.`)) {
    return
  }
  try {
    await api(`/api/teacher/${teacher.id}`, { method: 'DELETE' })
    await loadTeachers()
  } catch (e) {
    error.value = e.message
  }
}

onMounted(loadTeachers)
</script>

<template>
  <section class="content-page">
    <header class="page-header">
      <div>
        <div class="breadcrumb">WORKSPACE <span>/</span> TEACHERS</div>
        <h1>Teachers</h1>
        <p>Meet the educators supporting your students.</p>
      </div>
      <div class="header-actions">
        <div class="header-date">SCHOOL DIRECTORY <span>● LIVE</span></div>
        <button class="primary-button compact-button" @click="startCreate">
          ＋ Add teacher
        </button>
      </div>
    </header>

    <div class="stats-row">
      <div class="stat-card">
        <span class="stat-icon purple">♙</span>
        <div>
          <span class="stat-label">TOTAL TEACHERS</span>
          <strong>{{ teachers.length }}</strong>
        </div>
        <span class="stat-foot">On staff</span>
      </div>
      <div class="stat-card">
        <span class="stat-icon orange">✳</span>
        <div>
          <span class="stat-label">SUBJECT AREAS</span>
          <strong>{{ new Set(teachers.map(teacher => teacher.subject).filter(Boolean)).size }}</strong>
        </div>
        <span class="stat-foot">Represented</span>
      </div>
    </div>

    <form v-if="showForm" class="record-form" @submit.prevent="saveTeacher">
      <div class="form-title">
        <div>
          <h2>{{ editingId ? 'Edit teacher' : 'Add teacher' }}</h2>
          <p>Enter the teacher details below.</p>
        </div>
        <button type="button" class="icon-button" aria-label="Close form" @click="cancelEdit">
          ×
        </button>
      </div>
      <div class="form-grid">
        <label>
          Full name
          <input v-model.trim="draft.name" required maxlength="120" placeholder="Teacher name" />
        </label>
        <label>
          Email address
          <input v-model.trim="draft.email" type="email" maxlength="254" placeholder="teacher@example.com" />
        </label>
        <label>
          Subject
          <input v-model.trim="draft.subject" maxlength="100" placeholder="Mathematics" />
        </label>
        <label>
          Phone number
          <input v-model.trim="draft.phone" type="tel" maxlength="32" placeholder="+1 555 0100" />
        </label>
        <label>
          Department
          <input v-model.trim="draft.department" maxlength="100" placeholder="Science" />
        </label>
        <label>
          Qualification
          <input v-model.trim="draft.qualification" maxlength="120" placeholder="M.Ed." />
        </label>
      </div>
      <div class="form-actions">
        <button type="button" class="secondary-button" @click="cancelEdit">Cancel</button>
        <button class="primary-button compact-button" type="submit" :disabled="saving">
          {{ saving ? 'Saving…' : editingId ? 'Save changes' : 'Create teacher' }}
        </button>
      </div>
    </form>

    <div class="table-card">
      <div class="table-heading">
        <div>
          <h2>Teacher directory</h2>
          <p>Faculty and subject assignments</p>
        </div>
        <span class="count-pill">{{ teachers.length }} RECORDS</span>
      </div>
      <div v-if="error" class="error-message table-error" role="alert">{{ error }}</div>
      <div v-if="loading" class="empty-state">Loading teacher records…</div>
      <div v-else class="table-scroll">
        <table>
          <thead>
            <tr>
              <th>TEACHER</th>
              <th>EMAIL ADDRESS</th>
              <th>SUBJECT</th>
              <th>PHONE</th>
              <th>DEPARTMENT</th>
              <th>QUALIFICATION</th>
              <th>STATUS</th>
              <th>ACTIONS</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(teacher, index) in teachers" :key="teacher.id">
              <td>
                <div class="person-cell">
                  <span class="person-avatar" :class="`tone-${(index + 2) % 5}`">
                    {{ teacher.name.split(' ').map(part => part[0]).slice(0, 2).join('') }}
                  </span>
                  <strong>{{ teacher.name }}</strong>
                </div>
              </td>
              <td class="muted-cell">{{ teacher.email || '—' }}</td>
              <td><span class="grade-pill">{{ teacher.subject || '—' }}</span></td>
              <td class="muted-cell">{{ teacher.phone || '—' }}</td>
              <td>{{ teacher.department || '—' }}</td>
              <td>{{ teacher.qualification || '—' }}</td>
              <td><span class="status-pill"><i></i> Active</span></td>
              <td>
                <div class="row-actions">
                  <button class="text-action" @click="startEdit(teacher)">Edit</button>
                  <button class="text-action danger-action" @click="deleteTeacher(teacher)">Delete</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="!teachers.length" class="empty-state">
          No teacher records found. Add the first teacher to get started.
        </div>
      </div>
    </div>
  </section>
</template>
