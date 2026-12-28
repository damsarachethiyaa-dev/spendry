# Spendry

An expense tracker for Android that is quick to use and keeps everything on the phone.

**[Download the APK](https://github.com/damsarachethiyaa-dev/spendry/releases/latest/download/Spendry.apk)** (Android 8 or newer)

<p>
<img src="docs/home.png" width="200" alt="The month, with a bar for every day">
<img src="docs/add.png" width="200" alt="Adding an expense">
<img src="docs/insights.png" width="200" alt="Where the money went">
<img src="docs/budgets.png" width="200" alt="Budgets">
</p>

The entries in the pictures are invented.

## What it does

- **Add in seconds.** The number pad is open at once. Amount, category, done
- **See the month.** Every day is a bar. Slide a finger along them to see what each day cost
- **Budgets** for the whole month and for single categories. Spendry says how much you can still spend each day
- **Repeating entries** for rent, bills and salary, every week, month or year
- **Insights:** where the money went, six months side by side, and a fair comparison with the month before, only up to the same day
- **Search** in notes and categories, with the sum of what was found
- **Your own categories** with 30 icons and 10 colours
- **Every currency** with up to two decimals
- **Your data is yours:** save a table for Excel or Google Sheets, or a backup file for a new phone

## Private

Spendry does not ask for a single permission, not even for the internet. It could not send your entries anywhere if it wanted to.

## Install

1. Open the APK on the phone. Android asks once if your browser may install apps.
2. Play Protect may warn, because the app is not from the Play Store.

## How it is made

Kotlin, Jetpack Compose and Room.

| Folder | What it is |
| --- | --- |
| `logic` | Money, repeating dates, months, backup and table. Plain Kotlin without Android, tested on its own |
| `data` | The database |
| `ui` | The screens |

Some decisions behind it:

- **Money is counted in whole hundredths**, never in decimal fractions, which cannot hold 0.10 exactly.
- **Repeating entries are counted from the first date**, not from the last one. A rent paid on the 31st falls on 28 February and then on 31 March again, instead of staying on the 28th for ever.
- **Nothing is written twice.** Repeating entries are caught up when the app opens, also after months. The database allows each one only once per day.
- **Restoring is all or nothing.** The file is read and checked completely before anything changes.
- **Tables are safe to open.** A note like `=1+1` is saved as text, so Excel does not run it.

## Build and test

Needs JDK 17 and the Android SDK (platform 34).

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
```

The last one needs a phone or an emulator. It taps through all screens.

## Limits

- One currency at a time. Changing it changes the sign, it does not convert amounts.
- No sync between phones. Use the backup file to move.
- English only.

## Licence

[MIT](LICENSE). Made by Chethiya Rathnasekara. Typeface: [Red Hat Display](https://github.com/RedHatOfficial/RedHatFont) (SIL Open Font License). Icons: [Lucide](https://lucide.dev) (ISC).
