import { useState } from 'react'
import { Upload } from 'lucide-react'
import { recordsApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import Button from '../../components/ui/Button.jsx'
import { FormError, TextArea, TextField } from '../../components/ui/form.jsx'
import FileField from './FileField.jsx'
import { latestIssueDate } from '../../utils/format.js'
import { recordErrors } from '../../utils/validation.js'

/** Completes training in progress, or replaces a rejected certificate. */
export default function CertificateForm({ record, onSaved }) {
  const toast = useToast()
  const [values, setValues] = useState({
    certificateNumber: record.certificateNumber ?? '', issueDate: record.issueDate ?? '',
    expiryDate: record.expiryDate ?? '', remarks: record.remarks ?? '', file: null,
  })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const change = (event) => setValues({ ...values, [event.target.name]: event.target.value })

  const submit = async (event) => {
    event.preventDefault()
    const found = recordErrors(values, { completed: true, requireFile: true })
    setErrors(found)
    setFormError(null)
    if (Object.keys(found).length > 0) return
    setBusy(true)
    try {
      const saved = await recordsApi.submitCertificate(record.id, {
        certificateNumber: values.certificateNumber.trim(),
        issueDate: values.issueDate,
        expiryDate: values.expiryDate || null,
        remarks: values.remarks.trim(),
      }, values.file)
      toast.success('Certificate submitted for review')
      onSaved(saved)
    } catch (failure) {
      setErrors(failure.fieldErrors ?? {})
      setFormError(failure.message)
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="space-y-4">
      <FormError message={formError} />
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <TextField label="Certificate number" name="certificateNumber" value={values.certificateNumber} onChange={change} error={errors.certificateNumber} maxLength={100} required />
        <TextField label="Issue date" name="issueDate" type="date" max={latestIssueDate()} value={values.issueDate} onChange={change} error={errors.issueDate} required />
        <TextField label="Valid until" name="expiryDate" type="date" min={values.issueDate} value={values.expiryDate} onChange={change} error={errors.expiryDate} hint="Optional" />
        <FileField error={errors.file} onSelect={(file) => setValues((current) => ({ ...current, file }))} />
      </div>
      <TextArea label="Remarks" name="remarks" value={values.remarks} onChange={change} maxLength={2000} />
      <Button type="submit" icon={Upload} loading={busy}>Submit certificate</Button>
    </form>
  )
}
