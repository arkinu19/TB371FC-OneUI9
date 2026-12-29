# TB371FC One UI 9 OTA application source: R14.2 build 143

This directory publishes the project-authored portions cleared for sharing from the R14.2 build 143 OTA application. Of the 162 files in the app source directory, 114 are reproduced unchanged and 48 are published with redactions (47 Java files and `AndroidManifest.xml`). OEM components, APKs, production configuration and private installation components are not included. The README itself is not part of the source-file count.

The edited Java files omit operational settings, repository locations, deployment identifiers, signing data, measured file catalogs, diagnostic file requests and privileged service exchanges. Unconfigured operations are not enabled by this snapshot. A few edits only add guards so that an empty value fails closed, or remove a developer comment.

| Files | Removed or changed |
| --- | --- |
| `KernelPins.java`, `R11Pins.java`, `RollbackCatalog.java`, `KernelBundle.java`, `KernelSeed.java`, `KernelMenu.java`, `R14Files.java`, `R14SupplementalCatalog.java`, `LocalPackage.java`, `KernelManagerInstaller.java`, `PenRateBridgeProvider.java`, `OtaPatchCatalogDevice.java` | Verification keys, embedded catalogs, approved release list, kernel manager digest and version, measured R14 file and supplemental catalogs, image-fingerprint labels, local package key, manager signer, bridge caller and signer or companion digests |
| `DirectProductRecoveryPolicy.java`, `ProductSystemOtaPolicy.java`, `ReleaseInfo.java`, `FactoryChain.java`, `FactoryHeaders.java`, `OtaTestInstallPolicy.java`, `KernelPolicy.java` | Recovery trust data, build identities, approved baseline and release origin, AVB header tables, payload size and digests, test-install guard and kernel manager policy guard |
| `GithubOrigins.java`, `OtaPublicFeed.java`, `OtaPatchCatalogSource.java`, `OtaCheckJobService.java`, `KernelIndex.java`, `UserInitEntryActivity.java`, `AutoLogPlan.java`, `AutoLogTransport.java`, `BugReplyManager.java`, `BugReportRelay.java`, `TestApproval.java`, `TestKernelDisplay.java`, `KernelAssets.java`, `KernelReleaseNotes.java` | Repository names, feed and manifest addresses, default manifest URLs, diagnostic issuer, telemetry, report and approval addresses, bug reply feeds, test-kernel asset names and empty-value guards |
| `R11OtaAuthority.java`, `RomRestore.java`, `FirstUpgrade.java`, `KernelClient.java`, `DiagRequestHelper.java` | Release origin, base-version record paths, base build identity check and file or folder request path validation |
| `DexModeActivity.java`, `DexPanel.java`, `SmartPanel.java`, `FaceScorePanel.java`, `RegionPicker.java`, `BootReport.java`, `AutoLogService.java`, `V8Snapshot.java` | Privileged service connections, command names, reply parsing and diagnostic exchanges |
| `ClassicDexChoice.java` | Developer comment that named an internal working path |

`AndroidManifest.xml` is published as a public excerpt. Privileged permissions, companion-app visibility, provider authorities, push receiver, Settings alias, vendor Settings integration and externally callable entry points are omitted. The new `R14KernelJob` and `OtaDownloadService` components are kept alongside the existing `OtaCheckJobService`, `OtaBootReceiver` and `BluetoothReportImportActivity`, and every remaining component is declared non-exported. This file does not describe the shipped app.

With these values empty, catalog verification, kernel installation, kernel manager verification, local package verification, ROM updates and ROM restore are rejected. Bug reply, telemetry, report and approval requests fail closed. Screens that depend on the privileged service show an unavailable or error state.

## Values to supply for your own build

The tables describe the type and format of each omitted value. They do not contain the values used by the official releases. Generate your own keys, sign your own catalogs, and use hashes measured from your own files. Never put a private key in the app or in this repository.

Unless stated otherwise, a SHA-256 value is 64 lowercase hexadecimal characters, a public key is Base64-encoded X.509 SubjectPublicKeyInfo DER on one line, and `<owner>/<repo>` is your own GitHub repository.

### Keys and signed data

