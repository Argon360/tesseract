# F-Droid & IzzyOnDroid Packaging Guide

Tesseract (`io.github.argon360.tesseract`) is packaged to meet F-Droid and IzzyOnDroid inclusion guidelines:

- **License:** `GPL-3.0-or-later` ([`LICENSE`](../LICENSE))
- **Permanent Application ID:** `io.github.argon360.tesseract` (set in `app/build.gradle.kts` and `app/src/main/res/xml/shortcuts.xml`)
- **FLOSS Dependencies:** Zero Google Play Services, Firebase, ad SDKs, or analytics trackers
- **Self-Update Permission Removed:** `REQUEST_INSTALL_PACKAGES` was removed in `v1.1.0`; updates use GitHub Releases or Obtainium
- **`dependenciesInfo` Disabled:** `includeInApk = false` and `includeInBundle = false` in `app/build.gradle.kts`
- **Gradle Wrapper Verified:** `distributionSha256Sum` pinned in `gradle/wrapper/gradle-wrapper.properties`
- **APK Size:** `~7.35 MB` (`v1.5.0` measured; well under IzzyOnDroid's `30 MB` limit)
- **Fastlane Store Metadata:** Located at `fastlane/metadata/android/en-US/` (`title.txt`, `short_description.txt`, `full_description.txt`, `images/icon.png` 512×512, and `changelogs/`)

## Draft `fdroiddata` Recipe (`metadata/io.github.argon360.tesseract.yml`)

```yaml
Categories:
  - Security
License: GPL-3.0-or-later
AuthorName: Argon360
SourceCode: https://github.com/Argon360/tesseract
IssueTracker: https://github.com/Argon360/tesseract/issues
Changelog: https://github.com/Argon360/tesseract/blob/main/CHANGELOG.md

AutoName: Tesseract

RepoType: git
Repo: https://github.com/Argon360/tesseract.git

Builds:
  - versionName: 1.5.0
    versionCode: 17
    commit: v1.5.0
    subdir: app
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags
UpdateCheckData: ^v(.+)$
CurrentVersion: 1.5.0
CurrentVersionCode: 17
```

## Notes Before Submitting

1. **Main F-Droid submission:** Fork [`gitlab.com/fdroid/fdroiddata`](https://gitlab.com/fdroid/fdroiddata), add `metadata/io.github.argon360.tesseract.yml` (above), and open a Merge Request.
2. **IzzyOnDroid submission:** Inclusion requests moved from GitLab to Codeberg (see [IzzyOnDroid Inclusion Policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/)). IzzyOnDroid distributes your exact GitHub-signed release APKs directly.
3. **Screenshots (recommended):** Drop real phone screenshots into `fastlane/metadata/android/en-US/images/phoneScreenshots/` (`1.png`, `2.png`, etc.) to populate the store listing.
4. **GitHub Actions vs. F-Droid signing:** By default, F-Droid signs APKs with F-Droid's own key. To keep upgrades seamless with GitHub Releases / Obtainium, enable F-Droid **Reproducible Builds** (`Binaries:` + `AllowedAPKSigningKeys:`) or publish on IzzyOnDroid first.
5. **Optional online services:** Tesseract works fully offline; optional user-initiated integrations (private Git sync, Have I Been Pwned k-anonymity check, SimpleLogin / addy.io / Cloudflare alias relays, and GitHub Release checks) may be noted by F-Droid reviewers.
6. **Migrating from old `com.passforge.app` builds:** Because `io.github.argon360.tesseract` is a new Android application ID, export an encrypted backup (or sync to your private Git repo) before installing `v1.2.x`, then import or restore inside Tesseract.
