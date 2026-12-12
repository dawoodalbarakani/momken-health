import test from 'node:test';
import assert from 'node:assert/strict';
import { getCopy } from '../src/content.ts';

test('Arabic is the default complete marketing locale',()=>{
 const copy=getCopy('ar');
 assert.equal(copy.direction,'rtl');
 assert.match(copy.heroTitle,/صحتك/);
 assert.ok(copy.navigation.length>=4);
 assert.ok(copy.features.length>=3);
});
test('English marketing locale uses left-to-right direction',()=>{
 const copy=getCopy('en');
 assert.equal(copy.direction,'ltr');
 assert.match(copy.heroTitle,/health/i);
 assert.ok(copy.navigation.length>=4);
});
