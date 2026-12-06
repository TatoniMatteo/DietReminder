export interface Appearance {
  theme: 'light' | 'dark' | 'system'
  compact: boolean
  colorMode: 'brand' | 'custom' | 'system'
  seed: string
  reducedMotion: boolean
  systemAccentAvailable: boolean
}
declare global {
  interface Window {
    DietReminderAppearance: {
      get: () => Appearance
      update: (patch: Partial<Omit<Appearance, 'systemAccentAvailable'>>) => boolean
    }
  }
}
export const appearance = window.DietReminderAppearance

/** Read effective tokens after the existing bootstrap has applied user preferences. */
export function readThemeAppearance() {
  const root = document.documentElement
  const styles = getComputedStyle(root)
  return {
    mode: root.dataset.theme === 'light' ? ('light' as const) : ('dark' as const),
    compact: root.dataset.compact === 'true',
    reducedMotion:
      root.dataset.motion === 'reduced' || matchMedia('(prefers-reduced-motion: reduce)').matches,
    color: (name: string) => styles.getPropertyValue(`--${name}`).trim(),
  }
}
