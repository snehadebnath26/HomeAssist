import { useState } from 'react'
import { ArrowLeft, ArrowUpRight, House, ShieldCheck } from 'lucide-react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { getDashboardPath, useAuth } from '../contexts/auth.js'
import { getApiErrorMessage } from '../lib/api.js'

const inputClassName = 'mt-2 w-full rounded-xl border border-forest-950/10 bg-white px-4 py-3.5 text-sm text-forest-950 outline-none transition placeholder:text-forest-950/35 focus:border-forest-800 focus:ring-4 focus:ring-forest-800/10'

function LoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const { login } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setIsSubmitting(true)
    setError('')
    try {
      const account = await login(email.trim(), password)
      navigate(getDashboardPath(account.role), { replace: true })
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, requestError.message || 'We could not sign you in. Please try again.'))
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <main className="grid min-h-screen bg-sand-50 lg:grid-cols-[1fr_0.9fr]">
      <section className="flex flex-col px-6 py-7 sm:px-10 lg:px-16 lg:py-10">
        <Link to="/" aria-label="HomeAssist home" className="inline-flex w-fit items-center gap-2.5">
          <span className="grid size-9 place-items-center rounded-xl bg-coral-500 text-white">
            <House size={19} strokeWidth={2.2} />
          </span>
          <span className="text-[19px] font-semibold tracking-tight text-forest-950">
            home<span className="text-coral-600">assist</span>
          </span>
        </Link>

        <div className="my-auto py-14">
          <Link
            to="/"
            className="mb-9 inline-flex items-center gap-2 text-xs font-semibold text-forest-950/55 transition hover:text-coral-600"
          >
            <ArrowLeft size={15} /> Back home
          </Link>
          <p className="mb-3 text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
            Good to see you
          </p>
          <h1 className="max-w-lg text-4xl font-semibold leading-[1.08] tracking-[-0.055em] text-forest-950 sm:text-5xl">
            Your home care, all in one place.
          </h1>
          <p className="mt-5 max-w-md text-sm leading-7 text-forest-950/60">
            Sign in to continue to your HomeAssist workspace.
          </p>

          <form className="mt-8 max-w-md space-y-5" onSubmit={handleSubmit}>
            {location.state?.message && (
              <p role="status" className="rounded-xl border border-forest-800/15 bg-forest-100 px-4 py-3 text-sm text-forest-900">
                {location.state.message}
              </p>
            )}
            <label className="block text-xs font-semibold text-forest-950">
              Email address
              <input
                autoComplete="email"
                className={inputClassName}
                maxLength={254}
                onChange={(event) => {
                  setEmail(event.target.value)
                  setError('')
                }}
                placeholder="you@example.com"
                required
                type="email"
                value={email}
              />
            </label>
            <label className="block text-xs font-semibold text-forest-950">
              Password
              <input
                autoComplete="current-password"
                className={inputClassName}
                onChange={(event) => {
                  setPassword(event.target.value)
                  setError('')
                }}
                placeholder="Enter your password"
                required
                type="password"
                value={password}
              />
            </label>
            {error && (
              <p role="alert" className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                {error}
              </p>
            )}
            <button
              className="inline-flex min-h-12 w-full items-center justify-center gap-2 rounded-full bg-forest-900 px-6 text-sm font-semibold text-white transition hover:bg-forest-800 disabled:cursor-not-allowed disabled:opacity-60"
              disabled={isSubmitting}
              type="submit"
            >
              {isSubmitting ? 'Signing in…' : 'Sign in'}
              {!isSubmitting && <ArrowUpRight size={16} />}
            </button>
          </form>

          <p className="mt-6 max-w-md text-center text-sm text-forest-950/60">
            New to HomeAssist?{' '}
            <Link className="font-semibold text-coral-600 transition hover:text-coral-500" to="/register">
              Create an account
            </Link>
          </p>
        </div>

        <p className="text-xs text-forest-950/40">© {new Date().getFullYear()} HomeAssist</p>
      </section>

      <aside className="relative hidden overflow-hidden bg-forest-950 p-12 text-white lg:flex lg:flex-col lg:justify-between lg:p-16">
        <div className="absolute -right-28 -top-24 size-[420px] rounded-full border border-white/10" />
        <div className="absolute -right-4 top-20 size-[280px] rounded-full border border-white/10" />
        <div className="absolute -bottom-20 -left-20 size-[360px] rounded-full bg-[#456a56]/40 blur-3xl" />
        <div className="relative flex items-center gap-2 text-xs font-semibold uppercase tracking-[0.16em] text-white/55">
          <ShieldCheck size={16} className="text-[#f6b6a4]" />
          A little peace of mind
        </div>
        <div className="relative max-w-lg">
          <span className="font-serif text-7xl leading-none text-[#f6b6a4]">“</span>
          <p className="-mt-2 font-serif text-3xl italic leading-snug text-white/90">
            Home is where your story lives. We’re here to help you take care of it.
          </p>
          <div className="mt-8 flex items-center gap-3">
            <span className="grid size-10 place-items-center rounded-full bg-[#e8b99c] text-xs font-bold text-forest-950">
              HA
            </span>
            <div>
              <p className="text-xs font-semibold">The HomeAssist team</p>
              <p className="mt-1 text-[10px] text-white/45">Here for the everyday things</p>
            </div>
          </div>
        </div>
        <p className="relative text-[10px] uppercase tracking-[0.16em] text-white/35">
          Thoughtful care, right around the corner.
        </p>
      </aside>
    </main>
  )
}

export default LoginPage
