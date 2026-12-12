# Momken Health marketing website

A standalone Arabic-first marketing site for Momken Health, kept separate from the internal administration portal.

## Stack

- React 19 + TypeScript
- Vite
- Lucide icons
- IBM Plex Sans Arabic and Manrope
- Responsive RTL Arabic default with English LTR switch

## Local development

```bash
npm install
npm run dev -- --port 4179
```

## Verification

```bash
npm test
npm run build
```

The site currently uses product descriptions aligned with the Momken Health product and privacy boundaries. Future provider workflows, interoperability and clinical services are not presented as launched features. Production deployment and public DNS configuration are intentionally not included.

## Native React View Transitions

The marketing experience uses React's native `ViewTransition` boundaries for coordinated Arabic/English locale changes. Locale updates run inside `startTransition` and are tagged with `locale-change`; CSS applies a short cross-fade to the affected sections only. There is no custom DOM transition API or extra animation dependency.

Transitions are intentionally limited to content that changes with the locale. Section navigation retains smooth scrolling, and the site honors `prefers-reduced-motion`. Browsers without View Transition support retain the normal immediate React update.
