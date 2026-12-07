<p align="center">
  <img src="docs/images/banner.jpg" alt="Kizuna — manga, but make it yours" width="100%" />
</p>

<p align="center">
  <img src="docs/images/kizuna-icon.png" alt="Kizuna icon" width="76" />
</p>

<h1 align="center">Kizuna</h1>

<p align="center">
  <strong>manga, but make it yours.</strong><br/>
  A native Android manga shelf &amp; reader built with Kotlin + Jetpack Compose, styled with purple pixel windows, hard ink borders, offset shadows, and Mihon/Tachiyomi extension support.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-6A2FA0?style=for-the-badge&logo=android&logoColor=FFF8FF" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-FF4FA0?style=for-the-badge&logo=kotlin&logoColor=FFF8FF" alt="Kotlin Jetpack Compose" />
  <img src="https://img.shields.io/badge/Extensions-Mihon%20%2F%20Keiyoushi%201.6-2F0A44?style=for-the-badge" alt="Mihon Compatible" />
</p>

---

## Overview

**Kizuna** (*Japanese for bond*) is a local-first Android manga &amp; manhwa reader built around the `kurizu.exe` aesthetic — crisp cream windows, `#2F0A44` ink outlines, offset drop shadows, twinkling pixel hearts, and Silkscreen labels.

Read local `.cbz` archives and image folders offline, browse **MangaDex** out of the box, or install **Mihon / Tachiyomi-compatible extensions** from Keiyoushi and custom `index.json` repositories.

---

## Highlights &amp; Features

### Shelf &amp; Library
- **Layouts**: Adaptive cover grid, compact grid, or detailed list view.
- **Continue Reading**: Resume card with chapter progress at the top of your shelf.
- **Multi-Select (Long Press)**: Long-press any title on your shelf to select multiple mangas, then either **delete downloaded chapters only** (keeping the titles on your shelf) or **remove the selected mangas** completely.
- **Organize**: Search by title/author/tag, filter by status (`all`, `reading`, `unread`, `done`) or custom categories, and sort by last read, date added, title, or unread count.
- **Local Imports**: Import individual `.cbz`/`.zip` files or scan an entire folder tree of images into app storage.

### Reader
- **Vertical (Webtoon / Manhwa) &amp; Paged Modes**: Seamless continuous vertical scrolling across chapters (automatically preloads and flows into the next chapter without timers) or classic left-to-right / right-to-left paged reading.
- **Manhwa-Safe Image Rendering**: Smart aspect-ratio layout with capped GPU-safe texture decoding (`1600×4096`) and animated WebP/GIF support so long vertical strips always render sharply without stretching or blank frames.
- **Controls &amp; Comfort**: Pinch &amp; double-tap zoom, tap zones, volume-key page turns, adjustable page gap, grayscale/sepia/invert filters, brightness dimmer, keep-screen-on, and immersive fullscreen.

### Browse — Sources, Pinning &amp; Global Search
- **Pinned Sources &amp; Global Search**: Pin (**★**) your favourite sources to search **only those** when you type a title and tap **GO**. Leave nothing pinned to scan **all** visible sources at once and stream results grouped by source.
- **Language Filters**: Quickly filter installed extension sources by language (`EN`, `ALL`, and top installed languages) so multi-language extensions stay tidy.
- **Built-in Sources**: MangaDex (official API) and Local files included out of the box.

### Extensions (Mihon / Tachiyomi 1.6 Compatible)
- Hosts the `eu.kanade.tachiyomi` compatibility layer directly (including `BrotliInterceptor`, `RateLimitInterceptor`, `cloudflareClient`, `kotlinx.serialization 1.9`, and persisted per-host `Referer` / `User-Agent` headers).
- Pre-configured with the **Keiyoushi** extension repository (`index.json`) plus support for adding custom repository URLs.
- Install, update, reload, and uninstall extensions right from **Browse → Extensions**.

### Dedicated Downloads Tab (`dl`)
- **Live Queue &amp; Per-Page Progress**: Watch active downloads (`download.sys`) with current manga, chapter, and per-page progress.
- **Instant Cancel**: Cancel a single chapter, remove queued chapters, or cancel the entire queue immediately (aborts in-flight HTTP calls).
- **Batch Download &amp; Cleanup**: Download all chapters of a title in one tap, or delete offline copies per chapter, per manga, or globally from the **dl** tab or manga detail screen.

