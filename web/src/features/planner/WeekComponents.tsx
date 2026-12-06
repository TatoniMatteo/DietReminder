import { courseSummary } from '../../lib/alternatives'
import { t, locale } from '../../lib/i18n'
import { dayNames, mealNames, timeLabel, formatQuantity } from '../../lib/workspace'
import type { Meal, Course, Food } from '../../lib/types'
import {
  Utensils,
  Sun,
  Sunrise,
  Moon,
  Cookie,
  ChevronDown,
  CalendarDays,
  Pencil,
  Trash2,
} from 'lucide-react'
const mealIcons = {
  BREAKFAST: Sunrise,
  MORNING_SNACK: Cookie,
  LUNCH: Sun,
  AFTERNOON_SNACK: Cookie,
  DINNER: Moon,
  OTHER: Utensils,
}
export function DaySelector({
  monday,
  day,
  onChange,
  mealDays,
}: {
  monday: Date
  day: number
  onChange: (day: number) => void
  mealDays: number[]
}) {
  return (
    <div className="week-days">
      {dayNames.map((name, i) => {
        const date = new Date(monday)
        date.setDate(monday.getDate() + i)
        return (
          <button
            aria-label={`${name} ${date.toLocaleDateString(locale(), { day: 'numeric', month: 'long' })}${i === (new Date().getDay() + 6) % 7 ? ` · ${t('Oggi')}` : ''}`}
            aria-pressed={day === i + 1}
            className={`${day === i + 1 ? 'selected' : ''} ${i === (new Date().getDay() + 6) % 7 ? 'today' : ''}`}
            key={name}
            onClick={() => onChange(i + 1)}
          >
            <span>{name.slice(0, 3)}</span>
            <strong>{date.getDate()}</strong>
            <i className={mealDays.includes(i + 1) ? 'has-meals' : ''} />
          </button>
        )
      })}
    </div>
  )
}
export function WeekSelector({
  monday,
  day,
  setDay,
  mealDays,
}: {
  monday: Date
  day: number
  setDay: (day: number) => void
  mealDays: number[]
}) {
  const end = new Date(monday)
  end.setDate(monday.getDate() + 6)
  return (
    <div className="week-card surface">
      <div className="section-heading">
        <span className="subheading">
          <CalendarDays size={19} />
          {`${monday.toLocaleDateString(locale(), { day: 'numeric', month: 'short' })} – ${end.toLocaleDateString(locale(), { day: 'numeric', month: 'short', year: 'numeric' })}`}
        </span>
        <button className="text-button" onClick={() => setDay(((new Date().getDay() + 6) % 7) + 1)}>
          {t('Oggi')}
        </button>
      </div>
      <DaySelector monday={monday} day={day} onChange={setDay} mealDays={mealDays} />
    </div>
  )
}
export function IngredientRow({ food }: { food: Food }) {
  return (
    <div className="food-row">
      <span>{food.name}</span>
      <span className="muted">{formatQuantity(food.amount, food.unit)}</span>
    </div>
  )
}
export function CourseGroup({ courses, foods }: { courses: Course[]; foods: Food[] }) {
  return (
    <div className="week-courses">
      {courses.map((course, index) => (
        <section key={course.id}>
          {course.alternativeGroup && <span className="tag">{t('Alternativa')}</span>}
          {course.alternativeGroup &&
            courses.slice(0, index).some((c) => c.alternativeGroup === course.alternativeGroup) && (
              <p className="muted">{t('Oppure')}</p>
            )}
          {course.name && <h4>{course.name}</h4>}
          {course.description && <p className="muted small">{course.description}</p>}
          {foods
            .filter((f) => f.courseId === course.id)
            .sort((a, b) => a.order - b.order)
            .map((food) => (
              <IngredientRow key={food.id} food={food} />
            ))}
        </section>
      ))}
    </div>
  )
}
export function MealCard({
  meal,
  courses,
  foods,
  saving,
  onEdit,
  onDelete,
}: {
  meal: Meal
  courses: Course[]
  foods: Food[]
  saving: boolean
  onEdit: () => void
  onDelete: () => void
}) {
  const Icon = mealIcons[meal.type]
  const groups = courses.filter((c) => c.alternativeGroup)
  return (
    <details open className={`meal-card surface ${meal.type.toLowerCase()}`} key={meal.id}>
      <summary>
        <span className="meal-icon">
          <Icon size={24} aria-hidden="true" />
        </span>
        <span className="meal-title">
          <strong>{meal.customTypeLabel || mealNames[meal.type]}</strong>
          <small>
            {(groups.length ? courseSummary(courses) : meal.description) ||
              (foods.length
                ? t('{0} ingredienti, una buona idea', { '0': foods.length })
                : t('Il tuo momento di pausa'))}
          </small>
        </span>
        <span className="meal-time">{timeLabel(meal.timeMinutes)}</span>
        <ChevronDown aria-hidden="true" size={18} className="chevron" />
      </summary>
      <div className="meal-content">
        <p className="muted small">
          {t(meal.isNotificationEnabled ? 'Promemoria attivo' : 'Promemoria disattivato')}
        </p>
        <CourseGroup courses={courses} foods={foods} />
        {!foods.length && <p className="muted small">{t('Nessun ingrediente aggiunto.')}</p>}
        <div className="meal-actions">
          <button className="text-button" disabled={saving} onClick={onEdit}>
            <Pencil size={16} />
            {t('Modifica')}
          </button>
          <button className="text-button danger-text" disabled={saving} onClick={onDelete}>
            <Trash2 size={16} />
            {t('Rimuovi')}
          </button>
        </div>
      </div>
    </details>
  )
}
