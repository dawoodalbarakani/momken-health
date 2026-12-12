import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';

const app = await readFile(new URL('../src/App.tsx', import.meta.url), 'utf8');

test('mobile navigation exposes its expanded state and controlled navigation region', () => {
  assert.match(app, /<nav[^>]*id="primary-navigation"/);
  assert.match(app, /aria-controls="primary-navigation"/);
  assert.match(app, /aria-expanded=\{menuOpen\}/);
});
