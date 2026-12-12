import { ArrowUpRight } from 'lucide-react'

function ServiceCard({ icon: Icon, title, description, tint, label }) {
  return (
    <article className="group rounded-[24px] border border-forest-950/[0.07] bg-white p-6 transition duration-300 hover:-translate-y-1 hover:shadow-[0_18px_50px_-25px_rgba(20,37,30,0.24)] sm:p-7">
      <div className="mb-9 flex items-start justify-between">
        <span className={`grid size-[54px] place-items-center rounded-[18px] ${tint}`}>
          <Icon size={24} strokeWidth={1.8} />
        </span>
        <ArrowUpRight
          size={19}
          className="text-forest-950/30 transition group-hover:-translate-y-0.5 group-hover:translate-x-0.5 group-hover:text-coral-600"
        />
      </div>
      <p className="mb-2 text-[10px] font-bold uppercase tracking-[0.18em] text-forest-950/40">
        {label}
      </p>
      <h3 className="mb-2 text-xl font-semibold tracking-tight text-forest-950">{title}</h3>
      <p className="text-sm leading-6 text-forest-950/60">{description}</p>
    </article>
  )
}

export default ServiceCard
