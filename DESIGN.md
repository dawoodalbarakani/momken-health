# Momken Health — Product & Design System

## Product direction
A trusted personal health companion and healthcare interoperability platform, beginning in Yemen and designed for expansion across Arabic-speaking markets. The product combines a personal medical record with activity and wellness while preserving a strict boundary between the two domains.

## Experience principles
1. **Health clarity:** show what a measurement or record means, its unit, source and timestamp.
2. **Trust before engagement:** privacy, consent and transparency are visible product behaviors.
3. **Arabic first:** Arabic is a first-class language, with correct RTL layout; English LTR is equally supported.
4. **Calm and accessible:** clear hierarchy, readable typography, restrained color, accessible contrast and touch targets.
5. **Offline resilient:** core personal-record workflows remain useful with intermittent connectivity.
6. **Progressive disclosure:** show the most relevant summary first; keep detailed clinical context available without crowding.
7. **No false certainty:** distinguish user-entered, device-measured, imported and clinician-authored information.

## Visual foundation
- Native Android UI: Jetpack Compose + Material 3.
- Typeface: IBM Plex Sans Arabic with suitable Latin fallback.
- Light and dark themes with semantic color tokens.
- Consistent spacing, shape, elevation, icon sizing and motion tokens.
- Use Apple Health as inspiration for information clarity and calm presentation; do not copy its proprietary UI or assets.
- Charts must label units, time ranges and data provenance; avoid misleading scales.

## Navigation model (initial)
- Home
- Health
- Activity
- Medications
- Profile

Navigation labels and information architecture may be refined after task-level UX validation, without changing approved product scope.

## Domain separation
- **Medical:** conditions, allergies, medications, vitals, labs, procedures, vaccinations, clinical documents and appointments.
- **Wellness:** activity, steps, exercise, sleep and goals.
- Shared identity and consent services must not erase the different data sensitivity, ownership and provenance rules.

## Required screen states
Every data-driven screen must consider loading, empty, populated, offline, permission-denied, partial-permission, error, stale-data and retry states where applicable.

## Accessibility and localization
- Support screen readers, scalable text, keyboard/switch navigation and sufficient contrast.
- Do not encode meaning by color alone.
- Use localized date, number and unit formatting; store canonical values with explicit units.
- Mirror layout for RTL while preserving the expected direction of numbers, codes and identifiers.

## Privacy UX
- Explain why each permission is requested at the point of use.
- Provide clear consent scope, recipient, purpose, expiry and revocation.
- Never expose sensitive medical details in lock-screen notifications by default.
