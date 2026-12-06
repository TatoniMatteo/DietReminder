import { type Page } from '@playwright/test'

export async function itemAction(page: Page, item: string, action: 'organize' | 'remove') {
  const row = page
    .locator('.shopping-row')
    .filter({
      has: page.getByRole('checkbox', { name: new RegExp(`: ${item}(?:, .*)?$`) }),
    })
    .first()
  await row.getByRole('button', { name: /^Azioni per / }).click()
  await page
    .getByRole('menuitem', { name: action === 'organize' ? 'Organizza alimento' : /^Rimuovi / })
    .click()
}
