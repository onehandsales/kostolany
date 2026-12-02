import { messages, type Language } from '../../shared/messages';

export const contactTopics = {
  general: 'topicGeneral',
  content: 'topicContent',
  deletion: 'topicDeletion',
} as const;

export type ContactTopic = keyof typeof contactTopics;

export interface ContactDraft {
  topic: ContactTopic;
  email: string;
  message: string;
}

export function isContactTopic(value: string): value is ContactTopic {
  return Object.hasOwn(contactTopics, value);
}

export function validateDraft(draft: ContactDraft) {
  const errors: Partial<Record<'email' | 'message', 'emailError' | 'messageError'>> = {};
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(draft.email.trim())) {
    errors.email = 'emailError';
  }
  if (!draft.message.trim()) errors.message = 'messageError';
  return errors;
}

export function formatContact(draft: ContactDraft, language: Language = 'ko') {
  const copy = messages[language];
  return `${copy.topicLabel}: ${copy[contactTopics[draft.topic]]}\n${copy.replyEmailHeading}: ${draft.email.trim()}\n\n${draft.message.trim()}`;
}

export function createMailto(recipient: string, draft: ContactDraft, language: Language = 'ko') {
  const subject = encodeURIComponent(`[Kostolany] ${messages[language][contactTopics[draft.topic]]}`);
  return `mailto:${recipient}?subject=${subject}&body=${encodeURIComponent(formatContact(draft, language))}`;
}
