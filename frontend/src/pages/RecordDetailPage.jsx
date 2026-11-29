import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { ArrowLeft, Download, Pencil, Trash2 } from 'lucide-react'
import { recordsApi } from '../api/index.js'
import { useAuth } from '../context/auth-context.js'
import { useToast } from '../context/toast-context.js'
import { useAsync } from '../hooks/useAsync.js'
import Button from '../components/ui/Button.jsx'
import ConfirmDialog from '../components/ui/ConfirmDialog.jsx'
import { Card, PageHeader, StatusBadge } from '../components/ui/display.jsx'
import { AsyncContent } from '../components/ui/feedback.jsx'
import CertificateForm from '../features/records/CertificateForm.jsx'
import Progress from '../features/records/Progress.jsx'
import ReviewForm from '../features/records/ReviewForm.jsx'
import { saveBlob } from '../utils/download.js'
import { formatDate } from '../utils/format.js'

function Detail({ label, children }) {
  return (
    <div>
      <dt className="text-xs text-muted">{label}</dt>
      <dd className="mt-0.5 break-words text-sm">{children || '—'}</dd>
    </div>
  )
}

function RecordView({ record, onChange, onStale }) {
  const { user, isAdmin } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const [confirming, setConfirming] = useState(false)
  const [downloading, setDownloading] = useState(false)

  const owner = record.employeeId === user.employeeId
  const awaitingEmployee = record.displayStatus === 'IN_PROGRESS' || record.displayStatus === 'REJECTED'
  // The server decides; this only chooses which actions to offer.
  const manageable = owner || (isAdmin && record.enteredByOfficer)
  const needsCertificate = manageable && awaitingEmployee
  const reviewable = isAdmin && !owner && record.status === 'COMPLETED'
  const approved = record.status === 'COMPLETED' && record.approvalStatus === 'APPROVED'

  const download = async () => {
    setDownloading(true)
    try {
      saveBlob(await recordsApi.certificate(record.id), record.fileName)
    } catch (error) {
      toast.error(error.message)
    } finally {
      setDownloading(false)
    }
  }

  const remove = async () => {
    await recordsApi.remove(record.id)
    toast.success('Record deleted')
    navigate('/records', { replace: true })
  }

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
      <div className="space-y-6 lg:col-span-2">
        <Card title={record.moduleName} description={record.trainingType} actions={<StatusBadge status={record.displayStatus} />}>
          <dl className="grid gap-5 sm:grid-cols-2">
            <Detail label="Employee">{record.employeeName} ({record.employeeId})</Detail>
            <Detail label="Department">{record.department}</Detail>
            <Detail label="Instructor">{record.instructorName}</Detail>
            <Detail label="Added on">
              {formatDate(record.createdAt)}{record.enteredByOfficer && ' by a reporting officer'}
            </Detail>
            <Detail label="Certificate number">{record.certificateNumber}</Detail>
            <Detail label="Issue date">{formatDate(record.issueDate)}</Detail>
            <Detail label="Valid until">{record.expiryDate ? formatDate(record.expiryDate) : 'No expiry'}</Detail>
            <Detail label="Certificate file">
              {record.hasCertificate ? (
                <Button variant="secondary" size="sm" icon={Download} loading={downloading} onClick={download}>
                  {record.fileName ?? 'Download'}
                </Button>
              ) : 'Not uploaded'}
            </Detail>
            <div className="sm:col-span-2">
              <Detail label="Remarks"><span className="whitespace-pre-wrap">{record.remarks}</span></Detail>
            </div>
          </dl>
        </Card>

        {needsCertificate && (
          <Card
            title={record.displayStatus === 'REJECTED' ? 'Submit a corrected certificate' : 'Finished? Submit your certificate'}
            description="The record then goes to a reporting officer for review."
          >
            <CertificateForm key={record.displayStatus} record={record} onSaved={onChange} />
          </Card>
        )}
      </div>

      <div className="space-y-6">
        <Card title="Review">
          {record.reviewedAt || record.adminRemarks ? (
            <dl className="space-y-4">
              <Detail label="Reviewed by">{record.reviewedBy}</Detail>
              <Detail label="Reviewed on">{record.reviewedAt && formatDate(record.reviewedAt)}</Detail>
              <Detail label="Officer’s remarks"><span className="whitespace-pre-wrap">{record.adminRemarks}</span></Detail>
            </dl>
          ) : (
            <p className="text-sm text-muted">
              {record.status === 'COMPLETED' ? 'Waiting for a reporting officer.' : 'A review starts after a certificate is submitted.'}
            </p>
          )}
          {reviewable && (
            <div className="mt-5 border-t border-line pt-4">
              <ReviewForm record={record} onSaved={onChange} onStale={onStale} />
            </div>
          )}
          {isAdmin && owner && record.status === 'COMPLETED' && (
            <p className="mt-4 text-xs text-muted">Another reporting officer must review your own record.</p>
          )}
        </Card>

        {manageable && (
          <Card title="Manage">
            {approved ? (
              <p className="text-sm text-muted">An approved record is kept as evidence and cannot be changed or deleted.</p>
            ) : (
              <div className="flex flex-wrap gap-2">
                {awaitingEmployee && <Button variant="secondary" icon={Pencil} to={`/records/${record.id}/edit`}>Edit</Button>}
                <Button variant="secondary" icon={Trash2} onClick={() => setConfirming(true)}>Delete</Button>
              </div>
            )}
          </Card>
        )}
      </div>

      {confirming && (
        <ConfirmDialog
          title="Delete this record?"
          message={`"${record.moduleName}" and its certificate file will be permanently removed.`}
          confirmLabel="Delete record"
          onConfirm={remove}
          onClose={() => setConfirming(false)}
        />
      )}
    </div>
  )
}

export default function RecordDetailPage() {
  const { id } = useParams()
  const record = useAsync((signal) => recordsApi.get(id, signal), id)

  return (
    <>
      <PageHeader title={`Training record #${id}`} actions={<Button to="/records" variant="secondary" icon={ArrowLeft}>All records</Button>} />
      <AsyncContent state={record}>
        {(data) => (
          <>
            <Progress key={data.displayStatus} record={data} />
            <RecordView record={data} onChange={record.setData} onStale={record.reload} />
          </>
        )}
      </AsyncContent>
    </>
  )
}
