import { Check, Circle } from 'lucide-react'

const lifecycle = [
  { status: 'PENDING', label: 'Pending' },
  { status: 'ASSIGNED', label: 'Assigned' },
  { status: 'ACCEPTED', label: 'Accepted' },
  { status: 'IN_PROGRESS', label: 'In progress' },
  { status: 'COMPLETED', label: 'Completed' },
]

function RequestLifecycle({ status }) {
  const activeIndex = lifecycle.findIndex((step) => step.status === status)

  if (status === 'CANCELLED') {
    return (
      <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
        This request was cancelled.
      </div>
    )
  }

  return (
    <ol aria-label={`Request lifecycle: ${status.replaceAll('_', ' ').toLowerCase()}`} className="grid grid-cols-5 gap-2">
      {lifecycle.map((step, index) => {
        const isCurrent = index === activeIndex
        const isComplete = index < activeIndex || status === 'COMPLETED'

        return (
          <li key={step.status} aria-current={isCurrent ? 'step' : undefined} className="min-w-0">
            <div className={`mb-2 h-1.5 rounded-full ${isComplete || isCurrent ? 'bg-coral-500' : 'bg-forest-950/10'}`} />
            <span className={`flex items-center gap-1 text-[10px] font-semibold leading-4 sm:text-xs ${isCurrent ? 'text-forest-950' : 'text-forest-950/45'}`}>
              {isComplete ? <Check size={12} /> : <Circle size={10} />}
              <span className="truncate">{step.label}</span>
            </span>
          </li>
        )
      })}
    </ol>
  )
}

export default RequestLifecycle
