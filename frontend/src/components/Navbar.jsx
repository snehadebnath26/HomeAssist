import { useState } from 'react'
import { ArrowUpRight, House, LogOut, Menu, X } from 'lucide-react'
import { Link } from 'react-router-dom'
import { getDashboardPath, useAuth } from '../contexts/auth.js'

const navigation = [
  { label: 'Home', href: '#home' },
  { label: 'Services', href: '#services' },
  { label: 'About', href: '#about' },
  { label: 'Contact', href: '#contact' },
]

function Brand({ light = false }) {
  return (
    <Link
      to="/"
      aria-label="HomeAssist home"
      className={`inline-flex items-center gap-2.5 font-semibold tracking-tight ${
        light ? 'text-white' : 'text-forest-950'
      }`}
    >
      <span className="grid size-9 place-items-center rounded-xl bg-coral-500 text-white">
        <House size={19} strokeWidth={2.2} />
      </span>
      <span className="text-[19px]">
        home<span className={light ? 'text-[#f6b6a4]' : 'text-coral-600'}>assist</span>
      </span>
    </Link>
  )
}

function Navbar() {
  const [menuOpen, setMenuOpen] = useState(false)
  const { account, logout } = useAuth()
  const dashboardPath = getDashboardPath(account?.role)

  return (
    <header className="sticky top-0 z-50 border-b border-forest-950/5 bg-sand-50/90 backdrop-blur-xl">
      <div className="mx-auto flex h-[76px] max-w-7xl items-center justify-between px-5 sm:px-8 lg:px-10">
        <Brand />

        <nav aria-label="Main navigation" className="hidden items-center gap-9 md:flex">
          {navigation.map((item) => (
            <a
              key={item.label}
              href={item.href}
              className="text-[13px] font-medium text-forest-800/75 transition hover:text-coral-600"
            >
              {item.label}
            </a>
          ))}
        </nav>

        <div className="hidden items-center gap-5 md:flex">
          {account ? (
            <>
              <Link
                to={dashboardPath}
                className="text-[13px] font-semibold text-forest-950 transition hover:text-coral-600"
              >
                My workspace
              </Link>
              <button
                className="inline-flex items-center gap-2 rounded-full bg-forest-900 px-5 py-3 text-[13px] font-semibold text-white transition hover:bg-forest-800"
                onClick={logout}
                type="button"
              >
                <LogOut size={15} /> Sign out
              </button>
            </>
          ) : (
            <>
              <Link
                to="/login"
                className="text-[13px] font-semibold text-forest-950 transition hover:text-coral-600"
              >
                Log in
              </Link>
              <Link
                to="/register"
                className="inline-flex items-center gap-2 rounded-full bg-forest-900 px-5 py-3 text-[13px] font-semibold text-white transition hover:bg-forest-800"
              >
                Get started <ArrowUpRight size={15} />
              </Link>
            </>
          )}
        </div>

        <button
          type="button"
          aria-label={menuOpen ? 'Close navigation menu' : 'Open navigation menu'}
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((open) => !open)}
          className="grid size-10 place-items-center rounded-full border border-forest-950/10 text-forest-950 md:hidden"
        >
          {menuOpen ? <X size={19} /> : <Menu size={19} />}
        </button>
      </div>

      {menuOpen && (
        <nav aria-label="Mobile navigation" className="border-t border-forest-950/5 px-5 pb-5 pt-3 md:hidden">
          <div className="mx-auto flex max-w-7xl flex-col">
            {navigation.map((item) => (
              <a
                key={item.label}
                href={item.href}
                onClick={() => setMenuOpen(false)}
                className="border-b border-forest-950/5 py-3.5 text-sm font-medium text-forest-800"
              >
                {item.label}
              </a>
            ))}
            <div className="flex items-center gap-4 pt-4">
              {account ? (
                <>
                  <Link
                    to={dashboardPath}
                    onClick={() => setMenuOpen(false)}
                    className="text-sm font-semibold text-forest-950"
                  >
                    My workspace
                  </Link>
                  <button
                    className="ml-auto inline-flex items-center gap-2 rounded-full bg-forest-900 px-4 py-2.5 text-sm font-semibold text-white"
                    onClick={() => {
                      setMenuOpen(false)
                      logout()
                    }}
                    type="button"
                  >
                    <LogOut size={15} /> Sign out
                  </button>
                </>
              ) : (
                <>
                  <Link
                    to="/login"
                    onClick={() => setMenuOpen(false)}
                    className="text-sm font-semibold text-forest-950"
                  >
                    Log in
                  </Link>
                  <Link
                    to="/register"
                    onClick={() => setMenuOpen(false)}
                    className="ml-auto inline-flex items-center gap-2 rounded-full bg-forest-900 px-4 py-2.5 text-sm font-semibold text-white"
                  >
                    Get started <ArrowUpRight size={15} />
                  </Link>
                </>
              )}
            </div>
          </div>
        </nav>
      )}
    </header>
  )
}

export { Brand }
export default Navbar
