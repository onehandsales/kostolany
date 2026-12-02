// 공개 연락처는 빌드 시 주입하며 잘못된 주소로 메일을 열지 않는다.
const configuredEmail = (import.meta.env.VITE_SUPPORT_EMAIL ?? '').trim();

export const siteConfig = {
  name: 'Kostolany',
  operator: (import.meta.env.VITE_OPERATOR_NAME ?? '').trim(),
  supportEmail: /^[A-Za-z0-9._+-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$/.test(configuredEmail)
    ? configuredEmail
    : '',
} as const;
