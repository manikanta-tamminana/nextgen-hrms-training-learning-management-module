import { useState } from 'react'
import { Check, X } from 'lucide-react'
import { recordsApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import Button from '../../components/ui/Button.jsx'
import { FormError, TextArea } from '../../components/ui/form.jsx'

export default function ReviewForm({ record, onSaved, onStale }) {
  const toast = useToast()
  const [remarks, setRemarks] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(null)

  const decide = async (decision) => {
    setError(null)
    if (decision === 'INVALID' && !remarks.trim()) {
      setError('Explain why the certificate is invalid')
      return
    }
    setBusy(decision)
    try {
      const saved = await recordsApi.review(record.id, {
        decision, remarks: remarks.trim() || null, version: record.version,
      })
      toast.success(decision === 'APPROVED' ? 'Record approved' : 'Record marked invalid')
      setRemarks('')
      onSaved(saved)
    } catch (failure) {
      setError(failure.message)
      // The record is out of date: show the officer what is there now.
      if (failure.status === 409) onStale()
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="space-y-4">
      <FormError message={error} />
      <TextArea label="Review remarks" value={remarks} onChange={(e) => setRemarks(e.target.value)} hint="Required when marking a certificate invalid" maxLength={2000} />
      <div className="flex flex-wrap gap-2">
        <Button icon={Check} loading={busy === 'APPROVED'} disabled={Boolean(busy)} onClick={() => decide('APPROVED')}>Approve</Button>
        <Button variant="danger" icon={X} loading={busy === 'INVALID'} disabled={Boolean(busy)} onClick={() => decide('INVALID')}>Mark invalid</Button>
      </div>
    </div>
  )
}
