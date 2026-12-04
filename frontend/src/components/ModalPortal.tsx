import type { ReactNode } from 'react';
import { createPortal } from 'react-dom';

/**
 * Renders overlays and dialogs directly into document.body so parent glassmorphism
 * (backdrop-filter) or animation transforms never trap modal z-index stacking contexts.
 */
export function ModalPortal({ children }: { children: ReactNode }) {
  if (typeof document === 'undefined') {
    return <>{children}</>;
  }
  return createPortal(children, document.body);
}
