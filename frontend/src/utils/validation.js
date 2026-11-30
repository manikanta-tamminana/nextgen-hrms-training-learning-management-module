import { MAX_FILE_BYTES } from './constants.js'
import { latestIssueDate } from './format.js'

export const EMPLOYEE_ID_PATTERN = /^[A-Za-z0-9][A-Za-z0-9._-]{1,49}$/

/** These mirror the server rules for quick feedback. The server remains the authority. */
export function passwordError(password, employeeId = '') {
  if (password.length < 8 || new TextEncoder().encode(password).length > 72) {
    return 'Password must be 8 to 72 characters'
  }
  if (!password.trim() || password.toLowerCase() === employeeId.trim().toLowerCase()) {
    return 'Choose a password that is not blank or equal to the employee ID'
  }
  return null
}

export function fileError(file) {
  if (!file) return 'Attach the certificate file'
  if (!/\.(pdf|png|jpe?g)$/i.test(file.name)) return 'Only PDF, PNG and JPEG files are accepted'
  if (file.size === 0) return 'The file is empty'
  if (file.size > MAX_FILE_BYTES) return 'The file must be 5 MB or smaller'
  return null
}

/** Returns an object of field -> message; empty when everything is valid. */
export function recordErrors(values, { completed, requireFile }) {
  const errors = {}
  if ('moduleId' in values && !values.moduleId) errors.moduleId = 'Select a training module'
  if ('instructorId' in values && !values.instructorId) errors.instructorId = 'Select an instructor'
  if ('status' in values && !values.status) errors.status = 'Select the status'
  if (completed) {
    if (!values.certificateNumber?.trim()) errors.certificateNumber = 'Certificate number is required'
    if (!values.issueDate) errors.issueDate = 'Issue date is required'
  }
  if (values.issueDate && values.issueDate > latestIssueDate()) errors.issueDate = 'Issue date cannot be in the future'
  if (values.expiryDate && (!values.issueDate || values.expiryDate < values.issueDate)) {
    errors.expiryDate = 'Expiry date must be on or after the issue date'
  }
  if (requireFile) {
    const problem = fileError(values.file)
    if (problem) errors.file = problem
  }
  return errors
}
