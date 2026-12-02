import { useEffect, useRef } from 'react';
import type { ContentExample } from './examples';
import { useLanguage } from '../../shared/LanguageProvider';

interface ExampleReaderProps {
  example: ContentExample;
  onClose: () => void;
}

export function ExampleReader({ example, onClose }: ExampleReaderProps) {
  const { t } = useLanguage();
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    const previousOverflow = document.body.style.overflow;
    dialog.showModal();
    document.body.style.overflow = 'hidden';
    return () => {
      dialog.close();
      document.body.style.overflow = previousOverflow;
    };
  }, []);

  return (
    <dialog ref={dialogRef} className="example-reader" aria-labelledby="example-title" aria-describedby="example-notice"
      onCancel={(event) => { event.preventDefault(); onClose(); }}>
      <div className="reader-toolbar"><span>Kostolany</span><button type="button" className="text-button" onClick={onClose} autoFocus>{t('close')}</button></div>
      <div className="reader-content">
        <p className="example-topic">{example.topic}</p>
        <h2 id="example-title">{example.title}</h2>
        <p className="reader-byline">{example.author} · {t('readingTime')}</p>
        <img className="reader-image" src={example.image} alt="" width="900" height="675" />
        <p id="example-notice" className="example-notice">{t('exampleNotice')}</p>
        {example.paragraphs.map((paragraph) => <p key={paragraph}>{paragraph}</p>)}
        <blockquote>{example.question}</blockquote>
      </div>
    </dialog>
  );
}