| Setting | Value to supply |
| --- | --- |
| `KernelPins.SPKI` | RSA public key that verifies your kernel catalogs (`SHA256withRSA`) |
| `KernelPins.BASE`, `R10_BASE` | Complete signed kernel catalogs, including line breaks, in the R14.2 `KOTA3` text format. The header is `KOTA3\|TB371FC\|spinel\|<revision>` (a 7-field header adds embedded policy data). Image rows have 9, 12 or 13 `\|`-separated fields; the 13-column rows are name, variant, build, kernel version, vbmeta digest, boot SHA-256, vbmeta SHA-256, package SHA-256, package size, status, minimum ROM code, wake support and family SHA-256. Policy rows start with `@`. The last line is the Base64 signature of everything before it, followed by a line break |
| `cached` in `KernelPins.bestFor()` | Absolute paths of catalog cache files in the app's no-backup folder. May stay empty |
| `KernelSeed.MANAGER_SHA`, `MANAGER_CODE` | SHA-256 and version code of the kernel manager APK you distribute. A non-positive code fails the manager version check |
| `KernelSeed.text(boolean direct)` | Complete signed kernel catalog text in the same format as `KernelPins.BASE` for the requested direct or non-direct layout. The snapshot throws `NOT_CONFIGURED`. `ROM = 39` is the release code and may stay when you build R14.2 |
| `KernelManagerInstaller.CONTENT`, `SIGNER` | APK SHA-256 and signing certificate SHA-256 of the kernel manager you distribute. Use the same manager hash as `KernelSeed.MANAGER_SHA` |
| `LocalPackage.KEY` | RSA public key that verifies locally staged packages (`SHA256withRSA`) |
| `R11Pins.PUBLIC` | RSA-2048 public key that verifies the signed OTA loader |
| `R11Pins.catalog()` | One `h.put(Part.<NAME>, "<SHA-256>")` line for every `OtaPatchCatalogCore.Part` except `OTA_SYSTEM_APK` and `OTA_APPLY`, which the code calculates |
| `AutoLogPlan.DIAGNOSTIC_ISSUER` | RSA public key for diagnostic plans. It must differ from `KernelPins.SPKI` |
| `R14Files.ALL` | Rows of `{ "<id>", "<system path>", "<system SHA-256>", "<alternate path or empty>", "<alternate SHA-256 or empty>", "<kind>" }`, where `kind` is `overlay`, `model` or `voice` |
| `R14Files.EXTRAS` | Rows of `{ "<id>", "<SHA-256>" }` for the R14 supplemental extras checked against a signed patch catalog |
| `R14SupplementalCatalog.ENTRIES` | `new Entry("<id>", "<absolute path>", "<expected SHA-256>", "<baked SHA-256 or empty>")` for files delivered through `assets/tb084/files` |
| `OtaPatchCatalogDevice.R14_PINS` | Rows of `{ "<id>", "<absolute path>", "<expected SHA-256>" }` for files measured on the device |
| `OtaPatchCatalogDevice.CERT` | Signing certificate SHA-256 shared by your OTA app and pen companion |
| `OtaPatchCatalogDevice.WAKE_CERT`, `WAKE_SHA` | Signing certificate SHA-256 and APK SHA-256 of your wake companion |
| `PenRateBridgeProvider.CALLER_PKG`, `PEN_CERT_SHA256` | Package name of your pen companion and its signing certificate SHA-256 as 32 bytes, not text |
| `DirectProductRecoveryPolicy.RECOVERY_PUBLIC_ARCHIVE` | Base64 of a ZIP that contains only `releasekey.x509.pem`, the certificate trusted by your recovery (RSA, at least 2048 bits) |
| `DirectProductRecoveryPolicy.RECOVERY_SHA` | SHA-256 of that decoded ZIP |
| `DirectProductRecoveryPolicy.APPROVAL_FORMAT`, `LEGACY_SHA` | The `format` and `legacy_sha256` values in your signed approval JSON |
| `RollbackCatalog.RELEASES` | One `new Pin(<version code>, "<version name>", "<file>.zip", <size in bytes>, "<SHA-256>")` per approved full package |
| `KernelBundle.legacy()`, `KernelMenu.bootBase()` | Optional compatibility tables for older images: legacy family SHA-256 for each profile name (needed only for 9- or 12-column catalogs) and family SHA-256 to release base name. `KernelMenu.bootBase` returns an empty label while empty |
| `FactoryHeaders.VERSION`, `BOOT`, `VBMETA`, `DATA` | Eight entries each, in the order of `FactoryChain.TYPES`: kernel version string, boot image SHA-256, SHA-256 of the vbmeta image padded to 65,536 bytes, and Base64 of the unpadded vbmeta data |

### Fingerprints and approved releases

| Setting | Value to supply |
| --- | --- |
| `ReleaseInfo.SERVICES_SIZE`, `SERVICES_SHA` | Size in bytes and SHA-256 of your `services.jar` |
| `ReleaseInfo.FRAMEWORK_SHA`, `WFD_SHA`, `TOUCH_SHA`, `PEN_SHA` | SHA-256 of your framework, wireless display, touch service and pen companion APK payloads |
| `DirectProductRecoveryPolicy` and `ProductSystemOtaPolicy`: `RECOVERY_SOURCE`, `RECOVERY_INCREMENTAL` | Build fingerprint and incremental version of the installed recovery base. Use the same values in both files |
| `ProductSystemOtaPolicy.MIN_BASELINE` | Lowest installed version code approved for a product update. `Integer.MAX_VALUE` blocks all of them |

### Addresses

