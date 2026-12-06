import { t } from '../lib/i18n'
import { useEffect, useState } from 'react'
import { useLanguage } from '../lib/i18n'
import { ShieldCheck } from 'lucide-react'
import { AppShell, shellRoutes as routes } from './AppShell'
import { api, setCsrf } from '../lib/api'
import type { Providers, WebSession } from '../lib/types'
import { AccountContext, ready as accountReady } from '../lib/access'
import { EnrollmentPage } from '../features/auth/EnrollmentPage'
import { AdminIntroduction } from '../features/auth/AdminIntroduction'
import { AuthPage } from '../features/auth/AuthPage'
import { PlannerPage } from '../features/planner/PlannerPage'
import { DietsPage } from '../features/planner/DietsPage'
import { ShoppingPage } from '../features/shopping/ShoppingPage'
import { SettingsPage } from '../features/settings/SettingsPage'
import { AdminPage } from '../features/admin/AdminPage'
import { useWorkspace, WorkspaceProvider } from './WorkspaceContext'
import { EmptyState, ErrorNotice, Spinner } from '../components/ui'

export default function App() {
  useLanguage()
  const [session, setSession] = useState<WebSession | null>(null)
  const [ready, setReady] = useState(false)
  const [authNotice, setAuthNotice] = useState('')
  const [providers, setProviders] = useState<Providers>({
    clientId: '',
    signInEnabled: false,
    driveEnabled: false,
  })

  function accept(value: WebSession) {
    setProviders((current) => ({ ...current, firstRegistrationRequired: false }))
    setCsrf(value.csrfToken)
    setSession((current) =>
      current &&
      current.account.userId === value.account.userId &&
      (current.account.version ?? 0) > (value.account.version ?? 0)
        ? current
        : value,
    )
  }

  useEffect(() => {
    void Promise.allSettled([
      api<WebSession>('/api/web/auth/me')
        .then(accept)
        .catch(() => setSession(null)),
      api<Providers>('/api/auth/providers')
        .then(setProviders)
        .catch(() => {}),
    ]).finally(() => setReady(true))
    const expire = (event: Event) => {
      setAuthNotice((event as CustomEvent<{ notice?: string }>).detail?.notice ?? '')
      setCsrf('')
      setSession(null)
    }
    const changed = () => {
      void api<WebSession>('/api/web/auth/me')
        .then(accept)
        .catch(() => setSession(null))
    }
    window.addEventListener('session-expired', expire)
    window.addEventListener('account-status-changed', changed)
    return () => {
      window.removeEventListener('session-expired', expire)
      window.removeEventListener('account-status-changed', changed)
    }
  }, [])
  useEffect(() => {
    if (!session) return
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible')
        void api<WebSession>('/api/web/auth/me')
          .then(accept)
          .catch(() => {})
    }, 30000)
    return () => clearInterval(timer)
  }, [session?.account.userId])
  if (!ready)
    return (
      <div className="boot-screen">
        <span className="brand-icon">
          <span className="brand-logo" role="img" aria-label="Diet Reminder" />
        </span>
        <Spinner />
        <span className="muted">{t('Il tuo spazio sta arrivando…')}</span>
      </div>
    )
  if (!session)
    return <AuthPage providers={providers} onSession={accept} initialNotice={authNotice} />
  const refreshAccount = async () => accept(await api<WebSession>('/api/web/auth/me'))
  if (!accountReady(session.account))
    return (
      <EnrollmentPage
        account={session.account}
        refresh={refreshAccount}
        logout={async () => {
          await api('/api/web/auth/logout', 'POST')
          setCsrf('')
          setSession(null)
        }}
      />
    )
  return (
    <AccountContext.Provider value={session.account}>
      {session.account.role === 'ADMIN' && session.account.adminIntroductionPending && (
        <AdminIntroduction refresh={refreshAccount} />
      )}
      <WorkspaceProvider key={session.account.userId}>
        <Shell
          session={session}
          providers={providers}
          refreshAccount={async () => accept(await api<WebSession>('/api/web/auth/me'))}
          onLogout={() => {
            setCsrf('')
            setSession(null)
          }}
        />
      </WorkspaceProvider>
    </AccountContext.Provider>
  )
}

function Shell({
  session,
  providers,
  onLogout,
  refreshAccount,
}: {
  session: WebSession
  providers: Providers
  onLogout: () => void
  refreshAccount: () => Promise<void>
}) {
  const [route, setRoute] = useState(location.hash.slice(1).split('?')[0] || 'week')
  const [error, setError] = useState('')
  const { workspace, loading, saving, error: workspaceError, conflict, refresh } = useWorkspace()
  useEffect(() => {
    const change = () => setRoute(location.hash.slice(1).split('?')[0] || 'week')
    window.addEventListener('hashchange', change)
    return () => window.removeEventListener('hashchange', change)
  }, [])
  const navigate = (id: string) => {
    location.hash = id
    document.getElementById('main')?.scrollTo({ top: 0, behavior: 'instant' })
  }
  const account = session.account

  async function logout() {
    try {
      await api('/api/web/auth/logout', 'POST')
      onLogout()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  const label =
    route === 'admin'
      ? t('Amministrazione')
      : (routes.find((x) => x.id === route)?.label ?? t('La settimana'))
  return (
    <AppShell
      routes={routes}
      route={route}
      label={label}
      username={account.username}
      admin={account.role === 'ADMIN'}
      onLogout={() => {
        void logout()
      }}
      sync={{ saving, loading, conflict, error: workspaceError, ready: !!workspace }}
      onRefresh={() => {
        void refresh()
      }}
    >
      {error && <ErrorNotice message={error} />}
      {(workspaceError || conflict) && (
        <ErrorNotice
          message={workspaceError || t('Da ricaricare')}
          retry={() => {
            void refresh()
          }}
        />
      )}
      <div className="page-enter" key={route}>
        {route === 'admin' ? (
          account.role === 'ADMIN' ? (
            <AdminPage />
          ) : (
            <EmptyState
              icon={<ShieldCheck size={28} />}
              title={t('Uno spazio riservato')}
              description={t('Questa pagina è accessibile soltanto agli amministratori.')}
            />
          )
        ) : !workspace ? (
          <div className="loading-workspace">
            <Spinner />
            <p className="muted">{t('Prepariamo la tua settimana…')}</p>
          </div>
        ) : route === 'diets' ? (
          <DietsPage navigate={navigate} />
        ) : route === 'shopping' ? (
          <ShoppingPage />
        ) : route === 'settings' ? (
          <SettingsPage account={account} providers={providers} refreshAccount={refreshAccount} />
        ) : (
          <PlannerPage navigate={navigate} />
        )}
      </div>
    </AppShell>
  )
}
