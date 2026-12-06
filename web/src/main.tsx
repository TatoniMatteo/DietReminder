import { StrictMode, type ReactNode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './app/App'
import { AppThemeProvider } from './theme'
import './styles/theme.css'
import './styles/app.css'

const root = createRoot(document.getElementById('root')!)
function render(content: ReactNode) {
  root.render(
    <StrictMode>
      <AppThemeProvider>{content}</AppThemeProvider>
    </StrictMode>,
  )
}

if (import.meta.env.DEV && window.location.pathname === '/__dev/primitives') {
  void import('./components/ui/PrimitiveCatalog').then(({ default: Catalog }) =>
    render(<Catalog />),
  )
} else if (import.meta.env.DEV && window.location.pathname === '/__dev/shell') {
  void import('./components/ui/ShellCatalog').then(({ default: Catalog }) => render(<Catalog />))
} else if (import.meta.env.DEV && window.location.pathname === '/__dev/meal-editor') {
  void import('./components/ui/MealEditorCatalog').then(({ default: Catalog }) =>
    render(<Catalog />),
  )
} else {
  render(<App />)
}