| Setting | Value to supply |
| --- | --- |
| `GithubOrigins.OTA_REPO`, `TEST_OTA_REPO`, `KERNEL_REPO` | `<owner>/<repo>` names of your official OTA, test OTA and kernel repositories |
| `GithubOrigins.OTA_RAW_MAIN`, `TEST_OTA_RAW_MAIN`, `OTA_MANIFEST_URL`, `TEST_OTA_MANIFEST_URL`, `OTA_API_MANIFEST_URL`, `TEST_OTA_API_MANIFEST_URL`, `OTA_RELEASE_DOWNLOAD`, `TEST_OTA_RELEASE_DOWNLOAD`, `KERNEL_RELEASE_DOWNLOAD` | The nine addresses derived from those repository names in the unredacted source: `OTA_RAW_MAIN` and `TEST_OTA_RAW_MAIN` are `https://raw.githubusercontent.com/<owner>/<repo>/main/` with the final slash; the manifest URLs add `ota_manifest.json` to those raw roots; the API manifest URLs are `https://api.github.com/repos/<owner>/<repo>/contents/ota_manifest.json`; the three release download roots are `https://github.com/<owner>/<repo>/releases/download/` |
| `OtaCheckJobService.DEFAULT_MANIFEST_URL`, `GITHUB_API_MANIFEST_URL`, `TEST_MANIFEST_URL`, `TEST_GITHUB_API_MANIFEST_URL` | The matching official and test manifest and API addresses from the row above |
| `OtaPublicFeed`, `OtaPatchCatalogSource`, `OtaTestInstallPolicy`, `UserInitEntryActivity` | No separate values: they read the official, test and release roots from `GithubOrigins` |
| `ProductSystemOtaPolicy.ORIGIN`, `R11OtaAuthority.OFFICIAL` | `https://github.com/<owner>/<repo>/releases/download/` for your official OTA repository |
| `KernelIndex.API` | `https://api.github.com/repos/<owner>/<kernel repo>/releases` |
| `KernelIndex.ROOT`, `LEGACY_ROOT` | `https://github.com/<owner>/<kernel repo>/releases/download/`. `LEGACY_ROOT` may stay empty |
| `KernelIndex.FEED`, `DIRECT_FEED` | Full raw GitHub addresses of your signed kernel catalogs. Both must contain `/main/`; unused feeds may stay empty |
| `KernelIndex.NOTES` | Full raw GitHub address of the kernel release notes JSON. May stay empty |
| `KernelIndex.NAME`, `DIRECT_NAME` | Catalog file names. Replace the placeholders with the names used for your GitHub release assets |
| `AutoLogTransport.URL_BASE` | Your HTTPS telemetry base address without a final slash. The code appends `-profile` when it reads a plan |
| `BugReportRelay`, first argument of `RelayTransport.endpoint` | Your HTTPS report address. Its path must equal `RelayTransport.PATH`, with no query string |
| `BugReplyManager.PRIMARY_REPLIES_URL`, `REPLIES_API_URL`, `REPLIES_RAW_URL` | Your HTTPS primary replies JSON, GitHub contents API URL for `bug_replies.json`, and raw GitHub address for `bug_replies.json`. Supply at least one |
| `TestApproval.URL_TEXT` | Your HTTPS approval server address |
| `TestKernelDisplay.DIR`, `FEED`, `KEY`, `LEAF` | Asset folder with a final slash, name of the asset that holds the catalog address, name of the DER key asset (RSA-3072, exponent 65537, different from `KernelPins.SPKI`), and the catalog file name at the end of that address |

### Device paths

| Setting | Value to supply |
| --- | --- |
| `RomRestore.BASE_RECORD`, `FirstUpgrade.BASE_RECORD` | Absolute path of the base-version JSON in your system image, with `version_code` and `version_name`. Use the same path in both files |

### Parts that need code, not only values

Filling in the tables does not restore these parts:

- `KernelBundle.SOCKET` is the abstract socket name of your own root service. The service is not included. Keep the check that the peer UID is 0 where the exchange is restored.
- The `READ`, `ENABLE`, `DISABLE` constants in `DexModeActivity` and `DexPanel`, the `READ`, `CHANGE`, `REPLY` constants in `SmartPanel`, the `CHANGE`, `ERASE` constants in `FaceScorePanel`, and the command names in `RegionPicker.Field` are names that you define together with that service. You must also write the omitted exchange in `DexModeActivity.request`, `DexPanel.exchange`, `SmartPanel.request`, `FaceScorePanel.request`, `TestKernelDisplay.evidence`, `RomRestore.request`, `RomRestore.now`, `RomRestore.patches`, `BootReport.read`, `AutoLogService.sampleDetail`, `AutoLogService.probe`, `V8Snapshot.read`, `R11OtaAuthority.actual`, `OtaPatchCatalogDevice.installerRead`, and `KernelClient.readChain`, `unlockBase` and `request`. Commands that change a setting also need to carry the old and new values.
- `KernelClient.factoryBase()` must read the base build record in your system image and compare it with your expected base build identity (the removed `FactoryChain.BUILD` constant).
- `KernelSeed.text(boolean)` must return the signed seed catalog for your kernel layout.
- `DiagRequestHelper` omits file and folder requests. They stay unsupported unless you add your own path validation.
- `AndroidManifest.xml` needs the privileged permissions, providers, push receiver, companion package queries and entry points for your app. Privileged permissions also require your platform signature or a privileged-permission allowlist.

This is a partial source release, not a standalone build or an installable OTA. It does not include all ROM changes shipped with build 143.
