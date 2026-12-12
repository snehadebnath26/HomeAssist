import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  ArrowUpRight,
  ClipboardList,
  Clock3,
  House,
  LayoutDashboard,
  LoaderCircle,
  LogOut,
  Menu,
  Plus,
  RefreshCw,
  Search,
  UserRound,
  X,
} from 'lucide-react'
import { Brand } from '../components/Navbar.jsx'
import MaintenanceRequestModal from '../components/resident/MaintenanceRequestModal.jsx'
import RequestDetailsModal from '../components/resident/RequestDetailsModal.jsx'
import RequestLifecycle from '../components/resident/RequestLifecycle.jsx'
import { useAuth } from '../contexts/auth.js'
import { api, getApiErrorMessage } from '../lib/api.js'

const activeStatuses = ['ASSIGNED', 'ACCEPTED', 'IN_PROGRESS']

function formatLabel(value) {
  return value?.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase()) || '—'
}

function formatDate(value) {
  if (!value) return 'Date unavailable'
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? 'Date unavailable'
    : new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(date)
}

function getStatusStyles(status) {
  if (status === 'COMPLETED') return 'bg-emerald-50 text-emerald-800'
  if (status === 'CANCELLED') return 'bg-red-50 text-red-800'
  if (activeStatuses.includes(status)) return 'bg-blue-50 text-blue-800'
  return 'bg-amber-50 text-amber-800'
}

function StatusBadge({ status }) {
  return (
    <span className={`inline-flex items-center rounded-full px-3 py-1.5 text-[10px] font-bold ${getStatusStyles(status)}`}>
      {formatLabel(status)}
    </span>
  )
}

function getInitials(name) {
  return name
    ?.trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0])
    .join('')
    .toUpperCase() || 'R'
}

async function fetchDashboardData(principalId) {
  if (!Number.isSafeInteger(principalId) || principalId <= 0) {
    const message = 'Your resident profile could not be identified. Please sign in again.'
    return { profile: null, requests: null, profileError: message, requestsError: message }
  }

  const [profileResult, requestsResult] = await Promise.allSettled([
    api.get(`/users/${principalId}`),
    api.get(`/maintenance/user/${principalId}`),
  ])
  const profile = profileResult.status === 'fulfilled' ? profileResult.value.data : null
  let requests = null
  let requestsError = ''

  if (requestsResult.status === 'fulfilled') {
    if (Array.isArray(requestsResult.value.data)) {
      requests = requestsResult.value.data
    } else {
      requestsError = 'Maintenance requests could not be loaded because the service returned an unexpected response.'
    }
  } else {
    requestsError = getApiErrorMessage(requestsResult.reason, 'Your maintenance requests could not be loaded. Please try again.')
  }

  return {
    profile,
    requests,
    profileError: profileResult.status === 'rejected'
      ? getApiErrorMessage(profileResult.reason, 'Your profile could not be loaded. Please try again.')
      : '',
    requestsError,
  }
}

function SidebarNavigation({ activeSection, onNewRequest, onNavigate, onSectionChange, isMobile = false }) {
  const items = [
    { label: 'Overview', href: '#overview', icon: LayoutDashboard },
    { label: 'My requests', href: '#requests', icon: ClipboardList },
    { label: 'My profile', href: '#profile', icon: UserRound },
  ]

  return (
    <div className={`flex h-full flex-col ${isMobile ? 'gap-4' : ''}`}>
      <nav aria-label="Resident dashboard" className="space-y-1">
        {items.map(({ label, href, icon: Icon }) => (
          <a
            key={href}
            className={`flex items-center gap-3 rounded-xl px-4 py-3 text-sm font-semibold transition ${
              activeSection === href.slice(1)
                ? 'bg-forest-100 text-forest-900'
                : 'text-forest-950/55 hover:bg-sand-50 hover:text-forest-950'
            }`}
            href={href}
            onClick={() => {
              onSectionChange?.(href.slice(1))
              onNavigate?.()
            }}
          >
            <Icon size={17} strokeWidth={1.9} />
            {label}
          </a>
        ))}
      </nav>
      <button
        className="inline-flex min-h-11 items-center justify-center gap-2 rounded-full bg-coral-500 px-4 text-sm font-semibold text-white transition hover:bg-coral-600"
        onClick={() => {
          onNavigate?.()
          onNewRequest()
        }}
        type="button"
      >
        <Plus size={16} /> New request
      </button>
    </div>
  )
}

