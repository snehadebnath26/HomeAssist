import { ArrowLeft, ShieldAlert } from 'lucide-react'
import { Link } from 'react-router-dom'

function ForbiddenPage() {
  return (
    <main className="grid min-h-screen place-items-center bg-sand-50 px-5 py-16">
      <section className="w-full max-w-lg rounded-[28px] border border-forest-950/[0.07] bg-white p-8 text-center shadow-[0_24px_70px_-45px_rgba(20,37,30,0.3)] sm:p-11">
        <span className="mx-auto grid size-14 place-items-center rounded-2xl bg-red-50 text-red-700">
          <ShieldAlert size={25} />
        </span>
        <p className="mt-7 text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
          Access unavailable
        </p>
        <h1 className="mt-3 text-3xl font-semibold tracking-[-0.05em] text-forest-950">
          You don’t have access to that.
        </h1>
        <p className="mt-4 text-sm leading-6 text-forest-950/60">
          Your account can’t open this page or complete that action.
        </p>
        <Link
          className="mt-8 inline-flex items-center gap-2 rounded-full bg-forest-900 px-5 py-3 text-sm font-semibold text-white transition hover:bg-forest-800"
          to="/"
        >
          <ArrowLeft size={16} /> Back to HomeAssist
        </Link>
      </section>
    </main>
  )
}

export default ForbiddenPage
