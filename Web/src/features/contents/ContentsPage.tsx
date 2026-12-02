import { useLanguage } from '../../shared/LanguageProvider';
import { ContentFeed } from './ContentFeed';

export function ContentsPage() {
  const { t } = useLanguage();

  return (
    <section className="contents-page landing-container" aria-labelledby="contents-page-title">
      <header className="contents-heading">
        <h1 id="contents-page-title" tabIndex={-1}>{t('contents')}</h1>
        <p>{t('contentsDescription')}</p>
      </header>
      <p className="content-note">{t('examples')}</p>
      <ContentFeed />
    </section>
  );
}
