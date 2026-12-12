import test from 'node:test';
import assert from 'node:assert/strict';
import { runLocaleTransition } from '../src/transitions.ts';

test('locale updates run inside a React transition callback', () => {
  let updated = false;
  runLocaleTransition(() => { updated = true; });
  assert.equal(updated, true);
});
