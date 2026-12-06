import { useEffect, useRef, useState } from 'react'
import { Box, List, Stack, Typography } from '@mui/material'
import { ArrowRight, Info, Plus } from 'lucide-react'
import {
  Button,
  IconButton,
  TextField,
  Segmented,
  PageHeader,
  SectionHeader,
  SurfaceCard,
  ListRow,
  FormActions,
  EmptyState,
  LoadingState,
  ErrorNotice,
  ConfirmDialog,
  StatusNotice,
  Snackbar,
  Modal,
  Illustration,
  illustrationNames,
} from '../ui'

/** Only imported by the development catalogue; every operation stays in local state. */
export default function SurfaceCatalog({
  disabled,
  busy,
  error,
}: {
  disabled: boolean
  busy: boolean
  error: boolean
}) {
  const [state, setState] = useState('empty')
  const [draft, setDraft] = useState('')
  const [modal, setModal] = useState(false)
  const [confirm, setConfirm] = useState(false)
  const [confirmBusy, setConfirmBusy] = useState(false)
  const [confirmError, setConfirmError] = useState('')
  const [snackbar, setSnackbar] = useState(false)
  const loadTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  const confirmTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  useEffect(
    () => () => {
      clearTimeout(loadTimer.current)
      clearTimeout(confirmTimer.current)
    },
    [],
  )
  function retry() {
    setState('loading')
    clearTimeout(loadTimer.current)
    loadTimer.current = setTimeout(() => setState('empty'), 1200)
  }
  function confirmAction() {
    setConfirmBusy(true)
    setConfirmError('')
    confirmTimer.current = setTimeout(() => {
      setConfirmBusy(false)
      if (error) setConfirmError('Errore di anteprima: il dialog rimane aperto.')
      else {
        setConfirm(false)
        setSnackbar(true)
      }
    }, 1200)
  }
  return (
    <Stack component="section" id="surfaces" spacing={8}>
      <PageHeader
        title="Superfici e feedback"
        description="Catalogo R3: stati isolati e asset originali."
        action={
          <Button
            disabled={disabled}
            onClick={() => setSnackbar(true)}
            startIcon={<Plus size={24} aria-hidden="true" />}
          >
            Azione di anteprima
          </Button>
        }
      />
      <SectionHeader
        title="Intestazioni e liste"
        description="Titoli, descrizioni e azioni separate."
      />
      <SurfaceCard
        title="Una superficie"
        description="La riga conserva un solo controllo di azione, senza pulsanti annidati."
      >
        <List disablePadding>
          <ListRow
            title="Titolo della riga"
            description="Descrizione secondaria che può andare a capo."
            leading={<Info size={24} />}
            action={
              <IconButton
                label="Apri la riga di anteprima"
                disabled={disabled}
                onClick={() => setSnackbar(true)}
              >
                <ArrowRight size={24} />
              </IconButton>
            }
          />
          <ListRow title="Una riga senza azione" description="Solo contenuto informativo." />
        </List>
      </SurfaceCard>
      <SurfaceCard title="Stato del contenuto">
        <Segmented
          label="Stato da mostrare"
          value={state}
          onChange={(value) => {
            clearTimeout(loadTimer.current)
            setState(value)
          }}
          options={[
            { value: 'loading', label: 'Caricamento' },
            { value: 'empty', label: 'Vuoto' },
            { value: 'error', label: 'Errore' },
          ]}
        />
        {state === 'loading' ? (
          <LoadingState label="Caricamento dell’anteprima" />
        ) : state === 'error' ? (
          <ErrorNotice
            message="Operazione non riuscita. Il messaggio resta disponibile fino al nuovo tentativo."
            retry={retry}
          />
        ) : (
          <EmptyState
            title="Nessun piano"
            description="Illustrazione decorativa, titolo e una sola azione disponibile."
            illustration="empty-plans"
            action={
              <Button disabled={disabled} onClick={() => setSnackbar(true)}>
                Azione disponibile
              </Button>
            }
          />
        )}
      </SurfaceCard>
      <SurfaceCard title="Avvisi persistenti">
        <StatusNotice
          kind="info"
          title="Informazione"
          message="Un avviso leggibile insieme al contenuto."
        />
        <StatusNotice
          kind="warning"
          title="Attenzione"
          message="La situazione richiede un intervento: l’avviso rimane visibile."
        />
        <StatusNotice kind="success" message="Stato di anteprima disponibile." />
        <ErrorNotice message="Esempio di errore operativo persistente." retry={retry} />
      </SurfaceCard>
      <SurfaceCard
        title="Azioni del form"
        description="Attiva Errori visibili per vedere l’errore mantenendo la bozza."
      >
        <Box
          component="form"
          onSubmit={(event) => {
            event.preventDefault()
            if (!error) setSnackbar(true)
          }}
        >
          <Stack spacing={4}>
            <TextField
              label="Bozza locale"
              multiline
              minRows={2}
              value={draft}
              disabled={disabled}
              onChange={(event) => setDraft(event.target.value)}
              helperText="Il contenuto rimane nello stato locale del catalogo."
            />
            {error && (
              <ErrorNotice message="Salvataggio di anteprima non riuscito: la bozza è conservata." />
            )}
            <FormActions
              primaryLabel="Salva anteprima"
              onCancel={() => setDraft('')}
              busy={busy}
              disabled={disabled}
            />
          </Stack>
        </Box>
      </SurfaceCard>
      <SurfaceCard title="Dialog e snackbar">
        <Stack direction="row" sx={{ gap: 4, flexWrap: 'wrap' }}>
          <Button variant="outlined" disabled={disabled} onClick={() => setModal(true)}>
            Apri dialog
          </Button>
          <Button
            variant="danger"
            disabled={disabled}
            onClick={() => {
              setConfirmError('')
              setConfirm(true)
            }}
          >
            Apri conferma
          </Button>
          <Button variant="text" disabled={disabled} onClick={() => setSnackbar(true)}>
            Mostra snackbar
          </Button>
        </Stack>
      </SurfaceCard>
      <SurfaceCard
        title="Illustrazioni originali"
        description="Dieci SVG decorativi da 160 px, senza miniature dei pasti."
      >
        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: {
              xs: '1fr',
              sm: 'repeat(2, minmax(0, 1fr))',
              md: 'repeat(3, minmax(0, 1fr))',
            },
            gap: 4,
          }}
        >
          {illustrationNames.map((name) => (
            <Stack key={name} sx={{ alignItems: 'center', gap: 4, py: 4 }}>
              <Illustration name={name} />
              <Typography variant="caption">{name}</Typography>
            </Stack>
          ))}
        </Box>
      </SurfaceCard>
      {modal && (
        <Modal title="Dialog di anteprima" onClose={() => setModal(false)}>
          <Stack spacing={4}>
            <TextField
              label="Contenuto del dialog"
              value={draft}
              onChange={(event) => setDraft(event.target.value)}
            />
            <FormActions
              primaryLabel="Concludi anteprima"
              onSave={() => {
                setModal(false)
                setSnackbar(true)
              }}
              onCancel={() => setModal(false)}
            />
          </Stack>
        </Modal>
      )}
      {confirm && (
        <ConfirmDialog
          title="Conferma l’azione di anteprima"
          description="Questa azione modifica soltanto lo stato locale del catalogo."
          actionLabel="Conferma azione"
          onConfirm={confirmAction}
          onClose={() => {
            if (!confirmBusy && !busy) setConfirm(false)
          }}
          busy={confirmBusy || busy}
          error={confirmError}
        />
      )}
      <Snackbar
        open={snackbar}
        message="Azione di anteprima completata."
        onClose={() => setSnackbar(false)}
      />
    </Stack>
  )
}
