import { expect, test } from '@playwright/test';

test('Kor와 Eng만 제공하며 영문 페이지·예시 글·테마를 이동과 새로고침에 유지한다', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('button', { name: '한국어', exact: true })).toHaveAttribute('aria-pressed', 'true');
  await page.getByRole('button', { name: 'English', exact: true }).focus();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('group', { name: 'Language', exact: true }).getByRole('button')).toHaveCount(2);
  await expect(page.locator('html')).toHaveAttribute('lang', 'en');
  await expect(page).toHaveTitle('Kostolany · Economics, made simple');
  await expect(page.locator('meta[name="description"]')).toHaveAttribute('content', /Economics, made simple/);
  await expect(page.getByRole('button', { name: 'English', exact: true })).toBeFocused();
  await page.getByRole('button', { name: 'Dark mode', exact: true }).click();
  await page.getByRole('link', { name: 'Take a look', exact: true }).click();
  await expect(page.locator('#contents')).toBeFocused();
  for (const sample of await page.getByRole('button', { name: /^Read sample:/ }).all()) {
    await sample.click();
    await expect(page.getByRole('dialog')).toBeVisible();
    expect(await page.getByRole('dialog').innerText()).not.toMatch(/[가-힣]/);
    await page.getByRole('button', { name: 'Close', exact: true }).click();
    await expect(sample).toBeFocused();
  }
  for (const [route, title] of [['/contents', 'Contents'], ['/launch', 'Coming soon.'], ['/support', 'How can we help?'], ['/privacy', 'Privacy Policy'], ['/terms', 'Terms of Use'], ['/missing', 'Page not found.'], ['/', 'Economics,made simple.']]) {
    await page.goto(route ?? '/');
    await page.reload();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(title ?? '');
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
    await expect(page.getByRole('banner').getByRole('group')).toHaveCount(0);
    await expect(page.getByRole('contentinfo').getByRole('group', { name: 'Language', exact: true }).getByRole('button')).toHaveCount(2);
    await expect(page.getByRole('contentinfo').getByRole('group', { name: 'Appearance', exact: true }).getByRole('button')).toHaveCount(2);
    expect(await page.locator('body').innerText()).not.toMatch(/[가-힣]/);
  }
});

test('언어를 바꿔도 문의 입력·오류·문서 위치를 보존하고 다른 탭과 열린 글을 동기화한다', async ({ page, context }) => {
  await page.goto('/support');
  await page.getByLabel('답변받을 이메일').fill('wrong-address');
  await page.getByLabel('문의 내용', { exact: false }).fill('Keep this text 그대로');
  await page.getByRole('button', { name: '내용 복사', exact: true }).click();
  await page.getByRole('button', { name: 'English', exact: true }).click();
  await expect(page.getByText('Enter a valid email address so we can reply.')).toBeVisible();
  await expect(page.getByLabel('Your reply email')).toHaveValue('wrong-address');
  await expect(page.getByLabel('Message', { exact: false })).toHaveValue('Keep this text 그대로');
  await page.getByLabel('Your reply email').fill('private@example.test');
  await page.evaluate(() => Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: () => Promise.reject(new Error('blocked')) } }));
  await page.getByRole('button', { name: 'Copy message', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Could not copy. Select and copy your message manually.');
  await page.getByRole('button', { name: '한국어', exact: true }).click();
  await expect(page.getByRole('status')).toContainText('복사하지 못했습니다.');
  await expect(page.getByLabel('문의 내용', { exact: false })).toHaveValue('Keep this text 그대로');
  expect(await page.evaluate(() => Object.entries(localStorage))).toEqual([['kostolany-web-language', 'ko']]);

  await page.goto('/privacy#privacy-retention');
  await page.getByRole('button', { name: 'English', exact: true }).click();
  await expect(page).toHaveURL(/#privacy-retention$/);
  await expect(page.locator('#privacy-retention h2')).toHaveText('Retention and deletion');
  await page.goto('/');
  await page.getByRole('button', { name: /^Read sample:/ }).first().click();
  const otherTab = await context.newPage();
  await otherTab.goto('/');
  await otherTab.getByRole('button', { name: '한국어', exact: true }).click();
  await expect(page.locator('html')).toHaveAttribute('lang', 'ko');
  await expect(page.getByRole('dialog')).toBeVisible();
  await expect(page.getByRole('dialog').getByRole('heading')).toHaveText('금리가 바뀌면, 누구의 일상이 달라질까.');
  await page.getByRole('button', { name: '닫기', exact: true }).click();
  await otherTab.close();
});

test('저장소가 차단되어도 영문 전환과 320px 확대 화면을 사용할 수 있다', async ({ page }) => {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.addInitScript(() => Object.defineProperty(window, 'localStorage', { get() { throw new Error('blocked'); } }));
  await page.setViewportSize({ width: 320, height: 740 });
  for (const route of ['/', '/contents', '/launch', '/support', '/privacy', '/terms', '/missing']) {
    await page.goto(route);
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await page.getByRole('button', { name: 'Dark mode', exact: true }).click();
    await page.addStyleTag({ content: 'body { zoom: 1.25; }' });
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('button', { name: '한국어', exact: true })).toBeVisible();
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
  }
  expect(errors).toEqual([]);
});
