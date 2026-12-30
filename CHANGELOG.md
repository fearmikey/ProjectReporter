# Changelog

All notable changes to this project will be documented in this file.

## [Unreleased]

### Fixed

- **Restore keeps newer data:** Restoring a backup no longer deletes photos and notes added since the backup was made. Restore now only adds what the phone is missing: reports, photos and notes already on the phone stay exactly as they are (edited notes keep their new text), photos already here aren't copied again as `restored_*` files, and your current settings are kept (the company logo is restored only when none is set; blank profile fields are filled in). The result message says what was added and what was already there.
- **Deleted photos free their space:** Deleting a photo forever, emptying a Recycle Bin, the automatic 30-day cleanup and deleting a report forever now also delete the photo files, not just the database rows.
- **GPS watermark asks for location:** Turning on the GPS watermark now asks for location access and only turns on when it's granted. If Android won't ask again, the app explains why and opens App settings. Without location access, photos no longer get "Location unavailable" burned in.
- **Photo times:** A camera photo's time is now when the shutter was pressed, not when it was saved after adding a note. Imported photos without an EXIF date use the file's date; with no date at all they're labeled "Imported <time>" instead of "Captured".
- **Restore file picker:** Restore only offers .zip files, and choosing a file that isn't a ProjectReporter backup shows a plain explanation instead of a raw error.
- **Note drafts survive:** A note being written is saved as you type. If the app is closed or killed, the note editor reopens with the text and says "Draft restored".
- **Logo thumbnail:** Replacing the company logo now updates the thumbnail in Settings right away instead of showing the previous logo.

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
