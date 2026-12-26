# Daily Quran Verse

A lightweight, browser-based web application that delivers one Quran verse per day to each visitor. Verses are drawn from all 6,236 ayat and rotate daily without repetition over a 365-day window, uniquely sequenced per user. A regenerate button allows loading an additional random verse on demand.

No backend, no build step, no dependencies beyond a web browser.

---

## Features

- One verse per visitor per day, non-repeating over a 365-day window
- Verses that continue into the next one are shown together, for example 107:4-7
- Unique per-user sequence derived from a persistent browser seed
- Arabic text with English translation (Sahih International)
- Regenerate button to load any additional random verse on demand
- Live data from the alquran.cloud public API with session-level response caching
- Animated ambient background with floating particles
- Responsive layout for desktop and mobile

---

## Project Structure

```
daily-quran-verse/
├── index.html
├── assets/
│   ├── css/
│   │   └── style.css       # All styles and animations
│   └── js/
│       ├── seed.js         # RNG, daily verse selection, and random verse
│       ├── api.js          # alquran.cloud API client with caching
│       ├── ui.js           # DOM helpers, renderer, and particles
│       └── main.js         # Application entry point
├── android/                # Android home screen widget (Kotlin)
├── .gitignore
└── LICENSE
```

---

## Getting Started

Clone the repository and open `index.html` directly in a browser. No installation required.

```bash
git clone https://github.com/bushidoways/daily-quran-verse.git
cd daily-quran-verse
open index.html
```

For live reload during development, use any static file server:

```bash
npx serve .
# or
python3 -m http.server 3000
```

---

## Android Widget

`android/` contains a native home screen widget for Android 12 and later, designed for the Galaxy A57 5G on One UI 9. Its glass takes its color from your wallpaper. It comes in three sizes, small (2×2), medium (4×2), and large (4×3), and switches between them when resized. It shows the daily verse, keeps the last verse when offline, and shows a new verse each time the screen locks, and has buttons for another verse and for copying the verse with its translation. Long verses scroll inside the widget. It keeps its own seed, so its daily verse differs from the website's.

The translation is Indonesian (Kemenag, from [EQuran.id](https://equran.id)) or English (Sahih International). It follows the phone's language until you choose one when placing the widget, or later in the widget's settings.

Requires JDK 17 or newer and the Android SDK with platform 37.

```bash
cd android
./gradlew assembleDebug
adb install -r build/outputs/apk/debug/one-day-one-verse-widget-debug.apk
```

The app has no screen of its own. Long-press the home screen, open Widgets, search for "One Day One Verse", and pick a size.

---

## How Verse Selection Works

Each visitor is assigned a random numeric seed stored in `localStorage` under the key `odov_s`. On every visit, the application computes a year-keyed shuffled sequence of 5,213 passages covering all 6,236 verses, using a mulberry32 pseudo-random number generator (seeded with `userSeed XOR (year * 7919)`). The 1-based day of the year is used as an index into that sequence.

The result is a deterministic, personalized, non-repeating verse rotation. The sequence changes each calendar year.

Pressing "Another verse" loads a separately randomized passage that is excluded from the daily rotation logic.

A passage is one verse, or several verses that belong together. A verse is joined to the next one where the Indonesian Ministry of Religious Affairs mushaf ends it with a "do not stop" (lā) pause mark, so a verse such as 107:4 is never shown without its continuation. The list is `PASSAGES` in `index.html` for the web and desktop apps, and `android/src/main/res/raw/passages.txt` for the Android widget. A unit test in `android/` keeps the two equal.

---

## API Reference

Verse data is sourced from the [alquran.cloud API](https://alquran.cloud/api) (free, no authentication required).

| Endpoint | Content |
|---|---|
| `/v1/surah/{s}/editions/quran-uthmani,en.sahih?offset={o}&limit={l}` | Arabic text and English translation (Sahih International) of one passage |

With the Indonesian translation, the Android widget also uses `https://equran.id/api/v2/surat/{s}`.

API responses are cached in memory for the duration of the session to avoid duplicate requests.

---

## License

MIT License. See [LICENSE](LICENSE) for details.
