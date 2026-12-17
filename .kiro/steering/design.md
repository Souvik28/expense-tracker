# Design

Premium, dark-first look inspired by fintech apps such as CRED. Take inspiration from the style only. Do not copy CRED's logo, name, illustrations, fonts or other assets.

## Visual language
- Dark first. Near-black background (#0B0B0F), raised surfaces in slightly lighter charcoal (#16161D, #1F1F28), and a light theme that keeps the same character.
- Soft neumorphic cards: subtle inner and outer shadows, rounded corners (20 to 28dp), thin 1dp translucent borders. Avoid heavy gradients.
- One accent colour for key actions (a warm gold or electric violet), plus restrained semantic colours: green for savings and under budget, amber for near the limit, red for overspend.
- Large, confident typography with tight hierarchy. Big numbers for amounts, small muted labels. Use an open-licence font bundled in the app (for example Inter, Sora or Space Grotesk, all under the SIL Open Font License).
- Amounts shown in Indian grouping with the rupee symbol, and tabular figures so digits line up.
- Generous spacing, one primary action per screen, and no clutter.

## Motion
- Short, smooth transitions (200 to 350 ms) with Compose animations: shared-element transitions between list and detail, animated number counters on the dashboard, animated chart reveal, springy press feedback on cards and buttons.
- Haptic feedback on save and on delete with undo.
- Respect the system "remove animations" setting.

## Key screens
- Home: this period's spend as a hero number, a period switcher (Month, 3M, 6M, Year, FY), budget ring, top categories, upcoming EMIs, and a prominent Add button.
- Add expense: custom numeric keypad, category chips, merchant suggestions, split toggle, date and time chip.
- Reports: charts (donut by category, bar by month, trend line), comparison with the previous period.
- EMI: a card-style view per payment source, with progress toward payoff.
- Insights: suggestion cards with the saving amount in large type.

## Quality rules
- Material 3 as the base, customised through a single theme (colour, shape, typography tokens). No hard-coded colours in screens.
- Dark and light themes, with dynamic colour turned off by default so the brand look stays consistent.
- Accessibility: contrast ratio at least 4.5:1 for text, 48dp touch targets, TalkBack labels, font scaling to 200%, no meaning conveyed by colour alone.
- Edge-to-edge layout and predictive back.
- Compose previews for each component in dark, light and large-font settings. Screenshot tests for the main screens.
- Performance: no jank on a mid-range phone. Use Baseline Profiles and lazy lists.
