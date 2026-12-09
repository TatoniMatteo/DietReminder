import {
  test,
  expect,
  createPlan,
  workspace,
  secondaryContextOptions,
  login,
} from './helpers/integration'

test('general meal window persists across plans and sessions', async ({
  signedIn: page,
  user,
  browser,
}) => {
  await createPlan(page, 'Primo piano')
  await page.getByRole('link', { name: 'Impostazioni', exact: true }).click()
  const settings = page.locator('#settings-general')
  await settings.getByRole('button', { name: 'Modifica', exact: true }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByLabel('Minuti', { exact: true }).fill('0')
  await expect(dialog.getByRole('button', { name: 'Salva', exact: true })).toBeDisabled()
  await dialog.getByLabel('Minuti', { exact: true }).fill('1441')
  await expect(dialog.getByRole('button', { name: 'Salva', exact: true })).toBeDisabled()
  await dialog.getByLabel('Minuti', { exact: true }).fill('45')
  await dialog.getByRole('button', { name: 'Salva', exact: true }).click()
  await expect(dialog).toHaveCount(0)
  expect((await workspace(page.request)).snapshot.mealVisibilityWindowMinutes).toBe(45)
  await settings.getByRole('button', { name: 'Modifica', exact: true }).click()
  await dialog.getByLabel('Minuti', { exact: true }).fill('120')
  await dialog.getByRole('button', { name: 'Annulla', exact: true }).click()
  await createPlan(page, 'Secondo piano')
  expect((await workspace(page.request)).snapshot.mealVisibilityWindowMinutes).toBe(45)
  const context = await browser.newContext({
    baseURL: new URL(page.url()).origin,
    ...secondaryContextOptions(),
  })
  try {
    const other = await context.newPage()
    await login(other, user)
    await other.getByRole('link', { name: 'Impostazioni', exact: true }).click()
    await expect(other.locator('#settings-general')).toContainText('45 min')
  } finally {
    await context.close()
  }
})
