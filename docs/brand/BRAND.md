# Brand and app icon

## The mark

A receipt torn diagonally into two pieces, with its lines cut out, in gold on a near-black tile. It stands for the app's core idea: a bill split into what it was really spent on.

![Play Store icon](play-icon-512.png)

## Where it came from

- Drawn from scratch for this project on 18 December 2026, as vector paths in `app/src/main/res/drawable/ic_launcher_foreground.xml`. The PNG files are rendered from the same shapes.
- It uses no font, clip art, icon set, stock image or AI-generated image, and copies no other company's logo. Keep this record. It shows when and how the artwork was made if anyone ever asks.
- Colours come from the app theme (`ui/theme/Color.kt`): gold `#E8C170` with lighter `#F8E2A8` and deeper `#B3842A`, background `#0B0B0F` to `#2A2A35`.
- The design deliberately avoids common finance-app marks: no rupee sign in a circle, no wallet, no shield or crest, no card.

## Files

| File | Use |
|---|---|
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | Adaptive icon foreground (Android 8 and later) |
| `app/src/main/res/drawable/ic_launcher_background.xml` | Adaptive icon background |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` | Themed icon (Android 13 and later) |
| `app/src/main/res/mipmap-*/ic_launcher*.png` | Android 7.0 and 7.1 |
| `docs/brand/play-icon-512.png` | Google Play hi-res icon: 512 x 512 PNG, full square. Play adds the rounded corners and shadow itself. |

## Before you publish

An original drawing protects you from copyright claims. A trademark claim depends on the name and logo you use in the market:

1. **Pick a distinctive app name.** "Expense Tracker" describes the app, so nobody can own it, and hundreds of listings already use it. A made-up or unusual name is easier to find, and you can register it as a trademark. Search the name on Google Play and on the web first.
2. **Search the Indian trademark register** on the free [IP India public search](https://tmrsearch.ipindia.gov.in): a wordmark and phonetic search for the name, and a Vienna-code (image) search for the logo, in class 9 (software) and class 36 (finance).
3. **Optionally file a trademark** for the name and logo with IP India. A trademark attorney can do the search and filing for a fixed fee.

This is practical guidance, not legal advice. For certainty, ask a lawyer to review the name and logo before launch.
