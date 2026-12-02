import { Link } from 'react-router-dom';
import { siteConfig } from '../../shared/siteConfig';
import type { PolicyContent } from './content';
import { useLanguage } from '../../shared/LanguageProvider';

export function PolicyPage({ policy }: { policy: PolicyContent }) {
  const { t } = useLanguage();
  return (
    <div className="container policy-page">
      <section className="page-hero policy-hero">
        <h1 tabIndex={-1}>{policy.title}</h1>
        <p className="hero-description">{policy.description}</p>
        <div className="document-meta"><span className="status-tag">{t('draft')}</span><span>{t('effectiveDate')}</span></div>
      </section>
      <div className="policy-grid">
        <article className="policy-body" aria-label={policy.title}>
          <p className="draft-notice">{t('draftNotice')}</p>
          {policy.sections.map((section) => (
            <section id={section.id} key={section.id} tabIndex={-1} aria-labelledby={`${section.id}-title`}>
              <h2 id={`${section.id}-title`}>{section.title}</h2>
              {section.paragraphs.map((paragraph) => <p key={paragraph}>{paragraph}</p>)}
              {section.bullets && <ul>{section.bullets.map((bullet) => <li key={bullet}>{bullet}</li>)}</ul>}
            </section>
          ))}
          <section className="policy-contact" aria-labelledby="policy-contact-title">
            <h2 id="policy-contact-title">{t('serviceInfo')}</h2>
            <dl><div><dt>{t('service')}</dt><dd>{siteConfig.name}</dd></div><div><dt>{t('operator')}</dt><dd>{siteConfig.operator || t('operatorPending')}</dd></div><div><dt>{t('email')}</dt><dd>{siteConfig.supportEmail ? <a href={`mailto:${siteConfig.supportEmail}`}>{siteConfig.supportEmail}</a> : t('channelPending')}</dd></div></dl>
            <Link to="/support#account-deletion">{t('deletionInfo')}</Link>
          </section>
        </article>
        <aside className="policy-sidebar">
          <nav aria-label={t('documentNav')}>
            <p className="toc-heading">{t('tableOfContents')}</p>
            {policy.sections.map((section) => <Link key={section.id} to={`/${policy.kind}#${section.id}`}>{section.title}</Link>)}
          </nav>
          <Link className="sidebar-contact" to="/support#contact">{t('contact')}</Link>
        </aside>
      </div>
    </div>
  );
}
