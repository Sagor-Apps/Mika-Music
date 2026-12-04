# Mika Player

Mika Player (`v1.0.7`) is a modern, offline-first Android audio and video player built with Kotlin, Jetpack Compose, Material 3, and AndroidX Media3. It pairs a customizable multi-style player interface with fast persistent artwork/metadata caching, rich library management, and real-time audio controls.

## Features

- **Audio & Video Library:** Browse songs, albums, artists, album artists, genres, folders, playlists, and videos, with an option to include videos directly inside the Library tab.
- **Integrated & Full-Screen Video Playback:** Play videos inside the full-screen player artwork area and double-tap to switch seamlessly into the dedicated full-screen video player.
- **Player & Mini Player Customization:** Dedicated **Mini Player** (including Micro Mini Player docks) and **Player** style studios with configurable artwork scale, corner radius, borders, visualizer styles, and seekbars (including configurable waveform bar count).
- **Sound Control & Audio Effects:** Multi-band equalizer curve and presets, 432Hz pitch mode, linked or independent speed/pitch controls, skip silence, preamp/volume balance, mono audio, and sound effects.
- **Gestures & Multi-Selection:** Independent tap, double-tap, long-press, and swipe gestures for both Full Player artwork and song lists, expanded left/right swipe actions across tracks and queue, plus multi-select with Select All and Invert Selection.
- **File Operations & Scoped Storage Trash:** Copy and move audio tracks between folders, edit metadata tags, and safely trash or restore audio and video files (Android 11+ scoped storage compatible).
- **Persistent Artwork & Metadata Cache:** Per-track cached artwork and metadata stored locally for near-instant cold starts and smooth scrolling.
- **Home Screen Widgets:** Customizable 2x1 compact, 2x2 square (focused 3-button layout), and 4x2 expanded widgets.
- **Analytics, Lyrics & Backup:** Synchronized/custom `.lrc` lyrics viewer and editor, listening statistics and analytics, ZIP backup/restore, and custom adaptive app icons.

## Technology

- Kotlin & Coroutines / Flow
- Jetpack Compose & Material 3 (Edge-to-Edge, Navigation Compose)
- AndroidX Media3 (ExoPlayer & MediaSession)
- Room Database & Jetpack DataStore
- Coil, Palette & Gradle Kotlin DSL

## Requirements

- Android Studio with Android SDK 36 support
- JDK 11 or newer (JDK 17 used in CI)
- Android device or emulator running Android 7.0 (API 24) or newer

## Build and Run

Clone the repository and open it in Android Studio:

```bash
git clone https://github.com/sagorxzx/Mika.git
cd Mika
```

Run the `app` configuration on an emulator or physical device, or run unit tests locally with Gradle:

```bash
gradle :app:testDebugUnitTest
```

Release APKs are built automatically via GitHub Actions (`.github/workflows/build-release.yml`) on pushes to `main` or manual `workflow_dispatch`.

## Project Layout

```text
app/src/main/java/com/example/
├── cache/      # Persistent per-track artwork/metadata cache and observers
├── data/       # Room database, DataStore preferences, backup, and repository
├── media/      # Audio/video scanners, artwork manager, lyrics, and waveform extraction
├── model/      # Songs, videos, playlists, theme, and player configuration models
├── playback/   # Media3 playback service, controllers, DSP processor, and spectrum analyzer
├── ui/         # Compose screens, reusable components, Iconsax icons, navigation, and theme
├── util/       # Formatters, ringtone, and dynamic launcher icon utilities
└── widget/     # Home screen AppWidget providers
```

## Contributing

Bug reports and contributions are welcome. Please open an issue or pull request with a brief summary of your proposed change.

## License

No license file is currently included. Please check with the repository owner before redistributing or reusing this project.
