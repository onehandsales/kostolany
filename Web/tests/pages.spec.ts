import { expect, test } from '@playwright/test';

test('독립 페이지 직접 접속과 새로고침에서 본문이 보이고 가로 넘침이 없다', async ({ page }, testInfo) => {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  const pages = [
    { path: '/contents', title: '콘텐츠' },
    { path: '/launch', title: '곧 만나요.' },
    { path: '/support', title: '무엇을 도와드릴까요?' },
    { path: '/privacy', title: '개인정보 처리방침' },
    { path: '/terms', title: '이용약관' },
  ];
  for (const route of pages) {
    await page.goto(route.path);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(route.title);
    await page.reload();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(route.title);
    const menu = ['/privacy', '/terms'].includes(route.path) ? '하단 메뉴' : '주 메뉴';
    await expect(page.getByRole('navigation', { name: menu }).locator('[aria-current="page"]')).toHaveCount(1);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    await page.screenshot({ path: testInfo.outputPath(`${route.path.slice(1)}.png`), fullPage: true });
  }
  expect(errors).toEqual([]);
});

test('홈 이동, 문서 링크, 뒤로가기와 없는 주소의 복귀가 동작한다', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('경제,쉽게 읽다.');
  await page.getByRole('navigation', { name: '하단 메뉴' }).getByRole('link', { name: '개인정보 처리방침' }).click();
  await expect(page).toHaveTitle('개인정보 처리방침 · Kostolany');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await page.goBack();
  await expect(page).toHaveURL(/\/$/);
  await page.goto('/missing');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('페이지를 찾을 수 없습니다.');
  await page.getByRole('link', { name: '서비스 지원으로 이동' }).click();
  await expect(page).toHaveURL(/\/support$/);
});

test('문서 목차와 계정 삭제의 직접 링크가 읽기 위치와 초점을 옮긴다', async ({ page }) => {
  await page.goto('/privacy');
  await page.getByRole('navigation', { name: '문서 목차' }).getByRole('link', { name: '보관과 삭제' }).click();
  await expect(page).toHaveURL(/#privacy-retention$/);
  await expect(page.locator('#privacy-retention')).toBeFocused();
  await page.goto('/support#account-deletion');
  await expect(page.locator('#account-deletion')).toBeFocused();
  await expect(page.getByRole('heading', { name: '계정 삭제 안내', exact: true })).toBeInViewport();
});

test('연락처 미설정은 전송을 막으며 삭제 요청 선택 시 작성한 내용을 유지한다', async ({ page }) => {
  await page.goto('/support');
  await expect(page.getByRole('button', { name: '메일 앱에서 보내기' })).toBeDisabled();
  await expect(page.getByText('문의 채널을 준비하고 있습니다. 현재는 문의를 보낼 수 없습니다.')).toBeVisible();
  await page.getByLabel('답변받을 이메일').fill('reader@example.test');
  await page.getByLabel('문의 내용', { exact: false }).fill('작성 중인 문의입니다.');
  await page.getByRole('button', { name: '삭제 요청 작성', exact: true }).click();
  await expect(page.getByLabel('문의 유형')).toHaveValue('deletion');
  await expect(page.getByLabel('삭제할 계정의 이메일')).toHaveValue('reader@example.test');
  await expect(page.getByLabel('삭제할 계정의 이메일')).toBeFocused();
  await expect(page.getByLabel('문의 내용', { exact: false })).toHaveValue('작성 중인 문의입니다.');
});

test('빈 입력과 잘못된 이메일을 안내하고 복사 실패를 접수 완료로 표시하지 않는다', async ({ page }) => {
  await page.goto('/support');
  await page.getByRole('button', { name: '내용 복사', exact: true }).click();
  await expect(page.getByText('답변을 받을 수 있는 이메일 주소를 입력해 주세요.')).toBeVisible();
  await expect(page.getByLabel('답변받을 이메일')).toBeFocused();
  await page.getByLabel('답변받을 이메일').fill('wrong-address');
  await page.getByRole('button', { name: '내용 복사', exact: true }).click();
  await expect(page.getByLabel('답변받을 이메일')).toHaveAttribute('aria-invalid', 'true');
  await page.getByLabel('답변받을 이메일').fill('reader@example.test');
  await page.getByLabel('문의 내용', { exact: false }).fill('   ');
  await page.getByRole('button', { name: '내용 복사', exact: true }).click();
  await expect(page.getByText('문의 내용을 입력해 주세요.')).toBeVisible();
  await page.getByLabel('문의 내용', { exact: false }).fill('계정 삭제를 요청합니다.');
  await page.evaluate(() => {
    Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: () => Promise.reject(new Error('권한 거부')) } });
  });
  await page.getByRole('button', { name: '내용 복사', exact: true }).click();
  await expect(page.getByRole('status')).toContainText('복사하지 못했습니다.');
  await expect(page).toHaveURL(/\/support$/);
});

