# Changelog

All notable changes to Tesseract (formerly PassForge) are documented in this file.

## [1.6.0] - 2027-01-01

### Changed
- **Official Android Mobile Design Language (Material Design 3):** Migrated the app from custom frosted-glass / monochrome Inkday styling to authentic **Material Design 3** following `developer.android.com/design/ui/mobile`:
  - **Dynamic Color + HCT Baseline Palette:** Enabled Android 12+ wallpaper-adaptive `dynamicDarkColorScheme` / `dynamicLightColorScheme` by default (toggleable in **Settings → Appearance**), backed by a complete, accessible HCT-harmonized Material 3 tonal color scheme (`surfaceContainerLowest` → `surfaceContainerHighest`, `primary`/`secondary`/`tertiary`/`error` containers), M3 `Shapes`, and full M3 `Typography` scale.
  - **Adaptive Navigation (`NavigationBar` & `NavigationRail`):** Replaced the custom floating pill dock with the native M3 `NavigationBar` (`secondaryContainer` pill indicator + filled/outlined Material icons) on compact phones, and added an adaptive **`NavigationRail`** on tablets/foldables (`width ≥ 600dp`).
  - **Native M3 Tonal Surfaces & Controls:** Replaced custom blur cards, banners, chips, FAB, and top app bars with native M3 `Surface` tonal cards, `FloatingActionButton` (`primary` role), `FilterChip` (`secondaryContainer` selected state), M3 `TopAppBar` scrolled container tone, and smooth circular M3 progress rings for Security Health and 2FA/TOTP.
  - **Removed `haze` Blur Dependency:** Dropped `dev.chrisbanes.haze` for cleaner rendering, better performance, and a smaller APK.

## [1.5.0] - 2027-01-01

### Changed
- **Unified Inkday Design Language:** Replaced the 7 legacy themes and rainbow aurora backdrop with a calm, monochrome **Inkday** design system — obsidian void dark mode (`#09090B`) with stark paper-white (`#FAFAFA`) accents, crisp warm paper light mode (`#F6F6F3`), hairline borders, subtle spotlight vignette, and frosted monochrome navigation dock. Existing users upgrading from older theme preferences migrate automatically with zero crashes.
- **Smooth Animations & Signature Inkday Controls:** Added **60-tick radial progress dial** (`InkdayTickDial`) and **rolling odometer counters** (`OdometerCounter`) on the Security Health score and KPIs, a **30-tick countdown dial** on live 2FA/TOTP codes, directional horizontal slide + fade `AnimatedContent` transitions for routes and Settings sub-pages, smooth `fade + scale` unlock/lock transition, spring-animated `Modifier.animateItem()` list reordering, and collapsible `QuickSetup` animations.
- **Full Gesture Navigation:** Added `HorizontalPager` swipeable tabs synced 1:1 with the floating dock pill indicator (`selectedProgress`), subtle scale/alpha page depth curve, Android 13–16 **predictive back** (`enableOnBackInvokedCallback="true"`), left-edge swipe-back gesture on Detail and Editor screens, `BackHandler` returning to Vaults before exit, and **swipe actions** on vault items (swipe right to **Pin/Unpin** or **Restore** from Trash, swipe left to **Move to Trash** with **Undo** snackbar).

### Fixed
- **UI/UX & Tactile Bugs:** Restored real press `ripple()` indication on `GlassCard` and `FloatingGlassFab` (replacing dead `indication = null`), moved the `QuickSetup` card inside the scrollable `LazyColumn` so it stays usable on small screens and tracks local backup exports (`hasLocalBackup`), centered empty-state subtitles, replaced remaining hardcoded purple drawer/bottom-sheet hex tints with Inkday theme tokens, updated deprecated `MenuAnchorType` and icon imports to `ExposedDropdownMenuAnchorType` and `Icons.AutoMirrored.Filled.*`, removed redundant `callingAppInfo?.` safe calls and duplicate `lifecycleOwner` shadowing, and synced `PassForgeAllButtonsUiTest.kt` to the unified Inkday controls.

