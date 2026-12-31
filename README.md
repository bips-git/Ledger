# Ledger

A money tracker for Android that works fully offline. Record what you earn, spend and move between accounts, and see your net worth at a glance.

Ledger asks for no permissions at all, not even internet access. There are no ads, no tracking and no sign-up.

## What it does

- **Accounts:** cash, bank, cards and wallets. Credit cards and loans count as money you owe.
- **Transactions:** expenses, income and transfers, each with a date and a note.
- **Categories:** use your own, for spending and for income.
- **Search:** find a transaction by note, category, account or amount.
- **Overview:** net worth, this month's totals and recent activity on the home screen.
- **Appearance:** light, dark or pure black, with optional Material You colours and your choice of currency symbol.

## Your data

Everything is stored in a database on your phone. Android's app backup is turned off, so Ledger's data isn't copied to a cloud account.

That also means **there is no backup**. Ledger has no export yet, so uninstalling the app or losing the phone loses the data.

## Build it

There is no ready-made download yet. You need JDK 17, Gradle and the Android SDK (platform 36).

```sh
gradle assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. It is signed with your own local debug key. Ledger runs on Android 8.0 and newer.

It is written in Kotlin with Jetpack Compose and Material 3, and built with Claude as an openly credited collaborator.

## Licence

Ledger is free software under the [GNU General Public License v3.0](LICENSE). The bundled Inter and Manrope fonts are under the SIL Open Font License; see [`legal/`](legal/).