test('320px 및 확대된 글자에서도 안내와 입력을 사용할 수 있다', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 740 });
  for (const path of ['/', '/contents', '/launch', '/support', '/privacy', '/terms']) {
    await page.goto(path);
    await page.addStyleTag({ content: 'body { zoom: 1.25; }' });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  }
});

test('홈 미리보기와 독립 콘텐츠·출시 페이지를 오가고 기존 출시 링크도 연결된다', async ({ page }, testInfo) => {
  await page.goto('/');
  await expect(page).toHaveTitle('Kostolany · 경제, 쉽게 읽다');
  await page.reload();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('경제,쉽게 읽다.');
  await expect(page.locator('main').getByText('곧 만나요.', { exact: true })).toHaveCount(0);
  await page.getByRole('link', { name: '미리 보기', exact: true }).click();
  await expect(page.locator('#contents')).toBeFocused();
  await page.getByRole('navigation', { name: '주 메뉴' }).getByRole('link', { name: '콘텐츠', exact: true }).click();
  await expect(page).toHaveURL(/\/contents$/);
  await expect(page).toHaveTitle('콘텐츠 · Kostolany');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await expect(page.getByRole('button', { name: /^예시 글 읽기/ })).toHaveCount(3);
  await page.getByRole('navigation', { name: '주 메뉴' }).getByRole('link', { name: '출시 안내' }).click();
  await expect(page).toHaveURL(/\/launch$/);
  await expect(page).toHaveTitle('출시 안내 · Kostolany');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await expect(page.getByRole('group', { name: 'iOS · Android 출시 준비 중' })).toContainText('iOS');
  await expect(page.getByRole('group', { name: 'iOS · Android 출시 준비 중' })).toContainText('Android');
  await expect(page.getByRole('link', { name: /App Store|Google Play/ })).toHaveCount(0);
  await page.getByRole('link', { name: '콘텐츠 먼저 읽기', exact: true }).click();
  await expect(page).toHaveURL(/\/contents$/);
  await page.goBack();
  await expect(page).toHaveURL(/\/launch$/);
  await page.getByRole('link', { name: '서비스 문의', exact: true }).click();
  await expect(page).toHaveURL(/\/support$/);
  await page.getByRole('banner').getByRole('link', { name: 'Kostolany 홈', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
  await page.evaluate(() => document.fonts.ready);
  await page.screenshot({ path: testInfo.outputPath('landing.png'), fullPage: true });
  await page.goto('/#app');
  await expect(page).toHaveURL(/\/launch$/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('곧 만나요.');
});

test('콘텐츠 예시를 선택해 읽고 닫으면 원래 글로 초점이 돌아간다', async ({ page }) => {
  for (const route of ['/#contents', '/contents']) {
    await page.goto(route);
    const triggers = page.getByRole('button', { name: /^예시 글 읽기/ });
    await expect(triggers).toHaveCount(3);
    await expect(page.getByRole('article')).toHaveCount(3);
    const titles = ['금리가 바뀌면, 누구의 일상이 달라질까.', '물가를 읽을 때, 숫자 옆에 놓아둘 질문.', '기업의 이야기를 한 줄로 요약할 수 있을까.'];
    for (let index = 0; index < titles.length; index += 1) {
      const trigger = triggers.nth(index);
      await expect(page.getByRole('article').nth(index).locator('.story-author')).not.toBeEmpty();
      await trigger.click();
      const dialog = page.getByRole('dialog');
      await expect(dialog).toBeVisible();
      await expect(dialog.getByRole('heading', { level: 2 })).toHaveText(titles[index] ?? '');
      await expect(dialog.getByText('서비스 소개를 위해 작성한 예시입니다.', { exact: false })).toBeVisible();
      await expect(dialog.locator('.reader-image')).toHaveJSProperty('naturalWidth', 900);
      if (index === 1) await page.keyboard.press('Escape');
      else await dialog.getByRole('button', { name: '닫기', exact: true }).click();
      await expect(dialog).toHaveCount(0);
      await expect(trigger).toBeFocused();
      expect(await page.evaluate(() => document.body.style.overflow)).toBe('');
    }
  }
});

test('초안 상태를 분명히 표시하고 문의 입력을 브라우저 저장소에 남기지 않는다', async ({ page }) => {
  await page.goto('/privacy');
  await expect(page.getByText('검토 중인 초안', { exact: true })).toBeVisible();
  await expect(page.getByText('시행일 · 공개 전 확정')).toBeVisible();
  await page.goto('/support');
  await page.getByLabel('답변받을 이메일').fill('private@example.test');
  await page.getByLabel('문의 내용', { exact: false }).fill('저장하지 않을 입력');
  expect(await page.evaluate(() => ({ local: localStorage.length, session: sessionStorage.length }))).toEqual({ local: 0, session: 0 });
  await page.reload();
  await expect(page.getByLabel('답변받을 이메일')).toHaveValue('');
});
