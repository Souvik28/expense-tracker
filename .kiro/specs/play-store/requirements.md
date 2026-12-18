# Play Store Readiness: Requirements

## Introduction
Get the app ready to publish on Google Play without privacy or intellectual-property risk. The app keeps all data on the phone. This spec covers the icon, the in-app legal pages and the guards that keep the code and the privacy policy in step. Full publishing steps are in `docs/PLAY_STORE.md`.

## Requirements

### 1. Original app icon
1. The launcher icon, themed icon, legacy icons and the 512 px Play icon SHALL come from one original vector drawing made for this project, with no fonts, clip art or third-party marks.
2. The design SHALL avoid common finance marks (rupee in a circle, wallet, shield, card) and SHALL NOT resemble another company's logo.
3. Where the artwork came from SHALL be recorded in `docs/brand/BRAND.md`.

### 2. Privacy policy and terms in the app
1. The app SHALL show the privacy policy, the terms of use and the open-source licences without needing the internet.
2. The privacy policy in the app SHALL be identical to the copy in `docs/legal` that is published on the web.
3. The policy SHALL describe only what the app actually does: data on the phone only, internet only to download a shared invoice from allowlisted HTTPS hosts, no ads, analytics or tracking, no backup to the cloud.
4. The app SHALL say that store names belong to their owners and the app is not affiliated with them.

### 3. Guards
1. The build SHALL fail if the app gains a permission other than internet, turns cloud backup on, allows cleartext traffic, or adds an ads, analytics or crash-reporting library.
2. The build SHALL fail if the in-app policy or terms differ from the published copies.

### 4. Licences
1. The app SHALL ship the Apache License 2.0, the PdfBox-Android NOTICE and the SIL Open Font License for the bundled Inter font.

## Out of scope for now
Choosing the final app name, trademark filing, and the store listing text. These need the owner's decision; see `docs/brand/BRAND.md` and `docs/PLAY_STORE.md`.
