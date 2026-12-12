import { useEffect, useState } from 'react'
import { Activity, Check, RefreshCw, ShieldCheck, Wrench } from 'lucide-react'
import { api } from '../../lib/api.js'
import { useAuth } from '../../contexts/auth.js'

const technicianIds = [1, 2]
const allSkills = [
  'PLUMBING',
  'ELECTRICAL',
  'CARPENTRY',
  'CLEANING',
  'APPLIANCE_REPAIR',
  'PAINTING',
  'OTHER',
]

function errorDetails(error) {
  if (error.response) {
    return {
      status: error.response.status,
      data: error.response.data,
    }
  }
  return { message: error.message }
}

function json(value) {
  return JSON.stringify(value, null, 2)
}

async function fetchVerification() {
  const [profileResults, maintenanceResult, requestFourResult] = await Promise.all([
    Promise.allSettled(technicianIds.map((id) => api.get(`/technicians/${id}`))),
    api.get('/maintenance').then(
      (response) => ({ status: 'fulfilled', value: response.data }),
      (error) => ({ status: 'rejected', reason: errorDetails(error) }),
    ),
    api.get('/maintenance/4').then(
      (response) => ({ status: 'fulfilled', value: response.data }),
      (error) => ({ status: 'rejected', reason: errorDetails(error) }),
    ),
  ])

  const profiles = {}
  const errors = []
  profileResults.forEach((result, index) => {
    const id = technicianIds[index]
    if (result.status === 'fulfilled') {
      profiles[id] = result.value.data
    } else {
      errors.push({
        resource: `Technician ${id} profile`,
        details: errorDetails(result.reason),
      })
    }
  })

  const requests = maintenanceResult.status === 'fulfilled'
    ? maintenanceResult.value
    : []
  if (maintenanceResult.status === 'rejected') {
    errors.push({
      resource: 'Maintenance request list',
      details: maintenanceResult.reason,
    })
  }

  const requestFour = requestFourResult.status === 'fulfilled'
    ? requestFourResult.value
    : null
  if (requestFourResult.status === 'rejected') {
    errors.push({
      resource: 'Maintenance request 4',
      details: requestFourResult.reason,
    })
  }

  const jobReferences = (Array.isArray(requests) ? requests : [])
    .filter((request) => technicianIds.includes(request.technicianId))
    .map((request) => ({
      technicianId: request.technicianId,
      maintenanceRequestId: request.id,
    }))
  if (!jobReferences.some((job) => job.technicianId === 1 && job.maintenanceRequestId === 4)) {
    jobReferences.push({ technicianId: 1, maintenanceRequestId: 4 })
  }

  const uniqueJobReferences = [
    ...new Map(
      jobReferences.map((job) => [
        `${job.technicianId}:${job.maintenanceRequestId}`,
        job,
      ]),
    ).values(),
  ]
  const jobResults = await Promise.allSettled(
    uniqueJobReferences.map(({ technicianId, maintenanceRequestId }) => (
      api.get(`/technicians/${technicianId}/jobs/${maintenanceRequestId}`)
    )),
  )
  const jobs = jobResults.map((result, index) => {
    const reference = uniqueJobReferences[index]
    if (result.status === 'fulfilled') {
      return { ...reference, response: result.value.data }
    }
    return { ...reference, error: errorDetails(result.reason) }
  })

  jobResults.forEach((result, index) => {
    if (result.status === 'rejected') {
      const reference = uniqueJobReferences[index]
      errors.push({
        resource: `Technician ${reference.technicianId}, request ${reference.maintenanceRequestId} job`,
        details: errorDetails(result.reason),
      })
    }
  })

  return {
    profiles,
    requests: Array.isArray(requests) ? requests : [],
    requestFour,
    jobs,
    errors,
  }
}

