import { expect, test } from '@playwright/test';

test('선택한 테마가 이동·새로고침에 유지되고 글과 문의 입력도 함께 전환된다', async ({ page }) => {
  await page.emulateMedia({ colorScheme: 'light' });
  await page.goto('/');
  const root = page.locator('html');
  await expect(page.getByRole('button', { name: '라이트 모드', exact: true })).toHaveAttribute('aria-pressed', 'true');
  await page.getByRole('button', { name: '다크 모드', exact: true }).focus();
  await page.keyboard.press('Enter');
  await expect(root).toHaveAttribute('data-theme', 'dark');
  await expect(page.locator('body')).toHaveCSS('background-color', 'rgb(18, 18, 18)');
  await expect(page.getByRole('link', { name: '미리 보기', exact: true })).toHaveCSS('color', 'rgb(25, 25, 25)');
  await page.getByRole('button', { name: /^예시 글 읽기/ }).first().click();
  await expect(page.getByRole('dialog')).toHaveCSS('background-color', 'rgb(27, 27, 27)');
  await expect(page.getByRole('dialog')).toHaveCSS('color', 'rgb(242, 242, 242)');
  await page.keyboard.press('Escape');

  await page.getByRole('navigation', { name: '주 메뉴' }).getByRole('link', { name: '고객지원', exact: true }).click();
  await page.getByLabel('답변받을 이메일').fill('private@example.test');
  await page.getByLabel('문의 내용', { exact: false }).fill('테마를 바꿔도 유지할 문의');
  await expect(page.getByLabel('문의 내용', { exact: false })).toHaveCSS('background-color', 'rgb(27, 27, 27)');
  await page.getByRole('button', { name: '라이트 모드', exact: true }).click();
  await expect(page.getByLabel('문의 내용', { exact: false })).toHaveCSS('background-color', 'rgb(255, 255, 255)');
  await expect(page.getByLabel('문의 내용', { exact: false })).toHaveValue('테마를 바꿔도 유지할 문의');
  await page.getByRole('button', { name: '다크 모드', exact: true }).click();
  expect(await page.evaluate(() => Object.entries(localStorage))).toEqual([['kostolany-web-theme', 'dark']]);

  for (const label of ['개인정보 처리방침', '이용약관']) {
    await page.getByRole('navigation', { name: '하단 메뉴' }).getByRole('link', { name: label, exact: true }).click();
    await page.reload();
    await expect(root).toHaveAttribute('data-theme', 'dark');
    await expect(page.getByRole('button', { name: '다크 모드', exact: true })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.locator('body')).toHaveCSS('background-color', 'rgb(18, 18, 18)');
  }
  await page.emulateMedia({ media: 'print' });
  await expect(page.locator('body')).toHaveCSS('background-color', 'rgb(255, 255, 255)');
});

test('기기 테마를 따르다가 직접 선택하면 우선하며 다른 탭의 선택도 반영한다', async ({ page, context }) => {
  await page.emulateMedia({ colorScheme: 'dark' });
  await page.goto('/');
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
  expect(await page.evaluate(() => localStorage.length)).toBe(0);
  await page.emulateMedia({ colorScheme: 'light' });
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'light');
  await page.getByRole('button', { name: '다크 모드', exact: true }).click();
  await page.emulateMedia({ colorScheme: 'dark' });
  await page.emulateMedia({ colorScheme: 'light' });
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
  const otherTab = await context.newPage();
  await otherTab.emulateMedia({ colorScheme: 'light' });
  await otherTab.goto('/');
  await expect(otherTab.locator('html')).toHaveAttribute('data-theme', 'dark');
  await otherTab.getByRole('button', { name: '라이트 모드', exact: true }).click();
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'light');
  await otherTab.close();
});

test('저장소가 막혀도 테마를 선택하고 좁은 화면에서 모든 페이지를 이용할 수 있다', async ({ page }) => {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.addInitScript(() => {
    Object.defineProperty(window, 'localStorage', { get() { throw new Error('저장소 차단'); } });
  });
  await page.emulateMedia({ colorScheme: 'dark' });
  await page.setViewportSize({ width: 320, height: 740 });
  for (const route of ['/', '/contents', '/launch', '/support', '/privacy', '/terms', '/missing']) {
    await page.goto(route);
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
    await page.addStyleTag({ content: 'body { zoom: 1.25; }' });
    await page.getByRole('button', { name: '라이트 모드', exact: true }).click();
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'light');
    await page.getByRole('button', { name: '다크 모드', exact: true }).click();
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  }
  expect(errors).toEqual([]);
});
