import { useState } from 'react'
import { ArrowLeft, ArrowUpRight, House, ShieldCheck } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import { api, getApiErrorMessage } from '../lib/api.js'

const initialForm = {
  name: '',
  email: '',
  password: '',
  phone: '',
  addressLine1: '',
  city: '',
  state: '',
  postalCode: '',
}

const inputClassName = 'mt-2 w-full rounded-xl border border-forest-950/10 bg-white px-4 py-3 text-sm text-forest-950 outline-none transition placeholder:text-forest-950/35 focus:border-forest-800 focus:ring-4 focus:ring-forest-800/10'

function RegisterPage() {
  const navigate = useNavigate()
  const [form, setForm] = useState(initialForm)
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  function updateField(event) {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }))
    setError('')
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (new TextEncoder().encode(form.password).length > 72) {
      setError('Use a password of no more than 72 UTF-8 bytes.')
      return
    }

    setIsSubmitting(true)
    setError('')
    try {
      await api.post('/auth/register', form)
      navigate('/login', {
        replace: true,
        state: { message: 'Your account is ready. Sign in to continue.' },
      })
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, 'We could not create your account. Please try again.'))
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

        <div className="mx-auto my-auto w-full max-w-xl py-12">
          <Link
            to="/"
            className="mb-7 inline-flex items-center gap-2 text-xs font-semibold text-forest-950/55 transition hover:text-coral-600"
          >
            <ArrowLeft size={15} /> Back home
          </Link>
          <p className="mb-3 text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
            A little more care for home
          </p>
          <h1 className="text-4xl font-semibold leading-[1.08] tracking-[-0.055em] text-forest-950 sm:text-5xl">
            Create your account.
          </h1>
          <p className="mt-4 text-sm leading-7 text-forest-950/60">
            Tell us a little about yourself and the home you care for.
          </p>

          <form className="mt-8 space-y-4" onSubmit={handleSubmit}>
            <div className="grid gap-4 sm:grid-cols-2">
              <label className="block text-xs font-semibold text-forest-950">
                Full name
                <input
                  autoComplete="name"
                  className={inputClassName}
                  maxLength={120}
                  name="name"
                  onChange={updateField}
                  placeholder="Your name"
                  required
                  value={form.name}
                />
              </label>
              <label className="block text-xs font-semibold text-forest-950">
                Phone
                <input
                  autoComplete="tel"
                  className={inputClassName}
                  maxLength={40}
                  name="phone"
                  onChange={updateField}
                  placeholder="Your phone number"
                  required
                  type="tel"
                  value={form.phone}
                />
              </label>
            </div>
            <label className="block text-xs font-semibold text-forest-950">
              Email address
              <input
                autoComplete="email"
                className={inputClassName}
                maxLength={254}
                name="email"
                onChange={updateField}
                placeholder="you@example.com"
                required
                type="email"
                value={form.email}
              />
            </label>
            <label className="block text-xs font-semibold text-forest-950">
              Password
              <input
                autoComplete="new-password"
                className={inputClassName}
                maxLength={72}
                name="password"
                onChange={updateField}
                placeholder="Create a password"
                required
                type="password"
                value={form.password}
              />
              <span className="mt-1.5 block text-[11px] font-normal text-forest-950/45">
                Keep it within 72 UTF-8 bytes.
              </span>
            </label>
            <label className="block text-xs font-semibold text-forest-950">
              Street address
              <input
                autoComplete="address-line1"
                className={inputClassName}
                maxLength={200}
                name="addressLine1"
                onChange={updateField}
                placeholder="Street and number"
                required
                value={form.addressLine1}
              />
            </label>
            <div className="grid gap-4 sm:grid-cols-3">
              <label className="block text-xs font-semibold text-forest-950">
                City
                <input
                  autoComplete="address-level2"
                  className={inputClassName}
                  maxLength={100}
                  name="city"
                  onChange={updateField}
                  required
                  value={form.city}
                />
              </label>
              <label className="block text-xs font-semibold text-forest-950">
                State
                <input
                  autoComplete="address-level1"
                  className={inputClassName}
                  maxLength={100}
                  name="state"
                  onChange={updateField}
                  required
                  value={form.state}
                />
              </label>
              <label className="block text-xs font-semibold text-forest-950">
                Postal code
                <input
                  autoComplete="postal-code"
                  className={inputClassName}
                  maxLength={20}
                  name="postalCode"
                  onChange={updateField}
                  required
                  value={form.postalCode}
                />
              </label>
            </div>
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
              {isSubmitting ? 'Creating your account…' : 'Create account'}
              {!isSubmitting && <ArrowUpRight size={16} />}
            </button>
          </form>

          <p className="mt-6 text-center text-sm text-forest-950/60">
            Already have an account?{' '}
            <Link className="font-semibold text-coral-600 hover:text-coral-500" to="/login">
              Sign in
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
        </div>
        <p className="relative text-[10px] uppercase tracking-[0.16em] text-white/35">
          Thoughtful care, right around the corner.
        </p>
      </aside>
    </main>
  )
}

export default RegisterPage
