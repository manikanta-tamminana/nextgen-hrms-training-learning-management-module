import { AlertTriangle, CheckCircle2, CircleDashed, Clock, Hourglass, TimerOff, XCircle } from 'lucide-react'

/** `color` is the status's segment in the donut chart; it is always shown with the label. */
export const STATUS = {
  IN_PROGRESS: { label: 'In progress', tone: 'info', icon: Hourglass, color: '#b79cff' },
  UNDER_REVIEW: { label: 'Under review', tone: 'warning', icon: Clock, color: '#ffd43b' },
  COMPLETED: { label: 'Completed', tone: 'success', icon: CheckCircle2, color: '#7c4dee' },
  REJECTED: { label: 'Rejected', tone: 'danger', icon: XCircle, color: '#ff7b8a' },
  EXPIRED: { label: 'Expired', tone: 'serious', icon: AlertTriangle, color: '#8fdd45' },
}

/** Where an assigned course stands (see AssignmentStatus on the server). */
export const ASSIGNMENT_STATUS = {
  OVERDUE: { label: 'Overdue', tone: 'danger', icon: TimerOff },
  CORRECTION_NEEDED: { label: 'Correction needed', tone: 'serious', icon: XCircle },
  IN_PROGRESS: { label: 'In progress', tone: 'info', icon: Hourglass },
  NOT_STARTED: { label: 'Not started', tone: 'neutral', icon: CircleDashed },
  UNDER_REVIEW: { label: 'Under review', tone: 'warning', icon: Clock },
  COMPLETED: { label: 'Completed', tone: 'success', icon: CheckCircle2 },
}

export const ACCOUNT_STATUS = {
  ACTIVE: { label: 'Active', tone: 'success' },
  PENDING: { label: 'Pending approval', tone: 'warning' },
  REJECTED: { label: 'Rejected', tone: 'danger' },
  DISABLED: { label: 'Disabled', tone: 'neutral' },
  NO_ACCOUNT: { label: 'No login', tone: 'neutral' },
}

export const ROLE_LABEL = { ADMIN: 'Reporting officer', USER: 'Employee' }

export const SKILL_LEVELS = [
  { value: 1, label: '1 · Awareness' },
  { value: 2, label: '2 · Basic' },
  { value: 3, label: '3 · Working' },
  { value: 4, label: '4 · Advanced' },
  { value: 5, label: '5 · Expert' },
]

export const IMPORTANCE = {
  3: { label: 'Essential', tone: 'serious' },
  2: { label: 'Important', tone: 'info' },
  1: { label: 'Useful', tone: 'neutral' },
}

export const MAX_FILE_BYTES = 5 * 1024 * 1024
export const ACCEPTED_FILES = '.pdf,.png,.jpg,.jpeg'
