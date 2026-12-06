import { createElement, useEffect, useState, type PropsWithChildren } from 'react'
import { createTheme, ThemeProvider } from '@mui/material/styles'
import { readThemeAppearance } from '../lib/appearance'

export function createAppTheme() {
  const { mode, compact, reducedMotion, color } = readThemeAppearance()
  const focus = { outline: `2px solid ${color('primary')}`, outlineOffset: 2 }
  return createTheme({
    palette: {
      mode,
      primary: { main: color('primary'), contrastText: color('on-primary') },
      secondary: { main: color('secondary') },
      info: { main: color('secondary') },
      success: { main: color('primary'), contrastText: color('on-primary') },
      warning: { main: color('accent'), contrastText: '#1F2937' },
      error: { main: color('danger') },
      background: { default: color('bg'), paper: color('surface') },
      text: { primary: color('text'), secondary: color('muted') },
      divider: color('line'),
    },
    spacing: 4,
    shape: { borderRadius: 12 },
    breakpoints: { values: { xs: 0, sm: 600, md: 900, lg: 1200, xl: 1536 } },
    typography: {
      fontFamily: 'Roboto, system-ui, sans-serif',
      h1: {
        fontSize: '2rem',
        lineHeight: 1.25,
        fontWeight: 700,
        '@media (max-width:599px)': { fontSize: '1.5rem', lineHeight: 4 / 3 },
      },
      h2: { fontSize: '1.5rem', lineHeight: 4 / 3, fontWeight: 600 },
      h3: { fontSize: '1.25rem', lineHeight: 1.4, fontWeight: 600 },
      body1: { fontSize: '1rem', lineHeight: 1.5 },
      body2: { fontSize: '0.875rem', lineHeight: 10 / 7 },
      button: { fontSize: '0.875rem', lineHeight: 10 / 7, fontWeight: 500, textTransform: 'none' },
      caption: { fontSize: '0.75rem', lineHeight: 4 / 3 },
    },
    transitions: {
      duration: {
        shortest: reducedMotion ? 0 : 160,
        shorter: reducedMotion ? 0 : 160,
        short: reducedMotion ? 0 : 160,
        standard: reducedMotion ? 0 : 240,
        complex: reducedMotion ? 0 : 240,
        enteringScreen: reducedMotion ? 0 : 240,
        leavingScreen: reducedMotion ? 0 : 160,
      },
    },
    components: {
      MuiButtonBase: { styleOverrides: { root: { '&.Mui-focusVisible': focus } } },
      MuiButton: {
        defaultProps: { disableElevation: true },
        styleOverrides: { root: { minHeight: 48, borderRadius: 12 } },
      },
      MuiIconButton: {
        styleOverrides: { root: { width: 48, height: 48, '& svg': { fontSize: 24 } } },
      },
      MuiTextField: { defaultProps: { variant: 'outlined', size: compact ? 'small' : 'medium' } },
      MuiOutlinedInput: { styleOverrides: { root: { minHeight: compact ? 48 : 56 } } },
      MuiCard: {
        defaultProps: { variant: 'outlined' },
        styleOverrides: {
          root: { borderRadius: 16, boxShadow: 'none', padding: compact ? 12 : 16 },
        },
      },
      MuiDialog: { styleOverrides: { paper: { borderRadius: 24, backgroundImage: 'none' } } },
      // Floating labels extend above the input; preserve that room in every scrolling dialog.
      MuiDialogContent: { styleOverrides: { root: { '&&': { paddingTop: 12 } } } },
      MuiChip: { styleOverrides: { root: { borderRadius: 999 } } },
      MuiCheckbox: { styleOverrides: { root: { minWidth: 48, minHeight: 48 } } },
      MuiSwitch: { styleOverrides: { root: { minWidth: 48, minHeight: 48 } } },
      MuiSnackbar: { defaultProps: { anchorOrigin: { vertical: 'bottom', horizontal: 'center' } } },
    },
  })
}

export function AppThemeProvider({ children }: PropsWithChildren) {
  const [theme, setTheme] = useState(createAppTheme)
  useEffect(() => {
    const update = () => setTheme(createAppTheme())
    const motion = matchMedia('(prefers-reduced-motion: reduce)')
    window.addEventListener('appearance-changed', update)
    motion.addEventListener('change', update)
    update()
    return () => {
      window.removeEventListener('appearance-changed', update)
      motion.removeEventListener('change', update)
    }
  }, [])
  return createElement(ThemeProvider, { theme, children })
}
