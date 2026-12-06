import { useId, type ReactNode } from 'react'
import {
  Alert,
  AlertTitle,
  Box,
  Card,
  CircularProgress,
  Dialog,
  DialogContent,
  DialogTitle,
  ListItem,
  ListItemText,
  Skeleton,
  Snackbar as MuiSnackbar,
  Stack,
  Typography,
} from '@mui/material'
import { AlertCircle, ArrowRight, CheckCircle, Info, TriangleAlert, X } from 'lucide-react'
import { t } from '../../lib/i18n'
import { Button, IconButton } from './controls'
import { Illustration, type IllustrationName } from './Illustration'

export function PageHeader({
  title,
  description,
  action,
}: {
  title: string
  description?: string
  action?: ReactNode
}) {
  return (
    <Stack
      component="header"
      direction={{ xs: 'column', sm: 'row' }}
      sx={{ gap: 4, alignItems: { sm: 'center' }, justifyContent: 'space-between' }}
    >
      <Box sx={{ minWidth: 0, overflowWrap: 'anywhere' }}>
        <Typography variant="h1">{title}</Typography>
        {description && (
          <Typography color="text.secondary" sx={{ mt: 2 }}>
            {description}
          </Typography>
        )}
      </Box>
      {action && <Box sx={{ flexShrink: 0 }}>{action}</Box>}
    </Stack>
  )
}

export function SectionHeader({
  title,
  description,
  action,
}: {
  title: string
  description?: string
  action?: ReactNode
}) {
  return (
    <Stack
      direction="row"
      sx={{ gap: 4, flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center' }}
    >
      <Box sx={{ minWidth: 0, overflowWrap: 'anywhere' }}>
        <Typography variant="h2">{title}</Typography>
        {description && (
          <Typography color="text.secondary" sx={{ mt: 2 }}>
            {description}
          </Typography>
        )}
      </Box>
      {action}
    </Stack>
  )
}

export function SurfaceCard({
  title,
  description,
  children,
}: {
  title?: string
  description?: string
  children: ReactNode
}) {
  const id = useId()
  return (
    <Card component="section" aria-labelledby={title ? id : undefined}>
      <Stack spacing={4}>
        {title && (
          <Box>
            <Typography id={id} variant="h3">
              {title}
            </Typography>
            {description && (
              <Typography color="text.secondary" sx={{ mt: 2 }}>
                {description}
              </Typography>
            )}
          </Box>
        )}
        {children}
      </Stack>
    </Card>
  )
}

/** A static row: the trailing action remains a separate, unnested control. */
export function ListRow({
  title,
  description,
  leading,
  action,
}: {
  title: string
  description?: string
  leading?: ReactNode
  action?: ReactNode
}) {
  return (
    <ListItem disableGutters sx={{ minHeight: 48, gap: 2, alignItems: 'center' }}>
      {leading && (
        <Box aria-hidden="true" sx={{ display: 'flex', flexShrink: 0 }}>
          {leading}
        </Box>
      )}
      <ListItemText
        primary={title}
        secondary={description}
        sx={{ minWidth: 0, m: 0, overflowWrap: 'anywhere' }}
      />
      {action && <Box sx={{ flexShrink: 0, display: 'flex' }}>{action}</Box>}
    </ListItem>
  )
}

export function FormActions({
  primaryLabel,
  onSave,
  onCancel,
  busy = false,
  disabled = false,
  cancelLabel = t('Annulla'),
}: {
  primaryLabel: string
  onSave?: () => void
  onCancel: () => void
  busy?: boolean
  disabled?: boolean
  cancelLabel?: string
}) {
  return (
    <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 2, justifyContent: 'flex-end' }}>
      <Button variant="text" onClick={onCancel} disabled={busy}>
        {cancelLabel}
      </Button>
      <Button type={onSave ? 'button' : 'submit'} onClick={onSave} busy={busy} disabled={disabled}>
        {primaryLabel}
      </Button>
    </Stack>
  )
}

export function EmptyState({
  icon,
  title,
  description,
  action,
  illustration,
}: {
  icon?: ReactNode
  title: string
  description: string
  action?: ReactNode
  illustration?: IllustrationName
}) {
  return (
    <Card variant="outlined" sx={{ textAlign: 'center', p: { xs: 4, sm: 8 } }}>
      <Stack sx={{ gap: 4, alignItems: 'center' }}>
        {illustration ? (
          <Illustration name={illustration} />
        ) : (
          icon && (
            <Box
              aria-hidden="true"
              sx={{
                display: 'flex',
                p: 2,
                borderRadius: '12px',
                backgroundColor: 'var(--primary-container)',
                color: 'var(--on-primary-container)',
              }}
            >
              {icon}
            </Box>
          )
        )}
        <Typography variant="h3" sx={{ overflowWrap: 'anywhere' }}>
          {title}
        </Typography>
        <Typography color="text.secondary" sx={{ maxWidth: 320, overflowWrap: 'anywhere' }}>
          {description}
        </Typography>
        {action}
      </Stack>
    </Card>
  )
}

export function Spinner() {
  return (
    <CircularProgress
      color="inherit"
      size={20}
      aria-label={t('Caricamento')}
      sx={{ flexShrink: 0 }}
    />
  )
}

