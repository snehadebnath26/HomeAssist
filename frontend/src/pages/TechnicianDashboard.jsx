import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  BadgeCheck,
  BriefcaseBusiness,
  CheckCircle2,
  Clock3,
  LayoutDashboard,
  LoaderCircle,
  LogOut,
  Menu,
  RefreshCw,
  Search,
  UserRound,
  Wrench,
  X,
} from 'lucide-react'
import { Brand } from '../components/Navbar.jsx'
import JobDetailsModal from '../components/technician/JobDetailsModal.jsx'
import JobLifecycle from '../components/technician/JobLifecycle.jsx'
import { useAuth } from '../contexts/auth.js'
import { api, getApiErrorMessage } from '../lib/api.js'

const jobStatuses = ['ASSIGNED', 'ACCEPTED', 'IN_PROGRESS', 'COMPLETED']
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
  if (status === 'IN_PROGRESS') return 'bg-blue-50 text-blue-800'
  if (status === 'ACCEPTED') return 'bg-violet-50 text-violet-800'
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
    .toUpperCase() || 'T'
}

async function fetchTechnicianDashboard(principalId) {
  if (!Number.isSafeInteger(principalId) || principalId <= 0) {
    const message = 'Your technician profile could not be identified. Please sign in again.'
    return { profile: null, jobs: null, profileError: message, jobsError: message }
  }

  const [profileResult, jobsResult] = await Promise.allSettled([
    api.get(`/technicians/${principalId}`),
    api.get('/maintenance'),
  ])
  let jobs = null
  let jobsError = ''

  if (jobsResult.status === 'fulfilled') {
    if (Array.isArray(jobsResult.value.data)) {
      jobs = jobsResult.value.data
    } else {
      jobsError = 'Assigned jobs could not be loaded because the service returned an unexpected response.'
    }
  } else {
    jobsError = getApiErrorMessage(jobsResult.reason, 'Your assigned jobs could not be loaded. Please try again.')
  }

  return {
    profile: profileResult.status === 'fulfilled' ? profileResult.value.data : null,
    jobs,
    profileError: profileResult.status === 'rejected'
      ? getApiErrorMessage(profileResult.reason, 'Your technician profile could not be loaded. Please try again.')
      : '',
    jobsError,
  }
}

function applyDashboardResult(result, setters) {
  if (result.profile !== null) setters.setProfile(result.profile)
  if (result.jobs !== null) setters.setJobs(result.jobs)
  setters.setProfileError(result.profileError)
  setters.setJobsError(result.jobsError)
  setters.setIsLoading(false)
}

function SidebarNavigation({ activeSection, onNavigate, onSectionChange, isMobile = false }) {
  const items = [
    { label: 'Overview', href: '#overview', icon: LayoutDashboard },
    { label: 'Assigned jobs', href: '#jobs', icon: BriefcaseBusiness },
    { label: 'My profile', href: '#profile', icon: UserRound },
  ]

  return (
    <nav aria-label="Technician dashboard" className={`space-y-1 ${isMobile ? 'pb-1' : ''}`}>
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
            onSectionChange(href.slice(1))
            onNavigate?.()
          }}
        >
          <Icon size={17} strokeWidth={1.9} />
          {label}
        </a>
      ))}
    </nav>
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

