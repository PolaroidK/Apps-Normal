import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.tsx';
import './stil.css';

const wurzel = document.getElementById('wurzel');
if (!wurzel) throw new Error('Wurzelelement nicht gefunden.');

createRoot(wurzel).render(
  <StrictMode>
    <App />
  </StrictMode>,
);

if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  void navigator.serviceWorker.register('/sw.js').catch(() => undefined);
}
