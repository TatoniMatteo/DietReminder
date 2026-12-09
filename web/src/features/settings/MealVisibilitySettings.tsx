import { useState } from 'react'
import { Clock } from 'lucide-react'
import { useWorkspace } from '../../app/WorkspaceContext'
import { Button, TextField, Modal, FormActions, ErrorNotice } from '../../components/ui'
import { t } from '../../lib/i18n'

export function MealVisibilitySettings() {
  const { workspace, save, saving, conflict, error } = useWorkspace()
  const [draft, setDraft] = useState<string | null>(null)
  const minutes = Number(draft)
  const valid =
    draft !== null &&
    /^\d+$/.test(draft) &&
    Number.isInteger(minutes) &&
    minutes >= 1 &&
    minutes <= 1440
  return (
    <section className="settings-section" id="settings-general">
      <h2>
        <Clock size={21} />
        {t('Impostazioni generali')}
      </h2>
      <h3>{t('Durata di visualizzazione del pasto')}</h3>
      <p>{workspace?.snapshot.mealVisibilityWindowMinutes ?? 90} min</p>
      <Button
        disabled={!workspace || saving || conflict}
        onClick={() => setDraft(String(workspace!.snapshot.mealVisibilityWindowMinutes))}
      >
        {t('Modifica')}
      </Button>
      {draft !== null && (
        <Modal
          title={t('Durata di visualizzazione del pasto')}
          onClose={() => {
            if (!saving) setDraft(null)
          }}
        >
          <p>
            {t(
              'Indica per quanto tempo un pasto rimane visualizzato dopo il suo orario programmato, prima di passare al successivo.',
            )}
          </p>
          {error && <ErrorNotice message={error} />}
          <TextField
            autoFocus
            label={t('Minuti')}
            type="number"
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            disabled={saving}
            error={!valid}
            helperText={t('Inserisci un numero di minuti da 1 a 1440.')}
            slotProps={{ htmlInput: { min: 1, max: 1440, step: 1 } }}
          />
          <FormActions
            primaryLabel={t('Salva')}
            busy={saving}
            disabled={!valid || conflict}
            onCancel={() => setDraft(null)}
            onSave={() => {
              if (valid && workspace)
                void save({ ...workspace.snapshot, mealVisibilityWindowMinutes: minutes }).then(
                  (ok) => {
                    if (ok) setDraft(null)
                  },
                )
            }}
          />
        </Modal>
      )}
    </section>
  )
}
