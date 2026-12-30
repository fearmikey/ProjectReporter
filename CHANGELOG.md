# Changelog

All notable changes to this project will be documented in this file.

## [Unreleased]

### Changed

- **Default theme:** new installs follow the phone's light/dark setting (System) instead of always starting dark. A theme you picked in Settings is kept.
- **Plain form labels:** onboarding, the profile and the report dialogs say "Your name", "Your phone" and "Prepared by" instead of building labels from your role ("Owner Phone Number", "Field Inspection Engineer Name"). Report cards show "Prepared by: <name>".
- **Toolbars:** every toolbar icon shows its name when you press and hold it. Less common actions (Select, Recycle Bin, Edit report details) moved into a labeled ⋮ menu; Export stays on the report screen and Settings on the home screen. Selection mode no longer puts Delete where Settings or the Recycle Bin used to be.
- **Recycle Bin:** each item has labeled **Restore** and **Delete forever** buttons and shows the date and time it was deleted. "Restore all" and "Empty bin" are in the ⋮ menu.
- **Export dialog:** the whole row of each option is tappable, the photos-per-page choice stays in place (disabled for Word) so the dialog no longer jumps, it scrolls at large text sizes, and it starts from the choices of your last export.
- **Camera is optional:** setup lets you skip the camera, and a returning user without camera access goes straight to their reports. Tapping **Take Photo** without access asks again; once Android stops asking, a dialog explains how to turn it on and opens App settings. Gallery import and notes work without the camera.
- **Report details form:** **New Report** and **Edit report details** open a full screen instead of a cramped popup. Create/Save sits in the top bar and stays disabled until the project has a name (the form says why), the fields scroll above the keyboard, phone fields open the number pad, and Close or Back asks before throwing away what you typed. Typed text survives turning the phone. Field labels stay on one line and match the report ("Point of Contact", "POC Phone"; "Optional" moved under Project Number).
- **Project summary:** the field labeled "Notes (e.g. Visitor access)" is now **Project summary** with the hint "Printed on the report", since that is where its text ends up. Keep gate codes and other private notes out of it.

### Fixed

