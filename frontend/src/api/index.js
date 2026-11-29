import { multipart, request } from './client.js'

const id = encodeURIComponent

export const authApi = {
  login: (credentials) => request('/auth/login', { method: 'POST', body: credentials }),
  register: (form) => request('/auth/register', { method: 'POST', body: form }),
  me: (signal) => request('/auth/me', { signal }),
  changePassword: (body) => request('/auth/change-password', { method: 'POST', body }),
  departmentOptions: (signal) => request('/public/departments', { signal }),
}

export const recordsApi = {
  search: (query, signal) => request('/training-records', { query, signal }),
  get: (recordId, signal) => request(`/training-records/${id(recordId)}`, { signal }),
  create: (data, file) => request('/training-records', { method: 'POST', body: multipart(data, file) }),
  update: (recordId, data) => request(`/training-records/${id(recordId)}`, { method: 'PUT', body: data }),
  submitCertificate: (recordId, data, file) =>
    request(`/training-records/${id(recordId)}/certificate`, { method: 'POST', body: multipart(data, file) }),
  review: (recordId, body) => request(`/training-records/${id(recordId)}/review`, { method: 'POST', body }),
  remove: (recordId) => request(`/training-records/${id(recordId)}`, { method: 'DELETE' }),
  certificate: (recordId) => request(`/training-records/${id(recordId)}/certificate`, { responseType: 'blob' }),
}

export const employeesApi = {
  search: (query, signal) => request('/employees', { query, signal }),
  get: (employeeId, signal) => request(`/employees/${id(employeeId)}`, { signal }),
  create: (body) => request('/employees', { method: 'POST', body }),
  update: (employeeId, body) => request(`/employees/${id(employeeId)}`, { method: 'PUT', body }),
  approve: (employeeId, role) => request(`/employees/${id(employeeId)}/approve`, { method: 'POST', body: { role } }),
  reject: (employeeId) => request(`/employees/${id(employeeId)}/reject`, { method: 'POST' }),
  provision: (employeeId, body) => request(`/employees/${id(employeeId)}/account`, { method: 'PUT', body }),
  disable: (employeeId) => request(`/employees/${id(employeeId)}/disable`, { method: 'POST' }),
}

function catalogResource(path) {
  return {
    list: (signal) => request(path, { signal }),
    create: (body) => request(path, { method: 'POST', body }),
    update: (itemId, body) => request(`${path}/${id(itemId)}`, { method: 'PUT', body }),
    remove: (itemId) => request(`${path}/${id(itemId)}`, { method: 'DELETE' }),
  }
}

export const catalogApi = {
  departments: catalogResource('/departments'),
  trainingTypes: catalogResource('/training-types'),
  instructors: catalogResource('/instructors'),
  modules: catalogResource('/training-modules'),
  jobRoles: catalogResource('/job-roles'),
  skills: catalogResource('/skills'),
}

export const skillsApi = {
  requirements: catalogResource('/skill-requirements'),
  moduleSkills: (moduleId, signal) => request(`/training-modules/${id(moduleId)}/skills`, { signal }),
  setModuleSkills: (moduleId, skills) =>
    request(`/training-modules/${id(moduleId)}/skills`, { method: 'PUT', body: { skills } }),
  profile: (employeeId, signal) => request(`/employees/${id(employeeId)}/skills`, { signal }),
  /** kind is "self" or "verified"; a null level removes that rating. */
  rate: (employeeId, skillId, kind, level) =>
    request(`/employees/${id(employeeId)}/skills/${id(skillId)}/${kind}`, { method: 'PUT', body: { level } }),
}

/** Gap scores are calculated by the server from fixed rules; no AI is involved. */
export const skillGapsApi = {
  person: (employeeId, signal) => request(`/employees/${id(employeeId)}/skill-gaps`, { signal }),
  organisation: (query, signal) => request('/skill-gaps', { query, signal }),
}

/** Courses advised before a module. Saving replaces the whole list. */
export const prerequisitesApi = {
  list: (moduleId, signal) => request(`/training-modules/${id(moduleId)}/prerequisites`, { signal }),
  save: (moduleId, moduleIds) =>
    request(`/training-modules/${id(moduleId)}/prerequisites`, { method: 'PUT', body: { moduleIds } }),
}

export const assignmentsApi = {
  rules: catalogResource('/mandatory-training'),
  plan: (employeeId, signal) => request(`/employees/${id(employeeId)}/training-plan`, { signal }),
  enroll: (body) => request('/enrollments', { method: 'POST', body }),
  cancel: (enrollmentId) => request(`/enrollments/${id(enrollmentId)}`, { method: 'DELETE' }),
  compliance: (signal) => request('/training-compliance', { signal }),
}

export const dashboardApi = {
  summary: (signal) => request('/dashboard', { signal }),
}

export const assistantApi = {
  status: (signal) => request('/assistant/status', { signal }),
  chat: (body, signal) => request('/assistant/chat', { method: 'POST', body, signal }),
}
