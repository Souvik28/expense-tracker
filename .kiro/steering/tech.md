# Tech

- Package / applicationId: `com.souvikdutta.expensetracker`. Do not change after publishing.
- Kotlin, Jetpack Compose, Material 3, MVVM with clean layering (ui, domain, data).
- Room for storage, Hilt for DI, WorkManager for recurring entries and EMI reminders, DataStore for settings.
- minSdk 24, targetSdk latest. Use core library desugaring so `java.time` works on API 24.
- Money: integer paise (`Long`). Never Float or Double. Display in Indian grouping (1,23,456.00) with the rupee symbol.
- Time: store UTC epoch millis plus the time zone ID. Display in the user's zone.
- Only Apache-2.0 or MIT libraries. PDF text extraction uses PdfBox-Android (Apache-2.0). Network calls use the platform `HttpsURLConnection`, with no HTTP library.
- Database changes bump the Room version with a tested migration. Never use a destructive fallback.
- Never commit keystores, `local.properties`, API keys or `google-services.json`. The repo is public.
- Tests: JUnit and MockK for domain logic, Room tests, Compose UI tests.
