import { Link } from 'react-router-dom';
import { useLanguage } from '../../shared/LanguageProvider';
import './launch.css';

export function LaunchPage() {
  const { t } = useLanguage();

  return (
    <section className="launch-page landing-container" aria-labelledby="launch-page-title">
      <p className="launch-label">{t('freeApp')}</p>
      <h1 id="launch-page-title" tabIndex={-1}>{t('comingSoon')}</h1>
      <p className="launch-description">{t('launchDescription')}</p>
      <div className="launch-platforms" role="group" aria-label={t('platforms')}>
        <div><span>iOS</span><span>{t('preparing')}</span></div>
        <div><span>Android</span><span>{t('preparing')}</span></div>
      </div>
      <div className="launch-actions">
        <Link className="button" to="/contents">{t('readContents')}</Link>
        <Link className="accent-link" to="/support">{t('serviceInquiry')}</Link>
      </div>
    </section>
  );
}
