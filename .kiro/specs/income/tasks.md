# Income: Tasks
Prerequisite: the expense-entry spec is complete.

- [x] 1. Delete an expense from its edit screen: `AddExpenseViewModel.onDelete()`, a Delete action with a confirmation dialog, tests. _Requirements: 5.1, 5.2, 5.3_
- [x] 2. `IncomeEntity`, `IncomeDao`, database version 3 with a migration test, and DAO tests (range query, soft delete, restore). _Requirements: 1.6, 2.2, 2.3_
- [x] 3. `Income` model, `IncomeRepository`, `SaveIncome`, `DeleteIncome`, `UndoDeleteIncome` with unit tests. _Requirements: 1.2, 1.3, 1.4, 1.7_
- [ ] 4. `AddIncomeViewModel` and `AddIncomeScreen` with source chips and the route. ViewModel tests. _Requirements: 1.1 to 1.5, 2.1, 2.4_
- [ ] 5. Home screen tabs, the Income list with swipe delete and Undo, and the month summary rows. Tests. _Requirements: 2.2, 2.3, 2.5, 3.1 to 3.4, 4.1 to 4.3_
Each task ends with a passing build and tests, and one Conventional Commit.
