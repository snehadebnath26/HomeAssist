import { CalendarDays, MapPin, X } from 'lucide-react'
import RequestLifecycle from './RequestLifecycle.jsx'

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

function RequestDetailsModal({ request, onClose }) {
  if (!request) return null

  return (
    <div
      className="fixed inset-0 z-[60] flex items-end justify-center bg-forest-950/45 p-0 backdrop-blur-sm sm:items-center sm:p-5"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        aria-labelledby="request-details-title"
        aria-modal="true"
        className="max-h-[94vh] w-full overflow-y-auto rounded-t-[28px] bg-sand-50 p-6 shadow-2xl sm:max-w-2xl sm:rounded-[28px] sm:p-8"
        role="dialog"
      >
        <div className="flex items-start justify-between gap-5">
          <div className="min-w-0">
            <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-coral-600">
              Maintenance request #{request.id}
            </p>
            <h2 id="request-details-title" className="mt-2 break-words text-2xl font-semibold tracking-tight text-forest-950">
              {request.title}
            </h2>
          </div>
          <button
            aria-label="Close request details"
            className="grid size-10 shrink-0 place-items-center rounded-full border border-forest-950/10 text-forest-900 transition hover:bg-white"
            onClick={onClose}
            type="button"
          >
            <X size={18} />
          </button>
        </div>

        <div className="mt-7 rounded-2xl border border-forest-950/[0.07] bg-white p-5 sm:p-6">
          <div className="mb-5 flex items-center justify-between gap-4">
            <h3 className="text-sm font-semibold text-forest-950">Request progress</h3>
            <span className="rounded-full bg-sand-50 px-3 py-1.5 text-[10px] font-bold text-forest-800">
              {formatLabel(request.status)}
            </span>
          </div>
          <RequestLifecycle status={request.status} />
        </div>

        <div className="mt-5 grid gap-4 sm:grid-cols-2">
          <div className="rounded-2xl border border-forest-950/[0.07] bg-white p-5">
            <p className="text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">Category</p>
            <p className="mt-2 text-sm font-semibold text-forest-950">{formatLabel(request.category)}</p>
            <p className="mt-4 text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">Priority</p>
            <p className="mt-2 text-sm font-semibold text-forest-950">{formatLabel(request.priority)}</p>
          </div>
          <div className="rounded-2xl border border-forest-950/[0.07] bg-white p-5">
            <p className="flex items-center gap-2 text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">
              <CalendarDays size={13} /> Created
            </p>
            <p className="mt-2 text-sm font-medium text-forest-950">{formatDate(request.createdAt)}</p>
            <p className="mt-4 flex items-center gap-2 text-[10px] font-bold uppercase tracking-[0.16em] text-forest-950/40">
              <MapPin size={13} /> Assigned technician
            </p>
            {request.technicianId != null ? (
              <p className="mt-2 text-sm font-semibold text-forest-950">
                Technician profile #{request.technicianId}
              </p>
            ) : (
              <p className="mt-2 text-sm text-forest-950/55">Not assigned yet</p>
            )}
          </div>
        </div>

        <div className="mt-5 rounded-2xl border border-forest-950/[0.07] bg-white p-5">
          <h3 className="text-xs font-bold uppercase tracking-[0.16em] text-forest-950/45">Description</h3>
          <p className="mt-3 whitespace-pre-wrap text-sm leading-6 text-forest-950/75">
            {request.description}
          </p>
        </div>

        {request.technicianId != null && (
          <p className="mt-4 text-xs leading-5 text-forest-950/45">
            Technician profile details aren’t available to resident accounts through the current service permissions.
          </p>
        )}
      </section>
    </div>
  )
}

export default RequestDetailsModal
