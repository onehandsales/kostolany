import { useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { siteConfig } from '../../shared/siteConfig';
import { ContactForm } from './ContactForm';
import type { ContactTopic } from './contact';
import { useLanguage } from '../../shared/LanguageProvider';

export function SupportPage() {
  const { t } = useLanguage();
  const [topic, setTopic] = useState<ContactTopic>('general');
  const formSection = useRef<HTMLElement>(null);

  function startDeletionRequest() {
    setTopic('deletion');
    // 입력한 내용은 유지하고 삭제할 계정의 이메일로 초점을 옮긴다.
    requestAnimationFrame(() => {
      formSection.current?.scrollIntoView({ block: 'start' });
      document.getElementById('contact-email')?.focus();
    });
  }

  return (
    <div className="container support-page">
      <section className="page-hero support-hero" aria-labelledby="support-title">
        <h1 id="support-title" tabIndex={-1}>{t('supportHeading')}</h1>
        <p className="hero-description">{t('supportDescription')}</p>
        <div className="hero-links"><a className="button" href="#contact">{t('contact')}</a><a href="#account-deletion">{t('deletion')}</a></div>
      </section>

      <div className="support-grid">
        <section id="contact" className="contact-section" ref={formSection} tabIndex={-1} aria-labelledby="contact-title">
          <h2 id="contact-title">{t('contact')}</h2>
          <p className="section-description">{t('contactDescription')}</p>
          {siteConfig.supportEmail && <a className="contact-address" href={`mailto:${siteConfig.supportEmail}`}>{siteConfig.supportEmail}</a>}
          <ContactForm topic={topic} onTopicChange={setTopic} />
        </section>

        <aside className="support-aside">
          <section id="account-deletion" className="deletion-panel" tabIndex={-1} aria-labelledby="deletion-title">
            <h2 id="deletion-title">{t('deletion')}</h2>
            <p>{t('deletionDescription')}</p>
            <button className="text-button accent-link" type="button" onClick={startDeletionRequest}>{t('requestDeletion')}</button>
            <details className="deletion-details">
              <summary>{t('beforeDeletion')}</summary>
              <p>{t('deletionScope')}</p>
              <p>{t('deletionDraft')}</p>
            </details>
          </section>

          <section className="operator-info" aria-labelledby="operator-title">
            <h2 id="operator-title">{t('about')}</h2>
            <p>{t('aboutDescription')}</p>
            <dl><div><dt>{t('service')}</dt><dd>{siteConfig.name}</dd></div><div><dt>{t('operator')}</dt><dd>{siteConfig.operator || t('operatorPending')}</dd></div><div><dt>{t('pricing')}</dt><dd>{t('freePlanned')}</dd></div></dl>
            <Link to="/terms">{t('serviceTerms')}</Link>
          </section>
        </aside>
      </div>
    </div>
  );
}
