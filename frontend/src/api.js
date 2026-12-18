export async function api(path, options = {}) {
  const token = localStorage.getItem('authToken')
  const response = await fetch(path, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  })
  if (!response.ok) {
    if (response.status === 401 && path !== '/api/auth/login') {
      localStorage.removeItem('authToken')
    }
    let message = `Request failed (${response.status})`
    try {
      const body = await response.json()
      if (body.message) message = body.message
    } catch {
      // Some responses, such as 204, have no body.
    }
    throw new Error(message)
  }
  if (response.status === 204) return null
  return response.json()
}