## [1.4.0] - 2027-01-01

### Added
- **Simple vs. Power User Mode (Default: `Simple`):** Added a persistent **App Experience** toggle at the top of **Settings** so non-technical users get a calm, plain-English interface out of the box while every power-user feature (Git sync, email alias relays, SSH keys, custom fields, extra lock word, auto-wipe, SHA-256 verification, Obtainium, and manual Git builds) remains one tap away.
- **Quick Setup Checklist:** Added a dismissible 3-step **Quick Setup** card on the home screen showing live checkmarks and 1-tap shortcuts for **Turn on Auto-fill**, **Add fingerprint or PIN**, and **Save a backup copy**.
- **Friendly Onboarding & Recovery Help:** Streamlined `AuthScreen` into a warm **"Set up your safe"** flow with a 1-tap **4-word easy passphrase suggestion** (reusing `PasswordGenerator.generatePassphrase`), optional vault rename, calm plain-English strength messages, secondary Git restore link, and an expandable **"Forgot password?"** explanation card on unlock.

### Changed
- **Plain-English Settings & Add Sheet:** Translated everyday Settings labels, surfaced live **Auto-fill ON / OFF** status in the Settings hub, tucked technical sections under collapsible cards in Simple mode, hid the unconfigured cloud-push icon until Git sync is set up (or Power User mode is enabled), and updated the `+` sheet with everyday categories first and plain descriptions.
- **Synced F-Droid Packaging Doc:** Updated `docs/F-DROID.md` from stale `v1.2.1` metadata to `v1.4.0` (`versionCode 16`) and measured APK size (`~7.31 MB` on `v1.3.0`).

## [1.3.0] - 2027-01-01

### Added
- **Proton Pass-Inspired Autofill Engine (`AutofillHeuristics.kt`):** Added leaf/pseudo-leaf node extraction, ancestor & sibling proximity context walking (up to 3 levels) for unlabeled inputs, multilingual accented keyword dictionaries (English, Spanish, French) with regex fallbacks, per-field denied-keyword filters (`mozac`, `composer`, `message`, `search`, `buscar`, `line2`, `connectionsroletag`, `toot_text`), multiline/autocorrect input rejection, forbidden-app screen suppression (`com.azure.authenticator`), credit-card context gating for expiration fields, and origin-isolated form clustering (`SignUp`, `Login`, `Totp`, `CreditCard`, `Identity`).
- **Direct 2FA / TOTP Autofill:** Detects OTP/TOTP/2FA/MFA/`one-time-code` fields and offers live generated codes directly in autofill suggestions and `AutofillPickerActivity` (without touching the clipboard unless copying is requested for a non-OTP fill).
- **Multi-Step Autosave (`MultiStepSaveState.kt`):** Tracks username and password `AutofillId`s across `FillResponse` `clientState` and searches all `request.fillContexts` on save, delays step-1 prompts with `FLAG_DELAY_SAVE` on Android 12+, skips noisy single-field browser save prompts, ignores `com.android.settings`, strips masked password dot placeholders (`•••••`), and avoids double-prefixing `https://` in `AutoSaveActivity`.
- **Richer Card, Identity & Browser Support:** Added `MM/YY` vs `MM/YYYY` parsing, `AutofillValue.forList` dropdown index matching (including 2→4 digit year & leading-zero expansion), split cardholder first/last names, expanded Identity fields (first/middle/last name, email, organization, country, requiring ≥2 fields before triggering), self-autofill guard, non-default display inline check, ellipsized inline labels, and expanded browser `compatibility-packages` in `autofill_service.xml`.
- **Unit Tests:** Added `AutofillHeuristicsTest` covering context walking, credit-card gating, denied keywords, forbidden screens, multilingual/TOTP hints, browser origin isolation, form clustering, expiration/dropdown formatting, and masked-password filtering.

## [1.2.1] - 2027-01-01