function SummaryCard({ label, value, caption, icon: Icon, tone }) {
  return (
    <article className="rounded-2xl border border-forest-950/[0.06] bg-white p-5 shadow-[0_12px_30px_-25px_rgba(20,37,30,0.28)] sm:p-6">
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold text-forest-950/55">{label}</p>
          <p className="mt-3 text-3xl font-semibold tracking-[-0.06em] text-forest-950">{value}</p>
          <p className="mt-1 text-[11px] text-forest-950/40">{caption}</p>
        </div>
        <span className={`grid size-10 shrink-0 place-items-center rounded-xl ${tone}`}>
          <Icon size={18} />
        </span>
      </div>
    </article>
  )
}

function RequestCard({ request, onOpen }) {
  return (
    <article className="rounded-2xl border border-forest-950/[0.06] bg-white p-5 transition hover:border-forest-950/15 sm:p-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[10px] font-bold uppercase tracking-[0.15em] text-forest-950/40">
              Request #{request.id}
            </span>
            <StatusBadge status={request.status} />
          </div>
          <h3 className="mt-3 break-words text-base font-semibold text-forest-950">{request.title}</h3>
          <p className="mt-1 line-clamp-2 text-sm leading-6 text-forest-950/55">{request.description}</p>
        </div>
        <button
          aria-label={`View details for ${request.title}`}
          className="inline-flex min-h-10 shrink-0 items-center justify-center gap-2 self-start rounded-full border border-forest-950/10 px-4 text-xs font-semibold text-forest-900 transition hover:bg-sand-50"
          onClick={() => onOpen(request)}
          type="button"
        >
          View details <ArrowUpRight size={14} />
        </button>
      </div>
      <div className="mt-5 grid grid-cols-2 gap-3 border-t border-forest-950/[0.06] pt-4 sm:grid-cols-4">
        <div>
          <p className="text-[9px] font-bold uppercase tracking-[0.14em] text-forest-950/35">Category</p>
          <p className="mt-1 text-xs font-semibold text-forest-950">{formatLabel(request.category)}</p>
        </div>
        <div>
          <p className="text-[9px] font-bold uppercase tracking-[0.14em] text-forest-950/35">Priority</p>
          <p className="mt-1 text-xs font-semibold text-forest-950">{formatLabel(request.priority)}</p>
        </div>
        <div>
          <p className="text-[9px] font-bold uppercase tracking-[0.14em] text-forest-950/35">Created</p>
          <p className="mt-1 text-xs font-semibold text-forest-950">{formatDate(request.createdAt)}</p>
        </div>
        <div>
          <p className="text-[9px] font-bold uppercase tracking-[0.14em] text-forest-950/35">Technician</p>
          <p className="mt-1 text-xs font-semibold text-forest-950">
            {request.technicianId == null ? 'Not assigned' : `Profile #${request.technicianId}`}
          </p>
        </div>
      </div>
      <div className="mt-5 border-t border-forest-950/[0.06] pt-4">
        <RequestLifecycle status={request.status} />
      </div>
    </article>
  )
}

