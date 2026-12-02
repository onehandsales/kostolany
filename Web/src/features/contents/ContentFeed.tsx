import { useRef, useState, type MouseEvent } from 'react';
import { useLanguage } from '../../shared/LanguageProvider';
import { contentExamples } from './examples';
import { englishExamples } from './examples.en';
import { ExampleReader } from './ExampleReader';
import './contents.css';

export function ContentFeed({ headingLevel = 2 }: { headingLevel?: 2 | 3 }) {
  const { language, t } = useLanguage();
  const examples = language === 'en' ? englishExamples : contentExamples;
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const selectedExample = examples.find((example) => example.id === selectedId);
  const readerTrigger = useRef<HTMLButtonElement | null>(null);
  const Heading = headingLevel === 2 ? 'h2' : 'h3';

  function openExample(id: string, event: MouseEvent<HTMLButtonElement>) {
    readerTrigger.current = event.currentTarget;
    setSelectedId(id);
  }

  function closeExample() {
    setSelectedId(null);
    // 읽기를 마치면 실제로 선택한 카드로 키보드 초점을 돌려준다.
    requestAnimationFrame(() => readerTrigger.current?.focus({ preventScroll: true }));
  }

  return (
    <>
      <div className="content-feed" aria-label={t('contentPreview')}>
        {examples.map((example) => (
          <article className="story-card" key={example.id}>
            <div className="story-author"><span className="author-avatar" aria-hidden="true">{example.initials}</span><span>{example.author}</span></div>
            <div className="story-body">
              <div className="story-copy">
                <Heading className="story-title">
                  <button className="story-open" type="button" aria-haspopup="dialog" aria-label={`${t('readExample')}: ${example.topic}`}
                    onClick={(event) => openExample(example.id, event)}>{example.title.replace('\n', ' ')}</button>
                </Heading>
                <p className="story-description">{example.description}</p>
                <p className="story-meta"><span>{example.topic}</span><span aria-hidden="true">·</span><span>{t('readingTime')}</span></p>
              </div>
              <img className="story-image" src={example.image} alt="" width="900" height="675" loading="lazy" />
            </div>
          </article>
        ))}
      </div>
      {selectedExample && <ExampleReader example={selectedExample} onClose={closeExample} />}
    </>
  );
}