### Added
- **Gradle Wrapper Checksum:** Pinned official `distributionSha256Sum` for Gradle `9.6.0` in `gradle/wrapper/gradle-wrapper.properties` to satisfy F-Droid's automated wrapper security check.
- **Fastlane Store Icon:** Added a 512×512 PNG Tesseract icon at `fastlane/metadata/android/en-US/images/icon.png` and `changelogs/14.txt`.

## [1.2.0] - 2027-01-01

### Added
- **GPL-3.0-or-later License:** Added root `LICENSE` file for F-Droid and open-source compliance.
- **F-Droid / IzzyOnDroid Metadata:** Added `fastlane/metadata/android/en-US/` store metadata, `changelogs/13.txt`, and `docs/F-DROID.md` submission recipe.

### Changed
- **New Permanent `applicationId`:** Changed from `com.passforge.app` to `io.github.argon360.tesseract` (and updated `shortcuts.xml` target packages) ahead of F-Droid submission. Existing users should export an encrypted backup or sync to Git before installing `v1.2.0`, then restore inside the new app.
- **Disabled `dependenciesInfo`:** Set `includeInApk = false` and `includeInBundle = false` in `app/build.gradle.kts` to satisfy F-Droid / IzzyOnDroid APK checks.

## [1.1.0] - 2027-01-01

### Added
- **Tesseract Theme & Launcher Icon:** Introduced the default **Tesseract** color palette (dark *Space Stone Void* and light *Glacial Crystal*), animated 4D rotating hypercube backdrop (`Liquid Glass`), subtle wireframe watermark (`Android 18`), faceted crystal card/dock/FAB geometry, and a glowing geometric Tesseract adaptive launcher icon.
- **Play-Protect-Friendly App Updates:** Added **Settings → App Updates** to check signed GitHub Releases (`Argon360/tesseract`), view and copy the published SHA-256 checksum, open APK downloads in the browser, track updates automatically in **Obtainium**, and optionally dispatch a fresh GitHub Actions build from `main`.

### Changed
- **Rebranded to Tesseract:** Updated user-facing app, Autofill, Passkey, Quick Settings tile, lock screen, CLI, Git sync, workflow, and documentation names to **Tesseract** while preserving internal package/storage/encryption compatibility (`com.passforge.app`, `.passforge.enc.json`).
- **Removed `REQUEST_INSTALL_PACKAGES`:** Dropped the self-install permission and `updates/` cache path to reduce Play Protect false-positive warnings on sideloaded APKs and shrink the app's permission footprint.

## [1.0.10] - 2026-12-11

### Fixed
- **Android API Compatibility & Lint Cleanliness (`minSdk = 27`):** Guarded Android 9/11/13/14 autofill, inline-suggestion, fill-dialog icon, Credential Manager manifest components, and Quick Settings tile `startActivityAndCollapse` calls by OS API level, eliminating potential `NoSuchMethodError` crashes on Android 8.1–13 devices.
- **Screen Privacy & Zero Plaintext Leaks:** Applied `FLAG_SECURE` consistently across `AutofillPickerActivity`, `AutoSaveActivity`, `PasskeyProviderActivity`, and `QrScannerActivity`, and removed temporary cache-file creation during pasted-backup import.
- **Quick Tile, Clipboard & Auto-Lock Polish:** Fixed the Quick Settings tile lock state race condition, cancelled stale clipboard auto-clear alarms when copying non-sensitive values or using "Never", suppressed auto-lock while scanning 2FA QR codes, and fixed the `Auto-lock Immediate` label on the Settings hub.
- **QR Scanner, Parsers & Revision Fidelity:** Fixed CameraX `rowStride` alignment when scanning 2FA QR codes, fixed unescaped `+` Base64 decoding in Google Authenticator migration URIs, added `YYYY-MM` card expiration parsing in Security Watchtower, added standalone `\r` line-ending & zipped UTF-16 support to CSV import, preserved imported Identity subfields on edit, and preserved tags across item revisions and restores.

## [1.0.9] - 2026-12-11

