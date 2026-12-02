import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { siteConfig } from '../../shared/siteConfig';
import { contactTopics, createMailto, formatContact, isContactTopic, validateDraft, type ContactDraft, type ContactTopic } from './contact';
import { useLanguage } from '../../shared/LanguageProvider';

interface ContactFormProps {
  topic: ContactTopic;
  onTopicChange: (topic: ContactTopic) => void;
}

export function ContactForm({ topic, onTopicChange }: ContactFormProps) {
  const { language, t } = useLanguage();
  const [details, setDetails] = useState<Omit<ContactDraft, 'topic'>>({ email: '', message: '' });
  const draft: ContactDraft = { ...details, topic };
  const [errors, setErrors] = useState<ReturnType<typeof validateDraft>>({});
  const [status, setStatus] = useState<'mailOpened' | 'copied' | 'copyFailed' | null>(null);

  function updateDraft(next: Partial<Omit<ContactDraft, 'topic'>>) {
    setDetails((previous) => ({ ...previous, ...next }));
    setStatus(null);
    setErrors({});
  }

  function checkDraft() {
    const nextErrors = validateDraft(draft);
    setErrors(nextErrors);
    const firstError = nextErrors.email ? 'contact-email' : nextErrors.message ? 'contact-message' : null;
    if (firstError) document.getElementById(firstError)?.focus();
    return !firstError;
  }

  function sendMail(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!siteConfig.supportEmail || !checkDraft()) return;
    // 메일 앱으로 작성 내용을 넘기는 동작은 실제 접수 완료와 구분한다.
    window.location.href = createMailto(siteConfig.supportEmail, draft, language);
    setStatus('mailOpened');
  }

  async function copyDraft() {
    if (!checkDraft()) return;
    try {
      await navigator.clipboard.writeText(formatContact(draft, language));
      setStatus('copied');
    } catch {
      setStatus('copyFailed');
    }
  }

  return (
    <form className="contact-form" onSubmit={sendMail} noValidate>
      <div className="field">
        <label htmlFor="contact-topic">{t('topicLabel')}</label>
        <div className="select-wrap">
          <select id="contact-topic" value={draft.topic} onChange={(event) => {
            if (isContactTopic(event.target.value)) {
              onTopicChange(event.target.value);
              setStatus(null);
              setErrors({});
            }
          }}>
            {Object.entries(contactTopics).map(([value, label]) => <option key={value} value={value}>{t(label)}</option>)}
          </select>
        </div>
      </div>
      <div className="field">
        <label htmlFor="contact-email">{t(draft.topic === 'deletion' ? 'deletionEmail' : 'replyEmail')} <span className="required-label">{t('required')}</span></label>
        <input id="contact-email" name="email" type="email" autoComplete="email" inputMode="email" required maxLength={254}
          placeholder="you@example.com" value={draft.email} aria-invalid={Boolean(errors.email)}
          aria-describedby={errors.email ? 'email-error' : undefined}
          onChange={(event) => updateDraft({ email: event.target.value })} />
        {errors.email && <p className="field-error" id="email-error">{t(errors.email)}</p>}
      </div>
      <div className="field">
        <label htmlFor="contact-message">{t('message')} <span className="required-label">{t('required')}</span></label>
        <textarea id="contact-message" name="message" rows={5} required maxLength={1000}
          placeholder={t(draft.topic === 'deletion' ? 'deletionPlaceholder' : 'messagePlaceholder')}
          value={draft.message} aria-invalid={Boolean(errors.message)}
          aria-describedby={errors.message ? 'message-error message-hint' : 'message-hint'}
          onChange={(event) => updateDraft({ message: event.target.value })} />
        <div className="field-bottom"><p id="message-hint">{t('messageHint')}</p><span>{draft.message.length.toLocaleString(language === 'en' ? 'en-US' : 'ko-KR')} / 1,000</span></div>
        {errors.message && <p className="field-error" id="message-error">{t(errors.message)}</p>}
      </div>
      <p className="form-note">{t('formNote')} <Link to="/privacy">{t('privacy')}</Link></p>
      {!siteConfig.supportEmail && <p className="channel-notice" id="channel-status">{t('channelUnavailable')}</p>}
      <div className="form-actions">
        <button className="button" type="submit" disabled={!siteConfig.supportEmail} aria-describedby={!siteConfig.supportEmail ? 'channel-status' : undefined}>{t('sendMail')}</button>
        <button className="text-button" type="button" onClick={() => { void copyDraft(); }}>{t('copy')}</button>
      </div>
      <p className="form-status" role="status">{status ? t(status) : ''}</p>
    </form>
  );
}
