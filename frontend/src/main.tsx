import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App';
import { isTauriDesktop } from './desktop/tauriBridge';
import './index.css';

if (!isTauriDesktop() && 'serviceWorker' in navigator && window.location.port !== '5173') {
  window.addEventListener('load', () => {
    void navigator.serviceWorker.register('/sw.js');
  });
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
