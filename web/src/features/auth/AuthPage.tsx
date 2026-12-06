import { isPasswordValid } from '../../lib/password'
import { t } from '../../lib/i18n'
import { useState, type FormEvent, type PointerEvent } from 'react'
import { ArrowRight, Sparkles } from 'lucide-react'
import { api } from '../../lib/api'
import type { Providers, WebSession } from '../../lib/types'
import { GoogleButton } from './GoogleButton'
import { ErrorNotice, Spinner, Illustration } from '../../components/ui'
import { PasswordCriteria } from '../../components/PasswordCriteria'
import { LanguageSelector } from '../../components/LanguageSelector'
export function AuthPage({
  providers,
  onSession,
  initialNotice = '',
}: {
  initialNotice?: string
  providers: Providers
  onSession: (session: WebSession) => void
}) {
  const [selectedMode, setMode] = useState<'login' | 'register' | 'forgot' | 'reset'>('login')
  const firstRegistration = providers.firstRegistrationRequired === true
  const mode = firstRegistration ? 'register' : selectedMode
  const [error, setError] = useState('')
  const [notice, setNotice] = useState(initialNotice)
  const [busy, setBusy] = useState(false)
  const [draftPassword, setDraftPassword] = useState('')
  function moveArtwork(event: PointerEvent<HTMLElement>) {
    if (event.pointerType !== 'mouse') return
    const bounds = event.currentTarget.getBoundingClientRect()
    event.currentTarget.style.setProperty(
      '--art-x',
      `${((event.clientX - bounds.left) / bounds.width - 0.5) * 24}px`,
    )
    event.currentTarget.style.setProperty(
      '--art-y',
      `${((event.clientY - bounds.top) / bounds.height - 0.5) * 20}px`,
    )
  }
  function resetArtwork(event: PointerEvent<HTMLElement>) {
    event.currentTarget.style.setProperty('--art-x', '0px')
    event.currentTarget.style.setProperty('--art-y', '0px')
  }
  function changeMode(value: typeof mode) {
    setMode(value)
    setDraftPassword('')
  }
  async function signInGoogle(credential: string) {
    setBusy(true)
    setError('')
    try {
      onSession(await api<WebSession>('/api/web/auth/google', 'POST', { idToken: credential }))
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    if (
      (mode === 'register' || mode === 'reset') &&
      !isPasswordValid(String(form.get('password') ?? ''))
    )
      return
    setBusy(true)
    setError('')
    setNotice('')
    const email = form.get('email') as string
    const password = form.get('password') as string
    try {
      if (mode === 'forgot') {
        await api('/api/auth/forgot-password', 'POST', { email })
        setNotice(t('Se l’account esiste, riceverai un codice per reimpostare la password.'))
        changeMode('reset')
      } else if (mode === 'reset') {
        await api('/api/auth/reset-password', 'POST', { token: form.get('token'), password })
        setNotice(t('Password aggiornata. Puoi accedere.'))
        changeMode('login')
      } else
        onSession(
          await api<WebSession>(`/api/web/auth/${mode}`, 'POST', {
            email,
            password,
            ...(mode === 'register' ? { username: form.get('username') } : {}),
          }),
        )
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }
  return (
    <div className="auth-page">
      <section className="auth-story" onPointerMove={moveArtwork} onPointerLeave={resetArtwork}>
        <div className="brand">
          <span className="brand-icon">
            <span className="brand-logo" aria-hidden="true" />
          </span>
          <span>
            Diet Reminder<small>{t('UN PO’ PIÙ DI EQUILIBRIO')}</small>
          </span>
        </div>
        <div className="auth-story-content">
          <span className="eyebrow">
            <Sparkles size={14} />
            {t('LA TUA ROUTINE, CON CURA')}
          </span>
          <h1>
            {t('Il giusto spazio.')}
            <br />
            <em>{t('Per stare bene.')}</em>
          </h1>
          <p>
            {t('Pianifica con calma, fai spazio alle tue abitudini.')}
            <br />
            {t('Il tuo percorso alimentare, sempre con te.')}
          </p>
          <div className="auth-illustration">
            <svg className="auth-orbits" viewBox="0 0 480 320" fill="none" aria-hidden="true">
              <g className="auth-orbit-back">
                <ellipse
                  cx="240"
                  cy="166"
                  rx="208"
                  ry="116"
                  stroke="var(--primary)"
                  strokeOpacity=".18"
                  strokeDasharray="4 10"
                  transform="rotate(-16 240 166)"
                />
                <circle cx="390" cy="95" r="34" fill="var(--primary)" fillOpacity=".1" />
                <path
                  d="M50 220C34 174 60 136 100 132C108 173 91 205 50 220Z"
                  fill="var(--secondary)"
                  fillOpacity=".18"
                />
              </g>
              <g className="auth-orbit-front">
                <circle cx="87" cy="83" r="12" fill="var(--accent)" fillOpacity=".65" />
                <circle
                  cx="400"
                  cy="238"
                  r="19"
                  stroke="var(--secondary)"
                  strokeOpacity=".5"
                  strokeWidth="2"
                />
                <path
                  d="M345 38V54M337 46H353M115 260V272M109 266H121"
                  stroke="var(--primary)"
                  strokeOpacity=".55"
                  strokeWidth="2"
                  strokeLinecap="round"
                />
              </g>
            </svg>
            <Illustration name="auth-welcome" />
          </div>
          <div className="story-footer">
            <span className="dot" />
            {t('Android e web, sempre sincronizzati')}
          </div>
        </div>
        <span className="auth-copyright">{t('Meno pensieri. Più quotidianità.')}</span>
      </section>
      <section className="auth-form-panel">
        <div className="auth-form-wrap">
          <LanguageSelector />
          <span className="eyebrow">{t('IL TUO SPAZIO PERSONALE')}</span>
          <h2>
            {firstRegistration
              ? t('Sei il primo a registrarti!')
              : mode === 'register'
                ? t('Cominciamo da te.')
                : mode === 'forgot'
                  ? t('Ritrova il tuo accesso.')
                  : mode === 'reset'
                    ? t('Una nuova password.')
                    : t('Bentornato.')}
          </h2>
          <p className="muted">
            {firstRegistration
              ? t(
                  'Crea il primo account: diventerai l’amministratore di questa installazione. Potrai approvare gli utenti e assegnare i loro permessi.',
                )
              : mode === 'register'
                ? t('Crea il tuo account e porta le tue abitudini su ogni dispositivo.')
                : t('Accedi e riprendi il filo della tua settimana.')}
          </p>
          {!firstRegistration && (mode === 'login' || mode === 'register') && (
            <div className="segmented auth-tabs">
              <button
                className={mode === 'login' ? 'selected' : ''}
                onClick={() => {
                  changeMode('login')
                  setError('')
                }}
              >
                {t('Accedi')}
              </button>
              <button
                className={mode === 'register' ? 'selected' : ''}
                onClick={() => {
                  changeMode('register')
                  setError('')
                }}
              >
                {t('Crea account')}
              </button>
            </div>
          )}
          {error && <ErrorNotice message={error} />}{' '}
          {notice && (
            <p className="notice success" role="status">
              {notice}
            </p>
          )}
          <form
            onSubmit={(e) => {
              void submit(e)
            }}
            key={mode}
          >
            {mode === 'register' && (
              <label>
                {t('Come ti chiami?')}
                <input
                  name="username"
                  autoComplete="nickname"
                  required
                  maxLength={100}
                  placeholder={t('Il tuo nome')}
                />
              </label>
            )}
            {mode !== 'reset' && (
              <label>
                {t('Email')}
                <input
                  name="email"
                  type="email"
                  autoComplete="email"
                  required
                  maxLength={254}
                  placeholder="nome@esempio.it"
                />
              </label>
            )}
            {mode === 'reset' && (
              <label>
                {t('Codice ricevuto via email')}
                <input name="token" required autoComplete="one-time-code" />
              </label>
            )}
            {mode !== 'forgot' && (
              <label>
                Password
                <input
                  name="password"
                  onChange={(e) => setDraftPassword(e.target.value)}
                  type="password"
                  required
                  minLength={mode === 'login' ? 1 : 12}
                  maxLength={128}
                  autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                  placeholder={mode === 'login' ? t('La tua password') : t('Almeno 12 caratteri')}
                />
              </label>
            )}
            {(mode === 'register' || mode === 'reset') && (
              <PasswordCriteria password={draftPassword} />
            )}
            {mode === 'login' && (
              <button
                type="button"
                className="text-button forgot-link"
                onClick={() => changeMode('forgot')}
              >
                {t('Password dimenticata?')}
              </button>
            )}
            <button
              className="button primary full"
              disabled={
                busy ||
                ((mode === 'register' || mode === 'reset') && !isPasswordValid(draftPassword))
              }
            >
              {busy ? (
                <Spinner />
              ) : (
                <>
                  {mode === 'register'
                    ? t('Crea il tuo spazio')
                    : mode === 'forgot'
                      ? t('Invia il codice')
                      : mode === 'reset'
                        ? t('Aggiorna password')
                        : t('Entra nel tuo spazio')}{' '}
                  <ArrowRight size={18} />
                </>
              )}
            </button>
          </form>
          {mode === 'login' || mode === 'register' ? (
            <>
              <div className="divider">
                <span>{t('oppure')}</span>
              </div>
              <GoogleButton providers={providers} onCredential={signInGoogle} onError={setError} />
            </>
          ) : (
            <button className="text-button full" onClick={() => changeMode('login')}>
              {t('Torna all’accesso')}
            </button>
          )}
          <p className="auth-footnote">
            {t('I tuoi dati, nel tuo account.')}
            <br />
            {t('Pianificazione e spesa si aggiornano anche nell’app Android.')}
          </p>
        </div>
      </section>
    </div>
  )
}
