# Expense Entry: Tasks

- [x] 1. Build setup: add Room, Hilt, KSP, Navigation Compose, DataStore, core library desugaring and MockK to the version catalog and `app/build.gradle.kts`. Verify the debug build.
- [x] 2. Theme: implement the dark and light theme tokens, typography with a bundled open-licence font, and shapes from steering `design.md`. Add previews.
- [x] 3. `Money` value class with parsing and en-IN formatting, with unit tests.
- [x] 4. Domain models and `SplitCalculator` with unit tests (remainders, discounts, fees).
- [x] 5. Room entities, DAOs and database, with DAO tests (transaction, soft delete, date-range query).
- [x] 6. Category seed data from `categories.md`, run on first launch, with a test.
- [x] 7. Repositories and use cases: `ValidateExpense`, `SaveExpense`, delete and undo, merchant suggestions. Unit tests.
- [ ] 8. Hilt wiring and navigation graph.
- [ ] 9. Add expense screen and ViewModel: keypad, categories, merchant, date and time, payment method, note, tags. Tests.
- [ ] 10. Split editor with usual-split, fees and discounts. Tests.
- [ ] 11. Expense list with day grouping, filters, swipe delete and undo. Tests.
- [ ] 12. Needs-review list and flow. Tests.
- [ ] 13. Category and merchant management screens (add, rename, move, archive, mixed flag).
- [ ] 14. Accessibility and polish pass: TalkBack labels, font scaling, haptics, reduced motion.
- [ ] 15. Compose UI test for the add-expense flow, then update the README.

Each task ends with a passing build and tests, and one Conventional Commit.
