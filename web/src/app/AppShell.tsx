import { useEffect, useState, type ReactNode } from 'react'
import { Box, ButtonBase, Link, Menu, MenuItem } from '@mui/material'
import {
  LogOut,
  ChevronUp,
  PanelLeftClose,
  PanelLeftOpen,
  ShieldCheck,
  CalendarDays,
  Leaf,
  Settings2,
  ShoppingBasket,
  type LucideIcon,
} from 'lucide-react'
import { IconButton } from '../components/ui'
import { SyncStatus, type SyncState } from './SyncStatus'
import { t, localizedArray } from '../lib/i18n'

export const shellRoutes = localizedArray([
  {
    id: 'week',
    get label() {
      return t('La settimana')
    },
    icon: CalendarDays,
  },
  {
    id: 'diets',
    get label() {
      return t('I miei piani')
    },
    icon: Leaf,
  },
  {
    id: 'shopping',
    get label() {
      return t('La spesa')
    },
    icon: ShoppingBasket,
  },
  {
    id: 'settings',
    get label() {
      return t('Impostazioni')
    },
    icon: Settings2,
  },
])
type ShellRoute = { id: string; label: string; icon: LucideIcon }

export function NavigationItem({
  id,
  label,
  icon: Icon,
  selected,
}: ShellRoute & { selected: boolean }) {
  return (
    <Link
      href={`#${id}`}
      underline="none"
      className={selected ? 'active' : ''}
      aria-current={selected ? 'page' : undefined}
      aria-label={label}
      title={label}
    >
      <Icon size={24} aria-hidden="true" />
      <span>{label}</span>
    </Link>
  )
}

export function PageLayout({ children }: { children: ReactNode }) {
  return (
    <main id="main" className="main-content" tabIndex={-1}>
      {children}
      <footer className="page-footer">
        <span>Diet Reminder</span>
        <span>{t('Un po’ più di equilibrio, ogni giorno.')}</span>
      </footer>
    </main>
  )
}

/** Presentational shell: routing, authorization and network actions stay in the container. */
export function AppShell({
  routes,
  route,
  label,
  username,
  admin,
  sync,
  onRefresh,
  onLogout,
  children,
}: {
  routes: ShellRoute[]
  route: string
  label: string
  username: string
  admin: boolean
  sync: SyncState
  onRefresh: () => void
  onLogout: () => void
  children: ReactNode
}) {
  const [collapsed, setCollapsed] = useState(false)
  const [profileAnchor, setProfileAnchor] = useState<HTMLElement | null>(null)
  useEffect(() => {
    document.getElementById('main')?.scrollTo({ top: 0 })
  }, [route])
  return (
    <Box className={`app-shell responsive-shell ${collapsed ? 'sidebar-collapsed' : ''}`}>
      <aside className="sidebar">
        <a className="brand" href="#week" aria-label="Diet Reminder">
          <span className="brand-icon">
            <span className="brand-logo" aria-hidden="true" />
          </span>
          <span className="brand-name">Diet Reminder</span>
        </a>
        <nav aria-label={t('Navigazione principale')}>
          {routes.map((item) => (
            <NavigationItem key={item.id} {...item} selected={route === item.id} />
          ))}
        </nav>
        {admin && (
          <nav className="shell-admin-nav" aria-label={t('Amministrazione')}>
            <NavigationItem
              id="admin"
              label={t('Amministrazione')}
              icon={ShieldCheck}
              selected={route === 'admin'}
            />
          </nav>
        )}
        <div className="sidebar-bottom">
          <ButtonBase
            className="sidebar-profile sidebar-profile-trigger"
            aria-label={`${t('Profilo')}: ${username}`}
            title={username}
            aria-haspopup="menu"
            aria-expanded={!!profileAnchor}
            onClick={(event) => setProfileAnchor(event.currentTarget)}
          >
            <span className="avatar" aria-hidden="true">
              {username.slice(0, 1).toUpperCase()}
            </span>
            <span className="profile-identity">
              <strong>{username}</strong>
              <small>{admin ? t('Amministratore') : t('Il tuo spazio personale')}</small>
            </span>
            <ChevronUp className="profile-chevron" size={18} aria-hidden="true" />
            <span className="profile-caption">{t('Profilo')}</span>
          </ButtonBase>
        </div>
      </aside>
      <Menu
        anchorEl={profileAnchor}
        open={!!profileAnchor}
        onClose={() => setProfileAnchor(null)}
        anchorOrigin={{ vertical: 'top', horizontal: 'right' }}
        transformOrigin={{ vertical: 'bottom', horizontal: 'right' }}
      >
        <MenuItem component="a" href="#settings" onClick={() => setProfileAnchor(null)}>
          <Settings2 size={18} aria-hidden="true" />
          &nbsp;{t('Impostazioni')}
        </MenuItem>
        {admin && (
          <MenuItem component="a" href="#admin" onClick={() => setProfileAnchor(null)}>
            <ShieldCheck size={18} aria-hidden="true" />
            &nbsp;{t('Amministrazione')}
          </MenuItem>
        )}
        <MenuItem
          onClick={() => {
            setProfileAnchor(null)
            onLogout()
          }}
        >
          <LogOut size={18} aria-hidden="true" />
          &nbsp;{t('Esci dall’account')}
        </MenuItem>
      </Menu>
      <div className="main-column">
        <header className="topbar">
          <div className="breadcrumb">
            <IconButton
              className="sidebar-toggle"
              label={collapsed ? t('Espandi menu') : t('Riduci menu')}
              onClick={() => setCollapsed(!collapsed)}
            >
              {collapsed ? <PanelLeftOpen size={24} /> : <PanelLeftClose size={24} />}
            </IconButton>
            <strong>{label}</strong>
          </div>
          <div className="topbar-right">
            <SyncStatus {...sync} onRefresh={onRefresh} />
          </div>
        </header>
        <PageLayout>{children}</PageLayout>
      </div>
    </Box>
  )
}
