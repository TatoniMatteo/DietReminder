import { WeekSelector, MealCard } from './WeekComponents'
import { Select } from '../../components/Select'
import { usePermission } from '../../lib/access'
import { t } from '../../lib/i18n'
import { useState, useRef } from 'react'
import { Plus, ArrowUpRight, ShoppingBasket } from 'lucide-react'
import { useWorkspace } from '../../app/WorkspaceContext'
import { EmptyState, ConfirmDialog, PageHeader, Button } from '../../components/ui'
import { dayNames } from '../../lib/workspace'
import type { Meal } from '../../lib/types'
import { MealEditor } from './MealEditor'
export function PlannerPage({ navigate }: { navigate: (route: string) => void }) {
  const { workspace, save, saving: savingRemote, error } = useWorkspace()
  const canWrite = usePermission('DIETS_WRITE')
  const saving = savingRemote || !canWrite
  const s = workspace!.snapshot
  const draftVersion = useRef(workspace!.version)
  function startEdit(value: Meal | 'new') {
    if (!canWrite) return
    draftVersion.current = workspace!.version
    setEditing(value)
  }
  function startDelete(value: Meal) {
    if (!canWrite) return
    draftVersion.current = workspace!.version
    setDeleting(value)
  }
  const [day, setDay] = useState(((new Date().getDay() + 6) % 7) + 1)
  const [dietId, setDietId] = useState<number | null>(
    () => Number(new URLSearchParams(location.hash.split('?')[1]).get('diet')) || null,
  )
  const [editing, setEditing] = useState<Meal | 'new' | null>(null)
  const [deleting, setDeleting] = useState<Meal | null>(null)
  const diet = s.diets.find((x) => x.id === dietId) ?? s.diets.find((x) => x.isActive) ?? s.diets[0]
  const meals = s.meals
    .filter((x) => x.dietId === diet?.id && x.dayOfWeek === day)
    .sort((a, b) => a.timeMinutes - b.timeMinutes)
  const monday = new Date()
  monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7))
  async function deleteMeal() {
    const removed = deleting!
    const courses = new Set(s.courses.filter((c) => c.mealId === removed.id).map((c) => c.id))
    if (
      await save(
        {
          ...s,
          meals: s.meals.filter((x) => x.id !== removed.id),
          courses: s.courses.filter((x) => !courses.has(x.id)),
          foods: s.foods.filter((x) => !courses.has(x.courseId)),
        },
        draftVersion.current,
      )
    )
      setDeleting(null)
  }
  if (editing && diet)
    return (
      <MealEditor
        meal={editing === 'new' ? undefined : editing}
        dietId={diet.id}
        baseVersion={draftVersion.current}
        day={day}
        onClose={() => setEditing(null)}
      />
    )
  return (
    <>
      {!canWrite && (
        <p className="notice" role="status">
          {t('Questa sezione è disponibile in sola lettura con i tuoi permessi.')}
        </p>
      )}
      <PageHeader
        title={t('La settimana')}
        action={
          <Button
            disabled={!diet || saving}
            onClick={() => startEdit('new')}
            startIcon={<Plus size={24} aria-hidden="true" />}
          >
            {t('Aggiungi pasto')}
          </Button>
        }
      />
      <div className="planner-layout week-view">
        <section>
          <WeekSelector
            monday={monday}
            day={day}
            setDay={setDay}
            mealDays={s.meals.filter((m) => m.dietId === diet?.id).map((m) => m.dayOfWeek)}
          />
          <div className="section-heading day-heading">
            <div>
              <h2>{dayNames[day - 1]}</h2>
              <span className="muted small">
                {meals.length} {t('pasti pianificati')}
              </span>
            </div>
            {diet && (
              <Select
                aria-label={t('Piano alimentare')}
                className="plan-select"
                value={diet.id}
                onValueChange={(value) => setDietId(Number(value))}
              >
                {s.diets.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.name}
                  </option>
                ))}
              </Select>
            )}
          </div>
          {!diet ? (
            <EmptyState
              illustration="empty-plans"
              title={t('Una settimana tutta da immaginare')}
              description={t(
                'Crea il tuo primo piano alimentare. Poi aggiungi i pasti, con i tuoi tempi.',
              )}
              action={
                <button className="button primary" onClick={() => navigate('diets')}>
                  {t('Crea il primo piano')}
                  <ArrowUpRight size={17} />
                </button>
              }
            />
          ) : meals.length === 0 ? (
            <EmptyState
              illustration="empty-week"
              title={t('Qui c’è spazio per un buon pasto')}
              description={t(
                'Aggiungi la colazione, un pranzo o una piccola pausa. Comincia da quello che preferisci.',
              )}
              action={
                <button
                  className="button secondary"
                  disabled={saving}
                  onClick={() => startEdit('new')}
                >
                  <Plus size={17} />
                  {t('Aggiungi un pasto')}
                </button>
              }
            />
          ) : (
            <div className="meal-list">
              {meals.map((meal) => {
                const courses = s.courses
                  .filter((c) => c.mealId === meal.id)
                  .sort((a, b) => a.order - b.order)
                const foods = s.foods.filter((f) => courses.some((c) => c.id === f.courseId))
                return (
                  <MealCard
                    key={meal.id}
                    meal={meal}
                    courses={courses}
                    foods={foods}
                    saving={saving}
                    onEdit={() => startEdit(meal)}
                    onDelete={() => startDelete(meal)}
                  />
                )
              })}
            </div>
          )}
        </section>
        <aside className="planner-aside">
          <div className="surface aside-summary">
            <span className="eyebrow">{t('IL TUO PIANO')}</span>
            <h3>{diet?.name ?? t('Il prossimo passo è tuo')}</h3>
            <div className="summary-row">
              <span>{t('Pasti nella settimana')}</span>
              <strong>{s.meals.filter((x) => x.dietId === diet?.id).length}</strong>
            </div>
            <div className="summary-row">
              <span>{t('Giorni organizzati')}</span>
              <strong>
                {new Set(s.meals.filter((x) => x.dietId === diet?.id).map((x) => x.dayOfWeek)).size}{' '}
                / 7
              </strong>
            </div>
            <button className="text-button full" onClick={() => navigate('diets')}>
              {t('Gestisci i tuoi piani')}
              <ArrowUpRight size={16} />
            </button>
          </div>
          <button className="shopping-shortcut" onClick={() => navigate('shopping')}>
            <ShoppingBasket size={23} />
            <span>
              {t('La spesa, con calma')}
              <small>
                {s.items.filter((x) => !x.isBought).length} {t('ingredienti da acquistare')}
              </small>
            </span>
            <ArrowUpRight size={18} />
          </button>
        </aside>
      </div>
      {deleting && (
        <ConfirmDialog
          title={t('Rimuovere questo pasto?')}
          description={t(
            'Verranno rimossi anche i suoi ingredienti. La modifica verrà sincronizzata con l’app Android.',
          )}
          actionLabel={t('Rimuovi pasto')}
          busy={saving}
          error={error}
          onClose={() => setDeleting(null)}
          onConfirm={() => {
            void deleteMeal()
          }}
        />
      )}
    </>
  )
}
