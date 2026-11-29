import { useState } from 'react'
import { GraduationCap, Target } from 'lucide-react'
import { catalogApi, skillsApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import { Badge, Card } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { IMPORTANCE, SKILL_LEVELS } from '../../utils/constants.js'
import LevelMeter from './LevelMeter.jsx'

const SELECT = 'min-h-10 max-w-full rounded-xl border border-control bg-canvas px-3 text-sm text-ink transition-colors hover:border-accent focus:border-accent focus:outline-none focus:ring-4 focus:ring-accent/25 disabled:opacity-60'

function LevelSelect({ label, value, onChange, disabled }) {
  return (
    <select aria-label={label} className={SELECT} value={value ?? ''} disabled={disabled} onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)}>
      <option value="">Not rated</option>
      {SKILL_LEVELS.map((level) => <option key={level.value} value={level.value}>{level.label}</option>)}
    </select>
  )
}

function Source({ title, children }) {
  return (
    <div>
      <dt className="text-xs font-semibold uppercase tracking-wide text-muted">{title}</dt>
      <dd className="mt-1 text-sm">{children}</dd>
    </div>
  )
}

/**
 * One person's skills. Employees set their own rating; reporting officers verify
 * other people's levels. The server enforces both rules.
 */
export default function SkillProfile({ employeeId }) {
  const { user, isAdmin } = useAuth()
  const toast = useToast()
  const own = user.employeeId === employeeId
  // Nobody verifies themselves, so on your own profile you rate yourself.
  const kind = own ? 'self' : isAdmin ? 'verified' : null
  const profile = useAsync((signal) => skillsApi.profile(employeeId, signal), employeeId)
  const skills = useAsync(catalogApi.skills.list)
  const [saving, setSaving] = useState(false)

  const rate = async (skillId, level) => {
    setSaving(true)
    try {
      profile.setData(await skillsApi.rate(employeeId, skillId, kind, level))
      toast.success(kind === 'self' ? 'Your rating was saved' : 'Verified level saved')
    } catch (error) {
      toast.error(error.message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <Card
      title="Skills" icon={Target} bodyClassName="p-0"
      description={own ? 'Your own rating is shown to officers but does not count until verified.' : 'Verify a level to make it count.'}
    >
      <AsyncContent state={profile}>
        {(data) => {
          const listed = new Set(data.skills.map((line) => line.skillId))
          const others = (skills.data ?? []).filter((skill) => skill.active && !listed.has(skill.id))
          return (
            <>
              {data.skills.length === 0 ? (
                <EmptyState
                  icon={Target} title="No skills to show yet"
                  message="Skills appear when they are required for the job role or department, rated, or taught by approved training."
                />
              ) : (
                <ul className="divide-y divide-line">
                  {data.skills.map((line) => {
                    const importance = IMPORTANCE[line.importance]
                    return (
                      <li key={line.skillId} aria-label={line.skill} className="grid grid-cols-1 gap-4 px-5 py-4 transition-colors hover:bg-raised/50 lg:grid-cols-[14rem_12rem_1fr]">
                        <div>
                          <p className="text-sm font-semibold">{line.skill}</p>
                          <p className="mb-1.5 text-xs text-muted">{line.category ?? 'Uncategorised'}</p>
                          {importance ? <Badge tone={importance.tone}>{importance.label}</Badge> : <Badge>Not required</Badge>}
                        </div>
                        <div className="self-center">
                          <LevelMeter current={line.currentLevel} required={line.requiredLevel} />
                          <p className="mt-1.5 text-xs text-muted">
                            Current <strong className="text-ink">{line.currentLevel}</strong>
                            {line.requiredLevel && <> · Required <strong className="text-ink">{line.requiredLevel}</strong></>}
                          </p>
                        </div>
                        <dl className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                          <Source title="Self-rating">
                            {kind === 'self'
                              ? <LevelSelect label={`Your rating for ${line.skill}`} value={line.selfLevel} disabled={saving} onChange={(level) => rate(line.skillId, level)} />
                              : line.selfLevel ?? '—'}
                          </Source>
                          <Source title="Verified">
                            {kind === 'verified'
                              ? <LevelSelect label={`Verified level for ${line.skill}`} value={line.verifiedLevel} disabled={saving} onChange={(level) => rate(line.skillId, level)} />
                              : line.verifiedLevel ?? '—'}
                            {line.verifiedBy && <span className="mt-1 block text-xs text-muted">by {line.verifiedBy}</span>}
                          </Source>
                          <Source title="From training">
                            {line.trainingLevel ? (
                              <>
                                {line.trainingLevel}
                                <span className="mt-1 flex items-start gap-1 text-xs text-muted"><GraduationCap aria-hidden className="mt-0.5 size-3.5 shrink-0" />{line.trainingModule}</span>
                              </>
                            ) : '—'}
                          </Source>
                        </dl>
                      </li>
                    )
                  })}
                </ul>
              )}
              {kind && others.length > 0 && (
                <div className="flex flex-wrap items-center gap-2 border-t border-line bg-canvas/60 px-5 py-4">
                  <label htmlFor="add-skill" className="text-sm font-semibold">{kind === 'self' ? 'Rate another skill' : 'Verify another skill'}</label>
                  <select
                    id="add-skill" className={SELECT} value="" disabled={saving}
                    // Starts at the lowest level; the row's list then changes it.
                    onChange={(e) => e.target.value && rate(Number(e.target.value), 1)}
                  >
                    <option value="">Choose a skill…</option>
                    {others.map((skill) => <option key={skill.id} value={skill.id}>{skill.name}</option>)}
                  </select>
                  <span className="text-xs text-muted">It is added at level 1; then choose the right level.</span>
                </div>
              )}
            </>
          )
        }}
      </AsyncContent>
    </Card>
  )
}
