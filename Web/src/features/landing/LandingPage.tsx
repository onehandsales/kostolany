import { Link } from 'react-router-dom';
import { ContentFeed } from '../contents/ContentFeed';
import { useLanguage } from '../../shared/LanguageProvider';
import './landing.css';

export function LandingPage() {
  const { t } = useLanguage();

  return (
    <div className="landing-page">
      <section className="landing-hero" aria-labelledby="landing-title">
        <img className="hero-photo" src="/images/reading-cafe.jpg" alt="" width="1920" height="2560" fetchPriority="high" />
        <div className="hero-shade" />
        <div className="landing-hero-copy">
          <h1 id="landing-title" tabIndex={-1}>{t('heroFirst')}<br />{t('heroSecond')}</h1>
          <p>{t('heroDescription')}</p>
          <Link className="hero-action" to="/#contents">{t('preview')}</Link>
        </div>
      </section>

      <section id="contents" className="landing-contents landing-container" tabIndex={-1} aria-labelledby="contents-title">
        <div className="contents-intro">
          <div>
            <h2 id="contents-title">{t('homeContentsHeading')}</h2>
            <p>{t('contentsDescription')}</p>
          </div>
          <Link className="accent-link" to="/contents">{t('allContents')}</Link>
        </div>
        <p className="content-note">{t('examples')}</p>
        <ContentFeed headingLevel={3} />
      </section>
    </div>
  );
}
