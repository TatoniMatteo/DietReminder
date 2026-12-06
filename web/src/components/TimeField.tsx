import { useEffect, useId, useRef, useState } from 'react'
import { Box, ButtonBase, Popover, Typography } from '@mui/material'
import { Clock3 } from 'lucide-react'
import dayjs, { type Dayjs } from 'dayjs'
import 'dayjs/locale/it'
import 'dayjs/locale/en-gb'
import { LocalizationProvider } from '@mui/x-date-pickers/LocalizationProvider'
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs'
import { StaticTimePicker } from '@mui/x-date-pickers/StaticTimePicker'
import { renderTimeViewClock } from '@mui/x-date-pickers/timeViewRenderers'
import { itIT } from '@mui/x-date-pickers/locales'
import { readThemeAppearance } from '../lib/appearance'
import { t, useLanguage } from '../lib/i18n'

type TimeFieldProps = {
  label: string
  value?: string
  defaultValue?: string
  onValueChange?: (value: string) => void
  name?: string
  required?: boolean
  disabled?: boolean
}
const renderClock = (props: Parameters<typeof renderTimeViewClock>[0]) =>
  renderTimeViewClock({ ...props, showViewSwitcher: false })

/** A themed picker; a hidden native time control retains FormData, validity and reset. */
export function TimeField({
  label,
  value,
  defaultValue,
  onValueChange,
  name,
  required,
  disabled,
}: TimeFieldProps) {
  const id = useId()
  const language = useLanguage()
  const [draft, setDraft] = useState<Dayjs | null>(null)
  const [view, setView] = useState<'hours' | 'minutes'>('hours')
  const nativeRef = useRef<HTMLInputElement>(null)
  const triggerRef = useRef<HTMLButtonElement>(null)
  const [local, setLocal] = useState(defaultValue ?? '')
  const [anchor, setAnchor] = useState<HTMLElement | null>(null)
  const current = value ?? local
  function openPicker(target: HTMLElement) {
    const [hour, minute] = (current || '00:00').split(':').map(Number)
    setDraft(dayjs().hour(hour).minute(minute).second(0).millisecond(0))
    setView('hours')
    setAnchor(target)
  }
  useEffect(() => {
    const form = nativeRef.current?.form
    const reset = () => queueMicrotask(() => setLocal(nativeRef.current?.value ?? ''))
    form?.addEventListener('reset', reset)
    return () => form?.removeEventListener('reset', reset)
  }, [])
  useEffect(() => {
    if (disabled) setAnchor(null)
  }, [disabled])
  function select(next: string) {
    if (nativeRef.current) nativeRef.current.value = next
    setLocal(next)
    onValueChange?.(next)
  }
  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2, minWidth: 0 }}>
      <Typography component="span" sx={{ fontSize: 14, lineHeight: '20px', fontWeight: 550 }}>
        {label}
      </Typography>
      <input
        ref={nativeRef}
        type="time"
        name={name}
        value={value}
        defaultValue={defaultValue}
        required={required}
        disabled={disabled}
        tabIndex={-1}
        aria-hidden="true"
        onChange={(event) => {
          setLocal(event.target.value)
          onValueChange?.(event.target.value)
        }}
        onInvalid={(event) => {
          event.preventDefault()
          triggerRef.current?.focus()
          if (triggerRef.current) openPicker(triggerRef.current)
        }}
        style={{
          position: 'absolute',
          width: 1,
          height: 1,
          minHeight: 0,
          padding: 0,
          margin: -1,
          border: 0,
          overflow: 'hidden',
          clipPath: 'inset(50%)',
        }}
      />
      <ButtonBase
        ref={triggerRef}
        type="button"
        disabled={disabled}
        aria-label={`${label}: ${current || '--:--'}`}
        aria-haspopup="dialog"
        aria-expanded={!!anchor}
        aria-controls={anchor ? `${id}-panel` : undefined}
        onClick={(event) => openPicker(event.currentTarget)}
        sx={{
          display: 'flex',
          justifyContent: 'space-between',
          gap: 3,
          width: '100%',
          minHeight: 'var(--field-height, 48px)',
          px: 3,
          border: '1px solid',
          borderColor: 'divider',
          borderRadius: '12px',
          bgcolor: 'background.default',
          color: 'text.primary',
          fontSize: 16,
          fontVariantNumeric: 'tabular-nums',
          '&.Mui-disabled': { opacity: 0.5 },
        }}
      >
        <span>{current || '--:--'}</span>
        <Clock3 size={20} aria-hidden="true" />
      </ButtonBase>
      <Popover
        open={!!anchor}
        anchorEl={anchor}
        onClose={() => setAnchor(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
        transformOrigin={{ vertical: 'top', horizontal: 'left' }}
        slotProps={{
          paper: {
            id: `${id}-panel`,
            role: 'dialog',
            'aria-label': label,
            sx: {
              mt: 1,
              p: 0,
              width: 320,
              maxWidth: 'calc(100vw - 32px)',
              borderRadius: '16px',
              border: '1px solid',
              borderColor: 'divider',
              backgroundImage: 'none',
            },
          },
        }}
      >
        <LocalizationProvider
          dateAdapter={AdapterDayjs}
          adapterLocale={language === 'it' ? 'it' : 'en-gb'}
          localeText={
            language === 'it'
              ? itIT.components.MuiLocalizationProvider.defaultProps.localeText
              : undefined
          }
        >
          <Box sx={{ px: 4, pt: 4 }}>
            <Typography
              component="span"
              sx={{ display: 'block', fontSize: 12, lineHeight: '16px', color: 'text.secondary' }}
            >
              {label}
            </Typography>
            <Box
              role="group"
              aria-label={label}
              sx={{
                display: 'flex',
                justifyContent: 'center',
                alignItems: 'center',
                gap: 1,
                mt: 2,
              }}
            >
              <ButtonBase
                type="button"
                aria-label={`${t('Ore')}: ${draft?.format('HH') ?? '--'}`}
                aria-pressed={view === 'hours'}
                onClick={() => setView('hours')}
                sx={{
                  minWidth: 64,
                  height: 48,
                  borderRadius: '8px',
                  fontSize: 32,
                  lineHeight: '48px',
                  fontVariantNumeric: 'tabular-nums',
                  bgcolor: view === 'hours' ? 'action.selected' : 'transparent',
                  color: view === 'hours' ? 'primary.main' : 'text.secondary',
                }}
              >
                {draft?.format('HH') ?? '--'}
              </ButtonBase>
              <Typography
                component="span"
                aria-hidden="true"
                sx={{
                  display: 'flex',
                  alignItems: 'center',
                  height: 48,
                  fontSize: 32,
                  lineHeight: '48px',
                }}
              >
                :
              </Typography>
              <ButtonBase
                type="button"
                aria-label={`${t('Minuti')}: ${draft?.format('mm') ?? '--'}`}
                aria-pressed={view === 'minutes'}
                onClick={() => setView('minutes')}
                sx={{
                  minWidth: 64,
                  height: 48,
                  borderRadius: '8px',
                  fontSize: 32,
                  lineHeight: '48px',
                  fontVariantNumeric: 'tabular-nums',
                  bgcolor: view === 'minutes' ? 'action.selected' : 'transparent',
                  color: view === 'minutes' ? 'primary.main' : 'text.secondary',
                }}
              >
                {draft?.format('mm') ?? '--'}
              </ButtonBase>
            </Box>
          </Box>
          <StaticTimePicker
            key={anchor ? 'open' : 'closed'}
            value={draft}
            onChange={setDraft}
            onAccept={(next, context) => {
              if (next?.isValid() && !context.validationError) {
                select(next.format('HH:mm'))
                setAnchor(null)
              }
            }}
            onCancel={() => setAnchor(null)}
            ampm={false}
            minutesStep={1}
            views={['hours', 'minutes']}
            view={view}
            onViewChange={(next) => {
              if (next === 'hours' || next === 'minutes') setView(next)
            }}
            viewRenderers={{ hours: renderClock, minutes: renderClock }}
            orientation="portrait"
            displayStaticWrapperAs="mobile"
            reduceAnimations={readThemeAppearance().reducedMotion}
            localeText={{ toolbarTitle: label }}
            slotProps={{ toolbar: { hidden: true }, actionBar: { actions: ['cancel', 'accept'] } }}
            sx={{
              minWidth: 0,
              width: '100%',
              '& .MuiTimeClock-root': { width: '100%', minWidth: 0, alignItems: 'center' },
              '& .MuiClock-root': { mx: 'auto', my: 2 },
              '& .MuiClockNumber-root': {
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                lineHeight: 1,
              },
              '& .MuiPickersActionBar-root': { px: 4, pb: 2 },
              '& .MuiPickersLayout-contentWrapper': { minWidth: 0 },
            }}
          />
        </LocalizationProvider>
      </Popover>
    </Box>
  )
}
