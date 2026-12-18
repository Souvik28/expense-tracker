# Expense Entry: Tasks

- [x] 1. Build setup: add Room, Hilt, KSP, Navigation Compose, DataStore, core library desugaring and MockK to the version catalog and `app/build.gradle.kts`. Verify the debug build.
- [x] 2. Theme: implement the dark and light theme tokens, typography with a bundled open-licence font, and shapes from steering `design.md`. Add previews.
- [x] 3. `Money` value class with parsing and en-IN formatting, with unit tests.
- [x] 4. Domain models and `SplitCalculator` with unit tests (remainders, discounts, fees).
- [x] 5. Room entities, DAOs and database, with DAO tests (transaction, soft delete, date-range query).
- [x] 6. Category seed data from `categories.md`, run on first launch, with a test.
- [x] 7. Repositories and use cases: `ValidateExpense`, `SaveExpense`, delete and undo, merchant suggestions. Unit tests.
- [x] 8. Hilt wiring and navigation graph.
- [x] 9. Add expense screen and ViewModel: keypad, categories, merchant, date and time, payment method, note, tags. Tests.
- [x] 10. Split editor with usual-split, fees and discounts. Tests.
- [x] 11. Expense list with day grouping, filters, swipe delete and undo. Tests. _Requirements: 5.1, 5.2, 6.2_
- [x] 12. Needs-review list and flow. Tests. _Requirements: 4.3, 4.4_
- [x] 13. Category and merchant management screens (add, rename, move, archive, mixed flag). _Requirements: 3.6, 4a.1_
- [x] 14. Accessibility and polish pass: TalkBack labels, a Delete accessibility action on list rows, the split toggle row as one switch, font scaling, haptics, and motion that respects reduced animations (`Motion.kt`). _Requirements: 5.4, Non-functional_
- [x] 15. Instrumented Compose UI tests (quick add, empty amount error, split balance, accessible delete and undo) using `ui/TestTags.kt`, the Hilt test runner and androidx.test 1.3 / Espresso 3.7. Update the README.

- [x] 16. `CategorySuggester` and `CategorySearch` with synonyms in `DefaultCategories`, and the category usage DAO query. Unit and Room tests. _Requirements: 7.2, 7.3, 7.6_
- [x] 17. Suggestions in `AddExpenseUiState` for the main category and for split lines. ViewModel tests. _Requirements: 7.1, 7.2, 7.3, 7.8_
- [x] 18. `CategorySuggestionRow` on the add screen and the new `CategoryPickerSheet` (search, suggested, group grid, drill-down, empty search state), with group icons and previews. _Requirements: 7.1, 7.4, 7.5, 7.6, 7.7, 7.9_
- [x] 19. Instrumented tests: pick a suggested category in one tap, and find "Fuel" by searching "petrol". _Requirements: 7.1, 7.6_
- [x] 20. Keypad calculator: `AmountInput` expressions with + - Ã— Ã· =, `AmountDisplay` with live result, operator row on `Keypad`. Unit, ViewModel and instrumented tests. _Requirements: 8.1 to 8.10_

Each task ends with a passing build and tests, and one Conventional Commit.

## Follow-ups for later phases
- Favourite (pinned) categories and time-of-day suggestions, if the automatic suggestions turn out not to be enough.
- Custom date range filter: delivered by the period reporting engine (phase 3).
- Encrypted export and restore: phase 8.
