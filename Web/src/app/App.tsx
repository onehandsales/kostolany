import { useEffect } from 'react';
import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { LandingPage } from '../features/landing/LandingPage';
import { ContentsPage } from '../features/contents/ContentsPage';
import { LaunchPage } from '../features/launch/LaunchPage';
import { SupportPage } from '../features/support/SupportPage';
import { PolicyPage } from '../features/policies/PolicyPage';
import { privacyPolicy, termsPolicy } from '../features/policies/content';
import { ThemeSwitcher } from '../shared/ThemeSwitcher';
import { LanguageSwitcher, useLanguage } from '../shared/LanguageProvider';
import { privacyPolicyEn, termsPolicyEn } from '../features/policies/content.en';
import type { MessageKey } from '../shared/messages';

const navigation: { path: string; label: MessageKey }[] = [
  { path: '/contents', label: 'contents' },
  { path: '/launch', label: 'launch' },
  { path: '/support', label: 'support' },
];

const pageTitles: { path: string; label: MessageKey }[] = [
  { path: '/support', label: 'supportTitle' },
  ...navigation,
  { path: '/privacy', label: 'privacy' },
  { path: '/terms', label: 'terms' },
];

function RouteAccessibility() {
  const { pathname, hash, key } = useLocation();
  const { t } = useLanguage();

  useEffect(() => {
    const title = t(pageTitles.find((item) => item.path === pathname)?.label ?? 'notFoundTitle');
    document.title = pathname === '/' ? t('siteTitle') : `${title} · Kostolany`;
    document.querySelector('meta[name="description"]')?.setAttribute('content', pathname === '/' ? t('siteDescription') : `${title} · Kostolany`);
  }, [pathname, t]);

  useEffect(() => {
    // 같은 문서 링크를 다시 선택해도 읽기 위치와 키보드 초점을 함께 옮긴다.
    const target = hash ? document.getElementById(hash.slice(1)) : document.querySelector('h1');
    if (target instanceof HTMLElement) {
      target.focus({ preventScroll: true });
      if (hash) target.scrollIntoView({ block: 'start' });
      else window.scrollTo({ top: 0 });
    }
  }, [pathname, hash, key]);

  return null;
}

export function App() {
  const { language, t } = useLanguage();
  const { pathname, hash } = useLocation();
  const isPublicPage = ['/', '/contents', '/launch'].includes(pathname);

  return (
    <>
      <a className="skip-link" href="#main">{t('skip')}</a>
      <header className={`site-header${isPublicPage ? ' site-header--landing' : ''}`}>
        <div className="header-inner">
          <Link className="wordmark" to="/" aria-label={t('home')}>Kostolany</Link>
          <nav aria-label={t('mainNav')}>
            {navigation.map((item) => (
              <NavLink key={item.path} to={item.path}>{t(item.label)}</NavLink>
            ))}
          </nav>
        </div>
      </header>
      <main id="main" tabIndex={-1}>
        <Routes>
          <Route path="/" element={hash === '#app' ? <Navigate to="/launch" replace /> : <LandingPage />} />
          <Route path="/contents" element={<ContentsPage />} />
          <Route path="/launch" element={<LaunchPage />} />
          <Route path="/support" element={<SupportPage />} />
          <Route path="/privacy" element={<PolicyPage policy={language === 'en' ? privacyPolicyEn : privacyPolicy} />} />
          <Route path="/terms" element={<PolicyPage policy={language === 'en' ? termsPolicyEn : termsPolicy} />} />
          <Route path="*" element={(
            <section className="not-found container">
              <h1 tabIndex={-1}>{t('notFoundTitle')}</h1>
              <p>{t('notFoundDescription')}</p>
              <Link className="button" to="/support">{t('backToSupport')}</Link>
            </section>
          )} />
        </Routes>
      </main>
      <footer className="site-footer container">
        <div className="footer-brand">
          <Link className="wordmark footer-wordmark" to="/" aria-label={t('home')}>Kostolany</Link>
          <div className="footer-controls"><LanguageSwitcher /><ThemeSwitcher /></div>
        </div>
        <nav aria-label={t('footerNav')}>
          <NavLink to="/privacy">{t('privacy')}</NavLink>
          <NavLink to="/terms">{t('terms')}</NavLink>
          <NavLink to="/support">{t('support')}</NavLink>
          <Link to="/support#account-deletion">{t('deletion')}</Link>
        </nav>
      </footer>
      <RouteAccessibility />
    </>
  );
}
