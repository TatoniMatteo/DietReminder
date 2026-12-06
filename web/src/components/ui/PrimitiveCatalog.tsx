import { useEffect, useRef, useState } from 'react'
import { Box, Stack, Typography } from '@mui/material'
import { Plus } from 'lucide-react'
import {
  Button,
  IconButton,
  TextField,
  Select,
  Checkbox,
  Switch,
  Chip,
  Segmented,
  Tabs,
} from '../ui'
import SurfaceCatalog from './SurfaceCatalog'
import { appearance } from '../../lib/appearance'

/** Development entry only. Local state; no service, repository or workspace access. */
export default function PrimitiveCatalog() {
  const [preferences, setPreferences] = useState(appearance.get)
  const [disabled, setDisabled] = useState(false)
  const [error, setError] = useState(false)
  const [busy, setBusy] = useState(false)
  const [count, setCount] = useState(0)
  const [text, setText] = useState('')
  const [notes, setNotes] = useState('')
  const [choice, setChoice] = useState('one')
  const [checked, setChecked] = useState(false)
  const [switched, setSwitched] = useState(false)
  const [selected, setSelected] = useState(false)
  const [tab, setTab] = useState('one')
  const timeout = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  useEffect(() => () => clearTimeout(timeout.current), [])
  const options = [
    { value: 'one', label: 'Uno' },
    { value: 'two', label: 'Due' },
    { value: 'three', label: 'Disabilitato', disabled: true },
  ]
  function save() {
    setBusy(true)
    timeout.current = setTimeout(() => {
      setBusy(false)
      setCount((value) => value + 1)
    }, 1200)
  }
  return (
    <Box component="main" sx={{ maxWidth: 1200, mx: 'auto', p: { xs: 4, md: 8 } }}>
      <Stack spacing={8}>
        <Box>
          <Typography variant="overline">DietReminder · R2–R3 · Solo sviluppo</Typography>
          <Typography variant="h1">Catalogo dei componenti</Typography>
          <Typography color="text.secondary">
            Anteprima isolata, senza dati applicativi. Usa Tab per esplorare il focus.
          </Typography>
        </Box>
        <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 4 }}>
          <Segmented
            label="Tema anteprima"
            value={preferences.theme === 'light' ? 'light' : 'dark'}
            options={[
              { value: 'light', label: 'Chiaro' },
              { value: 'dark', label: 'Scuro' },
            ]}
            onChange={(value) => {
              appearance.update({ theme: value as 'light' | 'dark' })
              setPreferences(appearance.get())
            }}
          />

          <Switch
            label="Densità compatta"
            checked={preferences.compact}
            onChange={(_, value) => {
              appearance.update({ compact: value })
              setPreferences(appearance.get())
            }}
          />
          <Switch
            label="Controlli disabilitati"
            checked={disabled}
            onChange={(_, value) => setDisabled(value)}
          />
          <Switch
            label="Errori visibili"
            checked={error}
            onChange={(_, value) => setError(value)}
          />
          <Switch
            label="Caricamento persistente"
            checked={busy}
            onChange={(_, value) => {
              clearTimeout(timeout.current)
              setBusy(value)
            }}
          />
        </Stack>
        <Box component="section">
          <Typography variant="h2" sx={{ mb: 4 }}>
            Switch · proporzioni fisse
          </Typography>
          <div style={{ display: 'grid', gap: 12, maxWidth: 280 }}>
            <Switch label="Acceso" defaultChecked />
            <Switch label="Spento" />
            <Switch label="Acceso disabilitato" defaultChecked disabled />
            <Switch label="Spento disabilitato" disabled />
            <Switch label="Etichetta lunga: il testo va a capo e lo switch mantiene sempre le stesse proporzioni" />
          </div>
        </Box>
        <SurfaceCatalog disabled={disabled} busy={busy} error={error} />
        <Box component="section">
          <Typography variant="h2" sx={{ mb: 4 }}>
            Pulsanti
          </Typography>
          <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 4 }}>
            {(['primary', 'tonal', 'outlined', 'text', 'danger'] as const).map((variant) => (
              <Button
                key={variant}
                variant={variant}
                busy={busy}
                disabled={disabled}
                onClick={save}
              >
                {variant}
              </Button>
            ))}
            <IconButton
              label="Aggiungi alla prova locale"
              disabled={disabled}
              onClick={() => setCount((value) => value + 1)}
            >
              <Plus size={24} />
            </IconButton>
          </Stack>
          <Typography role="status" sx={{ mt: 3 }}>
            Azioni locali completate: {count}
          </Typography>
        </Box>
        <Box component="section">
          <Typography variant="h2" sx={{ mb: 4 }}>
            Campi e selezione
          </Typography>
          <Box
            component="form"
            onSubmit={(event) => {
              event.preventDefault()
              save()
            }}
            onReset={() => {
              setText('')
              setNotes('')
              setChoice('one')
            }}
          >
            <Stack spacing={4} sx={{ maxWidth: 760 }}>
              <TextField
                label="Nome"
                name="name"
                value={text}
                onChange={(event) => setText(event.target.value)}
                disabled={disabled}
                error={error}
                helperText={
                  error ? 'Esempio di errore persistente.' : 'Etichetta e aiuto collegati al campo.'
                }
              />
              <TextField
                label="Note"
                multiline
                minRows={3}
                value={notes}
                onChange={(event) => setNotes(event.target.value)}
                disabled={disabled}
                error={error}
                helperText={error ? 'Esempio di errore multilinea.' : 'Campo multilinea.'}
              />
              <Select
                label="Selezione controllata"
                name="controlled"
                value={choice}
                onValueChange={setChoice}
                disabled={disabled}
                error={error}
                helperText={error ? 'Esempio di errore selezione.' : 'Scegli una voce.'}
              >
                {options.map((option) => (
                  <option key={option.value} value={option.value} disabled={option.disabled}>
                    {option.label}
                  </option>
                ))}
              </Select>
              <Select
                label="Selezione non controllata"
                name="uncontrolled"
                defaultValue="one"
                disabled={disabled}
                helperText="Il pulsante Ripristina usa il reset nativo del form."
              >
                {options.map((option) => (
                  <option key={option.value} value={option.value} disabled={option.disabled}>
                    {option.label}
                  </option>
                ))}
              </Select>
              <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 4 }}>
                <Button type="submit" busy={busy} disabled={disabled}>
                  Invia localmente
                </Button>
                <Button type="reset" variant="outlined" disabled={busy}>
                  Ripristina
                </Button>
              </Stack>
            </Stack>
          </Box>
        </Box>
        <Box component="section">
          <Typography variant="h2" sx={{ mb: 4 }}>
            Scelte e stati
          </Typography>
          <Stack spacing={4} sx={{ alignItems: 'flex-start' }}>
            <Checkbox
              label="Scelta indipendente"
              checked={checked}
              onChange={(_, value) => setChecked(value)}
              disabled={disabled}
            />
            <Checkbox label="Selezione parziale" indeterminate disabled={disabled} />
            <Switch
              label="Opzione attiva"
              checked={switched}
              onChange={(_, value) => setSwitched(value)}
              disabled={disabled}
            />
            <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 4 }}>
              <Chip kind="status" label="Stato informativo" />
              <Chip
                kind="selection"
                label="Scelta selezionabile"
                selected={selected}
                onChange={setSelected}
                disabled={disabled}
              />
            </Stack>
            <Segmented
              label="Scelta esclusiva"
              options={options}
              value={choice}
              onChange={setChoice}
              disabled={disabled}
            />
          </Stack>
        </Box>
        <Box component="section">
          <Typography variant="h2" sx={{ mb: 4 }}>
            Schede
          </Typography>
          <Tabs
            label="Esempio di schede"
            value={tab}
            onChange={setTab}
            options={options.map((option) => ({
              ...option,
              disabled: disabled || option.disabled,
              content: <Typography>Contenuto della scheda {option.label}.</Typography>,
            }))}
          />
        </Box>
      </Stack>
    </Box>
  )
}