### Updates, History &amp; Backup
- **Updates**: Check all online titles for new chapters with one tap or automatic intervals (`6h`, `12h`, `24h`).
- **History**: Recent reading timeline with quick resume and incognito mode.
- **JSON Backup &amp; Restore**: Export and restore your entire shelf, categories, history, and settings as a single JSON file.

---

## Mascot &amp; Visual Identity

<p align="center">
  <img src="docs/images/mascot.png" alt="Kizuna mascot" width="140" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="docs/images/avatar.png" alt="kurizu avatar" width="140" />
</p>

| Token | Hex | Usage |
| --- | --- | --- |
| `ink` | `#2F0A44` | Hard borders, text, shadows |
| `plum` | `#3B1157` | Night gradient background |
| `grape` | `#6A2FA0` | Taskbar &amp; accents |
| `violet` | `#8B4FD0` | Surface highlights |
| `lilac` | `#DCC4F7` | Window titlebars &amp; metadata |
| `mist` | `#F3E8FF` | Secondary buttons &amp; chips |
| `paper` | `#FFF8FF` | Window card backgrounds |
| `pink` / `pink-hot` | `#FF8ECB` / `#FF4FA0` | Default accent &amp; pixel hearts |
| `lime` / `cyan` / `yellow` | `#C8FF64` / `#7EE8FF` / `#FFD84D` | Optional theme accents &amp; window dots |

Typography: **Chango** (display), **Quicksand** (UI), **Silkscreen** (pixel labels), **Gaegu** (handwritten notes).

---

## Build &amp; Install

### Requirements
- JDK 17+ (JDK 21 recommended)
- Android SDK 35 + build-tools
- Gradle wrapper (included)

### Build the Debug APK (PowerShell)
```powershell
.\gradlew.bat --no-daemon "-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8" "-Pkotlin.compiler.execution.strategy=in-process" :app:assembleDebug
```

Output APK:
```text
app\build\outputs\apk\debug\app-debug.apk
```

### Install via ADB
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
Or copy `app-debug.apk` onto any Android 8.0+ device and open it to install (allow *Install unknown apps* if prompted).

### Run Unit Tests
```powershell
.\gradlew.bat --no-daemon "-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8" "-Pkotlin.compiler.execution.strategy=in-process" :app:testDebugUnitTest
```

---

## Project Layout

```text
kizuna/
├─ app/src/main/
│  ├─ java/com/kurizu/kizuna/
│  │  ├─ MainActivity.kt          Edge-to-edge Compose host
│  │  ├─ KizunaApp.kt             Coil ImageLoader (GIF/WebP + OkHttp headers)
│  │  ├─ KizunaRoot.kt            Navigation, taskbar, toasts, file pickers
│  │  ├─ KizunaViewModel.kt       State, global search, downloads, imports, extensions
│  │  ├─ data/
│  │  │  ├─ Models.kt             Manga, Chapter, Category, Settings, PersistedState
│  │  │  ├─ KizunaRepository.kt   Atomic JSON persistence, categories, backup, CBZ/folder imports
│  │  │  ├─ ExtensionManager.kt   Repository index parser, APK loader, installed extensions
│  │  │  ├─ ImageHeaders.kt       Persisted per-host & per-URL headers for image requests
│  │  │  └─ MangaDexApi.kt        Popular, search, chapter feed, at-home pages, downloads
│  │  └─ ui/
│  │     ├─ theme/                Colors, typography, Material 3 theme
│  │     ├─ components/           Window cards, pixel buttons, covers, taskbar
│  │     └─ screens/              Library, Detail, Reader, Downloads, Updates, History, Browse, More
│  ├─ java/eu/kanade/tachiyomi/   Mihon / Tachiyomi extension compatibility layer
│  ├─ assets/demo/about/          Mascot & avatar artwork
│  └─ res/                        Fonts, launcher icons, splash, themes
├─ docs/images/                   README banner, icon, mascot & avatar
└─ gradle/                        Gradle wrapper 8.9
```

---

## Privacy

- No accounts, analytics, ads, or telemetry.
- Local imports and library JSON stay strictly on your device.
- Network requests are only made to MangaDex, installed extension sources, or extension repositories you explicitly browse or refresh.

---

## Credits

- Art, mascot, avatar, and palette: **kurizu**
- Inspired by **Mihon** for the library → detail → reader flow, sources/extensions architecture, and settings layout
- Built with Kotlin, Jetpack Compose, Material 3, Navigation Compose, Coil, OkHttp, Gson, and kotlinx.serialization

*Made with too much coffee and a pixel heart. ♡*
