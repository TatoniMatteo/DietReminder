import { Box, Tooltip } from '@mui/material'
import { CircleCheck, CircleAlert, LoaderCircle } from 'lucide-react'
import { IconButton } from '../components/ui'
import { t } from '../lib/i18n'

export type SyncState = {
  saving: boolean
  loading: boolean
  conflict: boolean
  error: string
  ready: boolean
}

/** Presentation only: the workspace owns refresh, persistence and conflict handling. */
export function SyncStatus({
  saving,
  loading,
  conflict,
  error,
  ready,
  onRefresh,
}: SyncState & { onRefresh: () => void }) {
  const active = saving || loading
  const problem = conflict || !!error
  const label = conflict
    ? t('Da ricaricare')
    : saving
      ? t('Salvataggio…')
      : loading
        ? t('Sincronizzazione…')
        : error
          ? t('Da verificare')
          : ready
            ? t('Sincronizzato')
            : t('Prepariamo la tua settimana…')
  const Icon = problem ? CircleAlert : active || !ready ? LoaderCircle : CircleCheck
  return (
    <Box className="workspace-sync" sx={{ display: 'inline-flex', flexShrink: 0 }}>
      <Box
        component="span"
        role="status"
        aria-live="polite"
        aria-atomic="true"
        sx={{
          position: 'absolute',
          width: 1,
          height: 1,
          overflow: 'hidden',
          clipPath: 'inset(50%)',
          whiteSpace: 'nowrap',
        }}
      >
        {label}
      </Box>
      <Tooltip title={active ? label : `${error || label} · ${t('Sincronizza adesso')}`}>
        <span>
          <IconButton
            label={active ? label : `${label} · ${t('Sincronizza adesso')}`}
            disabled={active}
            onClick={onRefresh}
            sx={{ color: problem ? 'error.main' : 'text.secondary' }}
          >
            <Icon
              size={20}
              aria-hidden="true"
              className={active && !problem ? 'spin' : undefined}
            />
          </IconButton>
        </span>
      </Tooltip>
    </Box>
  )
}