function AdminOperationsPanel() {
  const { account } = useAuth()
  const [profiles, setProfiles] = useState({})
  const [maintenanceRequests, setMaintenanceRequests] = useState([])
  const [maintenanceRequestFour, setMaintenanceRequestFour] = useState(null)
  const [technicianJobs, setTechnicianJobs] = useState([])
  const [verificationErrors, setVerificationErrors] = useState([])
  const [operationResults, setOperationResults] = useState([])
  const [refreshing, setRefreshing] = useState(true)
  const [activeOperation, setActiveOperation] = useState(null)

  async function refreshVerification() {
    if (account?.role !== 'ADMIN') return
    setRefreshing(true)
    setVerificationErrors([])
    try {
      const result = await fetchVerification()
      setProfiles(result.profiles)
      setMaintenanceRequests(result.requests)
      setMaintenanceRequestFour(result.requestFour)
      setTechnicianJobs(result.jobs)
      setVerificationErrors(result.errors)
    } catch (error) {
      setVerificationErrors([{ resource: 'Verification request', details: errorDetails(error) }])
    } finally {
      setRefreshing(false)
    }
  }

  useEffect(() => {
    if (account?.role !== 'ADMIN') return undefined

    let active = true
    fetchVerification().then((result) => {
      if (!active) return
      setProfiles(result.profiles)
      setMaintenanceRequests(result.requests)
      setMaintenanceRequestFour(result.requestFour)
      setTechnicianJobs(result.jobs)
      setVerificationErrors(result.errors)
      setRefreshing(false)
    }).catch((error) => {
      if (!active) return
      setVerificationErrors([{ resource: 'Verification request', details: errorDetails(error) }])
      setRefreshing(false)
    })
    return () => {
      active = false
    }
  }, [account?.role])

  const recordResult = (result) => {
    setOperationResults((previous) => [result, ...previous])
  }

  const updateTechnicianSkills = async (id) => {
    const technicianName = profiles[id]?.name || `Technician ${id}`
    if (!window.confirm(`Update ${technicianName} (ID ${id}) to all seven supported skills?`)) {
      recordResult({
        operation: `Update skills for technician ${id}`,
        endpoint: `PUT /api/technicians/${id}/skills`,
        cancelled: true,
      })
      return
    }

    setActiveOperation(`skills-${id}`)
    try {
      const response = await api.put(`/technicians/${id}/skills`, { skills: allSkills })
      recordResult({
        operation: `Update skills for technician ${id}`,
        endpoint: `PUT /api/technicians/${id}/skills`,
        status: response.status,
        response: response.data,
      })
      await refreshVerification()
    } catch (error) {
      recordResult({
        operation: `Update skills for technician ${id}`,
        endpoint: `PUT /api/technicians/${id}/skills`,
        error: errorDetails(error),
      })
    } finally {
      setActiveOperation(null)
    }
  }

  const reconcileRequestFour = async () => {
    if (!window.confirm(
      'Reconcile request #4 for technician 1? Maintenance will be marked ASSIGNED only if Technician Service confirms the matching job is ASSIGNED. This does not change the job or technician availability.',
    )) {
      recordResult({
        operation: 'Reconcile maintenance request 4',
        endpoint: 'PUT /api/maintenance/4/reconcile-assignment?technicianId=1',
        cancelled: true,
      })
      return
    }

    setActiveOperation('reconcile-4')
    try {
      const response = await api.put('/maintenance/4/reconcile-assignment', null, {
        params: { technicianId: 1 },
      })
      recordResult({
        operation: 'Reconcile maintenance request 4',
        endpoint: 'PUT /api/maintenance/4/reconcile-assignment?technicianId=1',
        status: response.status,
        response: response.data,
      })
      await refreshVerification()
    } catch (error) {
      recordResult({
        operation: 'Reconcile maintenance request 4',
        endpoint: 'PUT /api/maintenance/4/reconcile-assignment?technicianId=1',
        error: errorDetails(error),
      })
    } finally {
      setActiveOperation(null)
    }
  }

  if (account?.role !== 'ADMIN') return null

  const assignedRequests = maintenanceRequests.filter((request) => (
    technicianIds.includes(request.technicianId)
  ))

  return (
    <section className="mt-10 space-y-6" aria-labelledby="admin-operations-heading">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
            Protected operations
          </p>
          <h2
            id="admin-operations-heading"
            className="mt-2 text-2xl font-semibold tracking-[-0.04em] text-forest-950"
          >
            Admin Operations
          </h2>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-forest-950/60">
            Updates use the authenticated API client and secured Admin endpoints. Every change requires confirmation.
          </p>
        </div>
        <button
          className="inline-flex items-center gap-2 rounded-full border border-forest-950/10 bg-white px-4 py-2.5 text-xs font-semibold text-forest-900 transition hover:bg-sand-50 disabled:cursor-not-allowed disabled:opacity-60"
          disabled={refreshing || activeOperation !== null}
          onClick={refreshVerification}
          type="button"
        >
          <RefreshCw className={refreshing ? 'animate-spin' : ''} size={15} />
          {refreshing ? 'Refreshing…' : 'Refresh verification'}
        </button>
      </div>

      <div className="grid gap-4 lg:grid-cols-3">
        {technicianIds.map((id) => {
          const technician = profiles[id]
          const operationRunning = activeOperation === `skills-${id}`
          return (
            <article
              className="rounded-2xl border border-forest-950/[0.07] bg-white p-5 shadow-[0_18px_50px_-40px_rgba(20,37,30,0.3)]"
              key={id}
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-xs font-semibold text-forest-950/50">Technician ID {id}</p>
                  <h3 className="mt-1 text-lg font-semibold text-forest-950">
                    {technician?.name || 'Profile not loaded'}
                  </h3>
                </div>
                <span className="grid size-10 place-items-center rounded-xl bg-forest-100 text-forest-800">
                  <Wrench size={18} />
                </span>
              </div>
              <p className="mt-3 text-xs leading-5 text-forest-950/60">
                Current skills: {technician?.skills?.length ? technician.skills.join(', ') : 'Not available'}
              </p>
              <p className="mt-1 text-xs text-forest-950/60">
                Availability: {technician ? (technician.available ? 'Available' : 'Unavailable') : 'Not available'}
              </p>
              <button
                className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-forest-900 px-4 py-3 text-xs font-semibold text-white transition hover:bg-forest-800 disabled:cursor-not-allowed disabled:opacity-60"
                disabled={activeOperation !== null || refreshing}
                onClick={() => updateTechnicianSkills(id)}
                type="button"
              >
                <Check size={15} />
                {operationRunning ? 'Updating skills…' : 'Set all seven skills'}
              </button>
            </article>
          )
        })}
        <article className="rounded-2xl border border-coral-500/20 bg-white p-5 shadow-[0_18px_50px_-40px_rgba(20,37,30,0.3)]">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold text-forest-950/50">Maintenance request #4</p>
              <h3 className="mt-1 text-lg font-semibold text-forest-950">Assignment reconciliation</h3>
            </div>
            <span className="grid size-10 place-items-center rounded-xl bg-coral-500/10 text-coral-600">
              <ShieldCheck size={18} />
            </span>
          </div>
          <p className="mt-3 text-xs leading-5 text-forest-950/60">
            Current Maintenance status: {maintenanceRequestFour?.status || 'Not available'}
          </p>
          <p className="mt-1 text-xs text-forest-950/60">
            Technician ID: {maintenanceRequestFour?.technicianId ?? 'None'}
          </p>
          <button
            className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-coral-600 px-4 py-3 text-xs font-semibold text-white transition hover:bg-coral-500 disabled:cursor-not-allowed disabled:opacity-60"
            disabled={activeOperation !== null || refreshing}
            onClick={reconcileRequestFour}
            type="button"
          >
            <Activity size={15} />
            {activeOperation === 'reconcile-4' ? 'Reconciling…' : 'Reconcile with technician 1'}
          </button>
        </article>
      </div>

      <div className="grid gap-6 xl:grid-cols-2">
        <section className="rounded-2xl border border-forest-950/[0.07] bg-white p-5">
          <h3 className="text-base font-semibold text-forest-950">Read-only verification</h3>
          <p className="mt-1 text-xs leading-5 text-forest-950/55">
            Technician profiles and Maintenance assignments are fetched through the Gateway.
          </p>
          <div className="mt-4 space-y-4">
            {technicianIds.map((id) => {
              const technician = profiles[id]
              return (
                <div className="rounded-xl bg-sand-50 p-4" key={id}>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h4 className="text-sm font-semibold text-forest-950">
                      {technician?.name || `Technician ${id}`}
                    </h4>
                    <span className={`rounded-full px-3 py-1 text-[10px] font-bold ${
                      technician?.available
                        ? 'bg-forest-100 text-forest-800'
                        : 'bg-coral-500/10 text-coral-600'
                    }`}
                    >
                      {technician ? (technician.available ? 'AVAILABLE' : 'UNAVAILABLE') : 'PROFILE UNAVAILABLE'}
                    </span>
                  </div>
                  <p className="mt-2 text-xs leading-5 text-forest-950/65">
                    Skills: {technician?.skills?.length ? technician.skills.join(', ') : 'Unavailable'}
                  </p>
                  {technician && (
                    <details className="mt-3">
                      <summary className="cursor-pointer text-xs font-semibold text-forest-800">
                        Technician Service response
                      </summary>
                      <pre className="mt-2 max-h-48 overflow-auto rounded-lg bg-white p-3 text-[10px] leading-4 text-forest-950/70">
                        {json(technician)}
                      </pre>
                    </details>
                  )}
                </div>
              )
            })}
          </div>

          <div className="mt-5 rounded-xl border border-forest-950/[0.07] p-4">
            <h4 className="text-sm font-semibold text-forest-950">Maintenance request #4</h4>
            {maintenanceRequestFour ? (
              <>
                <p className="mt-2 text-xs text-forest-950/65">
                  Status: {maintenanceRequestFour.status} · Technician ID: {maintenanceRequestFour.technicianId ?? 'None'}
                </p>
                <details className="mt-3">
                  <summary className="cursor-pointer text-xs font-semibold text-forest-800">
                    Maintenance Service response
                  </summary>
                  <pre className="mt-2 max-h-48 overflow-auto rounded-lg bg-sand-50 p-3 text-[10px] leading-4 text-forest-950/70">
                    {json(maintenanceRequestFour)}
                  </pre>
                </details>
              </>
            ) : (
              <p className="mt-2 text-xs text-forest-950/55">No successful response yet.</p>
            )}
          </div>
        </section>

        <section className="rounded-2xl border border-forest-950/[0.07] bg-white p-5">
          <h3 className="text-base font-semibold text-forest-950">Technician Service jobs</h3>
          <p className="mt-1 text-xs leading-5 text-forest-950/55">
            Job lookups use the existing technician-and-request endpoint. The service does not expose a list-all-jobs endpoint.
          </p>
          <div className="mt-4 space-y-3">
            {technicianJobs.length === 0 && (
              <p className="rounded-xl bg-sand-50 p-4 text-xs text-forest-950/55">
                No job responses available.
              </p>
            )}
            {technicianJobs.map((job) => (
              <article
                className="rounded-xl bg-sand-50 p-4"
                key={`${job.technicianId}:${job.maintenanceRequestId}`}
              >
                <p className="text-xs font-semibold text-forest-950">
                  Request #{job.maintenanceRequestId} · Technician {job.technicianId}
                </p>
                {job.response ? (
                  <>
                    <p className="mt-2 text-xs text-forest-950/65">Job status: {job.response.status}</p>
                    <details className="mt-3">
                      <summary className="cursor-pointer text-xs font-semibold text-forest-800">
                        Technician Service job response
                      </summary>
                      <pre className="mt-2 max-h-40 overflow-auto rounded-lg bg-white p-3 text-[10px] leading-4 text-forest-950/70">
                        {json(job.response)}
                      </pre>
                    </details>
                  </>
                ) : (
                  <pre className="mt-2 max-h-40 overflow-auto rounded-lg bg-white p-3 text-[10px] leading-4 text-coral-600">
                    {json(job.error)}
                  </pre>
                )}
              </article>
            ))}
          </div>
          <div className="mt-5 rounded-xl border border-forest-950/[0.07] p-4">
            <h4 className="text-sm font-semibold text-forest-950">Maintenance assignments for technicians 1 and 2</h4>
            {assignedRequests.length ? (
              <ul className="mt-3 space-y-2">
                {assignedRequests.map((request) => (
                  <li
                    className="flex flex-wrap justify-between gap-2 text-xs text-forest-950/65"
                    key={request.id}
                  >
                    <span>Request #{request.id} · Technician {request.technicianId}</span>
                    <span>{request.status}</span>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="mt-2 text-xs text-forest-950/55">No assigned requests returned.</p>
            )}
          </div>
        </section>
      </div>

      {verificationErrors.length > 0 && (
        <section className="rounded-2xl border border-coral-500/20 bg-white p-5" aria-live="polite">
          <h3 className="text-sm font-semibold text-coral-600">Verification errors</h3>
          <div className="mt-3 space-y-3">
            {verificationErrors.map((item) => (
              <div className="rounded-xl bg-coral-500/5 p-3" key={item.resource}>
                <p className="text-xs font-semibold text-forest-950">{item.resource}</p>
                <pre className="mt-2 overflow-auto text-[10px] leading-4 text-coral-600">
                  {json(item.details)}
                </pre>
              </div>
            ))}
          </div>
        </section>
      )}

      {operationResults.length > 0 && (
        <section className="rounded-2xl border border-forest-950/[0.07] bg-white p-5" aria-live="polite">
          <h3 className="text-sm font-semibold text-forest-950">Operation responses</h3>
          <div className="mt-3 space-y-3">
            {operationResults.map((result, index) => (
              <article className="rounded-xl bg-sand-50 p-4" key={`${result.endpoint}-${index}`}>
                <p className="text-xs font-semibold text-forest-950">{result.operation}</p>
                <p className="mt-1 text-[10px] text-forest-950/55">{result.endpoint}</p>
                {result.cancelled ? (
                  <p className="mt-2 text-xs text-forest-950/60">Cancelled; no request was sent.</p>
                ) : (
                  <pre className="mt-3 max-h-64 overflow-auto rounded-lg bg-white p-3 text-[10px] leading-4 text-forest-950/70">
                    {json(result.error ? { error: result.error } : {
                      status: result.status,
                      data: result.response,
                    })}
                  </pre>
                )}
              </article>
            ))}
          </div>
        </section>
      )}
    </section>
  )
}

export default AdminOperationsPanel
