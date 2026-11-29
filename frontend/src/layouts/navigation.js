import {
  BookOpen, CalendarCheck, ChartColumn, ClipboardCheck, ClipboardList, FileText, HelpCircle, LayoutDashboard,
  ListChecks, Target, Users,
} from 'lucide-react'

/** `count` names the figure of the dashboard summary shown beside the entry. */
export const NAVIGATION = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/analytics', label: 'Analytics', icon: ChartColumn, adminOnly: true },
  { to: '/records', label: 'Training records', icon: FileText },
  { to: '/training', label: 'My training', icon: CalendarCheck },
  { to: '/skills', label: 'My skills', icon: Target },
  {
    to: '/review', label: 'Review queue', icon: ClipboardCheck, adminOnly: true,
    count: (summary) => summary.byStatus?.UNDER_REVIEW, countLabel: 'waiting for review',
  },
  {
    to: '/employees', label: 'Employees', icon: Users, adminOnly: true,
    count: (summary) => summary.pendingRegistrations, countLabel: 'registrations to approve',
  },
  { to: '/requirements', label: 'Skill requirements', icon: ListChecks, adminOnly: true },
  { to: '/assignments', label: 'Assignments', icon: ClipboardList, adminOnly: true },
  { to: '/catalog', label: 'Training catalog', icon: BookOpen },
  { to: '/help', label: 'Help', icon: HelpCircle },
]
