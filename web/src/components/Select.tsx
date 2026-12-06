import { Children, isValidElement, useEffect, useId, useRef, useState, type ReactNode } from 'react'
import {
  FormControl,
  FormHelperText,
  InputLabel,
  MenuItem,
  Select as MuiSelect,
} from '@mui/material'
import { ChevronDown } from 'lucide-react'

export type SelectProps = {
  children: ReactNode
  value?: string | number
  defaultValue?: string | number
  name?: string
  className?: string
  disabled?: boolean
  required?: boolean
  id?: string
  helperText?: ReactNode
  error?: boolean
  onValueChange?: (value: string) => void
} & ({ label: string; 'aria-label'?: string } | { label?: never; 'aria-label': string })

/** The native control retains FormData, validation and reset; MUI renders the themed menu. */
export function Select({
  children,
  label,
  'aria-label': ariaLabel,
  value,
  defaultValue,
  name,
  className,
  disabled,
  required,
  id,
  helperText,
  error,
  onValueChange,
}: SelectProps) {
  const generated = useId()
  const inputId = id ?? generated
  const helperId = helperText ? `${inputId}-helper` : undefined
  const nativeRef = useRef<HTMLSelectElement>(null)
  const displayRef = useRef<HTMLDivElement>(null)
  const [selection, setSelection] = useState(String(value ?? defaultValue ?? ''))
  const [fieldsetDisabled, setFieldsetDisabled] = useState(false)
  const options = Children.toArray(children).filter(
    isValidElement<{ value?: string | number; children?: ReactNode; disabled?: boolean }>,
  )
  useEffect(() => {
    const native = nativeRef.current!
    const sync = () => {
      setSelection(native.value)
      setFieldsetDisabled(native.matches(':disabled'))
    }
    sync()
    const reset = () => queueMicrotask(sync)
    const form = native.form
    form?.addEventListener('reset', reset)
    const observer = new MutationObserver(sync)
    let ancestor = native.parentElement
    while (ancestor) {
      if (ancestor.tagName === 'FIELDSET')
        observer.observe(ancestor, { attributes: true, attributeFilter: ['disabled'] })
      ancestor = ancestor.parentElement
    }
    return () => {
      form?.removeEventListener('reset', reset)
      observer.disconnect()
    }
  }, [value, defaultValue, disabled, children])
  return (
    <FormControl
      component="span"
      variant="standard"
      fullWidth
      disabled={disabled || fieldsetDisabled}
      error={error}
      required={required}
      className={`select ${className ?? ''}`}
      sx={{ minWidth: 0 }}
    >
      {label && (
        <InputLabel htmlFor={inputId} shrink sx={{ position: 'static', transform: 'none', mb: 2 }}>
          {label}
        </InputLabel>
      )}
      <select
        ref={nativeRef}
        name={name}
        value={value}
        defaultValue={defaultValue}
        disabled={disabled}
        required={required}
        tabIndex={-1}
        onChange={(event) => {
          setSelection(event.target.value)
          onValueChange?.(event.target.value)
        }}
        aria-hidden="true"
        onInvalid={(event) => {
          event.preventDefault()
          displayRef.current?.querySelector<HTMLElement>('[role="combobox"]')?.focus()
        }}
        style={{
          position: 'absolute',
          width: 1,
          height: 1,
          padding: 0,
          border: 0,
          margin: -1,
          overflow: 'hidden',
          clipPath: 'inset(50%)',
        }}
      >
        {children}
      </select>
      <MuiSelect
        ref={displayRef}
        id={inputId}
        value={value ?? selection}
        onChange={(event) => {
          const next = String(event.target.value)
          if (nativeRef.current) nativeRef.current.value = next
          setSelection(next)
          onValueChange?.(next)
        }}
        displayEmpty
        renderValue={(selected) => {
          const option = options.find(
            (option) =>
              String(option.props.value ?? option.props.children ?? '') === String(selected),
          )
          const text = option?.props.children ?? ''
          return (
            <span
              title={typeof text === 'string' ? text : undefined}
              style={{
                display: 'block',
                minWidth: 0,
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                whiteSpace: 'nowrap',
              }}
            >
              {text}
            </span>
          )
        }}
        disabled={disabled || fieldsetDisabled}
        variant="standard"
        disableUnderline
        IconComponent={ChevronDown}
        inputProps={{
          'aria-label': ariaLabel ?? label,
          'aria-describedby': helperId,
          'aria-invalid': error || undefined,
        }}
        MenuProps={{
          slotProps: {
            list: { sx: { p: 1 } },
            paper: {
              sx: {
                mt: 1,
                maxHeight: 320,
                borderRadius: '12px',
                border: '1px solid',
                borderColor: 'divider',
                backgroundImage: 'none',
              },
            },
          },
        }}
        sx={{
          border: '1px solid',
          borderColor: error ? 'error.main' : 'divider',
          borderRadius: '12px',
          minHeight: 'var(--field-height, 56px)',
          '& .MuiSelect-select': {
            display: 'flex',
            alignItems: 'center',
            boxSizing: 'border-box',
            py: 2,
            pl: 3,
            pr: '40px !important',
            minHeight: 0,
            whiteSpace: 'normal',
          },
          '& .MuiSelect-select:focus': { borderRadius: '12px', backgroundColor: 'transparent' },
          '& .MuiSelect-select:focus-visible': {
            outline: '2px solid',
            outlineColor: 'primary.main',
            outlineOffset: 2,
          },
          '& svg': { width: 24, height: 24, right: 8 },
        }}
      >
        {options.map((option, index) => (
          <MenuItem
            key={option.key ?? index}
            value={option.props.value ?? String(option.props.children ?? '')}
            disabled={option.props.disabled}
            sx={{ minHeight: '48px !important', borderRadius: '8px', px: 3, whiteSpace: 'normal' }}
          >
            {option.props.children}
          </MenuItem>
        ))}
      </MuiSelect>
      {helperText && (
        <FormHelperText component="span" id={helperId}>
          {helperText}
        </FormHelperText>
      )}
    </FormControl>
  )
}