export function LoadingState({
  label = t('Caricamento'),
  minHeight = 240,
}: {
  label?: string
  minHeight?: number
}) {
  return (
    <Stack
      role="status"
      aria-busy="true"
      sx={{ minHeight, gap: 4, alignItems: 'center', justifyContent: 'center', py: 4 }}
    >
      <Spinner />
      <Typography>{label}</Typography>
      <Box aria-hidden="true" sx={{ width: '100%', maxWidth: 480 }}>
        <Skeleton height={24} />
        <Skeleton height={24} width="80%" />
      </Box>
    </Stack>
  )
}

export function ErrorNotice({ message, retry }: { message: string; retry?: () => void }) {
  return (
    <Alert
      severity="error"
      role="alert"
      icon={<AlertCircle size={24} aria-hidden="true" />}
      sx={{
        alignItems: 'flex-start',
        '& .MuiAlert-message': { minWidth: 0, overflowWrap: 'anywhere' },
        my: 4,
      }}
    >
      {message}
      {retry && (
        <Box sx={{ mt: 2 }}>
          <Button
            variant="text"
            onClick={retry}
            endIcon={<ArrowRight size={20} aria-hidden="true" />}
            sx={{ color: 'inherit' }}
          >
            {t('Riprova')}
          </Button>
        </Box>
      )}
    </Alert>
  )
}

export function StatusNotice({
  kind = 'info',
  title,
  message,
}: {
  kind?: 'info' | 'warning' | 'success'
  title?: string
  message: string
}) {
  const Icon = kind === 'success' ? CheckCircle : kind === 'warning' ? TriangleAlert : Info
  return (
    <Alert
      severity={kind}
      role="status"
      icon={<Icon size={24} aria-hidden="true" />}
      sx={{ '& .MuiAlert-message': { minWidth: 0, overflowWrap: 'anywhere' } }}
    >
      {title && <AlertTitle>{title}</AlertTitle>}
      {message}
    </Alert>
  )
}

export function Modal({
  title,
  children,
  onClose,
  closeAutoFocus = true,
  descriptionId,
}: {
  title: string
  children: ReactNode
  onClose: () => void
  closeAutoFocus?: boolean
  descriptionId?: string
}) {
  const id = useId()
  return (
    <Dialog
      open
      onClose={onClose}
      aria-labelledby={id}
      aria-describedby={descriptionId}
      maxWidth={false}
      scroll="paper"
      slotProps={{
        paper: {
          component: 'dialog',
          ...{ open: true },
          sx: {
            border: '1px solid',
            borderColor: 'divider',
            padding: 0,
            width: 620,
            maxWidth: 'calc(100vw - 32px)',
            maxHeight: '90dvh',
            m: 4,
          },
        },
      }}
    >
      <DialogTitle
        id={`${id}-bar`}
        component="div"
        sx={{ display: 'flex', alignItems: 'center', gap: 4, p: { xs: 4, sm: 6 } }}
      >
        <Typography
          component="h2"
          variant="h2"
          id={id}
          sx={{ flex: 1, minWidth: 0, overflowWrap: 'anywhere' }}
        >
          {title}
        </Typography>
        <IconButton label={t('Chiudi')} autoFocus={closeAutoFocus} onClick={onClose}>
          <X size={24} />
        </IconButton>
      </DialogTitle>
      <DialogContent sx={{ px: { xs: 4, sm: 6 }, pb: { xs: 4, sm: 6 } }}>{children}</DialogContent>
    </Dialog>
  )
}

export function ConfirmDialog({
  title,
  description,
  actionLabel,
  onConfirm,
  onClose,
  busy = false,
  error,
}: {
  title: string
  description: string
  actionLabel: string
  onConfirm: () => void
  onClose: () => void
  busy?: boolean
  error?: string
}) {
  const descriptionId = useId()
  return (
    <Modal title={title} onClose={onClose} closeAutoFocus={false} descriptionId={descriptionId}>
      <Typography id={descriptionId} color="text.secondary">
        {description}
      </Typography>
      {error && <ErrorNotice message={error} />}
      <Stack direction="row" sx={{ flexWrap: 'wrap', justifyContent: 'flex-end', gap: 2, mt: 6 }}>
        <Button variant="text" autoFocus onClick={onClose} disabled={busy}>
          {t('Annulla')}
        </Button>
        <Button variant="danger" onClick={onConfirm} busy={busy}>
          {actionLabel}
        </Button>
      </Stack>
    </Modal>
  )
}

/** Nonblocking success feedback; operational errors belong in ErrorNotice. */
export function Snackbar({
  open,
  message,
  onClose,
}: {
  open: boolean
  message: string
  onClose: () => void
}) {
  return (
    <MuiSnackbar
      open={open}
      autoHideDuration={6000}
      onClose={(_, reason) => {
        if (reason !== 'clickaway') onClose()
      }}
      sx={{ bottom: { xs: 'calc(16px + env(safe-area-inset-bottom))' } }}
    >
      <Alert
        severity="success"
        variant="filled"
        role="status"
        icon={<CheckCircle size={24} aria-hidden="true" />}
        action={
          <IconButton label={t('Chiudi')} onClick={onClose} sx={{ color: 'inherit' }}>
            <X size={24} />
          </IconButton>
        }
        sx={{ alignItems: 'center', '& .MuiAlert-message': { overflowWrap: 'anywhere' } }}
      >
        {message}
      </Alert>
    </MuiSnackbar>
  )
}