function JobCard({ job, onOpen }) {
  return (
    <article className="rounded-2xl border border-forest-950/[0.06] bg-white p-5 transition hover:border-forest-950/15 sm:p-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[10px] font-bold uppercase tracking-[0.15em] text-forest-950/40">
              Request #{job.id}
            </span>
            <StatusBadge status={job.status} />
          </div>
          <h3 className="mt-3 break-words text-base font-semibold text-forest-950">{job.title}</h3>
          <p className="mt-1 line-clamp-2 text-sm leading-6 text-forest-950/55">{job.description}</p>
        </div>
        <button
          aria-label={`View job details for ${job.title}`}
          className="inline-flex min-h-10 shrink-0 items-center justify-center gap-2 self-start rounded-full border border-forest-950/10 px-4 text-xs font-semibold text-forest-900 transition hover:bg-sand-50"
          onClick={() => onOpen(job)}
          type="button"
        >
          View job <Wrench size={14} />
        </button>
      </div>
      <div className="mt-5 grid grid-cols-2 gap-3 border-t border-forest-950/[0.06] pt-4 sm:grid-cols-3">
        <div>
          <p className="text-[9px] font-bold uppercase tracking-[0.14em] text-forest-950/35">Category</p>
          <p className="mt-1 text-xs font-semibold text-forest-950">{formatLabel(job.category)}</p>
        </div>
        <div>
          <p className="text-[9px] font-bold uppercase tracking-[0.14em] text-forest-950/35">Priority</p>
          <p className="mt-1 text-xs font-semibold text-forest-950">{formatLabel(job.priority)}</p>
        </div>
        <div>
          <p className="text-[9px] font-bold uppercase tracking-[0.14em] text-forest-950/35">Submitted</p>
          <p className="mt-1 text-xs font-semibold text-forest-950">{formatDate(job.createdAt)}</p>
        </div>
      </div>
      <div className="mt-5 border-t border-forest-950/[0.06] pt-4">
        <JobLifecycle status={job.status} />
      </div>
    </article>
  )
}