### Fixed
- **Android 13–15 Autofill Popups & Inline Suggestions:** Added Fill Dialog presentations (`FLAG_SUPPORTS_FILL_DIALOG` with `setFillDialogTriggerIds` + `setDialogPresentation`), wildcard `Field.Builder.setFilter` patterns so suggestions remain visible when fields contain pre-filled/typed text, `PendingIntent.FLAG_IMMUTABLE` compatibility, strict `maxSuggestionCount` & `inlinePresentationSpecs` slot tracking with app icons/content descriptions, and reliable manual long-press (`FLAG_MANUAL_REQUEST`) + browser focused-field fallbacks.
- **2-Step & Unlabeled Login Field Detection:** Expanded `AutofillStructureParser` to match two-step login pages (such as Google `identifierId` / `"account"` / `"identifier"` / `"passwd"` / `"pwd"` / `"passcode"`), `placeholder` / `aria-label` HTML attributes, and unpaired text + password node sequences in apps and WebViews.
- **Autofill Picker & Live Status Feedback:** Sorted matching logins to the top of `AutofillPickerActivity`, added live `AutofillManager.hasEnabledAutofillServices()` status refresh on resume in **Settings -> Autofill & Clipboard**, and documented the Chrome *"Autofill using another service"* toggle.

## [1.0.8] - 2026-12-10

### Added
- **2FA QR Camera Scanner & Google Authenticator Import:** Scan `otpauth://` and multi-account `otpauth-migration://` QR codes directly when adding or editing logins using CameraX + ZXing.
- **Standalone Authenticator View & App Shortcuts:** Filter Vaults to live **2FA Codes** with 30s countdowns and 1-tap OTP copy, plus Android launcher shortcuts (`New Login`, `Generate Password`, `2FA Codes`, `Lock Vault`) and a Quick Settings tile.
- **Identity & Enhanced Card Autofill:** Extended `PassForgeAutofillService` with Identity fields (`personName`, `email`, `phone`, `address`, `city`, `postal`) and separate cardholder / month / year fields alongside inline keyboard suggestions.
- **Security Watchtower, Tags & Per-Item Re-Prompt:** Added Watchtower checks for expiring/expired cards, upcoming custom dates/tokens, and stale passwords (>180 days), tag filtering + comma-separated item tags, installed Android app icon badges, background app-switcher privacy cover, configurable failed-unlock wipe limits, and per-item biometric/PIN re-prompt protection.
- **Long-Press Batch Actions, In-Memory Attachment Preview & Sync Conflict Resolver:** Added multi-select move/trash toolbar in Vaults, single-item encrypted `.passforge.enc.json` sharing, in-memory image/text attachment previewing, and side-by-side Git conflict resolution (`Keep Local`, `Keep Remote`, `Keep Both`).
- **Desktop Companion CLI (`:cli`):** Added pure-JVM companion CLI sharing `:core` encryption, TOTP, Watchtower, and Git remote sync.

## [1.0.7] - 2026-12-10

### Changed
- **Native Grouped Settings Navigation:** Redesigned Settings into clean grouped preference rows (`Security & App Lock`, `Autofill & Clipboard`, `Private Git Encrypted Sync`, `Import & Export Backups`, `Appearance & Themes`, `Email Alias Relay`) with dedicated drill-down sub-pages, system back navigation, segmented controls, and a live Appearance preview card.
- **Subtle Visual Restraint:** Toned down card rim strokes and drop shadows so Liquid Glass, Android 18, and Clean styles stay balanced across screens.

## [1.0.6] - 2026-12-10

### Added
- **Theme Studio in Settings:** Choose **UI Style** (`Liquid Glass`, `Android 18` Material Expressive, or `Clean`), **Color Theme** (`Aurora Violet`, `Material Hue 3` dynamic wallpaper colors, `Cobalt Ice`, `Emerald Jade`, `Crimson Ember`, `Obsidian Slate`), and **Brightness** (`Dark`, `Light`, `System`).
- **Paste Backup / CSV / JSON Import:** Added a direct paste-import option alongside the system file picker in Settings.

