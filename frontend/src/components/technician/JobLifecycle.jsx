import { Check, Circle } from 'lucide-react'

const lifecycle = [
  { status: 'ASSIGNED', label: 'Assigned' },
  { status: 'ACCEPTED', label: 'Accepted' },
  { status: 'IN_PROGRESS', label: 'In progress' },
  { status: 'COMPLETED', label: 'Completed' },
]

function JobLifecycle({ status }) {
  const activeIndex = lifecycle.findIndex((step) => step.status === status)

  return (
    <ol aria-label={`Job lifecycle: ${status.replaceAll('_', ' ').toLowerCase()}`} className="grid grid-cols-4 gap-2">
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

export default JobLifecycle
