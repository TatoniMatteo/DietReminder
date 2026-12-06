import { Menu, MenuItem } from '@mui/material'
import { DietPdfPreview } from './DietPdfPreview'
import { downloadDietJson } from '../../lib/diet-export'
import { ImportDietDialog } from './ImportDietDialog'
import { usePermission } from '../../lib/access'
import { t } from '../../lib/i18n'
import { useState, useRef, type FormEvent } from 'react'
import { Plus, Check, CalendarDays, Pencil, Trash2, ArrowUpRight, MoreVertical } from 'lucide-react'
import { useWorkspace } from '../../app/WorkspaceContext'
import {
  Button,
  IconButton,
  Chip,
  TextField,
  PageHeader,
  FormActions,
  EmptyState,
  Modal,
  ConfirmDialog,
  ErrorNotice,
} from '../../components/ui'
import { nextId, removeDiet } from '../../lib/workspace'
import type { Diet } from '../../lib/types'
export function DietsPage({ navigate }: { navigate: (route: string) => void }) {
  const { workspace, save, saving: savingRemote, error } = useWorkspace()
  const canWrite = usePermission('DIETS_WRITE')
  const saving = savingRemote || !canWrite
  const s = workspace!.snapshot
  const draftVersion = useRef(workspace!.version)
  function startEdit(value: Diet | 'new') {
    if (!canWrite) return
    draftVersion.current = workspace!.version
    setEditing(value)
  }
  function startDelete(value: Diet) {
    if (!canWrite) return
    draftVersion.current = workspace!.version
    setDeleting(value)
  }
  const [menu, setMenu] = useState<{ element: HTMLElement; diet: Diet } | null>(null)
  const [pdfDietId, setPdfDietId] = useState<number | null>(null)
  const [importing, setImporting] = useState(false)
  const [editing, setEditing] = useState<Diet | 'new' | null>(null)
  const [deleting, setDeleting] = useState<Diet | null>(null)
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const name = String(new FormData(e.currentTarget).get('name')).trim()
    const diet: Diet =
      editing === 'new'
        ? {
            id: nextId(s),
            uuid: crypto.randomUUID(),
            name,
            isActive: s.diets.length === 0,
            nextMealWindowMinutes: 90,
            disabledNotificationDays: '',
          }
        : { ...(editing as Diet), name }
    if (
      await save(
        { ...s, diets: [...s.diets.filter((x) => x.id !== diet.id), diet] },
        draftVersion.current,
      )
    )
      setEditing(null)
  }
  return (
    <>
      {!canWrite && (
        <p className="notice" role="status">
          {t('Questa sezione è disponibile in sola lettura con i tuoi permessi.')}
        </p>
      )}
      <div className="plans-r7">
        <PageHeader
          title={t('I tuoi piani')}
          description={t('Organizza la settimana a modo tuo.')}
          action={
            <div className="heading-actions">
              <Button variant="outlined" disabled={saving} onClick={() => setImporting(true)}>
                {t('Importa dieta da JSON')}
              </Button>
              <Button
                startIcon={<Plus size={18} />}
                onClick={() => startEdit('new')}
                disabled={saving}
              >
                {t('Nuovo piano')}
              </Button>
            </div>
          }
        />
        {error && !editing && !deleting && !importing && <ErrorNotice message={error} />}
        {s.diets.length === 0 ? (
          <EmptyState
            illustration="empty-plans"
            title={t('Ogni abitudine inizia da qui')}
            description={t(
              'Dai un nome al tuo piano alimentare e comincia a riempirlo di buone idee.',
            )}
            action={
              <Button variant="outlined" disabled={saving} onClick={() => startEdit('new')}>
                {t('Crea un piano')}
              </Button>
            }
          />
        ) : (
          <div className="diet-grid">
            {s.diets.map((diet) => (
              <article
                key={diet.id}
                className={`diet-card surface ${diet.isActive ? 'active' : ''}`}
              >
                <div className="diet-top">
                  {diet.isActive && <Chip kind="status" label={t('Piano attivo')} />}
                  <div className="diet-tools">
                    <IconButton
                      label={t('Azioni per {0}', { '0': diet.name })}
                      aria-haspopup="menu"
                      aria-expanded={menu?.diet.id === diet.id}
                      onClick={(event) => setMenu({ element: event.currentTarget, diet })}
                    >
                      <MoreVertical size={20} />
                    </IconButton>
                  </div>
                </div>
                <h2>{diet.name}</h2>
                <p className="muted">
                  <CalendarDays size={16} /> {s.meals.filter((x) => x.dietId === diet.id).length}{' '}
                  {t('pasti ·')}{' '}
                  {
                    new Set(s.meals.filter((x) => x.dietId === diet.id).map((x) => x.dayOfWeek))
                      .size
                  }{' '}
                  {t('giorni organizzati')}
                </p>
                <div className="heading-actions">
                  <Button variant="outlined" onClick={() => downloadDietJson(s, diet.id)}>
                    {t('Esporta JSON')}
                  </Button>
                  <Button variant="outlined" onClick={() => setPdfDietId(diet.id)}>
                    {t('Esporta PDF')}
                  </Button>
                </div>
                <div className="diet-footer">
                  <Button variant="text" onClick={() => navigate(`week?diet=${diet.id}`)}>
                    {t('Vai alla settimana')}
                    <ArrowUpRight size={16} />
                  </Button>
                  <Button
                    disabled={diet.isActive || saving}
                    variant="tonal"
                    onClick={() => {
                      void save({
                        ...s,
                        diets: s.diets.map((x) => ({ ...x, isActive: x.id === diet.id })),
                      })
                    }}
                  >
                    {diet.isActive ? (
                      <>
                        <Check size={15} />
                        {t('In uso')}
                      </>
                    ) : (
                      t('Usa questo piano')
                    )}
                  </Button>
                </div>
              </article>
            ))}
          </div>
        )}
      </div>
      <Menu anchorEl={menu?.element} open={!!menu} onClose={() => setMenu(null)}>
        <MenuItem
          disabled={saving}
          onClick={() => {
            if (menu) startEdit(menu.diet)
            setMenu(null)
          }}
        >
          <Pencil size={18} />
          &nbsp;{t('Modifica il piano')}
        </MenuItem>
        <MenuItem
          disabled={saving}
          onClick={() => {
            if (menu) startDelete(menu.diet)
            setMenu(null)
          }}
        >
          <Trash2 size={18} />
          &nbsp;{t('Rimuovi piano')}
        </MenuItem>
      </Menu>
      {pdfDietId !== null && (
        <DietPdfPreview snapshot={s} dietId={pdfDietId} onClose={() => setPdfDietId(null)} />
      )}
      {importing && <ImportDietDialog onClose={() => setImporting(false)} />}
      {editing && (
        <Modal
          title={editing === 'new' ? t('Nuovo piano') : t('Modifica il piano')}
          onClose={() => setEditing(null)}
        >
          <form
            onSubmit={(e) => {
              void submit(e)
            }}
          >
            {error && <ErrorNotice message={error} />}
            <TextField
              label={t('Nome del piano')}
              name="name"
              autoFocus
              defaultValue={editing === 'new' ? '' : editing.name}
              placeholder={t('La mia settimana mediterranea')}
              required
              disabled={savingRemote}
              slotProps={{ htmlInput: { maxLength: 500 } }}
              fullWidth
            />
            <p className="muted small">
              {t('Pasti e ingredienti saranno disponibili anche su Android.')}
            </p>
            <FormActions
              primaryLabel={t('Salva piano')}
              onCancel={() => setEditing(null)}
              busy={savingRemote}
              disabled={saving}
            />
          </form>
        </Modal>
      )}
      {deleting && (
        <ConfirmDialog
          title={t('Rimuovere questo piano?')}
          description={t(
            '“{0}” e tutti i suoi pasti e ingredienti verranno rimossi anche dagli altri dispositivi. Le liste della spesa saranno conservate.',
            { '0': deleting.name },
          )}
          actionLabel={t('Rimuovi piano')}
          busy={saving}
          error={error}
          onClose={() => setDeleting(null)}
          onConfirm={() => {
            void save(removeDiet(s, deleting.id), draftVersion.current).then((ok) => {
              if (ok) setDeleting(null)
            })
          }}
        />
      )}
    </>
  )
}
