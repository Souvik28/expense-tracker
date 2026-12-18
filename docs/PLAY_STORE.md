# Publishing on Google Play: privacy and legal checklist

The app keeps all data on the phone and has no account, server, ads or analytics. That makes the Play forms short and the legal risk low, as long as what you declare matches what the app does. `PrivacyGuardTest` fails the build if the code drifts from the privacy policy (new permission, backup turned on, or an ads or analytics library).

This checklist is practical guidance, not legal advice. Have a lawyer review the policy, terms and name before launch if you want certainty.

## 1. Privacy policy (required)

Google Play requires a privacy policy link on the store listing and inside the app, even for apps that do not handle personal data ([Play Console Help](https://support.google.com/googleplay/android-developer/answer/9815348)).

- **In the app:** Manage, then Privacy and legal. Already done.
- **On the web:** publish `docs/legal/PRIVACY_POLICY.md` at a public, non-PDF address. The simplest way is GitHub Pages for this repository (Settings, Pages, branch `main`, folder `/docs`). The address will look like `https://<your-user>.github.io/<repo>/legal/PRIVACY_POLICY`. Put that address in Play Console under App content, then Privacy policy.
- Keep both copies identical. A test checks this.
- Use a contact email on your Play developer account that you read. The policy points people to it.

## 2. Data safety form

Google treats data as "collected" when it is sent off the device ([Google Play Help](https://support.google.com/googleplay/answer/11416267)). This app sends nothing to the developer or to third parties. Suggested answers:

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | Not applicable (no data collected). Invoice downloads use HTTPS only. |
| Do you provide a way for users to request that their data is deleted? | Not applicable: no data leaves the phone. Users can delete entries or uninstall. |

If you ever add sync, cloud backup, crash reporting, ads or analytics, update the policy and this form **before** releasing that version.

## 3. Financial features declaration

Every app with financial features must complete the Financial features declaration in Play Console, under App content ([Play Console Help](https://support.google.com/googleplay/android-developer/answer/16597822)).

- Declare **personal finance: budgeting or expense tracking** only.
- The app does **not** offer loans, credit lines, banking, payments, investments, insurance, crypto or money transfers. EMI tracking only records the user's own existing loans. Do not describe it as offering or arranging loans anywhere in the listing.

## 4. Other App content forms

| Form | Answer |
|---|---|
| Target audience | 18 and over |
| Ads | No ads |
| Content rating questionnaire | Utility or productivity; no violence, gambling, user-generated content sharing or chat |
| News app, COVID-19, government app | No |
| App access | All features work without login |

## 5. Store listing rules

- Do not use any store's or brand's logo, name or screenshots in the icon, feature graphic or title. Mentioning that the app "reads invoices from stores like Amazon, Flipkart and Nykaa" in the description is fine. Do not repeat brand names as keywords.
- Add a line to the description: "Not affiliated with or endorsed by any store mentioned."
- Screenshots must show the app with made-up data, never a real person's invoice, name or address.
- Do not promise savings or returns ("save ₹10,000 a month"). Say "track" and "see", not "guarantee".
- Upload `docs/brand/play-icon-512.png` as the hi-res icon.

## 6. India: DPDP Act 2023 and Rules 2025

The Digital Personal Data Protection Rules were notified in November 2025 ([PIB](https://static.pib.gov.in/WriteReadData/specificdocs/documents/2025/nov/doc20251117695301.pdf)). They put duties on organisations that process people's personal data. This app processes data only on the user's own phone, for their personal use, and the developer receives none of it. That is the strongest position you can be in. Keep it that way:

- Never add a server, sync or telemetry without a lawyer's review, consent screens and an updated policy.
- Answer privacy questions sent to your contact email.

## 7. Open-source licences

Shipped in the app under Privacy and legal: Apache License 2.0 (AndroidX, Compose, Kotlin, Hilt, Room, PdfBox-Android), the PdfBox-Android NOTICE, and the SIL Open Font License for Inter. If you add a library, check its licence (Apache-2.0 or MIT only, per `.kiro/steering/tech.md`) and add its notice.

## 8. Before each release

- [ ] `testDebugUnitTest` passes, including `PrivacyGuardTest`.
- [ ] The policy's effective date is updated if anything in it changed.
- [ ] The Data safety form still matches the app.
- [ ] Signing keys stay out of Git (see `.gitignore`).
