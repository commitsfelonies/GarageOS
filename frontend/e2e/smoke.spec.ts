import { expect, test } from '@playwright/test';

test.describe('GarageOS Vice City E2E Smoke', () => {
  test('renders Vice City login with glowing GarageOS logo strictly above login card and all auth channels', async ({
    page,
  }) => {
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'GarageOS' })).toBeAttached();

    const logo = page.getByAltText('GarageOS Neon Emblem');
    const createAccountBtn = page.getByRole('button', { name: 'Create Account', exact: true });

    await expect(logo).toBeVisible();
    await expect(createAccountBtn).toBeVisible();
    await expect(page.getByRole('button', { name: 'Mobile OTP', exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Passkey', exact: true })).toBeVisible();

    const logoBox = await logo.boundingBox();
    const formBox = await createAccountBtn.boundingBox();
    expect(logoBox).not.toBeNull();
    expect(formBox).not.toBeNull();
    expect(logoBox!.y + logoBox!.height).toBeLessThan(formBox!.y);
  });

  test('registers user, renders Vice City dashboard, matches OEM catalogue & 3D fallback cleanly on desktop and mobile', async ({
    page,
  }) => {
    const email = `e2e-${Date.now()}@garageos.test`;
    await page.goto('/');
    await page.getByRole('button', { name: 'Create Account', exact: true }).click();
    await page.getByPlaceholder('Aarav Mehta').fill('Playwright Owner');
    await page.getByPlaceholder('owner@example.com').fill(email);
    await page.getByPlaceholder('Minimum 8 characters').fill('Playwright!2026');
    await page.getByRole('button', { name: 'Create Personal Garage' }).click();

    await expect(page.getByRole('button', { name: 'Add Vehicle' })).toBeVisible({ timeout: 15_000 });
    await expect(page.getByText('Fleet Overview')).toBeVisible();
    await expect(page.getByText('Maintenance Reminders')).toBeVisible();
    await expect(page.getByText('Quick Actions')).toBeVisible();

    await page.getByRole('button', { name: 'Add Vehicle' }).click();

    await page.getByPlaceholder('MH12AB1234').fill('mh 12 ab 9876');
    await page.getByRole('button', { name: 'Check State & RTO Prefix' }).click();
    await expect(page.getByText(/Maharashtra.*Pune RTO/).first()).toBeVisible();

    await page.getByPlaceholder('Search Nexon, Creta, Swift, XUV700, Atto 3...').fill('Nexon');
    await expect(page.getByText('Tata Motors Nexon').first()).toBeVisible();
    await page.getByText('Tata Motors Nexon').first().click();

    await page.getByRole('button', { name: 'Save Vehicle' }).click();
    await expect(page.getByText('MH12AB9876').first()).toBeVisible({ timeout: 10_000 });

    await page.getByText('MH12AB9876').first().click();
    await expect(page.getByText(/Primary Photograph Fallback/)).toBeVisible({ timeout: 10_000 });
    await page.getByRole('button', { name: '3D Silhouette (SUV)' }).click();
    await expect(page.getByText(/Generic Representation:/)).toBeVisible();

    await page.setViewportSize({ width: 390, height: 844 });
    const hasOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth + 1,
    );
    expect(hasOverflow).toBe(false);
  });
});
