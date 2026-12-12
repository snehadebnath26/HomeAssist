import { ArrowLeft, LogOut, ShieldCheck } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Brand } from '../components/Navbar.jsx'
import AdminOperationsPanel from '../components/admin/AdminOperationsPanel.jsx'
import { useAuth } from '../contexts/auth.js'

const dashboardCopy = {
  RESIDENT: {
    eyebrow: 'Your home, in good hands',
    title: 'Resident home',
    description: 'Your HomeAssist space is ready. Request and track home maintenance here in a future update.',
  },
  TECHNICIAN: {
    eyebrow: 'The people who keep homes humming',
    title: 'Technician workspace',
    description: 'Your HomeAssist workspace is ready. Job and schedule tools will arrive in a future update.',
  },
  ADMIN: {
    eyebrow: 'A thoughtful view of the whole service',
    title: 'Admin workspace',
    description: 'Your HomeAssist workspace is ready. Service management tools will arrive in a future update.',
  },
}

function RoleDashboard({ role }) {
  const { account, logout } = useAuth()
  const copy = dashboardCopy[role]

  return (
    <main className="min-h-screen bg-sand-50">
      <header className="border-b border-forest-950/5 bg-white/80">
        <div className="mx-auto flex min-h-[76px] max-w-7xl items-center justify-between gap-4 px-5 sm:px-8 lg:px-10">
          <Brand />
          <button
            className="inline-flex items-center gap-2 rounded-full border border-forest-950/10 px-4 py-2.5 text-xs font-semibold text-forest-900 transition hover:bg-sand-50"
            onClick={logout}
            type="button"
          >
            <LogOut size={15} /> Sign out
          </button>
        </div>
      </header>
      <section className="mx-auto max-w-7xl px-5 py-16 sm:px-8 sm:py-24 lg:px-10">
        <Link
          className="inline-flex items-center gap-2 text-xs font-semibold text-forest-950/55 transition hover:text-coral-600"
          to="/"
        >
          <ArrowLeft size={15} /> HomeAssist
        </Link>
        <div className="mt-10 max-w-3xl rounded-[28px] border border-forest-950/[0.07] bg-white p-7 shadow-[0_24px_70px_-45px_rgba(20,37,30,0.3)] sm:p-11">
          <span className="grid size-12 place-items-center rounded-2xl bg-forest-100 text-forest-800">
            <ShieldCheck size={22} />
          </span>
          <p className="mt-8 text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
            {copy.eyebrow}
          </p>
          <h1 className="mt-3 text-3xl font-semibold tracking-[-0.05em] text-forest-950 sm:text-5xl">
            {copy.title}
          </h1>
          <p className="mt-5 max-w-xl text-sm leading-7 text-forest-950/60">
            {copy.description}
          </p>
          <div className="mt-8 flex flex-wrap gap-3 text-xs text-forest-950/55">
            <span className="rounded-full bg-sand-50 px-4 py-2">Signed in as {account.email}</span>
            {account.principalId != null && (
              <span className="rounded-full bg-sand-50 px-4 py-2">{role.toLowerCase()} account</span>
            )}
          </div>
        </div>
        {role === 'ADMIN' && <AdminOperationsPanel />}
      </section>
    </main>
  )
}

export default RoleDashboard
