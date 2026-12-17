---
name: compose-screen
description: Build or change a Jetpack Compose screen or component in the Expense Tracker so it follows the app's design system, motion, accessibility and testing conventions. Use when adding a screen, card, list, dialog or chart, or when restyling existing UI.
---

# Compose screens in this app

Read `.kiro/steering/design.md` first. It is the source of truth for the look. This skill covers how to apply it in code.

## Theme and components
- Colours come from `MaterialTheme.colorScheme` and `AppTheme.colors` (`positive`, `caution`, `negative`). Never hard-code a colour in a screen. New tokens go in `ui/theme/Color.kt` and `Theme.kt`.
- Text styles come from `MaterialTheme.typography` (Inter, with tabular figures). Big amounts use `displayMedium`. Labels use `labelMedium` with `onSurfaceVariant`.
- Shapes come from `MaterialTheme.shapes`. Cards use `AppCard` from `ui/components`.
- Reuse the shared components: `AppCard`, `Keypad`, `CategoryPickerSheet`, `DatePickerDialogFor`, `TimePickerDialogFor`, and the motion helpers in `Motion.kt`.
- Semantic colour never carries meaning alone. Pair it with text such as "₹1,200 over budget".

## Motion
- Use the tokens in `Motion` (enter 280 ms, counter 650 ms, stagger 40 ms). Stay within 200 to 350 ms for transitions.
- Tappable cards use `Modifier.bouncyClickable { }` instead of `clickable`.
- List items use `Modifier.animateItem().revealOnEnter(index)`.
- Changing totals use `AnimatedAmountText(amount)`.
- These helpers already skip animation when the system animator scale is 0. Custom animations must check `rememberReduceMotion()` too.
- Haptics: `Confirm` on save, `LongPress` on delete, `TextHandleMove` on keypad keys.

## State
- One `UiState` data class per screen, exposed by the ViewModel as `StateFlow`. Collect it with `collectAsStateWithLifecycle()`.
- ViewModels are `@HiltViewModel` and get data from repositories and use cases, never from DAOs directly.
- Navigation routes live in `ui/navigation/AppNavHost.kt`. Add new routes to `Routes` and wire them in `MainActivity`.

## Accessibility
- Every icon button has a `contentDescription`. Decorative icons pass `null`.
- Touch targets are at least 48 dp. Use `heightIn(min = 48.dp)`.
- A label and its switch form one row with `Modifier.toggleable(role = Role.Switch)`, and the `Switch` gets `onCheckedChange = null`.
- Any swipe action also needs a `CustomAccessibilityAction`, the way list rows offer "Delete".
- Text must wrap, not clip, at 200% font scale. Avoid fixed heights on text containers.
- Use edge-to-edge insets (`systemBarsPadding`, `imePadding`).

## Testing
- Add a tag to `ui/TestTags.kt` for each control a test needs, and apply it with `Modifier.testTag(...)`. Tests use `onNodeWithTag`, so copy and styling changes do not break them.
- Add `@Preview`s in dark, light and `fontScale = 2f` for new components.
- Instrumented flow tests go in `app/src/androidTest` with `@HiltAndroidTest`, and clear the database in `@Before`.
