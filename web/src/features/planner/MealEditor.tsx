import { TimeField } from '../../components/TimeField'
import { Select } from '../../components/Select'
import { t } from '../../lib/i18n'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Plus, Trash2, ArrowUp, ArrowDown } from 'lucide-react'
import {
  ErrorNotice,
  PageHeader,
  SurfaceCard,
  EmptyState,
  Button,
  Switch,
  FormActions,
  ConfirmDialog,
} from '../../components/ui'
import { useWorkspace } from '../../app/WorkspaceContext'
import { mealNames, nextId, timeLabel, unitNames } from '../../lib/workspace'
import type { Food, Meal, MealType, Unit, Course } from '../../lib/types'

type MealEditorProps = {
  meal?: Meal
  baseVersion: number
  dietId: number
  day: number
  onClose: () => void
}
export function MealEditor(props: MealEditorProps) {
  const state = useWorkspace()
  return <MealEditorContent {...props} state={state} />
}

/** Presentational editor; production continues to use the existing workspace container. */
export function MealEditorContent({
  meal,
  dietId,
  baseVersion,
  day,
  onClose,
  state,
}: MealEditorProps & {
  state: Pick<ReturnType<typeof useWorkspace>, 'workspace' | 'save' | 'saving' | 'error'>
}) {
  const { workspace, save, saving, error: saveError } = state
  const snapshot = workspace!.snapshot
  const id = useRef(meal?.id ?? nextId(snapshot)).current
  const counter = useRef(Math.max(nextId(snapshot), id + 1))
  const [type, setType] = useState<MealType>(meal?.type ?? 'BREAKFAST')
  const [time, setTime] = useState(timeLabel(meal?.timeMinutes ?? 480))
  const [description, setDescription] = useState(meal?.description ?? '')
  const [customLabel, setCustomLabel] = useState(meal?.customTypeLabel ?? '')
  const [courses, setCourses] = useState(
    snapshot.courses.filter((x) => x.mealId === id).sort((a, b) => a.order - b.order),
  )
  const [foods, setFoods] = useState<Food[]>(
    snapshot.foods.filter((x) => courses.some((c) => c.id === x.courseId)),
  )
  const [error, setError] = useState('')
  const errorRef = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (error || saveError) {
      errorRef.current?.focus({ preventScroll: true })
      errorRef.current?.scrollIntoView({ block: 'start' })
    }
  }, [error, saveError])
  const [notifications, setNotifications] = useState(meal?.isNotificationEnabled ?? true)
  const baseline = useRef(
    JSON.stringify({ type, time, description, customLabel, courses, foods, notifications }),
  )
  const dirty =
    JSON.stringify({ type, time, description, customLabel, courses, foods, notifications }) !==
    baseline.current
  const [leaving, setLeaving] = useState(false)
  const allowExit = useRef(false)
  const pendingExit = useRef<() => void>(onClose)
  function requestClose() {
    if (saving) return
    pendingExit.current = onClose
    if (dirty) setLeaving(true)
    else onClose()
  }
  useEffect(() => {
    const unload = (event: BeforeUnloadEvent) => {
      if (dirty && !allowExit.current) {
        event.preventDefault()
        event.returnValue = ''
      }
    }
    const click = (event: MouseEvent) => {
      const anchor = (event.target as Element).closest?.('a[href]') as HTMLAnchorElement | null
      if (
        !dirty ||
        !anchor ||
        anchor.hash === location.hash ||
        event.ctrlKey ||
        event.metaKey ||
        event.shiftKey
      )
        return
      event.preventDefault()
      if (saving) return
      pendingExit.current = () => {
        location.href = anchor.href
      }
      setLeaving(true)
    }
    // Same-document Back/Forward must be guarded before the shell sees a hash change.
    const navigation = (
      window as Window & { navigation?: EventTarget & { traverseTo: (key: string) => unknown } }
    ).navigation
    const navigate = (event: Event) => {
      const request = event as Event & {
        canIntercept: boolean
        navigationType: string
        destination: { url: string; key: string; sameDocument: boolean }
      }
      if (
        !dirty ||
        allowExit.current ||
        !event.cancelable ||
        !request.canIntercept ||
        !request.destination.sameDocument ||
        request.destination.url === location.href
      )
        return
      event.preventDefault()
      if (saving) return
      pendingExit.current = () => {
        if (request.navigationType === 'traverse') navigation?.traverseTo(request.destination.key)
        else location.href = request.destination.url
      }
      setLeaving(true)
    }
    navigation?.addEventListener('navigate', navigate)
    window.addEventListener('beforeunload', unload)
    document.addEventListener('click', click, true)
    return () => {
      navigation?.removeEventListener('navigate', navigate)
      window.removeEventListener('beforeunload', unload)
      document.removeEventListener('click', click, true)
    }
  }, [dirty, saving])
  function addCourse() {
    setCourses([...courses, { id: counter.current++, mealId: id, name: '', order: courses.length }])
  }
  function addAlternative(course: Course) {
    const group = course.alternativeGroup || crypto.randomUUID()
    setCourses([
      ...courses.map((c) => (c.id === course.id ? { ...c, alternativeGroup: group } : c)),
      {
        id: counter.current++,
        mealId: id,
        name: '',
        order: courses.length,
        alternativeGroup: group,
      },
    ])
  }
  function moveCourse(index: number, delta: number) {
    const reordered = [...courses]
    ;[reordered[index], reordered[index + delta]] = [reordered[index + delta], reordered[index]]
    setCourses(reordered.map((c, order) => ({ ...c, order })))
  }
  function addFood(target?: Course) {
    let course = target ?? courses[0]
    if (!course) {
      course = { id: counter.current++, mealId: id, name: '', order: 0 }
      setCourses([course])
    }
    setFoods([
      ...foods,
      {
        id: counter.current++,
        courseId: course.id,
        name: '',
        amount: '',
        unit: 'GRAMS',
        order:
          Math.max(-1, ...foods.filter((f) => f.courseId === course.id).map((f) => f.order)) + 1,
      },
    ])
  }
  async function submit(e: FormEvent) {
    e.preventDefault()
    if (foods.some((x) => !x.name.trim())) {
      setError(t('Inserisci il nome di ogni ingrediente.'))
      return
    }
    const oldCourses = new Set(snapshot.courses.filter((x) => x.mealId === id).map((x) => x.id))
    const [h, m] = time.split(':').map(Number)
    const updated: Meal = {
      id,
      dietId,
      dayOfWeek: meal?.dayOfWeek ?? day,
      type,
      timeMinutes: h * 60 + m,
      description,
      customTypeLabel: type === 'OTHER' ? customLabel : null,
      isNotificationEnabled: notifications,
    }
    if (
      await save(
        {
          ...snapshot,
          meals: [...snapshot.meals.filter((x) => x.id !== id), updated],
          courses: [
            ...snapshot.courses.filter((x) => x.mealId !== id),
            ...courses.map((c, order) => ({
              ...c,
              name: c.name.trim(),
              order,
            })),
          ],
          foods: [...snapshot.foods.filter((x) => !oldCourses.has(x.courseId)), ...foods],
        },
        baseVersion,
      )
    )
      onClose()
  }
  return (
    <section className="dedicated-editor meal-editor-r6" aria-label={t('Editor pasto')}>
      <Button variant="text" onClick={requestClose} disabled={saving}>
        {t('Torna alla settimana')}
      </Button>
      <PageHeader title={meal ? t('Modifica pasto') : t('Aggiungi pasto')} />
      <form
        onSubmit={(e) => {
          void submit(e)
        }}
      >
        <fieldset disabled={saving}>
          {(error || saveError) && (
            <div ref={errorRef} tabIndex={-1}>
              <ErrorNotice message={error || saveError} />
            </div>
          )}
          <SurfaceCard title={t('Dati del pasto')}>
            <div className="form-row">
              <label>
                {t('Pasto')}
                <Select
                  aria-label={t('Pasto')}
                  value={type}
                  onValueChange={(value) => setType(value as MealType)}
                >
                  {Object.entries(mealNames).map(([key, label]) => (
                    <option key={key} value={key}>
                      {label}
                    </option>
                  ))}
                </Select>
              </label>
              <TimeField
                label={t('Orario')}
                value={time}
                onValueChange={setTime}
                disabled={saving}
                required
              />
            </div>
            {type === 'OTHER' && (
              <label>
                {t('Nome del pasto')}
                <input
                  value={customLabel}
                  onChange={(e) => setCustomLabel(e.target.value)}
                  maxLength={500}
                />
              </label>
            )}
            <label>
              {t('Una nota per te')}
              <textarea
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder={t('Come ti va di prepararlo?')}
                maxLength={10000}
                rows={2}
              />
            </label>
            <Switch
              label={t('Promemoria per questo pasto')}
              checked={notifications}
              onChange={(e) => setNotifications(e.target.checked)}
            />
          </SurfaceCard>
          <div className="section-heading">
            <h2>{t('Portate e ingredienti')}</h2>
            <button type="button" className="text-button" onClick={addCourse}>
              <Plus size={17} />
              {t('Aggiungi portata')}
            </button>
          </div>
          <p className="muted small">
            {t(
              'Le portate dello stesso gruppo sono alternative: puoi scegliere cosa acquistare quando prepari la spesa.',
            )}
          </p>
          {courses.length === 0 && (
            <EmptyState
              illustration="empty-meal"
              title={t('Portate e ingredienti')}
              description={t('Aggiungi una portata per organizzare gli ingredienti.')}
              action={<Button onClick={addCourse}>{t('Aggiungi portata')}</Button>}
            />
          )}
          {courses.map((course, courseIndex) => (
            <section
              className="course-editor"
              key={course.id}
              aria-label={t('Portata {0}', { '0': courseIndex + 1 })}
            >
              <div className="course-heading">
                <label>
                  {t('Nome della portata')} {courseIndex + 1}
                  <input
                    value={course.name}
                    placeholder={t('Es. Pasta al pomodoro')}
                    maxLength={500}
                    onChange={(e) =>
                      setCourses(
                        courses.map((c) =>
                          c.id === course.id ? { ...c, name: e.target.value } : c,
                        ),
                      )
                    }
                  />
                </label>
                <button
                  type="button"
                  className="icon-button"
                  aria-label={t('Sposta su portata {0}', { '0': courseIndex + 1 })}
                  disabled={courseIndex === 0}
                  onClick={() => moveCourse(courseIndex, -1)}
                >
                  <ArrowUp size={17} />
                </button>
                <button
                  type="button"
                  className="icon-button"
                  aria-label={t('Sposta giù portata {0}', { '0': courseIndex + 1 })}
                  disabled={courseIndex === courses.length - 1}
                  onClick={() => moveCourse(courseIndex, 1)}
                >
                  <ArrowDown size={17} />
                </button>
                <button
                  type="button"
                  className="icon-button"
                  aria-label={t('Rimuovi portata {0}', { '0': courseIndex + 1 })}
                  onClick={() => {
                    setCourses(courses.filter((c) => c.id !== course.id))
                    setFoods(foods.filter((f) => f.courseId !== course.id))
                  }}
                >
                  <Trash2 size={17} />
                </button>
              </div>
              {course.alternativeGroup && <p className="muted small">{t('Alternativa')}</p>}
              <label>
                {t('Preparazione della portata')}
                <textarea
                  rows={2}
                  maxLength={10000}
                  value={course.description ?? ''}
                  onChange={(e) =>
                    setCourses(
                      courses.map((c) =>
                        c.id === course.id ? { ...c, description: e.target.value } : c,
                      ),
                    )
                  }
                />
              </label>
              <button type="button" className="text-button" onClick={() => addAlternative(course)}>
                {t('Aggiungi alternativa a questa portata')}
              </button>
              {foods
                .filter((f) => f.courseId === course.id)
                .sort((a, b) => a.order - b.order)
                .map((food) => {
                  const index = foods.indexOf(food)
                  return (
                    <div className="ingredient-editor" key={food.id}>
                      <label>
                        {t('Ingrediente')}
                        <input
                          aria-label={t('Ingrediente {0}', { '0': index + 1 })}
                          placeholder={t('Ingrediente')}
                          value={food.name}
                          maxLength={500}
                          required
                          onChange={(e) =>
                            setFoods(
                              foods.map((x) =>
                                x.id === food.id ? { ...x, name: e.target.value } : x,
                              ),
                            )
                          }
                        />
                      </label>
                      <label>
                        {t('Quantità')}
                        <input
                          aria-label={t('Quantità {0}', { '0': index + 1 })}
                          placeholder={t('Quantità')}
                          value={food.amount}
                          maxLength={200}
                          onChange={(e) =>
                            setFoods(
                              foods.map((x) =>
                                x.id === food.id ? { ...x, amount: e.target.value } : x,
                              ),
                            )
                          }
                        />
                      </label>
                      <Select
                        label={t('Unità')}
                        aria-label={t('Unità {0}', { '0': index + 1 })}
                        value={food.unit}
                        onValueChange={(value) =>
                          setFoods(
                            foods.map((x) =>
                              x.id === food.id ? { ...x, unit: value as Unit } : x,
                            ),
                          )
                        }
                      >
                        {Object.entries(unitNames).map(([value, label]) => (
                          <option key={value} value={value}>
                            {label || t('Personalizzata')}
                          </option>
                        ))}
                      </Select>
                      <button
                        type="button"
                        className="icon-button"
                        aria-label={t('Rimuovi ingrediente {0}', { '0': index + 1 })}
                        onClick={() => setFoods(foods.filter((x) => x.id !== food.id))}
                      >
                        <Trash2 size={17} />
                      </button>
                    </div>
                  )
                })}
              <button type="button" className="text-button" onClick={() => addFood(course)}>
                <Plus size={17} />
                {t('Aggiungi ingrediente alla portata')} {courseIndex + 1}
              </button>
            </section>
          ))}
          <FormActions
            primaryLabel={meal ? t('Salva modifiche') : t('Crea pasto')}
            onCancel={requestClose}
            busy={saving}
          />
        </fieldset>
      </form>
      {leaving && (
        <ConfirmDialog
          title={t('Uscire senza salvare?')}
          description={t('Le modifiche non salvate andranno perse.')}
          actionLabel={t('Esci senza salvare')}
          onConfirm={() => {
            allowExit.current = true
            setLeaving(false)
            pendingExit.current()
          }}
          onClose={() => setLeaving(false)}
        />
      )}
    </section>
  )
}