- **Large text in setup:** the permission steps and onboarding pages scroll, their buttons stay pinned at the bottom (including **Let's Go!**), and Back goes to the previous page without losing what you typed. Before, the location step had no reachable buttons at the largest font size.
- **Cut-off titles:** toolbar titles stay on one line and end in "…" instead of being clipped mid-letter; the photo viewer's "Captured …" line wraps.
- **Home screen:** the report date wraps onto its own line instead of one character per line, and the **New Report** button is hidden on the empty screen (which has its own button).
- **Report screen:** the photo grid and home list get room at the bottom so the last row can scroll clear of the action buttons, the scroll bar stays above them, and the buttons are hidden while selecting.
- **Note editors at large text:** the word counter no longer wraps one letter per line, the template chips move into an **Insert** menu so the text area keeps its space, the photo note panel scrolls instead of covering the photo, and the camera's title and zoom labels no longer run under the buttons. While editing, the editors' top bars keep Undo, Redo and Save/Done fully visible and leave out the title, which could only show "…".
- **Photo viewer:** a zoomed-in photo stays inside its area instead of drawing over the top bar's buttons.
- **Settings:** the version/GitHub footer scrolls with the list instead of covering a third of the screen at large text sizes; long dialogs scroll.
- **Status bar:** icons stay readable over the camera (1.6.1 fixed the note and photo screens).
- **Rotation:** a selection of reports, photos or notes survives turning the phone.
- **Keyboard:** screens now make room for the keyboard instead of Android sliding the whole window up, so the top bar stays on screen while you type (setup pages and the report details form).

## [1.6.1] - 2026-12-29

### Fixed

- The status bar on the note and photo screens was purple. It now matches the screen, with readable icons in light and dark theme.

## [1.6.0] - 2026-12-25

### Added

- Import photos from the gallery into a report: the new button above **Take Photo** opens the system photo picker (one or several photos, no storage permission needed). Imported photos are copied into the app, keep their original capture time when the photo has one, and aren't watermarked.
- **Save to gallery** in the photo viewer's menu saves a copy of a photo (watermark included) to `Pictures/ProjectReporter`.
- Share photos with other apps (messages, email, cloud storage): select photos in a report and choose **Share** in the ⋮ menu, or use **Share** in the photo viewer's menu. Photos are shared as stored (watermark included) with readable file names like `Bridge_Inspection_20261210_143005.jpg`.
- **Save to gallery** in a report's selection menu saves all selected photos to `Pictures/ProjectReporter` at once. Notes in the selection are skipped by Share and Save to gallery.

### Changed

- Scroll bars on every scrollable screen and dialog (project list, report grid, Recycle Bin, Settings, profile setup, the project dialogs and long photo notes). The thumb now matches how much of the content is on screen and where you are, shows while you scroll and fades out 1.5 seconds later, stays hidden when everything fits, and can be dragged to jump through long lists. The report grid's old scroll bar sat at a fixed half height with a misplaced thumb.

## [1.5.4] - 2026-11-25
No app functionality changes.

### Fixed
- Release builds no longer strip debug symbols from the prebuilt native libraries in AndroidX dependencies. Stripping only happened when an Android NDK was installed, so builds made with and without an NDK differed (1.5.3 failed F-Droid's reproducible-build check on `libdatastore_shared_counter.so`).

## [1.5.3] - 2026-11-25
No app functionality changes; this release makes builds reproducible and verifiable by F-Droid.

### Changed
- Release APKs are now built by `scripts/build-release.sh` from a fresh checkout of the release tag (reproducible, verifiable by F-Droid) and published as `ProjectReporter-<version>.apk` instead of `app-release.apk`.
- The F-Droid recipe now lives only in fdroiddata; the copy in `fdroid/` was removed.
- Upgraded the Android Gradle Plugin from 8.7.3 to 8.13.2. Its R8 fixes a race that made the bundled baseline profile (`assets/dexopt/baseline.prof`) differ between otherwise identical builds, which could make F-Droid's reproducible-build check fail.
- `LICENSE` copyright holder is now "FearMikey", and the store title (`fastlane/.../title.txt`) is "ProjectReporter".

## [1.5.2] - 2026-10-28
### Added
- F-Droid metadata recipe (`fdroid/com.fearmikey.projectreporter.yml`) and Fastlane store metadata (`fastlane/metadata/android/en-US/`).
- MIT `LICENSE` file.

### Changed
- Release builds no longer embed VCS info (`vcsInfo`) or Google-encrypted dependency metadata (`dependenciesInfo`), so F-Droid can build them reproducibly.
- `.gitignore` now excludes the whole `.idea/` directory and signing keys (`*.jks`, `*.keystore`, `keystore.properties`).

### Fixed
- README described PDF export as iText-based; it uses Android's native `PdfDocument`.

## [1.5.1] - 2026-10-28
### Added
- In-place JPEG photo watermarking (`PhotoWatermark`) burning timestamp, project details, and GPS coordinates directly into captured images while preserving camera EXIF metadata.
- App-wide haptic feedback system (`AppHaptics`) providing tactile responses for multi-selection, bin moves, item restores, and permanent deletions.

### Improved
- Camera capture flow and photo details view integrated with automatic watermark processing and haptic confirmation.
- Dashboard, report details, and Recycle Bin user interactions updated with tactile haptic feedback.

### Fixed
- Release build deprecation warnings: migrated to Room's `fallbackToDestructiveMigration(dropAllTables = true)` and Apache POI's `PictureType`-based `addPicture` API for Word export images.
- Confirmed camera photos showing as black/blank on the report screen: the camera's dispose cleanup read a stale copy of the pending photo and deleted the file that had just been saved.

## [1.5.0] - 2026-10-28
### Added
- Complete JSON & media backup and restore service (`BackupService`) with ZIP import/export.
- Interactive plain-text note editor with bullet lists, numbered lists, checklists, smart continuation, and multi-level Undo/Redo (`NoteFormatter`, `NoteEditingControls`).
- System notifications for completed report exports with file opening and Downloads folder launcher (`NotificationService`, `OpenDownloadsActivity`).
- Flexible role-aware field labels (`RoleLabels`) for custom engineer and inspector roles.
- Accessible Material 3 dynamic color contrast calculation engine (`ColorContrast`) supporting WCAG 2.x AA/AAA contrast ratios, High Contrast mode, and AMOLED dark theme.

### Improved
- PDF and Word export services with company branding, accessible color contrast checks, and styled note lists (`ReportBranding`).
- Enhanced settings screen and profile setup UI with role selection, backup controls, and theme contrast settings.
- Expanded database schema and repository layer supporting project branding metadata and role customizations.

## [1.4.0] - 2026-08-31
### Added
- `AGENTS.md` specifying F-Droid release workflow, build verification, and version control standards.
- Edit Site Report dialog (`EditProjectDialog`) for editing project numbers, names, and engineer details.
- Custom company logo image upload with automatic color extraction via AndroidX Palette API.
- Photo watermark configuration options for timestamp, GPS location, and project details in settings.

### Improved
- CameraPreview component with enhanced capture and preview controls.
- Profile setup screen and settings repository preferences.
- Theme system supporting dynamic branding color schemes.

## [1.3.0] - 2026-08-31
### Added
- Predictive back gesture support via `enableOnBackInvokedCallback`.
- Custom Coil `ImageLoader` configuration with crossfade transitions and memory caching controls.

### Improved
- Standardized UI state collection across screens using lifecycle-aware `collectAsStateWithLifecycle()`.
- Enabled R8 code minification and resource shrinking for release builds, with ProGuard rules for Apache POI dependencies.
- Updated core libraries including Compose BOM, Room, Hilt, Lifecycle, CameraX, and Navigation Compose.

## [1.2.0] - 2026-07-30
### Added
- Word document (.docx) export support using Apache POI.
- Professional PDF formatting with consistent headers and page numbering on all pages.

### Fixed
- PDF text wrapping issues for long notes and photo annotations.
- Site observations cutting off in PDF grid layouts.

### Improved
- Photo detail view: Optimized note visibility with tightened layout.
- Photo detail view: Implemented auto-scroll to keep cursor in view when typing or keyboard opens.
- Export UI: Added format selector for choosing between PDF and Word.

## [1.1.0] - 2026-07-23
### Added
- Project documentation (README.md and CHANGELOG.md).
- Settings screen for theme management.
- Recycle bin functionality for project recovery.
- PDF export service for site reports.

## [1.0.0] - Initial Release
### Added
- Core project reporting functionality.
- Camera integration for site photos.
- Local storage with Room database.
