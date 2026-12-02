import { useEffect, useRef, useState } from 'react';
import { useLanguage } from './LanguageProvider';

type Theme = 'light' | 'dark';

// 첫 화면용 theme-init.js와 같은 키로 색상 선택만 저장한다.
const storageKey = 'kostolany-web-theme';

function applyTheme(theme: Theme) {
  document.documentElement.dataset.theme = theme;
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'dark' ? '#121212' : '#ffffff');
}

export function ThemeSwitcher() {
  const { t } = useLanguage();
  const [theme, setTheme] = useState<Theme>(() => document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light');
  const manualChoice = useRef(document.documentElement.dataset.themePreference !== 'system');

  useEffect(() => {
    const systemTheme = window.matchMedia('(prefers-color-scheme: dark)');
    function updateTheme(nextTheme: Theme) {
      applyTheme(nextTheme);
      setTheme(nextTheme);
    }
    function followSystem() {
      if (!manualChoice.current) updateTheme(systemTheme.matches ? 'dark' : 'light');
    }
    function syncPreference(event: StorageEvent) {
      if (event.key !== storageKey && event.key !== null) return;
      const preference = event.newValue;
      manualChoice.current = preference === 'light' || preference === 'dark';
      document.documentElement.dataset.themePreference = manualChoice.current ? preference ?? 'system' : 'system';
      updateTheme(preference === 'light' || preference === 'dark' ? preference : (systemTheme.matches ? 'dark' : 'light'));
    }
    systemTheme.addEventListener('change', followSystem);
    window.addEventListener('storage', syncPreference);
    return () => {
      systemTheme.removeEventListener('change', followSystem);
      window.removeEventListener('storage', syncPreference);
    };
  }, []);

  function chooseTheme(nextTheme: Theme) {
    manualChoice.current = true;
    document.documentElement.dataset.themePreference = nextTheme;
    applyTheme(nextTheme);
    setTheme(nextTheme);
    try {
      localStorage.setItem(storageKey, nextTheme);
    } catch {
      // 저장이 막혀 있으면 현재 페이지를 사용하는 동안만 선택을 유지한다.
    }
  }

  return (
    <div className="theme-switcher" role="group" aria-label={t('theme')}>
      <button type="button" aria-label={t('lightMode')} aria-pressed={theme === 'light'} onClick={() => chooseTheme('light')}>
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true">
          <circle cx="12" cy="12" r="4" />
          <path d="M12 2v2m0 16v2M2 12h2m16 0h2M4.9 4.9l1.4 1.4m11.4 11.4 1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
        </svg>
      </button>
      <button type="button" aria-label={t('darkMode')} aria-pressed={theme === 'dark'} onClick={() => chooseTheme('dark')}>
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true">
          <path d="M20.5 14.5A9 9 0 0 1 9.5 3.5a9 9 0 1 0 11 11Z" />
        </svg>
      </button>
    </div>
  );
}
