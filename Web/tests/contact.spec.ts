import { expect, test } from '@playwright/test';

test('영문 문의 복사와 메일에는 영문 항목명과 수정하지 않은 사용자 입력을 전달한다', async ({ page, context }) => {
  await context.grantPermissions(['clipboard-read', 'clipboard-write']);
  await page.goto('/support');
  await page.getByRole('button', { name: 'English', exact: true }).click();
  await page.getByRole('button', { name: 'Request deletion', exact: true }).click();
  await page.getByLabel('Email of the account to delete').fill('reader+request@example.test');
  const message = 'Please delete my account.\n글 & 댓글? #확인 + privacy';
  await page.getByLabel('Message', { exact: false }).fill(message);
  await page.getByRole('button', { name: 'Copy message', exact: true }).click();
  // Windows 클립보드의 줄바꿈만 정규화하고 전달되는 내용은 그대로 비교한다.
  const clipboard = (await page.evaluate(() => navigator.clipboard.readText())).replace(/\r\n/g, '\n');
  expect(clipboard).toBe(`Topic: Account and personal data deletion\nReply email: reader+request@example.test\n\n${message}`);
  await expect(page.getByRole('status')).toHaveText('Message copied. Copying does not submit your request.');
  const client = await context.newCDPSession(page);
  await client.send('Page.enable');
  const navigation = new Promise<string>((resolve) => {
    client.on('Page.frameRequestedNavigation', (event: { url: string }) => {
      if (event.url.startsWith('mailto:')) resolve(event.url);
    });
  });
  await page.getByRole('button', { name: 'Open email app', exact: true }).click();
  const url = new URL(await navigation);
  expect(url.searchParams.get('subject')).toBe('[Kostolany] Account and personal data deletion');
  expect(url.searchParams.get('body')).toBe(clipboard);
  await expect(page.getByRole('status')).toContainText('Complete sending in your email app.');
  await client.detach();
});

test('설정된 문의 주소와 운영자를 표시하고 메일 전달 전에 입력을 검증한다', async ({ page }) => {
  await page.goto('/support');
  await expect(page.getByText('테스트 운영자', { exact: true })).toBeVisible();
  await expect(page.getByRole('link', { name: 'support@example.test' })).toHaveAttribute('href', 'mailto:support@example.test');
  await expect(page.getByRole('button', { name: '메일 앱에서 보내기' })).toBeEnabled();
  await page.getByRole('button', { name: '메일 앱에서 보내기' }).click();
  await expect(page.getByLabel('답변받을 이메일')).toBeFocused();
  await expect(page.getByRole('status')).toBeEmpty();
});

test('삭제 요청과 한글·특수문자를 메일 본문으로 안전하게 전달하고 접수 완료로 표시하지 않는다', async ({ page }) => {
  await page.goto('/support');
  await page.getByRole('button', { name: '삭제 요청 작성', exact: true }).click();
  await page.getByLabel('삭제할 계정의 이메일').fill('reader+request@example.test');
  const message = '계정 삭제 요청입니다.\n글 & 댓글? #확인 + 개인정보';
  await page.getByLabel('문의 내용', { exact: false }).fill(message);
  // 외부 메일 앱을 실제 실행하지 않고 브라우저가 요청한 이동 주소를 관찰한다.
  const client = await page.context().newCDPSession(page);
  await client.send('Page.enable');
  const navigation = new Promise<string>((resolve) => {
    client.on('Page.frameRequestedNavigation', (event: { url: string }) => {
      if (event.url.startsWith('mailto:')) resolve(event.url);
    });
  });
  await page.getByRole('button', { name: '메일 앱에서 보내기' }).click();
  const url = new URL(await navigation);
  expect(url.pathname).toBe('support@example.test');
  expect(url.searchParams.get('subject')).toBe('[Kostolany] 계정 및 개인정보 삭제 요청');
  expect(url.searchParams.get('body')).toContain('reader+request@example.test');
  expect(url.searchParams.get('body')).toContain(message);
  await expect(page.getByRole('status')).toContainText('메일 앱에서 전송을 완료해 주세요.');
  await expect(page.getByRole('status')).not.toContainText('접수했습니다');
  await client.detach();
});

test('실제 클립보드 복사는 요청 유형과 내용을 포함하며 전송과 구분한다', async ({ page, context }) => {
  await context.grantPermissions(['clipboard-read', 'clipboard-write']);
  await page.goto('/support');
  await page.getByLabel('문의 유형').selectOption('content');
  await page.getByLabel('답변받을 이메일').fill('reader@example.test');
  await page.getByLabel('문의 내용', { exact: false }).fill('콘텐츠 정정 요청입니다.');
  await page.getByRole('button', { name: '내용 복사', exact: true }).click();
  await expect(page.getByRole('status')).toContainText('복사만으로 문의가 접수되지는 않습니다.');
  const clipboard = await page.evaluate(() => navigator.clipboard.readText());
  expect(clipboard).toContain('콘텐츠·사용자 신고');
  expect(clipboard).toContain('reader@example.test');
  expect(clipboard).toContain('콘텐츠 정정 요청입니다.');
});
