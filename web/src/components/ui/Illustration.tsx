import { Box } from '@mui/material'

export const illustrationNames = [
  'auth-welcome',
  'empty-week',
  'empty-meal',
  'empty-plans',
  'empty-shopping',
  'empty-ingredients',
  'enrollment',
  'offline',
  'backup',
  'update',
] as const
export type IllustrationName = (typeof illustrationNames)[number]

// These are trusted, bundled project assets; the original SVG files stay unchanged.
const sources = import.meta.glob('../../../public/illustrations/*.svg', {
  eager: true,
  query: '?raw',
  import: 'default',
}) as Record<string, string>
const colors: Record<string, string> = {
  '#DCEEDB': 'color-mix(in srgb, var(--primary) 16%, var(--surface))',
  '#E5F1E1': 'color-mix(in srgb, var(--primary) 10%, var(--surface))',
  '#82AD78': 'color-mix(in srgb, var(--primary) 65%, var(--surface))',
  '#9BB9A0': 'color-mix(in srgb, var(--primary) 42%, var(--surface))',
  '#FFFFFF': 'var(--surface-high)',
  '#2E7D32': 'var(--primary)',
  '#245C28': 'var(--primary)',
  '#00695C': 'var(--secondary)',
  '#FFB300': 'var(--accent)',
  '#E58254': 'var(--accent)',
  '#F4D59A': 'color-mix(in srgb, var(--accent) 45%, var(--surface))',
  '#A87536': 'color-mix(in srgb, var(--accent) 70%, var(--text))',
}
const artwork = Object.fromEntries(
  illustrationNames.map((name) => [
    name,
    sources[`../../../public/illustrations/${name}.svg`].replace(
      /#[\da-f]{6}/gi,
      (color) => colors[color.toUpperCase()] ?? color,
    ),
  ]),
)

/** Inline decorative artwork inherits live theme colors without altering its geometry. */
export function Illustration({ name }: { name: IllustrationName }) {
  return (
    <Box
      component="span"
      aria-hidden="true"
      sx={{
        width: 160,
        maxWidth: '100%',
        aspectRatio: '4 / 3',
        display: 'block',
        flexShrink: 0,
        '& svg': { display: 'block', width: '100%', height: 'auto', aspectRatio: '4 / 3' },
      }}
      dangerouslySetInnerHTML={{ __html: artwork[name] }}
    />
  )
}
