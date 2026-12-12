import { useState } from 'react'
import { ArrowUpRight, X } from 'lucide-react'
import { api, getApiErrorMessage } from '../../lib/api.js'

const categories = [
  'PLUMBING',
  'ELECTRICAL',
  'CARPENTRY',
  'CLEANING',
  'APPLIANCE_REPAIR',
  'PAINTING',
  'OTHER',
]
const priorities = ['LOW', 'MEDIUM', 'HIGH', 'URGENT']
const fieldClassName = 'mt-2 w-full rounded-xl border border-forest-950/10 bg-white px-4 py-3 text-sm text-forest-950 outline-none transition focus:border-forest-800 focus:ring-4 focus:ring-forest-800/10'

function labelFor(value) {
  return value.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase())
}

function MaintenanceRequestModal({ principalId, onClose, onCreated }) {
  const [form, setForm] = useState({
    title: '',
    description: '',
    category: 'PLUMBING',
    priority: 'MEDIUM',
  })
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  function updateField(event) {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }))
    setError('')
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setIsSubmitting(true)
    setError('')
    try {
      await api.post('/maintenance', { ...form, userId: principalId })
      await onCreated()
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, 'Your request could not be created. Please try again.'))
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div
      className="fixed inset-0 z-[70] flex items-end justify-center bg-forest-950/45 p-0 backdrop-blur-sm sm:items-center sm:p-5"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !isSubmitting) onClose()
      }}
    >
      <section
        aria-labelledby="create-request-title"
        aria-modal="true"
        className="max-h-[94vh] w-full overflow-y-auto rounded-t-[28px] bg-sand-50 p-6 shadow-2xl sm:max-w-xl sm:rounded-[28px] sm:p-8"
        role="dialog"
      >
        <div className="flex items-start justify-between gap-5">
          <div>
            <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-coral-600">
              Tell us what needs care
            </p>
            <h2 id="create-request-title" className="mt-2 text-2xl font-semibold tracking-tight text-forest-950">
              New maintenance request
            </h2>
          </div>
          <button
            aria-label="Close new request form"
            className="grid size-10 shrink-0 place-items-center rounded-full border border-forest-950/10 text-forest-900 transition hover:bg-white"
            disabled={isSubmitting}
            onClick={onClose}
            type="button"
          >
            <X size={18} />
          </button>
        </div>

        <form className="mt-7 space-y-5" onSubmit={handleSubmit}>
          <label className="block text-xs font-semibold text-forest-950">
            Request title
            <input
              autoFocus
              className={fieldClassName}
              maxLength={150}
              name="title"
              onChange={updateField}
              placeholder="For example, leaking kitchen sink"
              required
              value={form.title}
            />
          </label>
          <label className="block text-xs font-semibold text-forest-950">
            What needs attention?
            <textarea
              className={`${fieldClassName} min-h-32 resize-y`}
              name="description"
              onChange={updateField}
              placeholder="Share a few details to help us understand the issue."
              required
              value={form.description}
            />
          </label>
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block text-xs font-semibold text-forest-950">
              Service category
              <select className={fieldClassName} name="category" onChange={updateField} value={form.category}>
                {categories.map((category) => (
                  <option key={category} value={category}>{labelFor(category)}</option>
                ))}
              </select>
            </label>
            <label className="block text-xs font-semibold text-forest-950">
              Priority
              <select className={fieldClassName} name="priority" onChange={updateField} value={form.priority}>
                {priorities.map((priority) => (
                  <option key={priority} value={priority}>{labelFor(priority)}</option>
                ))}
              </select>
            </label>
          </div>
          {error && (
            <p role="alert" className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
              {error}
            </p>
          )}
          <div className="flex flex-col-reverse gap-3 pt-1 sm:flex-row sm:justify-end">
            <button
              className="min-h-11 rounded-full border border-forest-950/15 px-5 text-sm font-semibold text-forest-900 transition hover:bg-white disabled:opacity-60"
              disabled={isSubmitting}
              onClick={onClose}
              type="button"
            >
              Cancel
            </button>
            <button
              className="inline-flex min-h-11 items-center justify-center gap-2 rounded-full bg-forest-900 px-5 text-sm font-semibold text-white transition hover:bg-forest-800 disabled:cursor-not-allowed disabled:opacity-60"
              disabled={isSubmitting}
              type="submit"
            >
              {isSubmitting ? 'Submitting…' : 'Submit request'}
              {!isSubmitting && <ArrowUpRight size={15} />}
            </button>
          </div>
        </form>
      </section>
    </div>
  )
}

export default MaintenanceRequestModal
