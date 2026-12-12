import { CalendarDays, CheckCircle2, X } from 'lucide-react'
import JobLifecycle from './JobLifecycle.jsx'

const lifecycleActions = {
  ASSIGNED: { action: 'accept', label: 'Accept job' },
  ACCEPTED: { action: 'start', label: 'Start job' },
  IN_PROGRESS: { action: 'complete', label: 'Complete job' },
}

function formatLabel(value) {
  return value?.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase()) || '—'
}

function formatDate(value) {
  if (!value) return 'Date unavailable'
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? 'Date unavailable'
    : new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}

function JobDetailsModal({ job, onClose, onAction, actionError, isActing }) {
  if (!job) return null
  const nextAction = lifecycleActions[job.status]

  return (
    <div
      className="fixed inset-0 z-[60] flex items-end justify-center bg-forest-950/45 p-0 backdrop-blur-sm sm:items-center sm:p-5"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !isActing) onClose()
      }}
    >
      <section
        aria-labelledby="job-details-title"
        aria-modal="true"
        className="max-h-[94vh] w-full overflow-y-auto rounded-t-[28px] bg-sand-50 p-6 shadow-2xl sm:max-w-2xl sm:rounded-[28px] sm:p-8"
        role="dialog"
      >
        <div className="flex items-start justify-between gap-5">
          <div className="min-w-0">
            <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-coral-600">
              Maintenance request #{job.id}
            </p>
            <h2 id="job-details-title" className="mt-2 break-words text-2xl font-semibold tracking-tight text-forest-950">
              {job.title}
            </h2>
          </div>
          <button
            aria-label="Close job details"
            className="grid size-10 shrink-0 place-items-center rounded-full border border-forest-950/10 text-forest-900 transition hover:bg-white"
            disabled={isActing}
            onClick={onClose}
            type="button"
          >
            <X size={18} />
          </button>
        </div>

        <div className="mt-7 rounded-2xl border border-forest-950/[0.07] bg-white p-5 sm:p-6">
          <div className="mb-5 flex items-center justify-between gap-4">
            <h3 className="text-sm font-semibold text-forest-950">Job progress</h3>
            <span className="rounded-full bg-sand-50 px-3 py-1.5 text-[10px] font-bold text-forest-800">
              {formatLabel(job.status)}
            </span>
          </div>
          <JobLifecycle status={job.status} />
        </div>

        <div className="mt-5 grid gap-4 sm:grid-cols-2">
          <div className="rounded-2xl border border-forest-950/[0.07] bg-white p-5">
            <p className="text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">Category</p>
            <p className="mt-2 text-sm font-semibold text-forest-950">{formatLabel(job.category)}</p>
            <p className="mt-4 text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">Priority</p>
            <p className="mt-2 text-sm font-semibold text-forest-950">{formatLabel(job.priority)}</p>
          </div>
          <div className="rounded-2xl border border-forest-950/[0.07] bg-white p-5">
            <p className="flex items-center gap-2 text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">
              <CalendarDays size={13} /> Submitted
            </p>
            <p className="mt-2 text-sm font-medium text-forest-950">{formatDate(job.createdAt)}</p>
            <p className="mt-4 text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">Request ID</p>
            <p className="mt-2 text-sm font-semibold text-forest-950">#{job.id}</p>
          </div>
        </div>

        <div className="mt-5 rounded-2xl border border-forest-950/[0.07] bg-white p-5">
          <h3 className="text-xs font-bold uppercase tracking-[0.16em] text-forest-950/45">Request description</h3>
          <p className="mt-3 whitespace-pre-wrap text-sm leading-6 text-forest-950/75">
            {job.description}
          </p>
        </div>

        {actionError && (
          <p role="alert" className="mt-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
            {actionError}
          </p>
        )}

        {nextAction ? (
          <button
            className="mt-6 inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-full bg-forest-900 px-5 text-sm font-semibold text-white transition hover:bg-forest-800 disabled:cursor-not-allowed disabled:opacity-60 sm:w-auto"
            disabled={isActing}
            onClick={() => onAction(nextAction.action)}
            type="button"
          >
            {isActing ? 'Updating job…' : nextAction.label}
          </button>
        ) : (
          <p className="mt-6 inline-flex items-center gap-2 text-sm font-semibold text-emerald-800">
            <CheckCircle2 size={17} /> This job is complete.
          </p>
        )}
      </section>
    </div>
  )
}

export default JobDetailsModal