function TechnicianDashboard() {
  const { account, logout } = useAuth()
  const principalId = Number(account?.principalId)
  const [profile, setProfile] = useState(null)
  const [jobs, setJobs] = useState([])
  const [profileError, setProfileError] = useState('')
  const [jobsError, setJobsError] = useState('')
  const [availabilityError, setAvailabilityError] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [isUpdatingAvailability, setIsUpdatingAvailability] = useState(false)
  const [actionPending, setActionPending] = useState('')
  const [actionError, setActionError] = useState('')
  const [selectedJob, setSelectedJob] = useState(null)
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const [activeSection, setActiveSection] = useState('overview')
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [successMessage, setSuccessMessage] = useState('')

  useEffect(() => {
    let active = true
    fetchTechnicianDashboard(principalId).then((result) => {
      if (!active) return
      applyDashboardResult(result, {
        setProfile,
        setJobs,
        setProfileError,
        setJobsError,
        setIsLoading,
      })
    })
    return () => {
      active = false
    }
  }, [principalId])

  const refreshDashboard = useCallback(async () => {
    const result = await fetchTechnicianDashboard(principalId)
    applyDashboardResult(result, {
      setProfile,
      setJobs,
      setProfileError,
      setJobsError,
      setIsLoading,
    })
    return result
  }, [principalId])

  async function handleRefresh() {
    setIsRefreshing(true)
    await refreshDashboard()
    setIsRefreshing(false)
  }

  const filteredJobs = useMemo(() => {
    const searchTerm = search.trim().toLowerCase()
    return jobs.filter((job) => {
      const matchesSearch = !searchTerm || [
        job.id,
        job.title,
        job.description,
        job.category,
        job.status,
      ].some((value) => String(value ?? '').toLowerCase().includes(searchTerm))
      return matchesSearch && (statusFilter === 'ALL' || job.status === statusFilter)
    })
  }, [jobs, search, statusFilter])

  const assignedCount = jobs.filter((job) => job.status === 'ASSIGNED').length
  const acceptedCount = jobs.filter((job) => job.status === 'ACCEPTED').length
  const inProgressCount = jobs.filter((job) => job.status === 'IN_PROGRESS').length
  const completedCount = jobs.filter((job) => job.status === 'COMPLETED').length
  const hasActiveJobs = jobs.some((job) => activeStatuses.includes(job.status))
  const firstName = profile?.name?.trim().split(/\s+/)[0] || 'there'
  const initials = getInitials(profile?.name)

  async function handleAvailabilityChange() {
    if (!profile || !Number.isSafeInteger(principalId) || principalId <= 0) return
    const available = !profile.available
    setAvailabilityError('')
    setIsUpdatingAvailability(true)
    try {
      const response = await api.put(`/technicians/${principalId}/availability`, { available })
      setProfile(response.data)
      setSuccessMessage(available ? 'You are now available for assignments.' : 'You are now unavailable for assignments.')
    } catch (error) {
      setAvailabilityError(getApiErrorMessage(error, 'Availability could not be updated. Please try again.'))
    } finally {
      setIsUpdatingAvailability(false)
    }
  }

  async function handleJobAction(action) {
    if (!selectedJob || !['accept', 'start', 'complete'].includes(action)) return
    setActionPending(action)
    setActionError('')
    setSuccessMessage('')
    try {
      const response = await api.put(`/maintenance/${selectedJob.id}/${action}`)
      setSelectedJob(response.data)
      const result = await refreshDashboard()
      if (result.jobs) {
        setSelectedJob(result.jobs.find((job) => job.id === selectedJob.id) || response.data)
      }
      const messages = {
        accept: 'Job accepted.',
        start: 'Job marked in progress.',
        complete: 'Job completed.',
      }
      setSuccessMessage(messages[action])
    } catch (error) {
      setActionError(getApiErrorMessage(error, 'The job could not be updated. Please try again.'))
    } finally {
      setActionPending('')
    }
  }

  const activeAvailabilityUpdate = !profile?.available && hasActiveJobs

  return (
    <div className="min-h-screen bg-[#f7f8f4] text-forest-950 lg:grid lg:grid-cols-[250px_minmax(0,1fr)]">
      <aside className="sticky top-0 hidden h-screen flex-col border-r border-forest-950/[0.06] bg-white px-5 py-7 lg:flex">
        <div className="px-2">
          <Brand />
          <p className="mt-2 text-[10px] font-bold uppercase tracking-[0.2em] text-forest-950/35">
            Technician workspace
          </p>
        </div>
        <div className="mt-10">
          <SidebarNavigation
            activeSection={activeSection}
            onSectionChange={setActiveSection}
          />
        </div>
        <div className="mt-auto border-t border-forest-950/[0.06] pt-5">
          <div className="flex items-center gap-3">
            <span className="grid size-10 shrink-0 place-items-center rounded-full bg-coral-500 text-xs font-bold text-white">
              {initials}
            </span>
            <div className="min-w-0">
              <p className="truncate text-xs font-semibold text-forest-950">{profile?.name || 'Technician account'}</p>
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
                onNavigate={() => setMobileMenuOpen(false)}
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
                  The people who keep homes humming
                </p>
                <h1 className="mt-2 text-3xl font-semibold tracking-[-0.06em] text-forest-950 sm:text-4xl">
                  Welcome, {firstName}
                </h1>
                <p className="mt-2 text-sm text-forest-950/55">
                  Your assigned work and job progress, all in one place.
                </p>
              </div>
              <div className={`inline-flex min-h-10 items-center gap-2 self-start rounded-full px-4 text-xs font-semibold sm:self-auto ${
                profile?.available ? 'bg-emerald-50 text-emerald-800' : 'bg-sand-100 text-forest-800'
              }`}>
                <span className={`size-2 rounded-full ${profile?.available ? 'bg-emerald-500' : 'bg-forest-400'}`} />
                {profile ? (profile.available ? 'Available for assignments' : 'Unavailable for assignments') : 'Availability'}
              </div>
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

          <section aria-label="Job summary" className="mt-8 grid grid-cols-2 gap-3 sm:gap-4 xl:grid-cols-4">
            <SummaryCard
              caption="Waiting for your response"
              icon={BriefcaseBusiness}
              label="Assigned"
              tone="bg-amber-50 text-amber-700"
              value={jobsError ? '—' : isLoading ? '…' : assignedCount}
            />
            <SummaryCard
              caption="Accepted by you"
              icon={BadgeCheck}
              label="Accepted"
              tone="bg-violet-50 text-violet-700"
              value={jobsError ? '—' : isLoading ? '…' : acceptedCount}
            />
            <SummaryCard
              caption="Work underway"
              icon={Clock3}
              label="In progress"
              tone="bg-blue-50 text-blue-700"
              value={jobsError ? '—' : isLoading ? '…' : inProgressCount}
            />
            <SummaryCard
              caption="Finished jobs"
              icon={CheckCircle2}
              label="Completed"
              tone="bg-emerald-50 text-emerald-700"
              value={jobsError ? '—' : isLoading ? '…' : completedCount}
            />
          </section>

          <section id="jobs" className="mt-10 scroll-mt-24">
            <div className="flex flex-col justify-between gap-5 sm:flex-row sm:items-end">
              <div>
                <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-coral-600">Your work queue</p>
                <h2 className="mt-2 text-2xl font-semibold tracking-tight text-forest-950">Assigned jobs</h2>
                <p className="mt-1 text-sm text-forest-950/50">
                  Review requests assigned to your technician profile and update their progress.
                </p>
              </div>
              <button
                aria-label="Refresh assigned jobs"
                className="inline-flex min-h-10 items-center justify-center gap-2 self-start rounded-full border border-forest-950/10 px-4 text-xs font-semibold text-forest-900 transition hover:bg-white disabled:opacity-60 sm:self-auto"
                disabled={isRefreshing || isLoading}
                onClick={handleRefresh}
                type="button"
              >
                <RefreshCw className={isRefreshing ? 'animate-spin' : ''} size={14} />
                {isRefreshing ? 'Refreshing' : 'Refresh'}
              </button>
            </div>

            <div className="mt-5 grid gap-3 sm:grid-cols-[minmax(0,1fr)_220px]">
              <label className="relative block">
                <span className="sr-only">Search assigned jobs</span>
                <Search className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-forest-950/35" size={17} />
                <input
                  className="min-h-11 w-full rounded-xl border border-forest-950/[0.08] bg-white pl-11 pr-4 text-sm text-forest-950 outline-none transition placeholder:text-forest-950/35 focus:border-forest-800 focus:ring-4 focus:ring-forest-800/10"
                  onChange={(event) => setSearch(event.target.value)}
                  placeholder="Search title, category or request ID"
                  type="search"
                  value={search}
                />
              </label>
              <label>
                <span className="sr-only">Filter jobs by status</span>
                <select
                  className="min-h-11 w-full rounded-xl border border-forest-950/[0.08] bg-white px-4 text-sm text-forest-900 outline-none focus:border-forest-800 focus:ring-4 focus:ring-forest-800/10"
                  onChange={(event) => setStatusFilter(event.target.value)}
                  value={statusFilter}
                >
                  <option value="ALL">All statuses</option>
                  {jobStatuses.map((status) => (
                    <option key={status} value={status}>{formatLabel(status)}</option>
                  ))}
                </select>
              </label>
            </div>

            <div aria-live="polite" className="mt-5 space-y-4">
              {isLoading ? (
                <div className="flex min-h-52 flex-col items-center justify-center rounded-2xl border border-forest-950/[0.06] bg-white text-center">
                  <LoaderCircle className="animate-spin text-coral-600" size={27} />
                  <p className="mt-3 text-sm font-medium text-forest-950/60">Loading your assigned jobs…</p>
                </div>
              ) : jobsError ? (
                <div className="rounded-2xl border border-red-200 bg-white p-6 text-center">
                  <p role="alert" className="text-sm text-red-800">{jobsError}</p>
                  <button
                    className="mt-4 rounded-full bg-forest-900 px-4 py-2.5 text-xs font-semibold text-white"
                    onClick={() => {
                      setIsLoading(true)
                      refreshDashboard()
                    }}
                    type="button"
                  >
                    Try again
                  </button>
                </div>
              ) : filteredJobs.length > 0 ? (
                filteredJobs.map((job) => (
                  <JobCard key={job.id} job={job} onOpen={(nextJob) => {
                    setSelectedJob(nextJob)
                    setActionError('')
                  }} />
                ))
              ) : jobs.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-forest-950/15 bg-white px-6 py-12 text-center">
                  <span className="mx-auto grid size-12 place-items-center rounded-2xl bg-sand-100 text-forest-800">
                    <BriefcaseBusiness size={22} />
                  </span>
                  <h3 className="mt-4 text-base font-semibold text-forest-950">No assigned jobs</h3>
                  <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-forest-950/55">
                    New jobs assigned to your technician profile will appear here.
                  </p>
                </div>
              ) : (
                <div className="rounded-2xl border border-forest-950/[0.06] bg-white px-6 py-12 text-center">
                  <p className="text-sm font-semibold text-forest-950">No matching jobs</p>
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
              <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-coral-600">Your technician profile</p>
              <h2 className="mt-2 text-2xl font-semibold tracking-tight text-forest-950">My profile</h2>
            </div>
            <div className="mt-5 rounded-2xl border border-forest-950/[0.06] bg-white p-5 sm:p-7">
              {profileError ? (
                <div className="flex flex-col items-start justify-between gap-4 sm:flex-row sm:items-center">
                  <p role="alert" className="text-sm text-red-800">{profileError}</p>
                  <button
                    className="inline-flex items-center gap-2 rounded-full border border-forest-950/10 px-4 py-2.5 text-xs font-semibold text-forest-900"
                    onClick={() => {
                      setIsLoading(true)
                      refreshDashboard()
                    }}
                    type="button"
                  >
                    <RefreshCw size={13} /> Reload profile
                  </button>
                </div>
              ) : isLoading && !profile ? (
                <div className="flex items-center gap-3 py-3 text-sm text-forest-950/50">
                  <LoaderCircle className="animate-spin" size={17} /> Loading your profile…
                </div>
              ) : profile ? (
                <>
                  <div className="grid gap-x-8 gap-y-6 sm:grid-cols-2 xl:grid-cols-3">
                    <div>
                      <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Full name</p>
                      <p className="mt-2 text-sm font-semibold text-forest-950">{profile.name}</p>
                    </div>
                    <div>
                      <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Email</p>
                      <p className="mt-2 break-all text-sm font-semibold text-forest-950">{profile.email}</p>
                    </div>
                    <div>
                      <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Phone</p>
                      <p className="mt-2 text-sm font-semibold text-forest-950">{profile.phone || 'Not provided'}</p>
                    </div>
                    <div className="sm:col-span-2 xl:col-span-3">
                      <p className="text-[9px] font-bold uppercase tracking-[0.15em] text-forest-950/35">Skills</p>
                      {profile.skills?.length ? (
                        <div className="mt-2 flex flex-wrap gap-2">
                          {profile.skills.map((skill) => (
                            <span key={skill} className="rounded-full bg-forest-100 px-3 py-1.5 text-[10px] font-semibold text-forest-800">
                              {formatLabel(skill)}
                            </span>
                          ))}
                        </div>
                      ) : (
                        <p className="mt-2 text-sm text-forest-950/50">No skills listed</p>
                      )}
                    </div>
                  </div>
                  <div className="mt-7 flex flex-col justify-between gap-4 border-t border-forest-950/[0.06] pt-5 sm:flex-row sm:items-center">
                    <div>
                      <p className="text-sm font-semibold text-forest-950">Availability</p>
                      <p className="mt-1 text-xs text-forest-950/50">
                        {activeAvailabilityUpdate
                          ? 'Complete your active jobs before becoming available again.'
                          : 'Control whether you can receive new job assignments.'}
                      </p>
                      {availabilityError && <p role="alert" className="mt-2 text-xs text-red-800">{availabilityError}</p>}
                    </div>
                    <button
                      aria-pressed={profile.available}
                      className={`inline-flex min-h-11 items-center justify-center gap-2 rounded-full px-5 text-sm font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${
                        profile.available
                          ? 'border border-forest-950/15 text-forest-900 hover:bg-sand-50'
                          : 'bg-forest-900 text-white hover:bg-forest-800'
                      }`}
                      disabled={isUpdatingAvailability || activeAvailabilityUpdate}
                      onClick={handleAvailabilityChange}
                      type="button"
                    >
                      {isUpdatingAvailability && <LoaderCircle className="animate-spin" size={15} />}
                      {profile.available ? 'Set unavailable' : 'Set available'}
                    </button>
                  </div>
                </>
              ) : (
                <p className="text-sm text-forest-950/50">Technician profile details are unavailable.</p>
              )}
            </div>
          </section>

          <footer className="mt-10 flex flex-col gap-2 border-t border-forest-950/[0.07] pt-5 text-[10px] text-forest-950/40 sm:flex-row sm:items-center sm:justify-between">
            <span>HomeAssist technician workspace</span>
            <span>Signed in as {profile?.email || account?.email}</span>
          </footer>
        </main>
      </div>

      <JobDetailsModal
        actionError={actionError}
        isActing={Boolean(actionPending)}
        job={selectedJob}
        onAction={handleJobAction}
        onClose={() => {
          setSelectedJob(null)
          setActionError('')
        }}
      />
    </div>
  )
}

export default TechnicianDashboard
