import { ArrowUpRight, House } from 'lucide-react'
import { Link } from 'react-router-dom'

function Footer() {
  return (
    <footer id="contact" className="bg-forest-950 text-white">
      <div className="mx-auto max-w-7xl px-5 py-14 sm:px-8 lg:px-10 lg:py-[72px]">
        <div className="grid gap-12 border-b border-white/10 pb-12 md:grid-cols-[1.4fr_1fr_1fr]">
          <div>
            <Link to="/" aria-label="HomeAssist home" className="inline-flex items-center gap-2.5">
              <span className="grid size-9 place-items-center rounded-xl bg-coral-500 text-white">
                <House size={19} strokeWidth={2.2} />
              </span>
              <span className="text-[19px] font-semibold tracking-tight">
                home<span className="text-[#f6b6a4]">assist</span>
              </span>
            </Link>
            <p className="mt-5 max-w-sm text-sm leading-6 text-white/55">
              A little more care for home. Find trusted local pros and make home maintenance feel
              simple again.
            </p>
          </div>

          <div>
            <h2 className="mb-5 text-xs font-bold uppercase tracking-[0.16em] text-white/40">
              Explore
            </h2>
            <div className="flex flex-col items-start gap-3 text-sm text-white/70">
              <a className="transition hover:text-white" href="#home">Home</a>
              <a className="transition hover:text-white" href="#services">Services</a>
              <a className="transition hover:text-white" href="#about">About HomeAssist</a>
              <Link className="transition hover:text-white" to="/login">Log in</Link>
            </div>
          </div>

          <div>
            <h2 className="mb-5 text-xs font-bold uppercase tracking-[0.16em] text-white/40">
              Say hello
            </h2>
            <p className="text-sm leading-6 text-white/70">
              Have a question about caring for your home?
            </p>
            <a
              className="mt-3 inline-flex items-center gap-1.5 text-sm font-semibold text-[#f6b6a4] transition hover:text-white"
              href="mailto:hello@homeassist.example"
            >
              hello@homeassist.example <ArrowUpRight size={15} />
            </a>
          </div>
        </div>

        <div className="flex flex-col gap-3 pt-6 text-xs text-white/40 sm:flex-row sm:items-center sm:justify-between">
          <p>© {new Date().getFullYear()} HomeAssist. Made for the place you call home.</p>
          <p>Thoughtful care, right around the corner.</p>
        </div>
      </div>
    </footer>
  )
}

export default Footer
