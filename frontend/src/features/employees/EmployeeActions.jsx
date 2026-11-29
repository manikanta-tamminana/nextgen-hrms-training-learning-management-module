import { useState } from 'react'
import { employeesApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'
import { useToast } from '../../context/toast-context.js'
import Button from '../../components/ui/Button.jsx'
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx'
import AccountModal from './AccountModal.jsx'
import EmployeeFormModal from './EmployeeFormModal.jsx'

/** The buttons that make sense for this employee's account state. */
export default function EmployeeActions({ employee, departments, onChanged }) {
  const { user } = useAuth()
  const toast = useToast()
  const [dialog, setDialog] = useState(null)
  const self = employee.employeeId === user.employeeId
  const status = employee.accountStatus
  const close = () => setDialog(null)

  const run = (action, message) => async () => {
    await action(employee.employeeId)
    toast.success(message)
    onChanged()
  }

  return (
    <div className="flex flex-wrap justify-end gap-1.5">
      <Button variant="secondary" size="sm" onClick={() => setDialog('edit')}>Edit</Button>
      {!self && status === 'PENDING' && (
        <>
          <Button size="sm" onClick={() => setDialog('approve')}>Approve</Button>
          <Button variant="secondary" size="sm" onClick={() => setDialog('reject')}>Reject</Button>
        </>
      )}
      {!self && status !== 'PENDING' && (
        <Button variant="secondary" size="sm" onClick={() => setDialog('provision')}>
          {status === 'ACTIVE' ? 'Reset login' : 'Set up login'}
        </Button>
      )}
      {!self && status === 'ACTIVE' && <Button variant="secondary" size="sm" onClick={() => setDialog('disable')}>Disable</Button>}

      {dialog === 'edit' && <EmployeeFormModal employee={employee} departments={departments} onClose={close} onSaved={onChanged} />}
      {(dialog === 'approve' || dialog === 'provision') && <AccountModal mode={dialog} employee={employee} onClose={close} onSaved={onChanged} />}
      {dialog === 'reject' && (
        <ConfirmDialog title="Reject registration?" message={`${employee.name} (${employee.employeeId}) will not be able to sign in.`} confirmLabel="Reject" onConfirm={run(employeesApi.reject, 'Registration rejected')} onClose={close} />
      )}
      {dialog === 'disable' && (
        <ConfirmDialog title="Disable account?" message={`${employee.name} will be signed out immediately. Training records are kept.`} confirmLabel="Disable" onConfirm={run(employeesApi.disable, 'Account disabled')} onClose={close} />
      )}
    </div>
  )
}
