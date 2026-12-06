import { expect, type Page } from '@playwright/test'

export async function selectTime(page: Page, label: string, value: string) {
  const [hours, minutes] = value.split(':').map(Number)
  await page.getByRole('button', { name: new RegExp(`^${label}:`) }).click()
  const picker = page.getByRole('dialog', { name: label, exact: true })
  await picker.getByRole('button', { name: /^Ore:/ }).click()
  // MUI's interaction mask receives clicks at the rendered clock-number coordinates.
  await picker
    .getByRole('option', { name: `${hours} ${hours === 1 ? 'ora' : 'ore'}`, exact: true })
    .click({ force: true })
  await picker
    .getByRole('option', { name: `${minutes} ${minutes === 1 ? 'minuto' : 'minuti'}`, exact: true })
    .click({ force: true })
  await picker.getByRole('button', { name: 'OK', exact: true }).click()
  await expect(picker).toHaveCount(0)
  await expect(page.getByRole('button', { name: `${label}: ${value}`, exact: true })).toBeVisible()
}
