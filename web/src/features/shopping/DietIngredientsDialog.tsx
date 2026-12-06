import { alternativeKey, shoppingCourses } from '../../lib/alternatives'
import { dayNames, mealNames, timeLabel } from '../../lib/workspace'
import { Select } from '../../components/Select'
import { useState, useRef, useMemo } from 'react'
import { Modal, ErrorNotice, Switch, FormActions, EmptyState } from '../../components/ui'
import { useWorkspace } from '../../app/WorkspaceContext'
import {
  dietIngredients,
  freshByDefault,
  aggregateQuantities,
  addDietShopping,
} from '../../lib/diet-shopping'
import { formatQuantity } from '../../lib/workspace'
import { t } from '../../lib/i18n'
import type { Snapshot } from '../../lib/types'

function IngredientSelection({
  snapshot,
  dietId,
  listId,
  version,
  onClose,
  onSaved,
  selectedCourseIds,
}: {
  selectedCourseIds?: number[]
  snapshot: Snapshot
  dietId: number
  listId: number
  version: number
  onClose: () => void
  onSaved: () => void
}) {
  const { save, saving, error } = useWorkspace()
  const base = useRef(snapshot).current
  const ingredients = useRef(dietIngredients(base, dietId, selectedCourseIds)).current
  const usage = useMemo(() => {
    const meals = new Map(
      base.meals.filter((meal) => meal.dietId === dietId).map((meal) => [meal.id, meal]),
    )
    const courses = new Map(
      shoppingCourses(
        base.courses.filter((course) => meals.has(course.mealId)),
        selectedCourseIds,
      ).map((course) => [course.id, course]),
    )
    const byName = new Map<string, Map<number, Set<number>>>()
    for (const food of base.foods) {
      const course = courses.get(food.courseId)
      if (!course || !food.name.trim()) continue
      const meal = meals.get(course.mealId)!
      const name = food.name.trim().toLowerCase()
      const days = byName.get(name) ?? new Map<number, Set<number>>()
      const ids = days.get(meal.dayOfWeek) ?? new Set<number>()
      ids.add(meal.id)
      days.set(meal.dayOfWeek, ids)
      byName.set(name, days)
    }
    return { meals, byName }
  }, [base, dietId, selectedCourseIds])
  const [choices, setChoices] = useState(() =>
    ingredients.map((i) => ({
      name: i.name,
      selected: true,
      fresh: freshByDefault(i.name),
      days: [...new Set(i.occurrences.map((o) => o.day))],
    })),
  )
  const selected = choices.filter((c) => c.selected && (!c.fresh || c.days.length > 0))
  return (
    <Modal
      title={t('Ingredienti dalla dieta')}
      onClose={() => {
        if (!saving) onClose()
      }}
    >
      <p className="muted">
        {t(
          'Scegli gli ingredienti. Per i freschi puoi selezionare i giorni di utilizzo; gli altri vengono sommati per la settimana.',
        )}
      </p>
      {error && <ErrorNotice message={error} />}
      {ingredients.length === 0 && (
        <EmptyState
          illustration="empty-ingredients"
          title={t('Ingredienti dalla dieta')}
          description={t('Questa dieta non contiene ingredienti.')}
        />
      )}
      <div className="diet-import-ingredients ingredient-table-list">
        {ingredients.map((i, index) => {
          const c = choices[index]
          const patch = (value: Partial<typeof c>) =>
            setChoices((prev) => prev.map((c, n) => (n === index ? { ...c, ...value } : c)))
          return (
            <fieldset key={i.name} disabled={saving} className="ingredient-table-card">
              <legend>
                {i.name}
                <span title={t('Totale settimana')}>
                  {' '}
                  ·{' '}
                  {aggregateQuantities(i.occurrences)
                    .map((q) => formatQuantity(q.amount, q.unit))
                    .join(' + ')}
                </span>
              </legend>
              <div className="ingredient-table-options">
                <Switch
                  checked={c.selected}
                  onChange={(e) => patch({ selected: e.target.checked })}
                  label={t('Includi')}
                />
                <Switch
                  checked={c.fresh}
                  disabled={!c.selected}
                  onChange={(e) => patch({ fresh: e.target.checked })}
                  label={t('Fresco · acquisti per giorno')}
                />
              </div>
              {c.selected && (
                <table className="ingredient-days-table">
                  <caption>
                    {i.name} · {t('Giorno e pasto')}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">{t('Giorno e pasto')}</th>
                      <th scope="col">{t('Quantità')}</th>
                      {c.fresh && <th scope="col">{t('Includi')}</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {[...new Set(i.occurrences.map((o) => o.day))].sort().map((day) => {
                      const meals = [...(usage.byName.get(i.name.toLowerCase())?.get(day) ?? [])]
                        .map((id) => usage.meals.get(id)!)
                        .sort((a, b) => a.timeMinutes - b.timeMinutes)
                      return (
                        <tr key={day}>
                          <th scope="row">
                            <span className="ingredient-day-name">{dayNames[day - 1]}</span>
                            {meals.map((meal) => (
                              <span className="ingredient-meal-use" key={meal.id}>
                                {meal.customTypeLabel || mealNames[meal.type]} ·{' '}
                                {timeLabel(meal.timeMinutes)}
                              </span>
                            ))}
                          </th>
                          <td className="ingredient-day-quantity">
                            {aggregateQuantities(i.occurrences.filter((o) => o.day === day)).map(
                              (q, index) => (
                                <span key={index}>{formatQuantity(q.amount, q.unit)}</span>
                              ),
                            )}
                          </td>
                          {c.fresh && (
                            <td className="ingredient-day-switch">
                              <Switch
                                hideLabel
                                label={`${i.name} · ${dayNames[day - 1]}`}
                                checked={c.days.includes(day)}
                                onChange={(e) =>
                                  patch({
                                    days: e.target.checked
                                      ? [...c.days, day]
                                      : c.days.filter((d) => d !== day),
                                  })
                                }
                              />
                            </td>
                          )}
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              )}
            </fieldset>
          )
        })}
      </div>
      <FormActions
        primaryLabel={t('Importa ingredienti')}
        onCancel={onClose}
        busy={saving}
        disabled={!selected.length}
        onSave={() => {
          void save(
            addDietShopping(base, listId, dietId, selected, selectedCourseIds),
            version,
          ).then((ok) => {
            if (ok) onSaved()
          })
        }}
      />
    </Modal>
  )
}

export function DietIngredientsDialog(props: {
  snapshot: Snapshot
  dietId: number
  listId: number
  version: number
  onClose: () => void
  onSaved: () => void
}) {
  const base = useRef(props.snapshot).current
  const meals = base.meals.filter((m) => m.dietId === props.dietId)
  const courses = base.courses.filter(
    (c) => c.alternativeGroup && meals.some((m) => m.id === c.mealId),
  )
  const keys = [...new Set(courses.map(alternativeKey))]
  const [selected, setSelected] = useState<(number | null)[]>(() => keys.map(() => null))
  const complete = selected.every((id) => id !== null)
  const [ready, setReady] = useState(keys.length === 0)
  if (ready)
    return (
      <IngredientSelection
        {...props}
        selectedCourseIds={selected.filter((id): id is number => id !== null)}
      />
    )
  return (
    <Modal title={t('Alternative per questa spesa')} onClose={props.onClose}>
      <p className="muted">
        {t('Scegli cosa acquistare questa volta. Le scelte non modificano il piano alimentare.')}
      </p>
      <div className="shopping-alternatives">
        {keys.map((key, index) => {
          const options = courses.filter((c) => alternativeKey(c) === key)
          const meal = meals.find((m) => m.id === options[0].mealId)!
          return (
            <Select
              key={key}
              label={`${dayNames[meal.dayOfWeek - 1]} · ${meal.customTypeLabel || mealNames[meal.type]}`}
              value={selected[index] ?? ''}
              onValueChange={(value) =>
                setSelected((prev) =>
                  prev.map((id, i) => (i === index ? (value ? Number(value) : null) : id)),
                )
              }
            >
              <option value="">{t('Scegli una alternativa')}</option>
              {options.map((course, optionIndex) => (
                <option key={course.id} value={course.id}>
                  {course.name || t('Portata {0}', { '0': optionIndex + 1 })}
                </option>
              ))}
            </Select>
          )
        })}
      </div>
      <FormActions
        primaryLabel={t('Continua')}
        onCancel={props.onClose}
        disabled={!complete}
        onSave={() => {
          if (complete) setReady(true)
        }}
      />
    </Modal>
  )
}
