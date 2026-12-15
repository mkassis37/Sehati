# Sehati Quality Review — 2026-12-15

## Scope and safety boundaries

- Repository: mkassis37/Sehati
- Production branch: main (read-only during this review)
- Review branch: quality/bilingual-redesign
- Current published version: 0.4.6 (versionCode 10)
- Application ID: com.mkassis37.sehati
- User decisions: Arabic + English; full visual redesign; quality-first scope.
- No database schema, signing configuration, application ID, release secrets, or production branch changes are included in this review.

## Existing strengths to preserve

1. Offline-first medical record storage using Room and SQLCipher.
2. SQLCipher passphrase wrapped by a non-exportable Android Keystore AES-GCM key.
3. Encrypted medical document storage.
4. Versioned encrypted backup/restore, including legacy formats and streaming attachment handling.
5. Member-scoped medical records and transactional cleanup on member deletion.
6. Lab result parsing/comparison with safeguards around units and reference ranges.
7. Local OCR pipeline combining Arabic Tesseract and Latin ML Kit recognition; tests cover synthetic Arabic and English lab content.
8. Medication schedules, dose logs, reminders, appointments, documents, search, and PDF reporting.
9. Unit and instrumentation tests covering database migrations, member separation, backup round trips, tamper handling, OCR, scanner workflow, and PDF output.

## Findings

### P0 — Localization architecture is not implemented

- MainActivity.kt currently provides LayoutDirection.Rtl unconditionally in both app content paths.
- SettingsScreens.kt explicitly says English support is incomplete.
- UI strings are hardcoded in Arabic across major screens. A scan found 134 Arabic UI-literal lines in MainActivity.kt alone, plus many in MedicalHealthScreen.kt, LabResultsScreen.kt, MedicationScreen.kt, AppointmentScreen.kt, DocumentLibraryScreen.kt, SettingsScreens.kt, and reports.
- The current values/strings.xml only defines app_name.
- Consequence: adding an English selector alone would leave large parts of the application Arabic and would not correctly reverse layout direction.

Required remediation:
- Add a persisted app-language preference (system / Arabic / English or explicit Arabic / English according to product decision).
- Apply locale at the application/activity resource layer without touching medical data.
- Replace visible UI literals with Android string resources, including dialogs, errors, empty states, accessibility descriptions, notifications, and PDF/report labels.
- Add values-en and verify all required keys exist in both locales.
- Derive layout direction from the active locale and audit directional icons, charts, dates, numeric fields, and mixed Arabic/Latin content.
- Add unit/instrumentation tests for preference persistence, locale selection, and RTL/LTR behavior.

### P0 — Release quality evidence is stale

- Latest visible successful workflow is Android Release for v0.4.6 on 2026-12-02.
- Several earlier Android CI runs on a feature branch failed or were cancelled on 2026-12-01.
- No fresh CI result for the current review branch exists yet.
- A successful release build does not establish that all workflows behave correctly on current main.

Required remediation:
- Run the full CI pipeline on the review branch after each coherent change set.
- Resolve failures before merging.
- Run API 36 and 16 KB page-size instrumentation jobs where supported.
- Validate installation, update-over-existing-install, database open, backup/restore, and reminder behavior on a physical device.

### P1 — Package size

- Published v0.4.6 APK asset is 254,558,785 bytes.
- The app includes native OpenCV, CameraX, Tesseract, ML Kit, PDF processing, and offline OCR assets.
- This is a user-experience and distribution concern; it is not proof of a defect by itself.

Required remediation:
- Produce an APK/AAB size breakdown by ABI, native library, asset, and dependency.
- Check duplicate native architectures and unused resources.
- Prefer ABI splits or store-generated device-specific APK delivery where supported.
- Do not remove OCR models, scanning, or medical functionality without explicit approval and regression testing.

### P1 — Visual consistency and usability

- Screens are spread across several large composables with Arabic labels embedded in implementation.
- Settings and appearance screens contain hardcoded labels.
- A full visual redesign should be implemented as a design-system pass, not as a navigation/data rewrite.

Required remediation:
- Establish consistent spacing, typography, cards, form fields, section headers, empty states, and error/success feedback.
- Preserve familiar navigation and existing feature coverage.
- Test small phones, large phones, font scaling, keyboard visibility, and both text directions.

### P1 — Medical report localization and correctness

- PDF report screen contains Arabic labels and messages.
- MedicalReportPdf.kt currently has no Arabic string literals in the Kotlin source, but the generated PDF content and fonts still require inspection.
- Reports need localized titles, dates, units, labels, and direction-aware mixed text.

Required remediation:
- Localize report generation and printing separately from Compose UI.
- Verify Arabic shaping and English text rendering in generated multi-page PDFs.
- Keep source medical values unchanged.

### P1 — Privacy and store disclosures

- The repository contains a privacy policy describing local encrypted records and optional encrypted Google Drive backup.
- INTERNET permission is present for online-dependent functionality.
- Store declarations must be reconciled against the actual release variant and enabled integrations.

Required remediation:
- Review manifest permissions and build variants.
- Verify optional Drive behavior and disclosures for the exact package submitted.
- Keep the privacy policy aligned with the shipped build and avoid claims not supported by implementation.

## Test inventory observed in repository

Unit tests include appearance settings, OCR layout/parser logic, medication editor logic, settings sections, allergy severity, lab result comparison, medication date handling, Drive backup integrity, reminder scheduling, and release updater URL validation.

