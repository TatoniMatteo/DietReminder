import { useId, type ReactNode } from 'react'
import {
  Button as MuiButton,
  IconButton as MuiIconButton,
  TextField as MuiTextField,
  Checkbox as MuiCheckbox,
  Chip as MuiChip,
  FormControlLabel,
  ToggleButton,
  ToggleButtonGroup,
  Tabs as MuiTabs,
  Tab,
  Box,
  type ButtonProps as MuiButtonProps,
  type IconButtonProps as MuiIconButtonProps,
  type TextFieldProps as MuiTextFieldProps,
  type CheckboxProps,
} from '@mui/material'
import { Check, Minus, Square, LoaderCircle } from 'lucide-react'

export type ButtonProps = Omit<MuiButtonProps, 'variant' | 'color' | 'loading'> & {
  variant?: 'primary' | 'tonal' | 'outlined' | 'text' | 'danger'
  busy?: boolean
}

/** MUI keeps the content in place while loading and disables the native submit button. */
export function Button({
  variant = 'primary',
  busy = false,
  type = 'button',
  sx,
  ...props
}: ButtonProps) {
  return (
    <MuiButton
      {...props}
      type={type}
      loading={busy}
      loadingIndicator={<LoaderCircle size={20} className="spin" aria-hidden="true" />}
      aria-busy={busy || undefined}
      variant={variant === 'outlined' || variant === 'text' ? variant : 'contained'}
      color={variant === 'danger' ? 'error' : 'primary'}
      sx={[
        ...(busy
          ? [
              {
                opacity: 1,
                '& .MuiButton-loadingIndicator': {
                  color: variant === 'danger' ? 'error.main' : 'primary.main',
                },
              },
            ]
          : []),
        ...(variant === 'tonal'
          ? [
              {
                backgroundColor: 'var(--primary-container)',
                color: 'var(--on-primary-container)',
                '&:hover': {
                  backgroundColor: 'var(--primary-container)',
                  filter: 'brightness(0.95)',
                },
              },
            ]
          : []),
        ...(Array.isArray(sx) ? sx : sx ? [sx] : []),
      ]}
    />
  )
}

export type IconButtonProps = Omit<MuiIconButtonProps, 'aria-label' | 'children'> & {
  label: string
  children: ReactNode
}
export function IconButton({ label, children, ...props }: IconButtonProps) {
  return (
    <MuiIconButton {...props} aria-label={label}>
      <span aria-hidden="true" style={{ display: 'flex' }}>
        {children}
      </span>
    </MuiIconButton>
  )
}

export type TextFieldProps = Omit<MuiTextFieldProps, 'label' | 'select'> & { label: string }
export function TextField({ id, label, ...props }: TextFieldProps) {
  const generated = useId()
  return <MuiTextField {...props} id={id ?? generated} label={label} />
}

export function Checkbox({
  label,
  ...props
}: Omit<CheckboxProps, 'icon' | 'checkedIcon' | 'indeterminateIcon'> & { label: string }) {
  return (
    <FormControlLabel
      sx={{ m: 0, flexDirection: 'row', gap: 0 }}
      label={label}
      control={
        <MuiCheckbox
          {...props}
          icon={<Square size={24} aria-hidden="true" />}
          checkedIcon={<Check size={24} aria-hidden="true" />}
          indeterminateIcon={<Minus size={24} aria-hidden="true" />}
        />
      }
    />
  )
}

export { Switch } from './Switch'

export type ChipProps = { label: string; disabled?: boolean } & (
  | { kind: 'status'; selected?: never; onChange?: never }
  | { kind: 'selection'; selected: boolean; onChange: (selected: boolean) => void }
)
export function Chip(props: ChipProps) {
  return (
    <MuiChip
      label={props.label}
      disabled={props.disabled}
      color={props.kind === 'selection' && props.selected ? 'primary' : 'default'}
      onClick={props.kind === 'selection' ? () => props.onChange(!props.selected) : undefined}
      aria-pressed={props.kind === 'selection' ? props.selected : undefined}
      sx={{
        minHeight: props.kind === 'selection' ? 48 : undefined,
        height: 'auto',
        '& .MuiChip-label': { whiteSpace: 'normal', py: 2 },
      }}
    />
  )
}

export type Choice = { value: string; label: string; disabled?: boolean }
export function Segmented({
  label,
  value,
  options,
  onChange,
  disabled = false,
}: {
  label: string
  value: string
  options: Choice[]
  onChange: (value: string) => void
  disabled?: boolean
}) {
  return (
    <ToggleButtonGroup
      exclusive
      value={value}
      aria-label={label}
      disabled={disabled}
      onChange={(_, next: string | null) => {
        if (next !== null) onChange(next)
      }}
      sx={{ flexWrap: 'wrap' }}
    >
      {options.map((option) => (
        <ToggleButton
          key={option.value}
          value={option.value}
          disabled={disabled || option.disabled}
          sx={{ minHeight: 48, textTransform: 'none' }}
        >
          {option.label}
        </ToggleButton>
      ))}
    </ToggleButtonGroup>
  )
}

export function Tabs({
  label,
  value,
  options,
  onChange,
}: {
  label: string
  value: string
  options: (Choice & { content: ReactNode })[]
  onChange: (value: string) => void
}) {
  const id = useId()
  return (
    <Box sx={{ minWidth: 0 }}>
      <MuiTabs
        value={value}
        aria-label={label}
        onChange={(_, next: string) => onChange(next)}
        variant="scrollable"
        scrollButtons={false}
      >
        {options.map((option, index) => (
          <Tab
            key={option.value}
            value={option.value}
            label={option.label}
            disabled={option.disabled}
            id={`${id}-tab-${index}`}
            aria-controls={`${id}-panel-${index}`}
            sx={{ minHeight: 48, textTransform: 'none' }}
          />
        ))}
      </MuiTabs>
      {options.map((option, index) => (
        <Box
          key={option.value}
          role="tabpanel"
          hidden={value !== option.value}
          id={`${id}-panel-${index}`}
          aria-labelledby={`${id}-tab-${index}`}
          tabIndex={0}
          sx={{ py: 4 }}
        >
          {option.content}
        </Box>
      ))}
    </Box>
  )
}