### Fixed
- **Dark-on-Dark Text Contrast:** Fixed `LocalContentColor` defaulting to black inside transparent `Scaffold` containers by setting explicit foreground content colors in `PassForgeTheme`, every screen `Scaffold`, drawers, sheets, and `OutlinedTextField` colors.
- **Import & Export Launchers:** Upgraded `androidx.fragment:fragment-ktx` to `1.8.6` to fix `Can only use lower 16 bits for requestCode` failures when launching Import/Export document pickers or file attachment pickers from `FragmentActivity`, preserved active tab state across external picker launches (`rememberSaveable`), surfaced import/export results immediately inline inside the Import card and via non-blocking top Snackbar banners, and added UTF-16 LE/BE BOM decoding support.
- **Responsive Chip Wrapping:** Switched chip strips (`App Lock`, `Auto-lock`, `Clipboard`, `Theme Studio`, and Item Editor `Custom Fields`) to `FlowRow` so buttons and chips never clip or wrap awkwardly on compact screens.

## [1.0.5] - 2026-12-10

### Changed
- **Liquid Glass UI Redesign:** Overhauled the interface across Obsidian Dark Glass and Frosted Light Crystal modes using an animated aurora mesh backdrop, frosted blur glass cards with specular rim highlights (`Haze 1.6.10`), transparent top bars, frosted search & category pills, glowing category icon orbs, and a floating spring-animated capsule navigation dock.

## [1.0.4] - 2026-12-09

### Security & Stability
- **Strict Domain Matching:** Replaced substring website matching with exact/subdomain host matching (`DomainMatcher`) across Autofill and Passkeys so spoofed lookalike domains (e.g., `evil-chase.com` or `chase.com.attacker.org`) cannot trigger credential suggestions.
- **Credential Manager Origin Validation:** Restricted `PassForgeCredentialService.extractHost` to HTTP/HTTPS origins so `android:apk-key-hash:...` calling origins cannot resolve as bogus hostnames, and aligned in-app passkey generation to Base64URL 32-byte IDs.
- **Repository Concurrency & Bounds:** Added a repository state mutex across key maps, vault CRUD, import batches, and background Git sync, enforced a 25 MiB attachment size ceiling before loading bytes into memory, and triggered background auto-sync on master password changes and generator history updates.
- **Null-Safe Import & WebAuthn Parsing:** Hardened Bitwarden, Proton Pass, 1Password, Email Alias Relay, and WebAuthn JSON parsers against `JsonNull` values, rejected headerless 1-column text files in CSV auto-detection, and prevented `Int` overflow on high-digit TOTP codes and spaces in `otpauth://` URIs.
- **Breach Check & Autofill Guards:** Stopped hiding offline/HTTP errors behind `0 compromised` results in Security Center breach checks, deduplicated repeated password queries, skipped empty autofill `onSaveRequest` prompts, and added session timeout checks to Autofill/Passkey picker activities.

### Fixed
- **Vault Search:** Indexed websites, usernames, forwarding targets, Wi-Fi SSIDs, and custom fields in the main vault search bar.
- **Wi-Fi QR Codes:** Escaped special `\` `;` `,` `"` `:` characters in `WIFI:` QR payloads so router passwords with punctuation scan properly.
- **Security Analyzer & Dialogs:** Added descending character sequence detection (e.g., `87654321`) and inline validation messages inside Settings modal dialogs.

## [1.0.3] - 2026-12-09

### Added
- **Email Alias Forwarding Relays:** Direct API integration for **SimpleLogin**, **addy.io (AnonAddy)**, and **Cloudflare Email Routing** (tokens sealed in Android Keystore), with remote alias provisioning and Pause/Activate toggling. Added clear local-only warnings when no relay is configured.
- **Background Auto-Sync:** Configurable **Auto-sync on vault changes & unlock** toggle in Settings with a 2-second debounced background worker and mutex protection around Git operations.
- **Android 14+ Credential Manager Passkeys & Passwords:** Full `PassForgeCredentialService` + `PasskeyProviderActivity` implementation with RFC 8152 COSE ES256 / WebAuthn Level 2 `attestationObject` registration, assertion signing with `signCount` tracking, unlock-on-demand action, and Password credential retrieval.
- Added Settings shortcut to open Android **Passwords, passkeys & accounts** settings.

