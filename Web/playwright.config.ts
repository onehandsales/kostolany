import { defineConfig, devices } from '@playwright/test';

// 테스트용 연락처는 별도 서버에만 주입하며 실제 운영 설정을 덮어쓰지 않는다.
export default defineConfig({
  testDir: './tests',
  fullyParallel: true,
  forbidOnly: Boolean(process.env.CI),
  retries: 0,
  workers: 3,
  reporter: 'list',
  use: { trace: 'retain-on-failure', screenshot: 'only-on-failure' },
  projects: [
    { name: 'desktop-draft', testMatch: ['pages.spec.ts', 'theme.spec.ts', 'language.spec.ts'], use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 1000 }, baseURL: 'http://127.0.0.1:4175' } },
    { name: 'mobile-draft', testMatch: ['pages.spec.ts', 'theme.spec.ts', 'language.spec.ts'], use: { ...devices['Pixel 7'], baseURL: 'http://127.0.0.1:4175' } },
    { name: 'configured-contact', testMatch: 'contact.spec.ts', use: { ...devices['Desktop Chrome'], baseURL: 'http://127.0.0.1:4176' } },
  ],
  webServer: [
    {
      command: 'npm run dev -- --port 4175 --strictPort --mode test-draft --bypass-lock',
      url: 'http://127.0.0.1:4175',
      env: { VITE_SUPPORT_EMAIL: '', VITE_OPERATOR_NAME: '' },
      reuseExistingServer: false,
    },
    {
      command: 'npm run dev -- --port 4176 --strictPort --mode test-contact --bypass-lock',
      url: 'http://127.0.0.1:4176',
      env: { VITE_SUPPORT_EMAIL: 'support@example.test', VITE_OPERATOR_NAME: '테스트 운영자' },
      reuseExistingServer: false,
    },
  ],
});