Instrumentation tests include appearance preference storage, scanner startup/workflow, lab OCR engines and PDF import, encrypted backup round-trip, backup preview security, member health database behavior/migrations, and medical report PDF output.

The presence of tests is positive, but they have not been executed by this review session. A new CI run is required to establish current pass/fail status.

## Recommended execution order

1. Capture baseline CI and branch metadata; keep main untouched.
2. Implement locale preference and Arabic/English resource infrastructure.
3. Migrate all visible UI text and notifications/reports to resources.
4. Make layout direction locale-aware and add RTL/LTR regression tests.
5. Apply the visual redesign using shared components while preserving feature behavior.
6. Run unit, lint, API 36, 16 KB, scanner, OCR, backup/restore, and report tests.
7. Measure package size and optimize only with evidence.
8. Prepare a test release on the review branch; verify same application ID and existing signing identity before any distribution build.
9. Open a pull request for review; do not merge to main or publish a release without explicit approval.

## Explicit non-goals for this quality pass

- No medical advice, diagnosis, or automated interpretation of test results.
- No cloud migration.
- No encryption removal or database reset.
- No signing key replacement or secret rotation.
- No changes to applicationId or package name.
- No destructive schema migration.
- No changes to main or existing release assets.


## Expanded audit observations (2026-12-15)

### Confirmed localization gaps

- `app/src/main/res/values/strings.xml` currently contains only `app_name`; there is no English resource directory.
- `SettingsScreens.kt` contains a LanguageRegionSection that explicitly reports English support as incomplete and has no language selector.
- `MainActivity.kt` supplies RTL direction unconditionally in both Compose content paths.
- `MedicalReminders.kt` hardcodes the Arabic notification title and test-notification message; reminder-kind titles and bodies are also localized in Kotlin enum labels.
- `MedicalReportPdf.kt` hardcodes Arabic text direction (`TextDirectionHeuristics.RTL`) and Arabic text locale for every generated PDF line. This will need locale-aware shaping/direction and layout tests before English PDF reports can be considered supported.
- This confirms that localization must include notification delivery and PDF generation, not just Compose labels.

### Existing test inventory

- 12 JVM unit-test source files under `app/src/test`.
- 9 Android instrumentation-test source files under `app/src/androidTest`.
- Existing instrumentation includes encrypted backup round-trip, preview/tamper protection, member/database behavior, scanner workflow, OCR engines/PDF import, and medical report PDF generation.
- Test source presence does not prove current pass status; the current branch CI run is the active baseline.

### CI branch coverage gap found and corrected on the review branch

- Before this review, `.github/workflows/android-ci.yml` push trigger targeted only `main`, so commits pushed directly to the review branch did not automatically run CI.
- The workflow push filter now includes `quality/bilingual-redesign` in addition to `main`.
- This change is confined to the review branch. It does not alter release workflow, signing secrets, or production branch configuration.
- Baseline run: https://github.com/mkassis37/Sehati/actions/runs/49601010885
- At report update time, the run had started successfully and was still in progress at the debug build step. No pass/fail conclusion is claimed.

### Security / data-preservation observations

- Manifest disables Android automatic backup and cleartext traffic, and enables RTL support.
- Database passphrase envelope is stored under `noBackupFilesDir`; when an existing database exists but its key envelope is missing, the code refuses to silently generate a replacement key. This is an important safeguard and must remain.
- Encrypted backup supports older payload versions and a newer streaming format; existing tests exercise wrong-password rejection, tamper rejection, and restoration of synthetic medical records and attachments.
- A debug log in the secure document store records preview duration and byte count, not document contents or patient data. Keep logs free of filenames, OCR text, record values, and identifiers.

### Build configuration observations

- Current applicationId: `com.mkassis37.sehati` (must remain unchanged).
- Current version: `0.4.6`, versionCode `10`.
- minSdk 26, targetSdk 36, compileSdk 36, Java 17.
- Release signing reads Gradle properties; CI release workflow uses repository secrets. No signing material was read or changed during this review.
- Debug builds use applicationId suffix `.debug`, so they cannot directly replace the installed production app. A same-signature release-like test build or an explicit device test plan will be needed to verify in-place update behavior later; do not distribute an unsigned or differently signed APK as an update.

## Current phase status

- Phase 1 source/configuration review: substantially completed; CI baseline still running.
- Phase 2 localization: not started.
- Phase 3 redesign: not started.
- No production data, schema, signing configuration, applicationId, or release artifact was modified.


## Phase 1 completion update — 2026-12-15

The review-branch CI baseline completed successfully on commit `aff76f3d7fa096dbbdedaa85c3bda483b2f763f8`.

Verified successful jobs:
- Build and test Android app: success.
  - Offline Arabic OCR model verification: success.
  - Debug build: success.
  - 16 KB native ELF and APK ZIP alignment audit: success.
  - Unit tests: success.
  - Android lint: success.
  - Instrumentation APK build: success.
- Android device tests (API 36): success.
- Android device tests (API 36, 16 KB pages): success.

Run: https://github.com/mkassis37/Sehati/actions/runs/49601147863

Phase 1 status: PASS for source/configuration review and CI baseline. Physical-device testing remains a later release validation requirement.

Phase 2 is now authorized to begin on the review branch. First implementation slice will establish persisted language selection and locale-aware layout direction; subsequent slices will migrate all user-visible strings, notification text, and PDF/report output. Do not claim full bilingual support until the complete migration and tests are done.
