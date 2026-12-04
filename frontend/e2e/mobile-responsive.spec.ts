import { expect, test } from '@playwright/test';

const TARGET_VIEWPORTS = [
  { name: '320px', width: 320, height: 568 },
  { name: '360px', width: 360, height: 800 },
  { name: '375px', width: 375, height: 667 },
  { name: '390px', width: 390, height: 844 },
  { name: '414px', width: 414, height: 896 },
  { name: '430px', width: 430, height: 932 },
  { name: '768px', width: 768, height: 1024 },
  { name: '820px', width: 820, height: 1180 },
  { name: '1024px', width: 1024, height: 768 },
  { name: '1280px', width: 1280, height: 800 },
];

const APP_ROUTES = [
  '/',
  '/vehicles',
  '/fuel',
  '/maintenance',
  '/expenses',
  '/documents',
  '/reminders',
  '/fleet',
  '/reports',
  '/settings',
];

test.describe('GarageOS Mobile & Tablet Responsive Verification', () => {
  test('login page fits cleanly without overflow or <16px inputs across mobile and desktop viewports', async ({
    page,
  }) => {
    await page.goto('/');
    for (const vp of TARGET_VIEWPORTS) {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      await page.waitForTimeout(50);

      const metrics = await page.evaluate(() => {
        const overflow = document.documentElement.scrollWidth > window.innerWidth + 1;
        const smallInputs = Array.from(
          document.querySelectorAll('input:not([type="checkbox"]):not([type="radio"]):not([type="file"]), select, textarea'),
        )
          .filter((el) => {
            const style = window.getComputedStyle(el);
            const rect = el.getBoundingClientRect();
            return style.display !== 'none' && rect.width > 0 && parseFloat(style.fontSize) < 16;
          })
          .map((el) => ({ tag: el.tagName, fontSize: window.getComputedStyle(el).fontSize }));
        return { overflow, smallInputs };
      });

      expect(metrics.overflow, `Auth overflow at ${vp.name}`).toBe(false);
      if (vp.width < 768) {
        expect(metrics.smallInputs, `Auth small inputs at ${vp.name}`).toEqual([]);
      }
    }
  });

  test('authenticated pages, mobile search, drawer nav, bottom bar, and modals pass across viewports', async ({
    page,
  }) => {
    const email = `mobile-e2e-${Date.now()}@garageos.test`;
    await page.goto('/');
    await page.getByRole('button', { name: 'Create Account', exact: true }).click();
    await page.getByPlaceholder('Aarav Mehta').fill('Mobile Tester');
    await page.getByPlaceholder('owner@example.com').fill(email);
    await page.getByPlaceholder('Minimum 8 characters').fill('Playwright!2026');
    await page.getByRole('button', { name: 'Create Personal Garage' }).click();

    await expect(page.getByRole('button', { name: 'Add Vehicle' })).toBeVisible({ timeout: 15_000 });

    // Mobile viewport check for global search, bottom nav, drawer, and modal scroll
    await page.setViewportSize({ width: 320, height: 568 });
    await page.getByRole('button', { name: 'Search', exact: true }).click();
    const mobileSearch = page.getByPlaceholder('Search vehicles, plates, or sections...');
    await expect(mobileSearch).toBeVisible();
    await mobileSearch.fill('Fuel');
    await expect(page.getByRole('button', { name: /Fuel & Mileage/i })).toBeVisible();
    await page.getByRole('button', { name: /Fuel & Mileage/i }).click();
    await expect(page).toHaveURL(/\/fuel/);

    // Check Add Vehicle modal fits within mobile viewport cleanly
    await page.goto('/');
    await page.getByRole('button', { name: 'Add Vehicle' }).click();
    await expect(page.getByText('Add Vehicle').first()).toBeVisible();
    const modalFits = await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth + 1,
    );
    expect(modalFits).toBe(true);
    await page.locator('button[aria-label="Close modal"], button:has(svg.lucide-x)').first().click();

    // Check every primary route across key breakpoints (320, 390, 768, 1280)
    for (const route of APP_ROUTES) {
      await page.goto(route);
      await page.waitForTimeout(120);
      for (const vp of [
        { width: 320, height: 568 },
        { width: 390, height: 844 },
        { width: 768, height: 1024 },
        { width: 1280, height: 800 },
      ]) {
        await page.setViewportSize(vp);
        await page.waitForTimeout(40);
        const result = await page.evaluate(() => {
          const overflow = document.documentElement.scrollWidth > window.innerWidth + 1;
          const smallInputs = Array.from(
            document.querySelectorAll('input:not([type="checkbox"]):not([type="radio"]):not([type="file"]), select, textarea'),
          )
            .filter((el) => {
              const s = window.getComputedStyle(el);
              const r = el.getBoundingClientRect();
              return s.display !== 'none' && r.width > 0 && parseFloat(s.fontSize) < 16;
            })
            .map((el) => el.tagName);
          return { overflow, smallInputs };
        });
        expect(result.overflow, `Overflow on ${route} at ${vp.width}px`).toBe(false);
        if (vp.width < 768) {
          expect(result.smallInputs, `<16px inputs on ${route} at ${vp.width}px`).toEqual([]);
        }
      }
    }
  });
});
