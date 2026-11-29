import { Card, PageHeader, StatusBadge } from '../components/ui/display.jsx'

const QUESTIONS = [
  ['How do I add a training record?', 'Open Training records and choose “New record”. Pick the module and instructor, then choose In progress or Completed. Completed training needs a certificate number, issue date and file.'],
  ['How do I upload a certificate later?', 'Open your record while it is In progress and use “Submit certificate”.'],
  ['My certificate was rejected. What now?', 'Read the officer’s remarks on the record, then submit a corrected certificate on the same page.'],
  ['Which files are accepted?', 'PDF, PNG and JPEG files up to 5 MB.'],
  ['Why can’t I edit or approve a record?', 'Only the owner can edit a record, and only while it is in progress or rejected. Reporting officers cannot review their own records.'],
  ['Registration says my employee ID cannot be registered.', 'Your ID is already known to the system. Ask a reporting officer to use “Set up login” on the Employees page.'],
  ['How are my skill levels decided?', 'Your current level is the higher of the level a reporting officer verified and the level taught by your approved, unexpired training. Your own rating is shown but does not count.'],
  ['What is in My training?', 'Courses that are mandatory for you or that you are enrolled in, with due dates. A valid approved certificate completes a course. Only one unfinished record per course is allowed.'],
  ['Why can’t I delete a record?', 'Approved records are kept as evidence for skills and compliance.'],
  ['I forgot my password.', 'Ask a reporting officer to set a new login for you from the Employees page.'],
  ['Where can I see skill gaps?', 'My skills shows your own gap score. Reporting officers also see the organisation’s gaps under Analytics. The figures come from fixed rules, not from AI.'],
  ['What can the assistant do?', 'It answers questions about training records, modules and how to use this application. It only reads data you are allowed to see and cannot change anything.'],
]

const MEANINGS = [
  ['IN_PROGRESS', 'Training is not finished.'],
  ['UNDER_REVIEW', 'A certificate is waiting for a reporting officer.'],
  ['COMPLETED', 'The certificate was approved.'],
  ['REJECTED', 'The certificate was marked invalid.'],
  ['EXPIRED', 'The approved certificate is past its expiry date.'],
]

export default function HelpPage() {
  return (
    <>
      <PageHeader title="Help" description="How this module works." />
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <Card title="Frequently asked questions" className="lg:col-span-2" bodyClassName="divide-y divide-line">
          {QUESTIONS.map(([question, answer]) => (
            <details key={question} className="group px-5 py-3.5 transition-colors hover:bg-raised/50 open:bg-raised/50">
              <summary className="text-sm font-medium transition-colors marker:text-primary group-hover:text-primary">{question}</summary>
              <p className="mt-2 text-sm text-muted">{answer}</p>
            </details>
          ))}
        </Card>
        <Card title="Statuses" className="self-start">
          <dl className="space-y-3">
            {MEANINGS.map(([status, meaning]) => (
              <div key={status}>
                <dt><StatusBadge status={status} /></dt>
                <dd className="mt-1 text-sm text-muted">{meaning}</dd>
              </div>
            ))}
          </dl>
        </Card>
      </div>
    </>
  )
}
