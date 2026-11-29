import { Field } from '../../components/ui/form.jsx'
import { ACCEPTED_FILES } from '../../utils/constants.js'

export default function FileField({ error, onSelect }) {
  return (
    <Field label="Certificate file" error={error} hint="PDF, PNG or JPEG, up to 5 MB" required>
      {(attributes) => (
        <input type="file" accept={ACCEPTED_FILES} {...attributes} onChange={(event) => onSelect(event.target.files[0] ?? null)} />
      )}
    </Field>
  )
}
