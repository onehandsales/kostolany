import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import './app/styles.css';
import { App } from './app/App';
import { LanguageProvider } from './shared/LanguageProvider';

const root = document.getElementById('root');
if (!root) throw new Error('앱을 표시할 요소가 없습니다.');

createRoot(root).render(
  <StrictMode>
    <LanguageProvider><BrowserRouter><App /></BrowserRouter></LanguageProvider>
  </StrictMode>,
);