### Fixed
- **Autofill:** Fixed Android 13–15 `setAuthentication` `Presentations` builder usage, added `SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE` for Chrome/SPA autosave prompts, prevented premature TOTP clipboard copying during dataset generation in `onFillRequest`, guarded empty field selections in `AutofillPickerActivity`, tightened credit card expiry matching, and added cold-start initialization support.
- **Biometrics:** Caught Android Keystore / `BiometricPrompt` setup errors cleanly instead of throwing uncaught exceptions.

### Changed
- Enabled R8 code shrinking and resource shrinking for release builds with dedicated ProGuard keep rules (`app/proguard-rules.pro`).

## [1.0.2] - 2026-12-09

### Added
- Unified **Import Passwords / Vault** picker supporting PassForge (`.enc.json`, `.json`), Proton Pass (`.zip`, `.json`), Bitwarden (`.json`, `.csv`), 1Password (`.1pux`, `.1pif`, `.csv`), KeePass (`.xml`, `.csv`), Chrome/Edge/Brave/Firefox/Safari/Apple Passwords, LastPass, Dashlane, and Keeper exports.
- Direct **Export JSON** option alongside **Export Enc** and **Export CSV**.
- Semicolon/tab/comma delimiter auto-detection and UTF-8 BOM handling for international CSV exports.

### Fixed
- Fixed import/export crashes caused by running Argon2id encryption and ContentResolver file I/O on the main UI thread.
- Prevented auto-lock from locking the vault and dropping state when returning from Android's document picker.
- Added bounded streaming file reads (32 MiB cap), separated `text/csv` vs `application/json` `CreateDocument` MIME types, preserved `isPrimary` vault flags on restore, and switched bulk imports to single-pass batch encryption.

## [1.0.1] - 2026-12-08

### Added
- Manual **Push to Private Repo** button in the Vaults top bar with inline loading state and snackbar status feedback.
- Direct **Settings** shortcut in the push snackbar when a private Git remote is not configured yet.
- Renamed the Settings sync button to **Push to Repo** for clearer one-tap sync behavior.

### Fixed
- Replaced text-based `git pull` during vault sync with clean `fetch`, branch reset, and envelope-level timestamp merging to prevent Git conflict markers inside encrypted `.enc.json` files.
- Fixed pushing to newly initialized GitHub/Git repositories that already contain a `README.md` commit.
- Fixed retry behavior when local commits exist ahead of remote and surfaced explicit remote push rejection or auth errors.

## [1.0.0] - 2026-12-07

### Added
- Client-side zero-knowledge vault engine with Argon2id key derivation and AES-256-GCM hierarchical key wrapping (`Root -> Vault -> Folder -> Item -> File`).
- Support for 8 item categories: Logins (with live RFC 6238 TOTP), Email Aliases, Credit Cards, Notes, Identities, Wi-Fi Networks (with QR code sharing), SSH Keys (Ed25519 generation), and Custom Items with hidden fields and chunked encrypted file attachments.
- Multiple vaults, nested folders, item pinning, revision history, and trash recovery.
- Offline Security Center (entropy checks, password reuse detection, missing 2FA alerts, exclusions, and optional k-anonymity HIBP password breach lookup).
- Password, passphrase, username/alias, and SSH key generators with 14-day password history.
- Android `AutofillService` with autosave prompt, Android 14+ `CredentialProviderService` for ECDSA P-256 passkeys, biometric/PIN/extra-password lock, `FLAG_SECURE` screen protection, and auto-clearing clipboard.
- CSV import/export, encrypted `.passforge.enc.json` backup/restore, and encrypted private Git repository sync.
- GitHub Actions workflow for signed release APKs and SHA-256 checksums.
