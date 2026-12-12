import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';

const publicUrl = 'https://health.momken.com';

test('robots.txt is a real crawler policy for the marketing domain', async () => {
  const robots = await readFile(new URL('../public/robots.txt', import.meta.url), 'utf8');
  assert.match(robots, /^User-agent: \*/m);
  assert.match(robots, new RegExp(`Sitemap: ${publicUrl.replaceAll('.', '\\.')}\\/sitemap\\.xml`));
});

test('sitemap.xml contains the canonical marketing URL', async () => {
  const sitemap = await readFile(new URL('../public/sitemap.xml', import.meta.url), 'utf8');
  assert.match(sitemap, /<urlset[^>]*xmlns="http:\/\/www\.sitemaps\.org\/schemas\/sitemap\/0\.9"/);
  assert.match(sitemap, new RegExp(`<loc>${publicUrl.replaceAll('.', '\\.')}\\/</loc>`));
});
