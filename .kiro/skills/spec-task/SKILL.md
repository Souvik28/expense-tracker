---
name: spec-task
description: Implement the next task from a feature spec in .kiro/specs/<feature>/tasks.md for the Expense Tracker Android app. Use when the user says "do the next task", "implement task N", "continue the spec", or names a feature such as emi or expense-entry.
---

# Implement a spec task

Each feature has `requirements.md`, `design.md` and `tasks.md` in `.kiro/specs/<feature>/`. Steering files in `.kiro/steering/` apply to every task.

## Steps
1. Read `tasks.md` and choose the first unchecked task, or the one the user named. Check its prerequisites and any notes at the top of the file.
2. Read the requirement numbers the task cites in `requirements.md`, and the matching part of `design.md`. Do not build beyond the task.
3. Read the existing code you will touch. Reuse the domain types (`Money`, `SplitLine`), the repositories and the shared UI components. Do not create parallel versions of them.
4. Write the code and its tests together:
   - Pure logic goes in `domain/` with JVM unit tests.
   - Database code gets Robolectric tests with an in-memory Room database.
   - ViewModels get Robolectric tests that use the real repositories over an in-memory database.
   - User flows get instrumented tests that find controls by `ui/TestTags.kt`.
5. Build and test. See the `android-build-test` skill for the commands and known problems.
6. If a requirement turns out wrong or incomplete, update `requirements.md` and `design.md` in the same change. Say so in the commit message.
7. Mark the task `- [x]` in `tasks.md`.
8. Commit with a Conventional Commit message (`feat:`, `fix:`, `test:`, `docs:`, `build:`, `chore:`), one commit per task. Push to `origin main`.

## Before committing
- `git status` shows no build logs, screenshots or `.kotlin/` files. Never commit `local.properties`, keystores or `google-services.json`. The repo is public.
- Run the `money-time-rules` skill's checklist on any code that touches amounts or dates.
- Do not revert or overwrite changes you did not make. If the user changed files, build on them.

## Reporting
Tell the user which task you finished, the test counts, anything you changed in the spec, and the next task.
