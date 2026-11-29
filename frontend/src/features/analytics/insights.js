/**
 * Plain sentences worked out from figures the server returned. These are fixed
 * rules, not predictions: every number in them is in the data.
 */
const share = (part, whole) => Math.round((part / whole) * 100)
const plural = (count, one, many = `${one}s`) => `${count} ${count === 1 ? one : many}`

export function trainingInsights(summary, monthName) {
  const lines = []
  const [before, latest] = summary.monthlySubmissions.slice(-2)
  if (latest) {
    const change = latest.total - before.total
    lines.push(change === 0
      ? `${plural(latest.total, 'record')} added in ${monthName(latest.name)}, the same as the month before.`
      : `${plural(latest.total, 'record')} added in ${monthName(latest.name)}, ${Math.abs(change)} ${change > 0 ? 'more' : 'fewer'} than the month before.`)
  }
  if (summary.totalRecords > 0) {
    lines.push(`${share(summary.byStatus.COMPLETED, summary.totalRecords)}% of training records have an approved, current certificate.`)
  }
  if (summary.byStatus.UNDER_REVIEW > 0) {
    lines.push(`${plural(summary.byStatus.UNDER_REVIEW, 'certificate is', 'certificates are')} waiting for review.`)
  }
  if (summary.expiringSoon > 0) {
    lines.push(`${plural(summary.expiringSoon, 'certificate expires', 'certificates expire')} within 60 days.`)
  }
  return lines
}

export function complianceInsights(data) {
  const lines = []
  if (data.mandatoryAssignments > 0) {
    lines.push(`${share(data.mandatoryCompleted, data.mandatoryAssignments)}% of mandatory assignments are completed.`)
  }
  if (data.overdue > 0) lines.push(`${plural(data.overdue, 'assignment is', 'assignments are')} overdue.`)
  return lines
}

export function gapInsights(data) {
  const lines = []
  const department = data.departments.find((d) => d.averageScore !== null && d.averageScore > 0)
  if (department) {
    lines.push(`${department.department ?? 'People without a department'} has the largest average skill gap score, ${department.averageScore}%.`)
  }
  const skill = data.skills.find((s) => s.gapPoints > 0)
  if (skill) {
    lines.push(`${skill.skill} needs the most attention: ${skill.employeesBelow} of ${skill.employeesRequired} people are below the required level.`)
  }
  return lines
}
