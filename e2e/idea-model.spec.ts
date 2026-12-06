import { expect, test } from '@playwright/test';
import { openFounder, signIn } from './support';

test('feature: idea-model', async ({ browser }) => {
  const { page, close } = await openFounder(browser);
  await signIn(page, 'ada@example.com');
  await page.goto('/dashboard');
  await expect(
    page.getByRole('heading', { name: 'What should we build from the questionnaires?' }),
  ).toBeVisible();

  const model = page.getByRole('button', { name: /^Model / });
  await expect(model).toHaveAccessibleName('Model GPT-6.2 Astra');
  await page.getByLabel('Steer').fill('hey test');
  await page.getByRole('button', { name: 'Send' }).click();

  const readings = page.getByRole('article');
  await expect(readings).toHaveCount(1);
  await expect(readings.nth(0).getByText('Model GPT-6.2 Astra', { exact: true })).toBeVisible();
  await expect(readings.nth(0).getByRole('heading', { name: 'Grades' })).toBeVisible();
  await expect(
    readings.nth(0).getByRole('heading', { name: 'This reading is not proof that a customer' }),
  ).toBeVisible();
  await expect(readings.nth(0).getByText('Has not said he wants this.')).toHaveCount(3);
  await expect(readings.nth(0).getByText('No customer has asked for it yet.')).toBeVisible();
  await expect(page.getByRole('progressbar')).toHaveCount(0);

  await model.click();
  await page.getByRole('option', { name: 'GPT-6.2 Sol', exact: true }).click();
  await expect(model).toHaveAccessibleName('Model GPT-6.2 Sol');
  await page.getByLabel('Steer').fill('testing again');
  await page.getByRole('button', { name: 'Send' }).click();
  await expect(readings).toHaveCount(2);
  await expect(readings.nth(0).getByText('Model GPT-6.2 Astra', { exact: true })).toBeVisible();
  await expect(readings.nth(1).getByText('Model GPT-6.2 Sol', { exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: 'hey test', exact: true })).toHaveCount(1);

  await page.getByRole('button', { name: 'New chat' }).click();
  await expect(
    page.getByRole('heading', { name: 'What should we build from the questionnaires?' }),
  ).toBeVisible();
  await page.getByRole('button', { name: 'hey test', exact: true }).click();
  await expect(readings.nth(0).getByText('Model GPT-6.2 Astra', { exact: true })).toBeVisible();
  await expect(readings.nth(1).getByText('Model GPT-6.2 Sol', { exact: true })).toBeVisible();
  await expect(readings.nth(0).getByText('Has not said he wants this.')).toHaveCount(3);
  await expect(readings.nth(1).getByText('No customer has asked for it yet.')).toBeVisible();
  await close();
});
