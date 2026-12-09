import { useState } from 'react'
import { Box, Stack, Typography } from '@mui/material'
import { MealEditorContent } from '../../features/planner/MealEditor'
import { Button, Switch } from '../ui'
import type { Snapshot, Workspace } from '../../lib/types'

const sample: Snapshot = {
  schemaVersion: 4,
  mealVisibilityWindowMinutes: 90,
  diets: [
    {
      id: 10,
      uuid: 'local-preview',
      name: 'Anteprima locale',
      isActive: true,
      disabledNotificationDays: '',
    },
  ],
  meals: [
    {
      id: 11,
      dietId: 10,
      dayOfWeek: 1,
      type: 'LUNCH',
      timeMinutes: 780,
      description: 'Una preparazione semplice.',
      customTypeLabel: null,
      isNotificationEnabled: true,
    },
  ],
  courses: [
    {
      id: 12,
      mealId: 11,
      name: 'Pasta al pomodoro',
      description: 'Cuocere e condire.',
      order: 0,
      alternativeGroup: 'preview-alternative',
    },
    {
      id: 14,
      mealId: 11,
      name: 'Riso alle verdure',
      description: '',
      order: 1,
      alternativeGroup: 'preview-alternative',
    },
  ],
  foods: [
    { id: 13, courseId: 12, name: 'Pasta integrale', amount: '80', unit: 'GRAMS', order: 0 },
    { id: 15, courseId: 14, name: 'Riso', amount: '80', unit: 'GRAMS', order: 0 },
  ],
  lists: [],
  items: [],
  days: [],
}

/** Runs the production editor with local state only; no API, account or repository. */
export default function MealEditorCatalog() {
  const [mode, setMode] = useState<'new' | 'edit'>('edit')
  const [version, setVersion] = useState(0)
  const [workspace, setWorkspace] = useState<Workspace>({ version: 1, snapshot: sample })
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [fail, setFail] = useState(true)
  const [closed, setClosed] = useState(false)
  function choose(next: 'new' | 'edit') {
    setMode(next)
    setVersion((value) => value + 1)
    setClosed(false)
    setError('')
    setWorkspace({
      version: 1,
      snapshot: next === 'edit' ? sample : { ...sample, meals: [], courses: [], foods: [] },
    })
  }
  return (
    <Box sx={{ maxWidth: 1000, mx: 'auto', p: { xs: 3, md: 8 } }}>
      <Typography variant="caption">
        Anteprima R6 · Solo sviluppo · Dati dimostrativi locali
      </Typography>
      <Stack direction="row" sx={{ gap: 4, flexWrap: 'wrap', my: 6 }}>
        <Button variant="outlined" onClick={() => choose('new')}>
          Creazione
        </Button>
        <Button variant="outlined" onClick={() => choose('edit')}>
          Modifica con alternative
        </Button>
        <Switch
          label="Simula errore di salvataggio"
          checked={fail}
          onChange={(_, value) => setFail(value)}
        />
      </Stack>
      {closed ? (
        <Typography role="status">Anteprima conclusa. Nessun dato reale modificato.</Typography>
      ) : (
        <MealEditorContent
          key={version}
          meal={mode === 'edit' ? workspace.snapshot.meals[0] : undefined}
          dietId={10}
          day={1}
          baseVersion={1}
          onClose={() => setClosed(true)}
          state={{
            workspace,
            saving,
            error,
            save: async (snapshot, expectedVersion) => {
              setSaving(true)
              setError('')
              await new Promise((resolve) => setTimeout(resolve, 900))
              setSaving(false)
              if (fail || expectedVersion !== workspace.version) {
                setError('Salvataggio di anteprima non riuscito. La bozza è conservata.')
                return false
              }
              setWorkspace({ version: workspace.version + 1, snapshot })
              return true
            },
          }}
        />
      )}
    </Box>
  )
}
