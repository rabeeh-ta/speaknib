# Speaknib for Android

Dictation into any app, on the phone itself. A bubble appears above the keyboard while you are in a text field: tap it, talk, and tap the check; or hold it while you talk. Android 13 or later, 64-bit ARM.

## Privacy

There is no login and no server. The app goes online only to download a language (`Models.kt`), from the same pinned files as the desktop app.

| It asks for | Because |
|---|---|
| Microphone | To hear you, from the moment you tap or hold the bubble until you finish. Audio is never saved. |
| Accessibility | To know when a text field and the keyboard are open, and to type there. It never reads the screen. When it types, it asks for the one character before the cursor, to know if a space is due. |
| Contacts (optional) | To spell people's names right. Only names are read, once, and the copy stays in the app's folder. |

Unlike on the desktop, dictated text is kept in a list on the home page, in the app's folder and outside backups. Settings turns that off.

## Names

`engine/src/names.rs` picks the contacts and own words that sound like what is being said, and has the engine lean towards those. When that is not enough, a dictionary entry can say what to write instead of what it hears. Snippets work the same way: a few spoken words become a longer text.

## Style

`Style` in `Store.kt` sets capitals and the last full stop by the kind of app (personal, work, email, other), told apart by package name. The words stay as they were said.

## Build it

You need Rust, JDK 21, and an Android SDK with NDK 28.2.13676358 (`ANDROID_HOME`).

```sh
rustup target add aarch64-linux-android
cd android
./gradlew installDebug
```

`cd engine && cargo test` tests the engine's side on your computer; `tests/speech.rs` explains how to do that with real speech.

Debug builds have two helpers for testing: `Rehearsal.kt` hears a file instead of the microphone, and `FieldsActivity.kt` shows a field of a given kind (text, search, password, number). Neither is in release builds.

| Path | What it does |
|---|---|
| `engine/` | The speech engine (`src-tauri/vendor/tinyasr`) for Android, and the names |
| `BubbleService.kt` | When the bubble shows, and typing |
| `BubbleView.kt`, `Wave.kt` | How it looks and is touched |
| `Dictation.kt` | From the microphone to text |
| `Store.kt`, `Models.kt` | What is kept, and downloads |
| `Onboarding.kt`, `MainActivity.kt`, `Parts.kt` | The pages |
