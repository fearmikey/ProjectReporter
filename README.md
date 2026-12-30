<h1 align="center"><img src="docs/readme/header.svg" width="100%" alt="ProjectReporter"></h1>

<p align="center">
  <a href="https://github.com/fearmikey/ProjectReporter/releases/latest"><img src="https://img.shields.io/github/v/release/fearmikey/ProjectReporter?style=flat-square&color=E67E22&labelColor=2C3E50&label=release" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-E67E22?style=flat-square&labelColor=2C3E50" alt="Android 11+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-E67E22?style=flat-square&labelColor=2C3E50" alt="license MIT"></a>
  <img src="https://img.shields.io/badge/works-offline-E67E22?style=flat-square&labelColor=2C3E50" alt="works offline">
</p>

<p align="center">
  <a href="#overview">Overview</a> ·
  <a href="#site-visit-form">Site visit form</a> ·
  <a href="#key-features">Key features</a> ·
  <a href="#technical-stack">Technical stack</a> ·
  <a href="#getting-started">Getting started</a>
</p>

## Overview
ProjectReporter is an Android application designed for site engineers to document site visits efficiently. It allows users to create project reports, capture photos, add notes, and export the final documentation as PDFs.

<table align="center">
  <tr>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="160" alt="Projects"><br><sub>Projects</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width="160" alt="Site photos"><br><sub>Site photos</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="160" alt="Notes"><br><sub>Notes</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="160" alt="Export options"><br><sub>Export options</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="160" alt="Finished report"><br><sub>Finished report</sub></td>
  </tr>
</table>

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Site Visit Form

| Section | What goes in it |
|---|---|
| **1. Project** | Project ID, name, and who made the visit |
| **2. Photos** | Taken in the app or imported, with optional time, GPS and project watermarks |
| **3. Notes** | Bullets, numbered lists and checklists |
| **4. Branding** | Your company logo, and colors picked from it |
| **5. Report** | ☑ PDF ☑ Word (.docx) |
| **6. Records** | Kept on the phone, with a full ZIP backup when you want one |

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Key Features
- Project Management: Organize and edit site visits by project ID, name, and engineer details in a full-screen form that stays usable on small phones with large text (the Project summary field is printed on the report).
- Multimedia Documentation: Capture and attach photos directly to project reports with configurable photo watermarks (Timestamp, GPS, Project Details), import photos from the gallery, a full-screen viewer that swipes between a report's photos (with a "14 of 60" counter, pinch and double-tap zoom, and the photo's note), save photos back to it (one or a whole selection), and share one or several photos with other apps through the system share sheet.
- Custom Branding: Company logo upload support with dynamic color scheme extraction using AndroidX Palette.
- Annotation & Rich Notes: Add detailed notes with interactive bullet lists, numbered lists, checklists, and undo/redo support. Unsaved note text is kept as a draft and comes back if the app is closed.
- Export Capabilities & Notifications: Generate professional PDF and Word (.docx) reports in Letter or A4, named `<Project name>_<date>`, with photos and notes in capture order (oldest first), note lists and checklists as real Word lists, a Share / Open message right after the export (shared under the report's file name), completion notifications and quick download folder access. The export dialog remembers your last format and layout.
- Data Backup & Restore: Full JSON and media ZIP export/import for complete cross-device data backup. Restore merges: it only adds the reports, photos and notes the phone doesn't have, never overwrites or deletes anything on the phone, and keeps your current settings; after a backup, send the zip to Drive, email or another app to keep a copy off the phone.
- Flexible Role Customization: Save your role or title (engineer, site inspector, architect, or anything else) with your profile; form fields use plain labels such as "Your name" and "Prepared by".
- Data Persistence: Local database storage using Room for offline access.
- User Profiles: Maintain inspector information for consistent report headers.
- Accessible Dynamic Themes: Custom Material 3 theme engine with WCAG 2.x AA/AAA color contrast validation, High Contrast mode, and AMOLED dark mode. Follows the phone's light/dark setting by default.
- Large Text Friendly: Every screen and dialog scrolls and keeps its buttons reachable at the largest font and display sizes; toolbar icons show their name on long-press.
- Tactile Feedback: System-integrated haptic responses for selection, deletion, and restoration actions.
- Recycle Bin: Deleted reports, photos and notes stay restorable for 30 days, with labeled Restore and Delete forever buttons and the date each item was deleted. Deleting forever (or the automatic 30-day cleanup) also removes the photo files.
- Optional Camera: Gallery import and notes work without camera access; if the camera is turned off, the app explains how to turn it back on in App settings.
- Optimized Performance: Memory-cached image loading with Coil, lifecycle-aware state collection, and predictive back navigation support.
- Fast Scrolling: Accurate, auto-hiding scroll bars on every scrollable screen; drag the thumb to jump through long project lists and reports.

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Technical Stack
- Language: Kotlin
- UI Framework: Jetpack Compose with Material 3
- Architecture: MVVM with Hilt for Dependency Injection
- Local Database: Room
- Image Loading: Coil (custom ImageLoader with memory caching and crossfade)
- Async Processing: Kotlin Coroutines & Lifecycle-Aware Flows
- Export Services: Android-native PdfDocument PDF generation and Apache POI-based Word document generation
- Build Optimization: R8 code minification and resource shrinking

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Getting Started
To build the project, ensure you have the latest version of Android Studio installed.
1. Clone the repository.
2. Sync the project with Gradle files.
3. Run the application on an Android device or emulator (API 30+).

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## License
Released under the MIT License. See [LICENSE](LICENSE) for details.
