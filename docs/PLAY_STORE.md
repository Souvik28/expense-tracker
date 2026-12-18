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

## 8. Building and uploading a release

### Upload key (one time, already done)

- The upload key is `C:\Users\souvi\keystores\expense-tracker-upload.jks` (alias `upload`). Its passwords are in `keystore.properties` at the project root. Git ignores both.
- **Back up both files somewhere safe outside this computer** (for example an encrypted USB drive or a password manager). Without them you cannot publish updates until Google resets the key, which takes days.
- Use **Play App Signing** (the default). Google keeps the key that signs the app on users' phones; this upload key only proves the upload came from you.
- Upload certificate SHA-256: `F7:EC:15:8A:FB:8F:A2:75:0F:B9:01:71:5B:74:90:04:C6:1B:77:81:4E:CD:66:B8:DA:3B:2C:DD:26:2F:C1:E2`

### Build

```
gradlew.bat bundleRelease
```

The signed bundle is `app/build/outputs/bundle/release/app-release.aab`. Raise `versionCode` in `app/build.gradle.kts` by 1 for every upload after the first.

Always install the release APK (`gradlew.bat assembleRelease`) on a device and try adding an expense, the dashboard and a PDF import before uploading. The release build shrinks the code, and some problems only show up there.

### First upload in Play Console

1. **Set up your app** tasks on the Dashboard: privacy policy URL (section 1), app access, ads, content rating, target audience, Data safety (section 2), Financial features (section 3), government apps. Then the store listing: name, short and full description, the 512 px icon from `docs/brand/play-icon-512.png`, a 1024 x 500 feature graphic, and at least 2 phone screenshots with made-up data.
2. **Testing, Internal testing:** create a release, upload `app-release.aab`, add yourself as a tester, roll out. Install it from the opt-in link and try it on your phone.
3. **Testing, Closed testing:** personal developer accounts created after 13 November 2023 must run a closed test with at least 12 testers who stay opted in for 14 days before production is unlocked ([Play Console Help](https://support.google.com/googleplay/android-developer/answer/14151465)). Create a closed track, upload the same bundle, invite 12 or more people by email or Google Group, and keep them opted in.
4. **Production:** after 14 days, apply for production access from the Dashboard, answer the questions about your test, then create a production release.

## 9. Before each release

- [ ] `testDebugUnitTest` passes, including `PrivacyGuardTest`.
- [ ] The policy's effective date is updated if anything in it changed.
- [ ] The Data safety form still matches the app.
- [ ] Signing keys stay out of Git (see `.gitignore`).
