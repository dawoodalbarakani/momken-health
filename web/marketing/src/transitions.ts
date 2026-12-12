import { addTransitionType, startTransition } from 'react';

/** Marks a locale update so its matching ViewTransition boundaries can animate together. */
export function runLocaleTransition(update: () => void): void {
  startTransition(() => {
    addTransitionType('locale-change');
    update();
  });
}