function ResidentDashboard() {
  const { account, logout } = useAuth()
  const principalId = Number(account?.principalId)
  const [profile, setProfile] = useState(null)
  const [requests, setRequests] = useState([])
  const [profileError, setProfileError] = useState('')
  const [requestsError, setRequestsError] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [newRequestOpen, setNewRequestOpen] = useState(false)
  const [selectedRequest, setSelectedRequest] = useState(null)
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const [activeSection, setActiveSection] = useState('overview')
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [successMessage, setSuccessMessage] = useState('')

  const loadDashboard = useCallback(async () => {
    const result = await fetchDashboardData(principalId)
    if (result.profile !== null) setProfile(result.profile)
    if (result.requests !== null) setRequests(result.requests)
    setProfileError(result.profileError)
    setRequestsError(result.requestsError)
    setIsLoading(false)
  }, [principalId])

  function retryDashboard() {
    setIsLoading(true)
    loadDashboard()
  }

  const refreshRequests = useCallback(async () => {
    if (!Number.isSafeInteger(principalId) || principalId <= 0) return
    setIsRefreshing(true)
    setRequestsError('')
    try {
      const response = await api.get(`/maintenance/user/${principalId}`)
      if (!Array.isArray(response.data)) {
        throw new Error('Maintenance requests could not be loaded because the service returned an unexpected response.')
      }
      setRequests(response.data)
    } catch (error) {
      setRequestsError(getApiErrorMessage(error, error.message || 'Your maintenance requests could not be refreshed.'))
    } finally {
      setIsRefreshing(false)
    }
  }, [principalId])

  useEffect(() => {
    let active = true
    fetchDashboardData(principalId).then((result) => {
      if (!active) return
      if (result.profile !== null) setProfile(result.profile)
      if (result.requests !== null) setRequests(result.requests)
      setProfileError(result.profileError)
      setRequestsError(result.requestsError)
      setIsLoading(false)
    })
    return () => {
      active = false
    }
  }, [principalId])

  const filteredRequests = useMemo(() => {
    const searchTerm = search.trim().toLowerCase()
    return requests.filter((request) => {
      const matchesSearch = !searchTerm || [
        request.id,
        request.title,
        request.description,
        request.category,
        request.status,
      ].some((value) => String(value ?? '').toLowerCase().includes(searchTerm))
      const matchesStatus = statusFilter === 'ALL' || request.status === statusFilter
      return matchesSearch && matchesStatus
    })
  }, [requests, search, statusFilter])

  const activeCount = requests.filter((request) => activeStatuses.includes(request.status)).length
  const pendingCount = requests.filter((request) => request.status === 'PENDING').length
  const completedCount = requests.filter((request) => request.status === 'COMPLETED').length
  const firstName = profile?.name?.trim().split(/\s+/)[0] || 'there'
  const address = [
    profile?.addressLine1,
    profile?.addressLine2,
    [profile?.city, profile?.state, profile?.postalCode].filter(Boolean).join(', '),
  ].filter(Boolean).join(', ')

  function handleCreated() {
    setNewRequestOpen(false)
    setSuccessMessage('Your maintenance request has been submitted.')
    setStatusFilter('ALL')
    setSearch('')
    return refreshRequests()
  }

  function closeMobileMenu() {
    setMobileMenuOpen(false)
  }

  return (
    <div className="min-h-screen bg-[#f7f8f4] text-forest-950 lg:grid lg:grid-cols-[250px_minmax(0,1fr)]">
      <aside className="sticky top-0 hidden h-screen flex-col border-r border-forest-950/[0.06] bg-white px-5 py-7 lg:flex">
        <div className="px-2">
          <Brand />
          <p className="mt-2 text-[10px] font-bold uppercase tracking-[0.2em] text-forest-950/35">
            Resident portal
          </p>
        </div>
        <div className="mt-10">
          <SidebarNavigation
            activeSection={activeSection}
            onNewRequest={() => setNewRequestOpen(true)}
            onSectionChange={setActiveSection}
          />
        </div>
        <div className="mt-auto border-t border-forest-950/[0.06] pt-5">
          <div className="flex items-center gap-3">
            <span className="grid size-10 shrink-0 place-items-center rounded-full bg-coral-500 text-xs font-bold text-white">
              {getInitials(profile?.name)}
            </span>
            <div className="min-w-0">
              <p className="truncate text-xs font-semibold text-forest-950">{profile?.name || 'Resident account'}</p>
              <p className="truncate text-[10px] text-forest-950/45">{profile?.email || account?.email}</p>
            </div>
          </div>
          <button
            className="mt-5 inline-flex w-full items-center gap-2 rounded-xl px-3 py-2.5 text-xs font-semibold text-forest-950/55 transition hover:bg-sand-50 hover:text-forest-950"
            onClick={logout}
            type="button"
          >
            <LogOut size={15} /> Sign out
          </button>
        </div>
      </aside>

      <div className="min-w-0">
        <header className="sticky top-0 z-30 border-b border-forest-950/[0.06] bg-white/90 px-5 py-3 backdrop-blur-xl lg:hidden">
          <div className="flex min-h-11 items-center justify-between gap-3">
            <Brand />
            <button
              aria-expanded={mobileMenuOpen}
              aria-label={mobileMenuOpen ? 'Close dashboard navigation' : 'Open dashboard navigation'}
              className="grid size-10 place-items-center rounded-full border border-forest-950/10 text-forest-900"
              onClick={() => setMobileMenuOpen((open) => !open)}
              type="button"
            >
              {mobileMenuOpen ? <X size={18} /> : <Menu size={18} />}
            </button>
          </div>
          {mobileMenuOpen && (
            <div className="border-t border-forest-950/[0.06] pb-2 pt-4">
              <SidebarNavigation
                activeSection={activeSection}
                isMobile
                onNavigate={closeMobileMenu}
                onNewRequest={() => setNewRequestOpen(true)}
                onSectionChange={setActiveSection}
              />
            </div>
          )}
        </header>

        <main className="mx-auto max-w-[1440px] px-5 pb-12 pt-7 sm:px-8 sm:pt-10 xl:px-12">
          <section id="overview" className="scroll-mt-24">
            <div className="flex flex-col justify-between gap-5 sm:flex-row sm:items-end">
              <div>
                <p className="text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
                  Your home, in good hands
                </p>
                <h1 className="mt-2 text-3xl font-semibold tracking-[-0.06em] text-forest-950 sm:text-4xl">
                  Welcome, {firstName}
                </h1>
                <p className="mt-2 text-sm text-forest-950/55">
                  Here’s an overview of your home maintenance requests.
                </p>
              </div>
              <button
                className="inline-flex min-h-11 items-center justify-center gap-2 self-start rounded-full bg-forest-900 px-5 text-sm font-semibold text-white shadow-sm transition hover:bg-forest-800 sm:self-auto"
                onClick={() => setNewRequestOpen(true)}
                type="button"
              >
                <Plus size={16} /> New request
              </button>
            </div>
          </section>

          {successMessage && (
            <div className="mt-6 flex items-center justify-between gap-4 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900">
              <span>{successMessage}</span>
              <button
                aria-label="Dismiss success message"
                className="grid size-7 shrink-0 place-items-center rounded-full hover:bg-emerald-100"
                onClick={() => setSuccessMessage('')}
                type="button"
              >
                <X size={15} />
              </button>
            </div>
          )}

          <section aria-label="Request summary" className="mt-8 grid grid-cols-2 gap-3 sm:grid-cols-2 sm:gap-4 xl:grid-cols-4">
            <SummaryCard
              caption="Across your account"
              icon={ClipboardList}
              label="Total requests"
              tone="bg-forest-100 text-forest-800"
              value={requestsError ? '—' : isLoading ? '…' : requests.length}
            />
            <SummaryCard
              caption="Awaiting assignment"
              icon={Clock3}
              label="Pending"
              tone="bg-amber-50 text-amber-700"
              value={requestsError ? '—' : isLoading ? '…' : pendingCount}
            />
            <SummaryCard
              caption="Assigned or in progress"
              icon={House}
              label="Assigned"
              tone="bg-blue-50 text-blue-700"
              value={requestsError ? '—' : isLoading ? '…' : activeCount}
            />
            <SummaryCard
              caption="Successfully completed"
              icon={LayoutDashboard}
              label="Completed"
              tone="bg-emerald-50 text-emerald-700"
              value={requestsError ? '—' : isLoading ? '…' : completedCount}
            />
          </section>

          <section id="requests" className="mt-10 scroll-mt-24">
            <div className="flex flex-col justify-between gap-5 sm:flex-row sm:items-end">
              <div>
                <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-coral-600">Stay in the loop</p>
                <h2 className="mt-2 text-2xl font-semibold tracking-tight text-forest-950">My requests</h2>
                <p className="mt-1 text-sm text-forest-950/50">
                  Follow progress from submission through completion.
                </p>
              </div>
              <button
                aria-label="Refresh maintenance requests"
                className="inline-flex min-h-10 items-center justify-center gap-2 self-start rounded-full border border-forest-950/10 px-4 text-xs font-semibold text-forest-900 transition hover:bg-white disabled:opacity-60 sm:self-auto"
                disabled={isRefreshing || isLoading}
                onClick={refreshRequests}
                type="button"
              >
                <RefreshCw className={isRefreshing ? 'animate-spin' : ''} size={14} />
                {isRefreshing ? 'Refreshing' : 'Refresh'}
              </button>
            </div>

            <div className="mt-5 grid gap-3 sm:grid-cols-[minmax(0,1fr)_220px]">
              <label className="relative block">
                <span className="sr-only">Search maintenance requests</span>
                <Search className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-forest-950/35" size={17} />
                <input
                  className="min-h-11 w-full rounded-xl border border-forest-950/[0.08] bg-white pl-11 pr-4 text-sm text-forest-950 outline-none transition placeholder:text-forest-950/35 focus:border-forest-800 focus:ring-4 focus:ring-forest-800/10"
                  onChange={(event) => setSearch(event.target.value)}
                  placeholder="Search by title, category or request ID"
                  type="search"
                  value={search}
                />
              </label>
              <label>
                <span className="sr-only">Filter requests by status</span>
                <select
                  className="min-h-11 w-full rounded-xl border border-forest-950/[0.08] bg-white px-4 text-sm text-forest-900 outline-none focus:border-forest-800 focus:ring-4 focus:ring-forest-800/10"
                  onChange={(event) => setStatusFilter(event.target.value)}
                  value={statusFilter}
                >
                  <option value="ALL">All statuses</option>
                  <option value="PENDING">Pending</option>
                  <option value="ASSIGNED">Assigned</option>
                  <option value="ACCEPTED">Accepted</option>
                  <option value="IN_PROGRESS">In progress</option>
                  <option value="COMPLETED">Completed</option>
                  <option value="CANCELLED">Cancelled</option>
                </select>
              </label>
            </div>

            <div aria-live="polite" className="mt-5 space-y-4">
              {isLoading ? (
                <div className="flex min-h-52 flex-col items-center justify-center rounded-2xl border border-forest-950/[0.06] bg-white text-center">
                  <LoaderCircle className="animate-spin text-coral-600" size={27} />
                  <p className="mt-3 text-sm font-medium text-forest-950/60">Loading your requests…</p>
                </div>
              ) : requestsError ? (
                <div className="rounded-2xl border border-red-200 bg-white p-6 text-center">
                  <p role="alert" className="text-sm text-red-800">{requestsError}</p>
                  <button
                    className="mt-4 rounded-full bg-forest-900 px-4 py-2.5 text-xs font-semibold text-white"
                    onClick={retryDashboard}
                    type="button"
                  >
                    Try again
                  </button>
                </div>
              ) : filteredRequests.length > 0 ? (
                filteredRequests.map((request) => (
                  <RequestCard key={request.id} onOpen={setSelectedRequest} request={request} />
                ))
              ) : requests.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-forest-950/15 bg-white px-6 py-12 text-center">
                  <span className="mx-auto grid size-12 place-items-center rounded-2xl bg-sand-100 text-forest-800">
                    <ClipboardList size={22} />
                  </span>
                  <h3 className="mt-4 text-base font-semibold text-forest-950">No requests yet</h3>
                  <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-forest-950/55">
                    When something at home needs attention, create a request and track it here.
                  </p>
                  <button
                    className="mt-5 inline-flex min-h-10 items-center gap-2 rounded-full bg-coral-500 px-4 text-xs font-semibold text-white transition hover:bg-coral-600"
                    onClick={() => setNewRequestOpen(true)}
                    type="button"
                  >
                    <Plus size={15} /> Create a request
                  </button>
                </div>
              ) : (
                <div className="rounded-2xl border border-forest-950/[0.06] bg-white px-6 py-12 text-center">
                  <p className="text-sm font-semibold text-forest-950">No matching requests</p>
                  <p className="mt-2 text-sm text-forest-950/50">Try a different search or status filter.</p>
                  <button
                    className="mt-4 text-xs font-semibold text-coral-600 hover:text-coral-700"
                    onClick={() => {
                      setSearch('')
                      setStatusFilter('ALL')
                    }}
                    type="button"
                  >
                    Clear filters
                  </button>
                </div>
              )}
            </div>
          </section>

          <section id="profile" className="mt-12 scroll-mt-24">
            <div>
              <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-coral-600">Your details</p>
              <h2 className="mt-2 text-2xl font-semibold tracking-tight text-forest-950">My profile</h2>
            </div>
            <div className="mt-5 rounded-2xl border border-forest-950/[0.06] bg-white p-5 sm:p-7">
              {profileError ? (
                <div className="flex flex-col items-start justify-between gap-4 sm:flex-row sm:items-center">
                  <p role="alert" className="text-sm text-red-800">{profileError}</p>
                  <button
                    className="inline-flex items-center gap-2 rounded-full border border-forest-950/10 px-4 py-2.5 text-xs font-semibold text-forest-900"
                    onClick={retryDashboard}
                    type="button"
                  >
                    <RefreshCw size={13} /> Reload profile
                  </button>
                </div>
              ) : isLoading && !profile ? (
                <div className="flex items-center gap-3 py-3 text-sm text-forest-950/50">
                  <LoaderCircle className="animate-spin" size={17} /> Loading your profile…
                </div>
              ) : (
                <div className="grid gap-x-8 gap-y-6 sm:grid-cols-2 xl:grid-cols-3">
                  <div>
                    <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Full name</p>
                    <p className="mt-2 text-sm font-semibold text-forest-950">{profile?.name || 'Not provided'}</p>
                  </div>
                  <div>
                    <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Email</p>
                    <p className="mt-2 break-all text-sm font-semibold text-forest-950">{profile?.email || account?.email || 'Not provided'}</p>
                  </div>
                  <div>
                    <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Phone</p>
                    <p className="mt-2 text-sm font-semibold text-forest-950">{profile?.phone || 'Not provided'}</p>
                  </div>
                  <div className="sm:col-span-2 xl:col-span-3">
                    <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Address</p>
                    <p className="mt-2 text-sm font-semibold text-forest-950">{address || 'No address on file'}</p>
                  </div>
                </div>
              )}
            </div>
          </section>

          <footer className="mt-10 flex flex-col gap-2 border-t border-forest-950/[0.07] pt-5 text-[10px] text-forest-950/40 sm:flex-row sm:items-center sm:justify-between">
            <span>HomeAssist resident portal</span>
            <span>Signed in as {profile?.email || account?.email}</span>
          </footer>
        </main>
      </div>

      {newRequestOpen && (
        <MaintenanceRequestModal
          onClose={() => setNewRequestOpen(false)}
          onCreated={handleCreated}
          principalId={principalId}
        />
      )}
      <RequestDetailsModal onClose={() => setSelectedRequest(null)} request={selectedRequest} />
    </div>
  )
}

export default ResidentDashboard
