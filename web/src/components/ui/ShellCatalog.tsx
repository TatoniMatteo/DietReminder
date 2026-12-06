import { useEffect, useState } from 'react'
import { AppShell, shellRoutes } from '../../app/AppShell'
import { PageHeader, Segmented, SurfaceCard, StatusNotice, Switch } from '../ui'

/** An isolated shell preview, never an authenticated feature page or a production route. */
export default function ShellCatalog() {
  const [route, setRoute] = useState(location.hash.slice(1) || 'week')
  const [admin, setAdmin] = useState(false)
  const [state, setState] = useState('loading')
  useEffect(() => {
    const update = () => setRoute(location.hash.slice(1) || 'week')
    window.addEventListener('hashchange', update)
    return () => window.removeEventListener('hashchange', update)
  }, [])
  const label =
    route === 'admin'
      ? 'Amministrazione'
      : (shellRoutes.find((item) => item.id === route)?.label ?? shellRoutes[0].label)
  return (
    <AppShell
      routes={shellRoutes}
      route={route}
      label={label}
      username="Anteprima locale"
      admin={admin}
      sync={{
        ready: state === 'ready',
        loading: state === 'loading',
        saving: state === 'saving',
        conflict: state === 'conflict',
        error: state === 'error' ? 'Errore di anteprima' : '',
      }}
      onRefresh={() => setState('loading')}
      onLogout={() => {
        location.hash = 'settings'
      }}
    >
      <div className="page-enter">
        <PageHeader
          title="Anteprima della shell"
          description="Solo sviluppo: nessun account o dato applicativo. Le schede mostrano il contenitore, non le funzionalità autenticate."
        />
        <Switch
          label="Ruolo amministratore nell’anteprima"
          checked={admin}
          onChange={(_, value) => setAdmin(value)}
        />
        <Segmented
          label="Stato sync di anteprima"
          value={state}
          onChange={setState}
          options={[
            { value: 'loading', label: 'Caricamento' },
            { value: 'saving', label: 'Salvataggio' },
            { value: 'ready', label: 'Sincronizzato' },
            { value: 'conflict', label: 'Conflitto' },
            { value: 'error', label: 'Errore' },
          ]}
        />
        <SurfaceCard title={label}>
          <StatusNotice message="Questa è una superficie dimostrativa della navigazione. Nessuna chiamata API." />
        </SurfaceCard>
      </div>
    </AppShell>
  )
}
